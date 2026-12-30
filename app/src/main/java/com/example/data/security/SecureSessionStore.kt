package com.example.data.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.example.data.model.RingAuthSession
import java.security.KeyStore
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Encrypts sensitive Ring OAuth credentials on-device using an Android Keystore AES-256-GCM key.
 * Excluded from Android cloud backup and device transfer via XML backup rules.
 */
class SecureSessionStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getOrCreateHardwareId(): String {
        val existing = prefs.getString(KEY_HARDWARE_ID, null)
        if (!existing.isNullOrBlank()) return existing
        val generated = UUID.randomUUID().toString()
        prefs.edit().putString(KEY_HARDWARE_ID, generated).apply()
        return generated
    }

    fun saveSession(session: RingAuthSession) {
        val editor = prefs.edit()
        editor.putString(KEY_EMAIL, encrypt(session.email))
        editor.putString(KEY_ACCESS_TOKEN, encrypt(session.accessToken))
        editor.putString(KEY_REFRESH_TOKEN, encrypt(session.refreshToken))
        editor.putLong(KEY_EXPIRES_AT, session.expiresAtEpochSec)
        editor.putString(KEY_HARDWARE_ID, session.hardwareId)
        editor.apply()
    }

    fun loadSession(): RingAuthSession? {
        val encAccess = prefs.getString(KEY_ACCESS_TOKEN, null) ?: return null
        val encRefresh = prefs.getString(KEY_REFRESH_TOKEN, null) ?: return null
        val encEmail = prefs.getString(KEY_EMAIL, null)
        val expiresAt = prefs.getLong(KEY_EXPIRES_AT, 0L)
        val hardwareId = getOrCreateHardwareId()

        val access = decrypt(encAccess) ?: return null
        val refresh = decrypt(encRefresh) ?: return null
        val email = encEmail?.let(::decrypt).orEmpty()

        return RingAuthSession(
            email = email,
            accessToken = access,
            refreshToken = refresh,
            expiresAtEpochSec = expiresAt,
            hardwareId = hardwareId,
        )
    }

    fun clearSession() {
        prefs.edit()
            .remove(KEY_EMAIL)
            .remove(KEY_ACCESS_TOKEN)
            .remove(KEY_REFRESH_TOKEN)
            .remove(KEY_EXPIRES_AT)
            .apply()
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null)
        if (existing is SecretKey) return existing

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

    private fun encrypt(plainText: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val iv = cipher.iv
        val cipherBytes = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        val ivB64 = Base64.encodeToString(iv, Base64.NO_WRAP)
        val dataB64 = Base64.encodeToString(cipherBytes, Base64.NO_WRAP)
        return "$ivB64:$dataB64"
    }

    private fun decrypt(encoded: String): String? {
        return runCatching {
            val parts = encoded.split(':', limit = 2)
            if (parts.size != 2) return null
            val iv = Base64.decode(parts[0], Base64.NO_WRAP)
            val cipherBytes = Base64.decode(parts[1], Base64.NO_WRAP)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
        }.getOrNull()
    }

    private companion object {
        const val PREFS_NAME = "ring_secure_session"
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val KEY_ALIAS = "ringview_session_aes_gcm"
        const val TRANSFORMATION = "AES/GCM/NoPadding"

        const val KEY_EMAIL = "enc_email"
        const val KEY_ACCESS_TOKEN = "enc_access_token"
        const val KEY_REFRESH_TOKEN = "enc_refresh_token"
        const val KEY_EXPIRES_AT = "expires_at_epoch"
        const val KEY_HARDWARE_ID = "hardware_id"
    }
}
