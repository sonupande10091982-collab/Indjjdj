package com.example.data.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Hardware/Android-Keystore-backed AES/GCM encrypted secret storage.
 * Stores OAuth tokens, client configuration, and LAN credentials without plaintext exposure.
 */
class KeystoreVault(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val keyStore: KeyStore by lazy {
        KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
    }

    @Synchronized
    private fun getOrCreateKey(): SecretKey {
        val existing = keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry
        if (existing != null) return existing.secretKey
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    fun putSecret(key: String, value: String) {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val iv = cipher.iv
        val encrypted = cipher.doFinal(value.toByteArray(StandardCharsets.UTF_8))
        val encodedIv = Base64.encodeToString(iv, Base64.NO_WRAP)
        val encodedCipher = Base64.encodeToString(encrypted, Base64.NO_WRAP)
        prefs.edit().putString(key, "$encodedIv:$encodedCipher").apply()
    }

    fun getSecret(key: String): String? {
        val stored = prefs.getString(key, null) ?: return null
        val parts = stored.split(":")
        if (parts.size != 2) return null
        return runCatching {
            val iv = Base64.decode(parts[0], Base64.NO_WRAP)
            val cipherBytes = Base64.decode(parts[1], Base64.NO_WRAP)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(cipherBytes), StandardCharsets.UTF_8)
        }.getOrNull()
    }

    fun removeSecret(key: String) {
        prefs.edit().remove(key).apply()
    }

    fun clearAllDriveTokens() {
        prefs.edit()
            .remove(KEY_DRIVE_ACCESS_TOKEN)
            .remove(KEY_DRIVE_REFRESH_TOKEN)
            .remove(KEY_DRIVE_TOKEN_EXPIRY_MS)
            .remove(KEY_DRIVE_SCOPE)
            .remove(KEY_DRIVE_ACCOUNT_EMAIL)
            .remove(KEY_DRIVE_ACCOUNT_NAME)
            .apply()
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "deskostv_vault_aes256"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val PREFS_NAME = "deskostv_secure_vault"

        const val KEY_DRIVE_CLIENT_ID = "drive_oauth_client_id"
        const val KEY_DRIVE_CLIENT_SECRET = "drive_oauth_client_secret"
        const val KEY_DRIVE_ACCESS_TOKEN = "drive_access_token"
        const val KEY_DRIVE_REFRESH_TOKEN = "drive_refresh_token"
        const val KEY_DRIVE_TOKEN_EXPIRY_MS = "drive_token_expiry_ms"
        const val KEY_DRIVE_SCOPE = "drive_scope"
        const val KEY_DRIVE_ACCOUNT_EMAIL = "drive_account_email"
        const val KEY_DRIVE_ACCOUNT_NAME = "drive_account_name"
        const val KEY_LAN_SERVERS_JSON = "lan_servers_json"

        fun lanPasswordKey(serverId: String): String = "lan_pwd_$serverId"
    }
}
