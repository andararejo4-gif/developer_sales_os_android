package com.andararejo.salesos.data

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

data class UserSession(
    val token: String,
    val email: String,
    val name: String,
    val role: String,
    val tenantId: String,
    val projectId: String
)

class SessionManager(context: Context) {
    private val prefs: SharedPreferences = try {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            context,
            "devos_secure_prefs",
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    } catch (_: Exception) {
        context.getSharedPreferences("devos_fallback_prefs", Context.MODE_PRIVATE)
    }

    fun saveSession(session: UserSession) {
        prefs.edit()
            .putString("token", session.token)
            .putString("email", session.email)
            .putString("name", session.name)
            .putString("role", session.role)
            .putString("tenantId", session.tenantId)
            .putString("projectId", session.projectId)
            .apply()
    }

    fun getSession(): UserSession? {
        val token = prefs.getString("token", null) ?: return null
        if (token.isBlank()) return null
        return UserSession(
            token = token,
            email = prefs.getString("email", "") ?: "",
            name = prefs.getString("name", "") ?: "",
            role = prefs.getString("role", "SE") ?: "SE",
            tenantId = prefs.getString("tenantId", "andara_rejo_makmur") ?: "andara_rejo_makmur",
            projectId = prefs.getString("projectId", "the-park-sukoharjo") ?: "the-park-sukoharjo"
        )
    }

    fun clearSession() {
        prefs.edit()
            .remove("token")
            .remove("email")
            .remove("name")
            .remove("role")
            .remove("tenantId")
            .remove("projectId")
            .apply()
    }

    fun getBaseUrl(): String {
        return prefs.getString("baseUrl", "http://10.0.2.2:3040") ?: "http://10.0.2.2:3040"
    }

    fun setBaseUrl(url: String) {
        prefs.edit().putString("baseUrl", url.trim().trimEnd('/')).apply()
    }
}
