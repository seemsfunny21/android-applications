package com.seemsfunny.applications.feature.staff

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

private const val WORK_AUTH = "https://zrbmsziipzabnniqcpav.supabase.co/functions/v1/predictions-account"
private const val WORK_API = "https://oikcdjnxkmgrpyedxera.supabase.co/functions/v1/work-directory"
private const val WORK_PREFS = "seemsfunny.work-directory"
private const val WORK_TOKEN = "session-token"
private const val WORK_LOGIN_PHOTOS = "login-photos"
private const val WORK_KEY_ALIAS = "seemsfunny.work-directory.session.v1"
private const val ENCRYPTED_PREFIX = "enc:v1:"

data class WorkProfile(val nickname: String, val avatar: String = "")
data class WorkStaff(val id: String, val name: String, val role: String, val active: Boolean, val avatar: String = "")
data class WorkLeave(val id: String, val staffId: String, val startDate: String, val endDate: String, val daysCount: Int)
data class WorkSnapshot(val staff: List<WorkStaff>, val leaves: List<WorkLeave>, val serverDate: String, val isAdmin: Boolean, val syncPending: Boolean = false)

object WorkDirectoryClient {
    fun hasSession(context: Context): Boolean = token(context).isNotBlank()

    fun clearSession(context: Context) {
        context.getSharedPreferences(WORK_PREFS, Context.MODE_PRIVATE).edit().remove(WORK_TOKEN).apply()
    }

    private fun encryptionKey(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(WORK_KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(
                WORK_KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }

    private fun encryptToken(value: String): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, encryptionKey())
        val iv = Base64.encodeToString(cipher.iv, Base64.NO_WRAP)
        val ciphertext = Base64.encodeToString(cipher.doFinal(value.toByteArray(Charsets.UTF_8)), Base64.NO_WRAP)
        return ENCRYPTED_PREFIX + iv + ":" + ciphertext
    }

    private fun decryptToken(value: String): String {
        require(value.startsWith(ENCRYPTED_PREFIX)) { "Μη έγκυρη αποθηκευμένη συνεδρία." }
        val parts = value.removePrefix(ENCRYPTED_PREFIX).split(":", limit = 2)
        require(parts.size == 2) { "Μη έγκυρη αποθηκευμένη συνεδρία." }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(
            Cipher.DECRYPT_MODE,
            encryptionKey(),
            GCMParameterSpec(128, Base64.decode(parts[0], Base64.NO_WRAP))
        )
        return String(cipher.doFinal(Base64.decode(parts[1], Base64.NO_WRAP)), Charsets.UTF_8)
    }

    private fun token(context: Context): String {
        val prefs = context.getSharedPreferences(WORK_PREFS, Context.MODE_PRIVATE)
        val stored = prefs.getString(WORK_TOKEN, null).orEmpty()
        if (stored.isBlank()) return ""
        if (stored.startsWith(ENCRYPTED_PREFIX)) {
            return try {
                decryptToken(stored)
            } catch (_: Exception) {
                clearSession(context)
                ""
            }
        }

        // One-time migration: older builds stored the session token as plaintext.
        return try {
            val encrypted = encryptToken(stored)
            check(prefs.edit().putString(WORK_TOKEN, encrypted).commit())
            stored
        } catch (_: Exception) {
            clearSession(context)
            ""
        }
    }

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
                if (code == 409 || response.optBoolean("conflict")) {
                    throw IllegalStateException("Η Αποθήκη άλλαξε από άλλη συσκευή. Κάνε ανανέωση πριν αποθηκεύσεις ξανά.")
                }
                if (code !in 200..299 || error.isNotBlank() && error != "null") {
                    throw IllegalStateException(error.ifBlank { "Σφάλμα σύνδεσης (" + code + ")." })
                }
                response
            } finally { connection.disconnect() }
        }

    suspend fun loginProfiles(context: Context): List<WorkProfile> {
        val response = post(WORK_AUTH, "login_profiles")
        val cached = runCatching {
            val raw = context.getSharedPreferences(WORK_PREFS, Context.MODE_PRIVATE).getString(WORK_LOGIN_PHOTOS, "{}").orEmpty()
            JSONObject(raw)
        }.getOrDefault(JSONObject())
        val array = response.optJSONArray("profiles") ?: JSONArray()
        return (0 until array.length()).mapNotNull { i ->
            val nickname = array.optJSONObject(i)?.optString("nickname").orEmpty()
            nickname.takeIf { it.isNotBlank() }?.let { WorkProfile(it, cached.optString(it)) }
        }
    }

    suspend fun login(context: Context, nickname: String, pin: String) {
        val fields = JSONObject().put("nickname", nickname).put("pin", pin)
        val response = post(WORK_AUTH, "login", fields)
        val newToken = response.optString("token")
        require(newToken.isNotBlank() && newToken != "null") { "Δεν επιστράφηκε έγκυρο token σύνδεσης." }
        val encrypted = encryptToken(newToken)
        check(context.getSharedPreferences(WORK_PREFS, Context.MODE_PRIVATE).edit().putString(WORK_TOKEN, encrypted).commit())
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
        val photoMap = runCatching {
            val photoResponse = post(WORK_AUTH, "work_photos", session = current)
            val photoArray = photoResponse.optJSONArray("photos") ?: JSONArray()
            val photos = (0 until photoArray.length()).mapNotNull { i ->
                val item = photoArray.optJSONObject(i) ?: return@mapNotNull null
                val id = item.optString("staff_id")
                val avatar = item.optString("avatar")
                if (id.isBlank() || !avatar.startsWith("data:image/") || avatar.length > 100_000) null else id to avatar
            }.toMap()
            val loginIndex = photoResponse.optJSONArray("login_index") ?: JSONArray()
            val loginPhotos = JSONObject()
            for (i in 0 until loginIndex.length()) {
                val item = loginIndex.optJSONObject(i) ?: continue
                val nickname = item.optString("nickname")
                val avatar = photos[item.optString("staff_id")]
                if (nickname.isNotBlank() && avatar != null) loginPhotos.put(nickname, avatar)
            }
            if (loginPhotos.length() > 0) {
                context.getSharedPreferences(WORK_PREFS, Context.MODE_PRIVATE).edit()
                    .putString(WORK_LOGIN_PHOTOS, loginPhotos.toString()).apply()
            }
            photos
        }.getOrDefault(emptyMap())
        val staffWithPhotos = staff.map { person -> person.copy(avatar = photoMap[person.id].orEmpty()) }
        return WorkSnapshot(staffWithPhotos, leaves, response.optString("serverDate"), response.optBoolean("is_admin"), response.optBoolean("sync_pending"))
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
