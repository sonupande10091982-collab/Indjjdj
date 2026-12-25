package com.example.data.drive

import com.example.data.model.DriveAuthState
import com.example.data.model.DriveOAuthConfig
import com.example.data.security.KeystoreVault
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Real Google OAuth 2.0 for TV and Limited-Input Device Applications.
 * Uses minimum appropriate Drive scope: https://www.googleapis.com/auth/drive.file
 * Zero hardcoded credentials — user configures OAuth Client ID (and optional Client Secret
 * issued by Google Cloud Console for "TVs and Limited Input devices" clients).
 */
class GoogleDriveOAuth(
    private val vault: KeystoreVault,
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build(),
) {
    sealed interface PollResult {
        data object Pending : PollResult
        data class SlowDown(val newIntervalSec: Int) : PollResult
        data class Authorized(val email: String?, val displayName: String?, val scope: String) : PollResult
        data class Failed(val message: String, val isTerminal: Boolean) : PollResult
    }

    fun getConfig(): DriveOAuthConfig = DriveOAuthConfig(
        clientId = vault.getSecret(KeystoreVault.KEY_DRIVE_CLIENT_ID).orEmpty(),
        clientSecret = vault.getSecret(KeystoreVault.KEY_DRIVE_CLIENT_SECRET).orEmpty(),
    )

    fun saveConfig(config: DriveOAuthConfig) {
        val id = config.clientId.trim()
        val secret = config.clientSecret.trim()
        if (id.isEmpty()) {
            vault.removeSecret(KeystoreVault.KEY_DRIVE_CLIENT_ID)
        } else {
            vault.putSecret(KeystoreVault.KEY_DRIVE_CLIENT_ID, id)
        }
        if (secret.isEmpty()) {
            vault.removeSecret(KeystoreVault.KEY_DRIVE_CLIENT_SECRET)
        } else {
            vault.putSecret(KeystoreVault.KEY_DRIVE_CLIENT_SECRET, secret)
        }
    }

    fun currentSessionState(): DriveAuthState {
        val refreshToken = vault.getSecret(KeystoreVault.KEY_DRIVE_REFRESH_TOKEN)
        val accessToken = vault.getSecret(KeystoreVault.KEY_DRIVE_ACCESS_TOKEN)
        return if (!refreshToken.isNullOrBlank() || !accessToken.isNullOrBlank()) {
            DriveAuthState.Connected(
                email = vault.getSecret(KeystoreVault.KEY_DRIVE_ACCOUNT_EMAIL),
                displayName = vault.getSecret(KeystoreVault.KEY_DRIVE_ACCOUNT_NAME),
                scope = vault.getSecret(KeystoreVault.KEY_DRIVE_SCOPE) ?: DRIVE_FILE_SCOPE,
                connectedAtMs = System.currentTimeMillis(),
            )
        } else {
            DriveAuthState.Disconnected
        }
    }

    suspend fun requestDeviceCode(): Result<DriveAuthState.AwaitingDeviceCode> = withContext(Dispatchers.IO) {
        val config = getConfig()
        if (config.clientId.isBlank()) {
            return@withContext Result.failure(
                IllegalStateException(
                    "Google OAuth Client ID is not configured. Open Manual Configuration and enter a 'TVs and Limited Input devices' OAuth Client ID from Google Cloud Console."
                )
            )
        }
        val body = FormBody.Builder()
            .add("client_id", config.clientId)
            .add("scope", DRIVE_FILE_SCOPE)
            .build()

        val request = Request.Builder()
            .url(DEVICE_CODE_ENDPOINT)
            .post(body)
            .build()

        try {
            client.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                val json = runCatching { JSONObject(raw) }.getOrNull()
                if (!response.isSuccessful) {
                    val errDesc = json?.optString("error_description")
                        ?.takeIf { it.isNotBlank() }
                        ?: json?.optString("error")
                        ?.takeIf { it.isNotBlank() }
                        ?: "HTTP ${response.code} from Google OAuth"
                    return@withContext Result.failure(IOException(errDesc))
                }
                if (json == null) {
                    return@withContext Result.failure(IOException("Invalid response from Google OAuth endpoint."))
                }
                val deviceCode = json.optString("device_code")
                val userCode = json.optString("user_code")
                val verificationUrl = json.optString("verification_url").ifBlank {
                    json.optString("verification_uri", "https://www.google.com/device")
                }
                val expiresIn = json.optInt("expires_in", 1800)
                val interval = json.optInt("interval", 5).coerceAtLeast(5)
                if (deviceCode.isBlank() || userCode.isBlank()) {
                    return@withContext Result.failure(IOException("Google OAuth did not return a device verification code."))
                }
                Result.success(
                    DriveAuthState.AwaitingDeviceCode(
                        verificationUrl = verificationUrl,
                        userCode = userCode,
                        deviceCode = deviceCode,
                        expiresAtEpochMs = System.currentTimeMillis() + expiresIn * 1000L,
                        intervalSec = interval,
                    )
                )
            }
        } catch (e: IOException) {
            Result.failure(IOException("Network error contacting Google OAuth: ${e.message ?: "check internet connection"}"))
        }
    }

    suspend fun pollForToken(challenge: DriveAuthState.AwaitingDeviceCode): PollResult = withContext(Dispatchers.IO) {
        val config = getConfig()
        if (config.clientId.isBlank()) {
            return@withContext PollResult.Failed("OAuth Client ID was cleared.", isTerminal = true)
        }
        val form = FormBody.Builder()
            .add("client_id", config.clientId)
            .add("device_code", challenge.deviceCode)
            .add("grant_type", DEVICE_GRANT_TYPE)
        if (config.clientSecret.isNotBlank()) {
            form.add("client_secret", config.clientSecret)
        }
        val request = Request.Builder()
            .url(TOKEN_ENDPOINT)
            .post(form.build())
            .build()

        try {
            client.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                val json = runCatching { JSONObject(raw) }.getOrNull()
                    ?: return@withContext PollResult.Failed("Malformed token response.", isTerminal = false)

                if (response.isSuccessful) {
                    val accessToken = json.optString("access_token")
                    if (accessToken.isBlank()) {
                        return@withContext PollResult.Failed("Google returned an empty access token.", isTerminal = true)
                    }
                    val refreshToken = json.optString("refresh_token").takeIf { it.isNotBlank() }
                    val expiresIn = json.optLong("expires_in", 3600L)
                    val scope = json.optString("scope", DRIVE_FILE_SCOPE)

                    vault.putSecret(KeystoreVault.KEY_DRIVE_ACCESS_TOKEN, accessToken)
                    vault.putSecret(
                        KeystoreVault.KEY_DRIVE_TOKEN_EXPIRY_MS,
                        (System.currentTimeMillis() + (expiresIn - 60) * 1000L).toString(),
                    )
                    vault.putSecret(KeystoreVault.KEY_DRIVE_SCOPE, scope)
                    if (refreshToken != null) {
                        vault.putSecret(KeystoreVault.KEY_DRIVE_REFRESH_TOKEN, refreshToken)
                    }
                    val userInfo = fetchDriveAccountInfo(accessToken)
                    if (userInfo.first != null) vault.putSecret(KeystoreVault.KEY_DRIVE_ACCOUNT_EMAIL, userInfo.first!!)
                    if (userInfo.second != null) vault.putSecret(KeystoreVault.KEY_DRIVE_ACCOUNT_NAME, userInfo.second!!)
                    return@withContext PollResult.Authorized(userInfo.first, userInfo.second, scope)
                }

                when (val error = json.optString("error")) {
                    "authorization_pending" -> PollResult.Pending
                    "slow_down" -> PollResult.SlowDown(challenge.intervalSec + 5)
                    "access_denied" -> PollResult.Failed("Authorization was cancelled or denied.", isTerminal = true)
                    "expired_token" -> PollResult.Failed("Device code expired. Start sign-in again.", isTerminal = true)
                    else -> {
                        val desc = json.optString("error_description").ifBlank { error.ifBlank { "HTTP ${response.code}" } }
                        PollResult.Failed(desc, isTerminal = true)
                    }
                }
            }
        } catch (e: IOException) {
            PollResult.Failed("Connection lost while verifying sign-in: ${e.message}", isTerminal = false)
        }
    }

    suspend fun getValidAccessToken(): Result<String> = withContext(Dispatchers.IO) {
        val currentToken = vault.getSecret(KeystoreVault.KEY_DRIVE_ACCESS_TOKEN)
        val expiryMs = vault.getSecret(KeystoreVault.KEY_DRIVE_TOKEN_EXPIRY_MS)?.toLongOrNull() ?: 0L
        if (!currentToken.isNullOrBlank() && System.currentTimeMillis() < expiryMs) {
            return@withContext Result.success(currentToken)
        }
        refreshAccessToken()
    }

    suspend fun refreshAccessToken(): Result<String> = withContext(Dispatchers.IO) {
        val refreshToken = vault.getSecret(KeystoreVault.KEY_DRIVE_REFRESH_TOKEN)
            ?: return@withContext Result.failure(IllegalStateException("Session expired. Please reconnect Google Drive."))
        val config = getConfig()
        if (config.clientId.isBlank()) {
            return@withContext Result.failure(IllegalStateException("OAuth Client ID is missing."))
        }

        val form = FormBody.Builder()
            .add("client_id", config.clientId)
            .add("refresh_token", refreshToken)
            .add("grant_type", "refresh_token")
        if (config.clientSecret.isNotBlank()) {
            form.add("client_secret", config.clientSecret)
        }

        val request = Request.Builder()
            .url(TOKEN_ENDPOINT)
            .post(form.build())
            .build()

        try {
            client.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                val json = runCatching { JSONObject(raw) }.getOrNull()
                if (!response.isSuccessful || json == null) {
                    val err = json?.optString("error_description")
                        ?.takeIf { it.isNotBlank() }
                        ?: "Failed to refresh Google Drive session (HTTP ${response.code})."
                    if (response.code == 400 || response.code == 401) {
                        vault.clearAllDriveTokens()
                    }
                    return@withContext Result.failure(IOException(err))
                }
                val newToken = json.optString("access_token")
                if (newToken.isBlank()) {
                    return@withContext Result.failure(IOException("Token refresh returned an empty access token."))
                }
                val expiresIn = json.optLong("expires_in", 3600L)
                vault.putSecret(KeystoreVault.KEY_DRIVE_ACCESS_TOKEN, newToken)
                vault.putSecret(
                    KeystoreVault.KEY_DRIVE_TOKEN_EXPIRY_MS,
                    (System.currentTimeMillis() + (expiresIn - 60) * 1000L).toString(),
                )
                Result.success(newToken)
            }
        } catch (e: IOException) {
            Result.failure(IOException("Network error refreshing Google token: ${e.message}"))
        }
    }

    suspend fun disconnect(): Result<Unit> = withContext(Dispatchers.IO) {
        val tokenToRevoke = vault.getSecret(KeystoreVault.KEY_DRIVE_REFRESH_TOKEN)
            ?: vault.getSecret(KeystoreVault.KEY_DRIVE_ACCESS_TOKEN)
        if (!tokenToRevoke.isNullOrBlank()) {
            runCatching {
                val request = Request.Builder()
                    .url(REVOKE_ENDPOINT)
                    .post(FormBody.Builder().add("token", tokenToRevoke).build())
                    .build()
                client.newCall(request).execute().close()
            }
        }
        vault.clearAllDriveTokens()
        Result.success(Unit)
    }

    private fun fetchDriveAccountInfo(accessToken: String): Pair<String?, String?> {
        return runCatching {
            val req = Request.Builder()
                .url("https://www.googleapis.com/drive/v3/about?fields=user(displayName,emailAddress)")
                .header("Authorization", "Bearer $accessToken")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching null to null
                val user = JSONObject(resp.body?.string().orEmpty()).optJSONObject("user")
                val email = user?.optString("emailAddress")?.takeIf { it.isNotBlank() }
                val name = user?.optString("displayName")?.takeIf { it.isNotBlank() }
                email to name
            }
        }.getOrDefault(null to null)
    }

    companion object {
        const val DRIVE_FILE_SCOPE = "https://www.googleapis.com/auth/drive.file"
        private const val DEVICE_CODE_ENDPOINT = "https://oauth2.googleapis.com/device/code"
        private const val TOKEN_ENDPOINT = "https://oauth2.googleapis.com/token"
        private const val REVOKE_ENDPOINT = "https://oauth2.googleapis.com/revoke"
        private const val DEVICE_GRANT_TYPE = "urn:ietf:params:oauth:grant-type:device_code"
    }
}
