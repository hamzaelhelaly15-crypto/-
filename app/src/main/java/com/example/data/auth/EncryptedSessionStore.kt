package com.example.data.auth

import android.content.Context
import com.example.data.security.CryptoBox
import org.json.JSONObject

enum class OwnerAuthProvider {
    GOOGLE,
    PASSWORD;

    companion object {
        fun safeValueOf(raw: String?): OwnerAuthProvider =
            entries.firstOrNull { it.name == raw } ?: GOOGLE
    }
}

data class OwnerSession(
    val uid: String,
    val email: String,
    val displayName: String,
    val authProvider: OwnerAuthProvider,
    val emailVerified: Boolean,
    val mustChangePassword: Boolean,
    val lastVerifiedAtMillis: Long
)

/**
 * Stores the verified single-owner session encrypted at rest using CryptoBox
 * so the owner can open and work in the app securely even without internet connectivity.
 */
class EncryptedSessionStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun saveSession(session: OwnerSession) {
        val json = JSONObject().apply {
            put("uid", session.uid)
            put("email", session.email)
            put("displayName", session.displayName)
            put("authProvider", session.authProvider.name)
            put("emailVerified", session.emailVerified)
            put("mustChangePassword", session.mustChangePassword)
            put("lastVerifiedAtMillis", session.lastVerifiedAtMillis)
        }.toString()
        val encrypted = CryptoBox.encrypt(json)
        prefs.edit().putString(KEY_SESSION, encrypted).apply()
    }

    fun loadSession(): OwnerSession? {
        val raw = prefs.getString(KEY_SESSION, null) ?: return null
        return try {
            val decrypted = CryptoBox.decrypt(raw)
            val obj = JSONObject(decrypted)
            val uid = obj.optString("uid", "")
            val verified = obj.optBoolean("emailVerified", false)
            if (uid.isBlank() || !verified) return null
            OwnerSession(
                uid = uid,
                email = obj.optString("email", ""),
                displayName = obj.optString("displayName", ""),
                authProvider = OwnerAuthProvider.safeValueOf(obj.optString("authProvider")),
                emailVerified = true,
                mustChangePassword = obj.optBoolean("mustChangePassword", false),
                lastVerifiedAtMillis = obj.optLong("lastVerifiedAtMillis", 0L)
            )
        } catch (_: Exception) {
            null
        }
    }

    fun updateMustChangePassword(mustChange: Boolean) {
        val current = loadSession() ?: return
        saveSession(current.copy(mustChangePassword = mustChange, lastVerifiedAtMillis = System.currentTimeMillis()))
    }

    fun clearSession() {
        prefs.edit().remove(KEY_SESSION).apply()
    }

    companion object {
        private const val PREFS_NAME = "nl_owner_session_enc"
        private const val KEY_SESSION = "owner_session_v1"
    }
}
