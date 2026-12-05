package com.seemsfunny.applications.feature.staff

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

private const val WORK_AUTH = "https://zrbmsziipzabnniqcpav.supabase.co/functions/v1/predictions-account"
private const val WORK_API = "https://oikcdjnxkmgrpyedxera.supabase.co/functions/v1/work-directory"
private const val WORK_PREFS = "seemsfunny.work-directory"
private const val WORK_TOKEN = "session-token"

data class WorkProfile(val nickname: String)
data class WorkStaff(val id: String, val name: String, val role: String, val active: Boolean)
data class WorkLeave(val id: String, val staffId: String, val startDate: String, val endDate: String, val daysCount: Int)
data class WorkSnapshot(val staff: List<WorkStaff>, val leaves: List<WorkLeave>, val serverDate: String, val isAdmin: Boolean)

object WorkDirectoryClient {
    fun hasSession(context: Context): Boolean =
        context.getSharedPreferences(WORK_PREFS, Context.MODE_PRIVATE).getString(WORK_TOKEN, null).orEmpty().isNotBlank()

    fun clearSession(context: Context) {
        context.getSharedPreferences(WORK_PREFS, Context.MODE_PRIVATE).edit().remove(WORK_TOKEN).apply()
    }

    private fun token(context: Context): String =
        context.getSharedPreferences(WORK_PREFS, Context.MODE_PRIVATE).getString(WORK_TOKEN, "").orEmpty()

    private suspend fun post(url: String, action: String, fields: JSONObject = JSONObject(), session: String = ""): JSONObject =
        withContext(Dispatchers.IO) {
            val payload = JSONObject(fields.toString()).put("action", action)
            val connection = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15000
                readTimeout = 20000
                requestMethod = "POST"
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Accept", "application/json")
                setRequestProperty("Cache-Control", "no-store")
                setRequestProperty("User-Agent", "SeemsFunny-Android")
                if (session.isNotBlank()) setRequestProperty("x-predictions-session", session)
            }
            try {
                connection.outputStream.bufferedWriter(Charsets.UTF_8).use { it.write(payload.toString()) }
                val code = connection.responseCode
                val raw = (if (code in 200..299) connection.inputStream else connection.errorStream)
                    ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                val response = try { JSONObject(raw) } catch (_: Exception) { JSONObject() }
                val error = response.optString("error")
                if (code !in 200..299 || error.isNotBlank() && error != "null") {
                    throw IllegalStateException(error.ifBlank { "Σφάλμα σύνδεσης (" + code + ")." })
                }
                response
            } finally { connection.disconnect() }
        }

    suspend fun loginProfiles(): List<WorkProfile> {
        val response = post(WORK_AUTH, "login_profiles")
        val array = response.optJSONArray("profiles") ?: JSONArray()
        return (0 until array.length()).mapNotNull { i ->
            val nickname = array.optJSONObject(i)?.optString("nickname").orEmpty()
            nickname.takeIf { it.isNotBlank() }?.let(::WorkProfile)
        }
    }

    suspend fun login(context: Context, nickname: String, pin: String) {
        val fields = JSONObject().put("nickname", nickname).put("pin", pin)
        val response = post(WORK_AUTH, "login", fields)
        val newToken = response.optString("token")
        require(newToken.isNotBlank() && newToken != "null") { "Δεν επιστράφηκε έγκυρο token σύνδεσης." }
        context.getSharedPreferences(WORK_PREFS, Context.MODE_PRIVATE).edit().putString(WORK_TOKEN, newToken).apply()
    }

    suspend fun logout(context: Context) {
        val current = token(context)
        try { if (current.isNotBlank()) post(WORK_AUTH, "logout", session = current) } finally { clearSession(context) }
    }

    suspend fun load(context: Context): WorkSnapshot {
        val current = token(context)
        check(current.isNotBlank()) { "Απαιτείται σύνδεση." }
        val response = post(WORK_API, "list", session = current)
        val staffJson = response.optJSONArray("staff") ?: JSONArray()
        val leavesJson = response.optJSONArray("leaves") ?: JSONArray()
        val staff = (0 until staffJson.length()).mapNotNull { i ->
            val item = staffJson.optJSONObject(i) ?: return@mapNotNull null
            val id = item.optString("id")
            val name = item.optString("name")
            val role = item.optString("role", "other")
            if (id.isBlank() || name.isBlank()) null else WorkStaff(id, name, role, item.optBoolean("active", true))
        }
        val leaves = (0 until leavesJson.length()).mapNotNull { i ->
            val item = leavesJson.optJSONObject(i) ?: return@mapNotNull null
            val id = item.optString("id")
            val staffId = item.optString("staff_id")
            if (id.isBlank() || staffId.isBlank()) null else WorkLeave(
                id, staffId, item.optString("start_date"), item.optString("end_date"), item.optInt("days_count")
            )
        }
        return WorkSnapshot(staff, leaves, response.optString("serverDate"), response.optBoolean("is_admin"))
    }

    suspend fun saveStaff(context: Context, id: String?, name: String, role: String, active: Boolean) {
        val fields = JSONObject().put("id", id ?: JSONObject.NULL).put("name", name).put("role", role).put("active", active)
        post(WORK_API, "save_staff", fields, token(context))
    }

    suspend fun addLeave(context: Context, staffId: String, kind: String) {
        post(WORK_API, "add_leave", JSONObject().put("staff_id", staffId).put("kind", kind), token(context))
    }

    suspend fun deleteLeave(context: Context, id: String) {
        post(WORK_API, "delete_leave", JSONObject().put("id", id), token(context))
    }
    suspend fun warehouseRead(context: Context): JSONObject {
        val current = token(context)
        check(current.isNotBlank()) { "Απαιτείται σύνδεση." }
        return post(WORK_API, "warehouse_read", session = current)
    }

    suspend fun warehouseWrite(context: Context, revision: Long, snapshot: JSONObject): JSONObject {
        val current = token(context)
        check(current.isNotBlank()) { "Απαιτείται σύνδεση." }
        val fields = JSONObject().put("revision", revision).put("snapshot", snapshot)
        return post(WORK_API, "warehouse_write", fields, current)
    }

    suspend fun predictionsState(context: Context): JSONObject {
        val current = token(context)
        check(current.isNotBlank()) { "Απαιτείται σύνδεση." }
        return post(WORK_AUTH, "state", session = current)
    }

    suspend fun predictionsAction(context: Context, action: String, fields: JSONObject = JSONObject()): JSONObject {
        val current = token(context)
        check(current.isNotBlank()) { "Απαιτείται σύνδεση." }
        return post(WORK_AUTH, action, fields, current)
    }

}
