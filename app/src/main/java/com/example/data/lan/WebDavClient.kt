package com.example.data.lan

import com.example.data.model.LanEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Credentials
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.io.StringReader
import java.net.URLDecoder
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Real WebDAV client (PROPFIND, GET, PUT, MKCOL, MOVE, DELETE) for LAN / self-hosted servers.
 * Kept strictly separated from Google Drive cloud storage.
 */
class WebDavClient(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build(),
) {
    suspend fun list(baseUrl: String, username: String, password: String): Result<List<LanEntry>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val normalized = baseUrl.trim().trimEnd('/') + "/"
                validateEndpoint(normalized)
                val auth = Credentials.basic(username, password)
                val propBody = """
                    <?xml version="1.0" encoding="utf-8"?>
                    <d:propfind xmlns:d="DAV:">
                      <d:prop>
                        <d:displayname/>
                        <d:getcontentlength/>
                        <d:getlastmodified/>
                        <d:resourcetype/>
                      </d:prop>
                    </d:propfind>
                """.trimIndent().toRequestBody("application/xml; charset=utf-8".toMediaType())

                val req = Request.Builder()
                    .url(normalized)
                    .header("Authorization", auth)
                    .header("Depth", "1")
                    .method("PROPFIND", propBody)
                    .build()

                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful && resp.code != 207) {
                        throw IOException("WebDAV server returned HTTP ${resp.code}.")
                    }
                    val xml = resp.body?.string().orEmpty()
                    parsePropfind(xml, normalized)
                }
            }
        }

    suspend fun createFolder(targetUrl: String, username: String, password: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                validateEndpoint(targetUrl)
                val req = Request.Builder()
                    .url(targetUrl.trimEnd('/') + "/")
                    .header("Authorization", Credentials.basic(username, password))
                    .method("MKCOL", null)
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) throw IOException("MKCOL failed: HTTP ${resp.code}")
                }
            }
        }

    suspend fun delete(targetUrl: String, username: String, password: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                validateEndpoint(targetUrl)
                val req = Request.Builder()
                    .url(targetUrl)
                    .header("Authorization", Credentials.basic(username, password))
                    .delete()
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) throw IOException("DELETE failed: HTTP ${resp.code}")
                }
            }
        }

    suspend fun upload(targetUrl: String, username: String, password: String, input: InputStream): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                validateEndpoint(targetUrl)
                val bytes = input.readBytes()
                val req = Request.Builder()
                    .url(targetUrl)
                    .header("Authorization", Credentials.basic(username, password))
                    .put(bytes.toRequestBody("application/octet-stream".toMediaType()))
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) throw IOException("PUT failed: HTTP ${resp.code}")
                }
            }
        }

    suspend fun download(targetUrl: String, username: String, password: String, out: OutputStream): Result<Long> =
        withContext(Dispatchers.IO) {
            runCatching {
                validateEndpoint(targetUrl)
                val req = Request.Builder()
                    .url(targetUrl)
                    .header("Authorization", Credentials.basic(username, password))
                    .get()
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) throw IOException("GET failed: HTTP ${resp.code}")
                    val body = resp.body ?: throw IOException("Empty WebDAV response.")
                    body.byteStream().use { it.copyTo(out) }
                }
            }
        }

    private fun validateEndpoint(url: String) {
        val lower = url.lowercase()
        require(lower.startsWith("https://") || lower.startsWith("http://localhost") || lower.startsWith("http://127.0.0.1")) {
            "Use an HTTPS WebDAV endpoint (e.g., https://nas.local/webdav). Plaintext HTTP is disabled by network security policy except on localhost."
        }
    }

    private fun parsePropfind(xml: String, requestUrl: String): List<LanEntry> {
        val results = mutableListOf<LanEntry>()
        val factory = XmlPullParserFactory.newInstance().apply { isNamespaceAware = true }
        val parser = factory.newPullParser().apply { setInput(StringReader(xml)) }
        var inResponse = false
        var href = ""
        var displayName = ""
        var contentLength = 0L
        var lastMod = 0L
        var isCollection = false
        var currentTag = ""

        val dateFormat = SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss zzz", Locale.US)

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    currentTag = parser.name
                    when (currentTag) {
                        "response" -> {
                            inResponse = true
                            href = ""
                            displayName = ""
                            contentLength = 0L
                            lastMod = 0L
                            isCollection = false
                        }
                        "collection" -> if (inResponse) isCollection = true
                    }
                }
                XmlPullParser.TEXT -> {
                    if (inResponse) {
                        val text = parser.text.trim()
                        if (text.isNotEmpty()) {
                            when (currentTag) {
                                "href" -> href = text
                                "displayname" -> displayName = text
                                "getcontentlength" -> contentLength = text.toLongOrNull() ?: 0L
                                "getlastmodified" -> lastMod = runCatching { dateFormat.parse(text)?.time ?: 0L }.getOrDefault(0L)
                            }
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (parser.name == "response" && inResponse) {
                        inResponse = false
                        val decodedPath = runCatching { URLDecoder.decode(href, "UTF-8") }.getOrDefault(href)
                        val requestPath = runCatching { java.net.URI(requestUrl).path.trimEnd('/') }.getOrDefault("")
                        val cleanHrefPath = decodedPath.trimEnd('/')
                        if (cleanHrefPath.isNotEmpty() && cleanHrefPath != requestPath) {
                            val resolvedUrl = runCatching {
                                java.net.URI(requestUrl).resolve(href).toString()
                            }.getOrDefault(requestUrl + decodedPath.trimStart('/'))
                            val fallbackName = cleanHrefPath.substringAfterLast('/')
                            results.add(
                                LanEntry(
                                    name = displayName.ifBlank { fallbackName },
                                    path = resolvedUrl,
                                    isDirectory = isCollection,
                                    sizeBytes = contentLength,
                                    lastModifiedMs = lastMod,
                                )
                            )
                        }
                    }
                    currentTag = ""
                }
            }
            event = parser.next()
        }
        return results.sortedWith(compareBy({ !it.isDirectory }, { it.name.lowercase() }))
    }
}
