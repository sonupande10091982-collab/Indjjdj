package com.example.data.drive

import com.example.data.model.DriveItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okio.BufferedSink
import okio.source
import org.json.JSONObject
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.concurrent.TimeUnit

/**
 * Genuine Google Drive API v3 client using drive.file scope.
 * Never returns simulated data — surfaces real API errors and supports automatic token refresh.
 */
class GoogleDriveApi(
    private val oauth: GoogleDriveOAuth,
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(120, TimeUnit.SECONDS)
        .build(),
) {
    suspend fun listFiles(parentId: String = "root"): Result<List<DriveItem>> =
        executeWithAuth { token ->
            val escapedParent = parentId.replace("'", "\\'")
            val query = "'$escapedParent' in parents and trashed = false"
            val url = "$FILES_ENDPOINT".toHttpUrl().newBuilder()
                .addQueryParameter("q", query)
                .addQueryParameter("pageSize", "100")
                .addQueryParameter("orderBy", "folder,name_natural")
                .addQueryParameter("fields", "files(id,name,mimeType,size,modifiedTime,parents)")
                .build()
            val req = Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $token")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.code == 401) return@use AuthResult.Unauthorized
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@use AuthResult.Failure(parseApiError(raw, resp.code))
                }
                val arr = JSONObject(raw).optJSONArray("files")
                val items = buildList {
                    if (arr != null) {
                        for (i in 0 until arr.length()) {
                            val obj = arr.getJSONObject(i)
                            val mime = obj.optString("mimeType")
                            val parents = obj.optJSONArray("parents")
                            add(
                                DriveItem(
                                    id = obj.getString("id"),
                                    name = obj.optString("name", "Untitled"),
                                    mimeType = mime,
                                    sizeBytes = obj.optString("size").toLongOrNull() ?: 0L,
                                    modifiedTime = obj.optString("modifiedTime"),
                                    parentId = if (parents != null && parents.length() > 0) parents.getString(0) else null,
                                    isFolder = mime == FOLDER_MIME,
                                )
                            )
                        }
                    }
                }
                AuthResult.Success(items)
            }
        }

    suspend fun createFolder(name: String, parentId: String = "root"): Result<DriveItem> =
        executeWithAuth { token ->
            val bodyJson = JSONObject()
                .put("name", name.trim())
                .put("mimeType", FOLDER_MIME)
                .put("parents", org.json.JSONArray().put(parentId))
            val req = Request.Builder()
                .url("$FILES_ENDPOINT?fields=id,name,mimeType,size,modifiedTime,parents")
                .header("Authorization", "Bearer $token")
                .post(bodyJson.toString().toRequestBody(JSON_MEDIA))
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.code == 401) return@use AuthResult.Unauthorized
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) return@use AuthResult.Failure(parseApiError(raw, resp.code))
                val obj = JSONObject(raw)
                AuthResult.Success(
                    DriveItem(
                        id = obj.getString("id"),
                        name = obj.optString("name", name),
                        mimeType = FOLDER_MIME,
                        sizeBytes = 0L,
                        modifiedTime = obj.optString("modifiedTime"),
                        parentId = parentId,
                        isFolder = true,
                    )
                )
            }
        }

    suspend fun uploadStream(
        name: String,
        mimeType: String,
        parentId: String,
        totalBytes: Long,
        streamProvider: () -> InputStream,
        onProgress: (Long, Long) -> Unit,
    ): Result<DriveItem> = executeWithAuth { token ->
        val metadataJson = JSONObject()
            .put("name", name)
            .put("parents", org.json.JSONArray().put(parentId))
            .toString()

        val progressBody = object : RequestBody() {
            override fun contentType() = mimeType.ifBlank { "application/octet-stream" }.toMediaType()
            override fun contentLength(): Long = if (totalBytes > 0) totalBytes else -1L
            override fun writeTo(sink: BufferedSink) {
                streamProvider().use { input ->
                    val source = input.source()
                    var transferred = 0L
                    var read: Long
                    while (source.read(sink.buffer, 8192L).also { read = it } != -1L) {
                        transferred += read
                        sink.emitCompleteSegments()
                        onProgress(transferred, totalBytes.coerceAtLeast(transferred))
                    }
                }
            }
        }

        val multipart = MultipartBody.Builder()
            .setType("multipart/related".toMediaType())
            .addPart(metadataJson.toRequestBody(JSON_MEDIA))
            .addPart(progressBody)
            .build()

        val req = Request.Builder()
            .url("$UPLOAD_ENDPOINT?uploadType=multipart&fields=id,name,mimeType,size,modifiedTime")
            .header("Authorization", "Bearer $token")
            .post(multipart)
            .build()

        client.newCall(req).execute().use { resp ->
            if (resp.code == 401) return@use AuthResult.Unauthorized
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) return@use AuthResult.Failure(parseApiError(raw, resp.code))
            val obj = JSONObject(raw)
            AuthResult.Success(
                DriveItem(
                    id = obj.getString("id"),
                    name = obj.optString("name", name),
                    mimeType = obj.optString("mimeType", mimeType),
                    sizeBytes = obj.optString("size").toLongOrNull() ?: totalBytes,
                    modifiedTime = obj.optString("modifiedTime"),
                    parentId = parentId,
                    isFolder = false,
                )
            )
        }
    }

    suspend fun downloadFile(
        fileId: String,
        expectedBytes: Long,
        outputStream: OutputStream,
        onProgress: (Long, Long) -> Unit,
    ): Result<Long> = executeWithAuth { token ->
        val req = Request.Builder()
            .url("$FILES_ENDPOINT/$fileId?alt=media")
            .header("Authorization", "Bearer $token")
            .get()
            .build()
        client.newCall(req).execute().use { resp ->
            if (resp.code == 401) return@use AuthResult.Unauthorized
            if (!resp.isSuccessful) {
                val raw = resp.body?.string().orEmpty()
                return@use AuthResult.Failure(parseApiError(raw, resp.code))
            }
            val body = resp.body ?: return@use AuthResult.Failure("Empty response body from Drive.")
            val total = body.contentLength().takeIf { it > 0 } ?: expectedBytes
            var transferred = 0L
            val buf = ByteArray(16 * 1024)
            body.byteStream().use { input ->
                while (true) {
                    val read = input.read(buf)
                    if (read <= 0) break
                    outputStream.write(buf, 0, read)
                    transferred += read
                    onProgress(transferred, total.coerceAtLeast(transferred))
                }
            }
            outputStream.flush()
            AuthResult.Success(transferred)
        }
    }

    suspend fun renameFile(fileId: String, newName: String): Result<DriveItem> =
        executeWithAuth { token ->
            val bodyJson = JSONObject().put("name", newName.trim()).toString()
            val req = Request.Builder()
                .url("$FILES_ENDPOINT/$fileId?fields=id,name,mimeType,size,modifiedTime,parents")
                .header("Authorization", "Bearer $token")
                .patch(bodyJson.toRequestBody(JSON_MEDIA))
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.code == 401) return@use AuthResult.Unauthorized
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) return@use AuthResult.Failure(parseApiError(raw, resp.code))
                val obj = JSONObject(raw)
                val mime = obj.optString("mimeType")
                AuthResult.Success(
                    DriveItem(
                        id = obj.getString("id"),
                        name = obj.optString("name", newName),
                        mimeType = mime,
                        sizeBytes = obj.optString("size").toLongOrNull() ?: 0L,
                        modifiedTime = obj.optString("modifiedTime"),
                        parentId = null,
                        isFolder = mime == FOLDER_MIME,
                    )
                )
            }
        }

    suspend fun deleteFile(fileId: String): Result<Unit> =
        executeWithAuth { token ->
            val req = Request.Builder()
                .url("$FILES_ENDPOINT/$fileId")
                .header("Authorization", "Bearer $token")
                .delete()
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.code == 401) return@use AuthResult.Unauthorized
                if (!resp.isSuccessful) {
                    val raw = resp.body?.string().orEmpty()
                    return@use AuthResult.Failure(parseApiError(raw, resp.code))
                }
                AuthResult.Success(Unit)
            }
        }

    private sealed interface AuthResult<out T> {
        data class Success<T>(val data: T) : AuthResult<T>
        data object Unauthorized : AuthResult<Nothing>
        data class Failure(val message: String) : AuthResult<Nothing>
    }

    private suspend fun <T> executeWithAuth(block: (String) -> AuthResult<T>): Result<T> =
        withContext(Dispatchers.IO) {
            val tokenRes = oauth.getValidAccessToken()
            val token = tokenRes.getOrElse { return@withContext Result.failure(it) }
            try {
                when (val first = block(token)) {
                    is AuthResult.Success -> Result.success(first.data)
                    is AuthResult.Failure -> Result.failure(IOException(first.message))
                    AuthResult.Unauthorized -> {
                        val refreshed = oauth.refreshAccessToken()
                            .getOrElse { return@withContext Result.failure(it) }
                        when (val retry = block(refreshed)) {
                            is AuthResult.Success -> Result.success(retry.data)
                            is AuthResult.Failure -> Result.failure(IOException(retry.message))
                            AuthResult.Unauthorized -> Result.failure(
                                IOException("Google Drive authorization expired. Please reconnect.")
                            )
                        }
                    }
                }
            } catch (e: IOException) {
                Result.failure(IOException("Network error: ${e.message ?: "Unable to reach Google Drive"}"))
            }
        }

    private fun parseApiError(raw: String, code: Int): String {
        val parsed = runCatching {
            JSONObject(raw).optJSONObject("error")?.optString("message")
        }.getOrNull()
        return parsed?.takeIf { it.isNotBlank() } ?: "Google Drive API returned HTTP $code"
    }

    companion object {
        const val FOLDER_MIME = "application/vnd.google-apps.folder"
        private const val FILES_ENDPOINT = "https://www.googleapis.com/drive/v3/files"
        private const val UPLOAD_ENDPOINT = "https://www.googleapis.com/upload/drive/v3/files"
        private val JSON_MEDIA = "application/json; charset=UTF-8".toMediaType()
    }
}
