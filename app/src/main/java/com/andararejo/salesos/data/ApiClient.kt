package com.andararejo.salesos.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

sealed class LoginResult {
    data class Success(val session: UserSession) : LoginResult()
    data class MfaRequired(val challengeId: String, val email: String, val role: String) : LoginResult()
    data class Failure(
        val message: String,
        val remainingAttempts: Int? = null,
        val maxAttempts: Int = 5,
        val isLastAttempt: Boolean = false
    ) : LoginResult()
}

data class ApiResponse(val ok: Boolean, val status: Int, val json: JSONObject, val error: String? = null)

class ApiClient(private val sessionManager: SessionManager) {
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()

    private fun base(): String = sessionManager.getBaseUrl().trimEnd('/')

    private fun enc(v: String): String = URLEncoder.encode(v, "UTF-8")

    suspend fun request(
        method: String,
        path: String,
        body: JSONObject? = null,
        withAuth: Boolean = true
    ): ApiResponse = withContext(Dispatchers.IO) {
        try {
            val builder = Request.Builder().url("${base()}$path")
            if (withAuth) {
                sessionManager.getSession()?.token?.let { tok ->
                    builder.header("Authorization", "Bearer $tok")
                }
            }
            val reqBody = body?.toString()?.toRequestBody(jsonMedia)
            when (method.uppercase()) {
                "GET" -> builder.get()
                "POST" -> builder.post(reqBody ?: "{}".toRequestBody(jsonMedia))
                "PUT" -> builder.put(reqBody ?: "{}".toRequestBody(jsonMedia))
                "PATCH" -> builder.patch(reqBody ?: "{}".toRequestBody(jsonMedia))
                "DELETE" -> if (reqBody != null) builder.delete(reqBody) else builder.delete()
                else -> builder.get()
            }
            client.newCall(builder.build()).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                val obj = try {
                    if (raw.isNotBlank()) JSONObject(raw) else JSONObject()
                } catch (_: Exception) {
                    JSONObject().put("raw", raw)
                }
                val ok = resp.isSuccessful && obj.optBoolean("ok", resp.isSuccessful)
                val err = if (!ok) obj.optString("error").ifBlank { "HTTP ${resp.code}" } else null
                ApiResponse(ok, resp.code, obj, err)
            }
        } catch (e: Exception) {
            ApiResponse(false, 0, JSONObject(), e.message ?: "Gagal terhubung ke server")
        }
    }

    suspend fun login(email: String, password: String): LoginResult {
        val body = JSONObject().put("email", email.trim()).put("password", password)
        val res = request("POST", "/api/auth/login", body, withAuth = false)
        if (!res.ok) {
            return LoginResult.Failure(
                message = res.error ?: "Email atau kata sandi salah",
                remainingAttempts = if (res.json.has("remainingAttempts")) res.json.optInt("remainingAttempts") else null,
                maxAttempts = res.json.optInt("maxAttempts", 5),
                isLastAttempt = res.json.optBoolean("isLastAttempt", false)
            )
        }
        if (res.json.optBoolean("requiresMfa", false)) {
            return LoginResult.MfaRequired(
                challengeId = res.json.optString("challengeId"),
                email = res.json.optString("email"),
                role = res.json.optString("role")
            )
        }
        val s = res.json.optJSONObject("session") ?: return LoginResult.Failure("Sesi tidak ditemukan")
        val userSession = UserSession(
            token = res.json.optString("token").ifBlank { s.optString("token") },
            email = s.optString("email"),
            name = s.optString("name"),
            role = s.optString("role", "SE"),
            tenantId = s.optString("tenantId", "andara_rejo_makmur"),
            projectId = s.optString("projectId", "the-park-sukoharjo")
        )
        sessionManager.saveSession(userSession)
        return LoginResult.Success(userSession)
    }

    suspend fun verifyMfa(challengeId: String, code: String): LoginResult {
        val body = JSONObject().put("challengeId", challengeId).put("code", code.trim())
        val res = request("POST", "/api/auth/verify-mfa", body, withAuth = false)
        if (!res.ok) {
            return LoginResult.Failure(res.error ?: "Kode 2FA tidak valid")
        }
        val s = res.json.optJSONObject("session") ?: return LoginResult.Failure("Sesi tidak ditemukan")
        val userSession = UserSession(
            token = res.json.optString("token").ifBlank { s.optString("token") },
            email = s.optString("email"),
            name = s.optString("name"),
            role = s.optString("role", "SE"),
            tenantId = s.optString("tenantId", "andara_rejo_makmur"),
            projectId = s.optString("projectId", "the-park-sukoharjo")
        )
        sessionManager.saveSession(userSession)
        return LoginResult.Success(userSession)
    }

    suspend fun logout() {
        request("POST", "/api/auth/logout", JSONObject())
        sessionManager.clearSession()
    }

    suspend fun getDashboardSummary(projectId: String): ApiResponse =
        request("GET", "/api/dashboard/summary?projectId=${enc(projectId)}")

    suspend fun getDailyReport(isManagement: Boolean, startDate: String, endDate: String): ApiResponse {
        val path = if (isManagement) "/api/sm/daily-report" else "/api/se/daily-report"
        return request("GET", "$path?startDate=${enc(startDate)}&endDate=${enc(endDate)}")
    }

    suspend fun saveManualActivity(activityDate: String, category: String, note: String): ApiResponse =
        request(
            "POST",
            "/api/daily-report/manual-activity",
            JSONObject()
                .put("activityDate", activityDate)
                .put("category", category)
                .put("note", note)
        )

    suspend fun deleteManualActivity(id: String): ApiResponse =
        request("DELETE", "/api/daily-report/manual-activity?id=${enc(id)}")

    suspend fun postFieldLog(
        logType: String,
        title: String,
        locationLabel: String,
        lat: Double?,
        lng: Double?,
        photoDataUrl: String?
    ): ApiResponse {
        val obj = JSONObject()
            .put("logType", logType)
            .put("title", title)
            .put("locationLabel", locationLabel)
        if (lat != null) obj.put("lat", lat)
        if (lng != null) obj.put("lng", lng)
        if (!photoDataUrl.isNullOrBlank()) obj.put("photoDataUrl", photoDataUrl)
        return request("POST", "/api/field-ops/log", obj)
    }

    suspend fun getFieldLogs(): ApiResponse = request("GET", "/api/field-ops/logs")

    suspend fun getPipelineLeads(): ApiResponse = request("GET", "/api/pipeline/leads")

    suspend fun createPipelineLead(fullName: String, phoneWa: String, unitInterest: String, source: String): ApiResponse =
        request(
            "POST",
            "/api/pipeline/leads",
            JSONObject()
                .put("fullName", fullName)
                .put("phoneWa", phoneWa)
                .put("unitInterest", unitInterest)
                .put("source", source)
        )

    suspend fun updateLeadStage(leadId: String, stage: String): ApiResponse =
        request("PATCH", "/api/pipeline/leads/${enc(leadId)}", JSONObject().put("stage", stage))

    suspend fun getUnits(): ApiResponse = request("GET", "/api/units")

    suspend fun getOrgUsers(): ApiResponse = request("GET", "/api/org/users")

    suspend fun getCompanyBankAccounts(): ApiResponse = request("GET", "/api/company/bank-accounts")

    suspend fun getKprApplications(): ApiResponse = request("GET", "/api/kpr/applications")

    suspend fun getVaultDocuments(): ApiResponse = request("GET", "/api/vault/documents")

    suspend fun getTenantProjects(): ApiResponse = request("GET", "/api/tenant/projects")

    suspend fun getTruthDocuments(): ApiResponse = request("GET", "/api/truth/documents")

    companion object {
        fun JSONObject.optArray(key: String): List<JSONObject> {
            val arr: JSONArray = optJSONArray(key) ?: return emptyList()
            return (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }
        }
    }
}
