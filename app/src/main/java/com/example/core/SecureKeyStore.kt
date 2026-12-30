package com.example.core

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

enum class ApiKeyProvider(val id: String, val label: String, val endpointHint: String) {
    GROK("grok", "Grok (xAI)", "api.x.ai"),
    GEMINI("gemini", "Google Gemini (Optional Override)", "generativelanguage.googleapis.com"),
    FISH_AUDIO("fish_audio", "Fish Audio TTS", "api.fish.audio"),
    CUSTOM("custom", "Future AI Provider", "Custom HTTPS endpoint")
}

/**
 * Hardware-backed Android Keystore AES-256-GCM storage for user-supplied API keys.
 * Secret keys NEVER leave the device in plaintext, are NEVER logged, and are NEVER written
 * to Firestore or source code.
 */
class SecureKeyStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    fun saveKey(provider: ApiKeyProvider, rawValue: String): Boolean {
        val trimmed = rawValue.trim()
        if (trimmed.isEmpty()) {
            deleteKey(provider)
            return true
        }
        return try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
            val iv = cipher.iv
            val encrypted = cipher.doFinal(trimmed.toByteArray(Charsets.UTF_8))
            val combined = ByteArray(iv.size + encrypted.size)
            System.arraycopy(iv, 0, combined, 0, iv.size)
            System.arraycopy(encrypted, 0, combined, iv.size, encrypted.size)
            prefs.edit()
                .putString(provider.id, Base64.encodeToString(combined, Base64.NO_WRAP))
                .apply()
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to encrypt key for ${provider.id}", e)
            false
        }
    }

    fun getKey(provider: ApiKeyProvider): String? {
        val encoded = prefs.getString(provider.id, null) ?: return null
        return try {
            val combined = Base64.decode(encoded, Base64.NO_WRAP)
            if (combined.size <= GCM_IV_LENGTH) return null
            val iv = combined.copyOfRange(0, GCM_IV_LENGTH)
            val ciphertext = combined.copyOfRange(GCM_IV_LENGTH, combined.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateSecretKey(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(ciphertext), Charsets.UTF_8)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to decrypt key for ${provider.id}", e)
            null
        }
    }

    fun deleteKey(provider: ApiKeyProvider) {
        prefs.edit().remove(provider.id).apply()
    }

    fun hasKey(provider: ApiKeyProvider): Boolean = !getKey(provider).isNullOrBlank()

    fun getMaskedKey(provider: ApiKeyProvider): String {
        val key = getKey(provider) ?: return ""
        return if (key.length <= 6) "••••••" else "${key.take(3)}••••••••${key.takeLast(4)}"
    }

    fun getCustomBaseUrl(): String = prefs.getString(CUSTOM_BASE_URL_KEY, "").orEmpty()

    fun saveCustomBaseUrl(url: String) {
        prefs.edit().putString(CUSTOM_BASE_URL_KEY, url.trim()).apply()
    }

    companion object {
        private const val TAG = "SecureKeyStore"
        private const val PREFS_NAME = "friday_secure_keys"
        private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
        private const val KEY_ALIAS = "friday_ai_master_key_v1"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_IV_LENGTH = 12
        private const val CUSTOM_BASE_URL_KEY = "custom_provider_base_url"
    }
}
