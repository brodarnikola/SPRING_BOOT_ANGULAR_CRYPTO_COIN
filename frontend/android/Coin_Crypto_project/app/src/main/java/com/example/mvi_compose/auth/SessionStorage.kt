package com.example.mvi_compose.auth

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import java.security.GeneralSecurityException
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

/** [isAdmin] only decides which screen to show. The backend protects the data. */
data class StoredSession(val refreshToken: String, val isAdmin: Boolean) {
    override fun toString() = "StoredSession(isAdmin=$isAdmin)"
}

interface SessionStorage {
    fun load(): StoredSession?
    fun save(session: StoredSession)
    fun clear()
}

/** Encrypts the refresh token with a key that never leaves the Android Keystore. */
@Singleton
class KeystoreSessionStorage @Inject constructor(
    @ApplicationContext context: Context
) : SessionStorage {

    // The backup rules in res/xml exclude this file by name
    private val preferences = context.getSharedPreferences("session", Context.MODE_PRIVATE)

    override fun load(): StoredSession? {
        val encrypted = preferences.getString(REFRESH_TOKEN, null) ?: return null
        return try {
            StoredSession(decrypt(encrypted), preferences.getBoolean(IS_ADMIN, false))
        } catch (e: GeneralSecurityException) {
            forgetUnreadableSession(e)
        } catch (e: IllegalArgumentException) {
            forgetUnreadableSession(e)
        }
    }

    override fun save(session: StoredSession) {
        val encrypted = try {
            encrypt(session.refreshToken)
        } catch (e: GeneralSecurityException) {
            Log.w("AUTH", "The session can't be saved, so it ends when the app closes", e)
            return clear()
        }
        // commit, because losing a new refresh token would end the login on the next start
        preferences.edit()
            .putString(REFRESH_TOKEN, encrypted)
            .putBoolean(IS_ADMIN, session.isAdmin)
            .commit()
    }

    override fun clear() {
        preferences.edit().clear().commit()
    }

    private fun forgetUnreadableSession(e: Exception): StoredSession? {
        Log.w("AUTH", "The saved session can't be read, so the user has to log in again", e)
        clear()
        return null
    }

    private fun encrypt(text: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key())
        return Base64.encodeToString(cipher.iv + cipher.doFinal(text.toByteArray()), Base64.NO_WRAP)
    }

    private fun decrypt(text: String): String {
        val bytes = Base64.decode(text, Base64.NO_WRAP)
        require(bytes.size > IV_BYTES) { "The saved session is too short" }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(TAG_BITS, bytes, 0, IV_BYTES))
        return String(cipher.doFinal(bytes, IV_BYTES, bytes.size - IV_BYTES))
    }

    private fun key(): SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }

        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .build()
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE)
            .apply { init(spec) }
            .generateKey()
    }

    private companion object {
        const val REFRESH_TOKEN = "refreshToken"
        const val IS_ADMIN = "isAdmin"
        const val KEYSTORE = "AndroidKeyStore"
        const val KEY_ALIAS = "session"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_BYTES = 12
        const val TAG_BITS = 128
    }
}
