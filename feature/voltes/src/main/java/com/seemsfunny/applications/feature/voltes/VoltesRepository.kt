package com.seemsfunny.applications.feature.voltes

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import javax.crypto.KeyGenerator
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class VoltesRide(
    val id: String,
    val title: String,
    val date: String,
    val time: String,
    val timePeriod: String,
    val place: String,
    val done: Boolean,
    val distanceKm: Double,
    val estimateKm: Double,
    val participants: Int,
    val mySignup: Boolean = false,
    val elevationGain: Int? = null,
    val movingMinutes: Int? = null,
    val routePoints: List<String> = emptyList(),
    val routeType: String = "flat",
    val routeTemplateId: String? = null,
    val attendees: List<String> = emptyList(),
    val signups: List<String> = emptyList(),
    val temperature: Double? = null,
    val wind: Double? = null,
    val rain: Double? = null,
    val publicForecastMinutes: Int? = null
)

data class VoltesPublicMember(
    val name: String,
    val activityCount: Int,
    val activityTotal: Int,
    val activityKm: Double,
    val avatarDataUrl: String? = null
)

data class VoltesAdminRider(val id: String, val name: String, val isMember: Boolean, val avatarDataUrl: String? = null)
data class VoltesRouteTemplate(val id: String, val name: String, val points: List<String>, val routeType: String, val estimateKm: Double?)

data class VoltesState(
    val rides: List<VoltesRide>,
    val memberCount: Int,
    val publicMembers: List<VoltesPublicMember>,
    val isAdmin: Boolean = false,
    val adminRiders: List<VoltesAdminRider> = emptyList(),
    val routeTemplates: List<VoltesRouteTemplate> = emptyList()
)

data class VoltesMember(val name: String, val avatarDataUrl: String? = null)

data class VoltesBike(
    val id: String,
    val name: String,
    val isDefault: Boolean,
    val odometerKm: Double,
    val details: JSONObject
)

data class VoltesService(
    val id: String,
    val bikeId: String,
    val date: String,
    val work: String,
    val km: Double?,
    val notes: String
)

data class VoltesMaintenance(
    val id: String,
    val bikeId: String,
    val label: String,
    val intervalKm: Double?,
    val intervalDays: Int?,
    val lastKm: Double?,
    val lastDate: String,
    val notes: String
)

data class VoltesBikeState(
    val bikes: List<VoltesBike>,
    val services: List<VoltesService>,
    val maintenance: List<VoltesMaintenance>,
    val memberKm: Double
)


object VoltesRepository {
    private const val BASE = "https://zrbmsziipzabnniqcpav.supabase.co/functions/v1/"
    private const val PREFS = "voltes-native-secure"
    private const val TOKEN = "member-token"
    private const val ADMIN_TOKEN = "admin-token"
    private const val KEY_ALIAS = "seemsfunny.voltes.member.v1"

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            ).setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }

    private fun saveSecret(context: Context, name: String, value: String) {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val encrypted = cipher.doFinal(value.toByteArray(Charsets.UTF_8))
        val packed = Base64.encodeToString(cipher.iv, Base64.NO_WRAP) + ":" +
            Base64.encodeToString(encrypted, Base64.NO_WRAP)
        check(context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(name, packed).commit())
    }

    private fun readSecret(context: Context, name: String): String? {
        val packed = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(name, null) ?: return null
        return try {
            val parts = packed.split(":", limit = 2)
            require(parts.size == 2)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(
                Cipher.DECRYPT_MODE,
                key(),
                GCMParameterSpec(128, Base64.decode(parts[0], Base64.NO_WRAP))
            )
            String(cipher.doFinal(Base64.decode(parts[1], Base64.NO_WRAP)), Charsets.UTF_8)
        } catch (_: Exception) {
            clearSecret(context, name)
            null
        }
    }

    private fun clearSecret(context: Context, name: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(name).apply()
    }

    fun memberToken(context: Context): String? = readSecret(context, TOKEN)
    fun adminSessionToken(context: Context): String? = readSecret(context, ADMIN_TOKEN)
    private fun saveMemberToken(context: Context, token: String) = saveSecret(context, TOKEN, token)
    fun clearMemberToken(context: Context) = clearSecret(context, TOKEN)

    private fun post(path: String, payload: JSONObject): JSONObject {
        val connection = (URL(BASE + path).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15000
            readTimeout = 20000
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Cache-Control", "no-store")
        }
        try {
            connection.outputStream.use {
                it.write(payload.toString().toByteArray(Charsets.UTF_8))
            }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val raw = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            val result = if (raw.isBlank()) JSONObject() else JSONObject(raw)
            if (code !in 200..299 || result.has("error") || (result.has("ok") && !result.optBoolean("ok"))) {
                throw IllegalStateException(result.optString("error").ifBlank { "Σφάλμα επικοινωνίας ($code)." })
            }
            return result
        } finally {
            connection.disconnect()
        }
    }

    fun loadState(context: Context): VoltesState {
        val signupTokens = JSONObject()
        val saved = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).all.keys
            .filter { it.startsWith("signup-") }
        saved.forEach { key ->
            val rideId = key.removePrefix("signup-")
            readSecret(context, key)?.let { signupTokens.put(rideId, it) }
        }
        val payload = JSONObject()
            .put("action", "state")
            .put("signupTokens", signupTokens)
        readSecret(context, ADMIN_TOKEN)?.let { payload.put("adminToken", it) }
        val result = post("rapid-responder", payload)
        val ridesJson = result.optJSONArray("rides") ?: JSONArray()
        val rides = (0 until ridesJson.length()).mapNotNull { index ->
            val item = ridesJson.optJSONObject(index) ?: return@mapNotNull null
            VoltesRide(
                id = item.optString("id"),
                title = item.optString("title").ifBlank { "Ποδηλατική βόλτα" },
                date = item.optString("date"),
                time = item.optString("time"),
                timePeriod = item.optString("timePeriod"),
                place = item.optString("place"),
                done = item.optBoolean("done"),
                distanceKm = item.optDouble("km", 0.0),
                estimateKm = item.optDouble("estimate", 0.0),
                participants = if (item.has("attendeeCount")) item.optInt("attendeeCount")
                    else item.optInt("signupCount"),
                mySignup = item.optBoolean("mySignup"),
                elevationGain = if (item.isNull("elevationGain")) null else item.optInt("elevationGain"),
                movingMinutes = if (item.isNull("movingMinutes")) null else item.optInt("movingMinutes"),
                routePoints = item.optJSONArray("routePoints")?.let { a -> (0 until a.length()).map { a.optString(it) } } ?: emptyList(),
                routeType = item.optString("routeType", "flat"),
                routeTemplateId = item.optString("routeTemplateId").takeIf { it.isNotBlank() && it != "null" },
                attendees = item.optJSONArray("attendees")?.let { a -> (0 until a.length()).map { a.optString(it) } } ?: emptyList(),
                signups = item.optJSONArray("signups")?.let { a ->
                    (0 until a.length()).mapNotNull { a.optJSONObject(it)?.optString("name")?.takeIf(String::isNotBlank) }
                } ?: emptyList(),
                temperature = item.optJSONObject("weather")?.let { if (it.has("temperature")) it.optDouble("temperature") else null },
                wind = item.optJSONObject("weather")?.let { if (it.has("wind")) it.optDouble("wind") else null },
                rain = item.optJSONObject("weather")?.let { if (it.has("rain")) it.optDouble("rain") else null },
                publicForecastMinutes = if (item.isNull("publicForecastMinutes")) null else item.optInt("publicForecastMinutes")
            )
        }
        val publicMembersJson = result.optJSONArray("publicMembers") ?: JSONArray()
        val publicMembers = (0 until publicMembersJson.length()).mapNotNull { i ->
            val p = publicMembersJson.optJSONObject(i) ?: return@mapNotNull null
            val name = p.optString("name").trim()
            if (name.isBlank()) null else VoltesPublicMember(
                name = name,
                activityCount = p.optInt("activityCount"),
                activityTotal = p.optInt("activityTotal"),
                activityKm = p.optDouble("activityKm"),
                avatarDataUrl = p.optString("avatar_data_url").takeIf { it.startsWith("data:image/jpeg;base64,") }
            )
        }
        val adminRidersJson = result.optJSONArray("riders") ?: JSONArray()
        val adminRiders = (0 until adminRidersJson.length()).mapNotNull { i ->
            val item = adminRidersJson.optJSONObject(i) ?: return@mapNotNull null
            val id = item.optString("id")
            val riderName = item.optString("name").trim()
            if (id.isBlank() || riderName.isBlank()) null else VoltesAdminRider(
                id, riderName, item.optBoolean("member"),
                item.optString("avatar_data_url").takeIf { it.startsWith("data:image/jpeg;base64,") }
            )
        }
        val templatesJson = result.optJSONArray("routeTemplates") ?: JSONArray()
        val routeTemplates = (0 until templatesJson.length()).mapNotNull { i ->
            val item = templatesJson.optJSONObject(i) ?: return@mapNotNull null
            val id = item.optString("id")
            val templateName = item.optString("name").trim()
            if (id.isBlank() || templateName.isBlank()) null else VoltesRouteTemplate(
                id, templateName,
                item.optJSONArray("points")?.let { points -> (0 until points.length()).map { points.optString(it) } } ?: emptyList(),
                item.optString("route_type", "flat"),
                if (item.isNull("estimate")) null else item.optDouble("estimate")
            )
        }
        return VoltesState(
            rides = rides, memberCount = result.optInt("members"), publicMembers = publicMembers,
            isAdmin = result.optBoolean("admin"), adminRiders = adminRiders, routeTemplates = routeTemplates
        )
    }

    fun activityLinkAction(context: Context, action: String): JSONObject {
        val token = memberToken(context)
            ?: throw IllegalStateException("Συνδέσου στο προσωπικό σου προφίλ.")
        return post("member-accounts", JSONObject().put("action", action).put("memberToken", token))
    }

    fun gameAction(context: Context, action: String, fields: JSONObject = JSONObject(), admin: Boolean = false): JSONObject {
        val tokenName = if (admin) ADMIN_TOKEN else TOKEN
        val token = readSecret(context, tokenName)
            ?: throw IllegalStateException(if (admin) "Η συνεδρία Admin έληξε. Συνδέσου ξανά." else "Συνδέσου στο προφίλ σου.")
        val payload = JSONObject().put("action", action)
            .put(if (admin) "adminToken" else "memberToken", token)
        val keys = fields.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            payload.put(key, fields.get(key))
        }
        return post("voltes-game", payload)
    }

    fun adminAction(context: Context, action: String, fields: JSONObject = JSONObject()): JSONObject {
        val token = readSecret(context, ADMIN_TOKEN)
            ?: throw IllegalStateException("Η συνεδρία Admin έληξε. Συνδέσου ξανά.")
        val payload = JSONObject().put("action", action).put("adminToken", token)
        val keys = fields.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            payload.put(key, fields.get(key))
        }
        return post("rapid-responder", payload)
    }

    fun keepaliveAction(context: Context, action: String): JSONObject {
        val token = readSecret(context, ADMIN_TOKEN)
            ?: throw IllegalStateException("Η συνεδρία Admin έληξε. Συνδέσου ξανά.")
        return post("voltes-keepalive", JSONObject().put("action", action).put("adminToken", token))
    }

    fun loginAdmin(context: Context, pin: String): JSONObject {
        val result = post("rapid-responder", JSONObject().put("action", "login").put("pin", pin))
        val token = result.optString("adminToken")
        require(token.matches(Regex("^[0-9a-f]{64}$"))) { "Η σύνδεση Admin δεν επέστρεψε έγκυρο κλειδί." }
        saveSecret(context, ADMIN_TOKEN, token)
        return result
    }

    fun logoutAdmin(context: Context) {
        val token = readSecret(context, ADMIN_TOKEN)
        try {
            if (token != null) post("rapid-responder", JSONObject().put("action", "logout").put("adminToken", token))
        } finally {
            clearSecret(context, ADMIN_TOKEN)
        }
    }

    fun login(context: Context, name: String, password: String, newPassword: String? = null): JSONObject {
        val payload = JSONObject()
            .put("action", "login")
            .put("name", name)
            .put("password", password)
        if (newPassword != null) payload.put("newPassword", newPassword)
        val result = post("member-accounts", payload)
        result.optString("memberToken").takeIf { it.matches(Regex("^[0-9a-f]{64}$")) }
            ?.let { saveMemberToken(context, it) }
        return result
    }

    fun register(context: Context, name: String, password: String): JSONObject {
        val result = post(
            "member-accounts",
            JSONObject().put("action", "register").put("name", name).put("password", password)
        )
        result.optString("memberToken").takeIf { it.matches(Regex("^[0-9a-f]{64}$")) }
            ?.let { saveMemberToken(context, it) }
        return result
    }

    fun restoreSession(context: Context): VoltesMember? {
        val token = memberToken(context) ?: return null
        return try {
            val result = post("member-accounts", JSONObject().put("action", "session").put("memberToken", token))
            result.optJSONObject("member")?.let { m ->
                m.optString("name").takeIf { it.isNotBlank() }?.let { VoltesMember(it, m.optString("avatar_data_url").takeIf { v -> v.startsWith("data:image/jpeg;base64,") }) }
            }
        } catch (_: Exception) {
            clearMemberToken(context)
            null
        }
    }




    fun resetPassword(context: Context, name: String, resetCode: String, newPassword: String): JSONObject {
        val result = post(
            "member-accounts",
            JSONObject()
                .put("action", "resetPassword")
                .put("name", name)
                .put("resetCode", resetCode)
                .put("newPassword", newPassword)
        )
        result.optString("memberToken").takeIf { it.matches(Regex("^[0-9a-f]{64}$")) }
            ?.let { saveMemberToken(context, it) }
        return result
    }

    fun setAvatar(context: Context, dataUrl: String): JSONObject {
        val token = memberToken(context)
            ?: throw IllegalStateException("Η σύνδεση έληξε. Συνδέσου ξανά.")
        return post(
            "member-accounts",
            JSONObject()
                .put("action", "setAvatar")
                .put("memberToken", token)
                .put("avatar", dataUrl)
        )
    }

    fun changePassword(context: Context, currentPassword: String, newPassword: String): JSONObject {
        val token = memberToken(context)
            ?: throw IllegalStateException("Η σύνδεση έληξε. Συνδέσου ξανά.")
        val result = post(
            "member-accounts",
            JSONObject()
                .put("action", "changePassword")
                .put("memberToken", token)
                .put("currentPassword", currentPassword)
                .put("newPassword", newPassword)
        )
        result.optString("memberToken").takeIf { it.matches(Regex("^[0-9a-f]{64}$")) }
            ?.let { saveMemberToken(context, it) }
        return result
    }

    fun logout(context: Context) {
        val token = memberToken(context)
        try {
            if (token != null) post(
                "member-accounts",
                JSONObject().put("action", "logout").put("memberToken", token)
            )
        } finally {
            clearMemberToken(context)
        }
    }


    fun loadBikeState(context: Context, memberName: String): VoltesBikeState {
        val token = memberToken(context)
            ?: throw IllegalStateException("Συνδέσου στο προσωπικό σου προφίλ.")
        val payload = JSONObject()
            .put("action", "state")
            .put("memberToken", token)
            .put("memberName", memberName)
        val result = postBike(payload)
        val bikesJson = result.optJSONArray("bikes") ?: JSONArray()
        val bikes = (0 until bikesJson.length()).mapNotNull { i ->
            val item = bikesJson.optJSONObject(i) ?: return@mapNotNull null
            val id = item.optString("id")
            if (id.isBlank()) null else VoltesBike(
                id = id,
                name = item.optString("name"),
                isDefault = item.optBoolean("is_default"),
                odometerKm = item.optDouble("odometer_km", 0.0),
                details = item.optJSONObject("bike_details") ?: JSONObject()
            )
        }
        val servicesJson = result.optJSONArray("services") ?: JSONArray()
        val services = (0 until servicesJson.length()).mapNotNull { i ->
            val item = servicesJson.optJSONObject(i) ?: return@mapNotNull null
            val id = item.optString("id")
            if (id.isBlank()) null else VoltesService(
                id = id,
                bikeId = item.optString("bike_id"),
                date = item.optString("service_date"),
                work = item.optString("work"),
                km = if (item.isNull("km")) null else item.optDouble("km"),
                notes = item.optString("notes")
            )
        }
        val maintenanceJson = result.optJSONArray("maintenance") ?: JSONArray()
        val maintenance = (0 until maintenanceJson.length()).mapNotNull { i ->
            val item = maintenanceJson.optJSONObject(i) ?: return@mapNotNull null
            val id = item.optString("id")
            if (id.isBlank()) null else VoltesMaintenance(
                id = id,
                bikeId = item.optString("bike_id"),
                label = item.optString("label"),
                intervalKm = if (item.isNull("interval_km")) null else item.optDouble("interval_km"),
                intervalDays = if (item.isNull("interval_days")) null else item.optInt("interval_days"),
                lastKm = if (item.isNull("last_km")) null else item.optDouble("last_km"),
                lastDate = item.optString("last_date"),
                notes = item.optString("notes")
            )
        }
        return VoltesBikeState(bikes, services, maintenance, result.optDouble("memberKm", 0.0))
    }

    fun bikeAction(context: Context, memberName: String, action: String, fields: JSONObject): JSONObject {
        val token = memberToken(context)
            ?: throw IllegalStateException("Συνδέσου στο προσωπικό σου προφίλ.")
        val payload = JSONObject()
            .put("action", action)
            .put("memberToken", token)
            .put("memberName", memberName)
        val keys = fields.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            payload.put(key, fields.get(key))
        }
        return postBike(payload)
    }

    private fun postBike(payload: JSONObject): JSONObject {
        val connection = (URL(BASE + "bike-services").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15000
            readTimeout = 20000
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Cache-Control", "no-store")
        }
        try {
            connection.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val raw = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            val result = if (raw.isBlank()) JSONObject() else JSONObject(raw)
            if (code !in 200..299 || result.has("error") || (result.has("ok") && !result.optBoolean("ok"))) {
                throw IllegalStateException(result.optString("error").ifBlank { "Σφάλμα επικοινωνίας ($code)." })
            }
            return result
        } finally {
            connection.disconnect()
        }
    }

    fun signup(context: Context, rideId: String, name: String) {
        val token = memberToken(context)
            ?: throw IllegalStateException("Συνδέσου στο προσωπικό σου προφίλ για να δηλώσεις συμμετοχή.")
        val cancelToken = ByteArray(32).also { SecureRandom().nextBytes(it) }
            .joinToString("") { "%02x".format(it) }
        post(
            "rapid-responder",
            JSONObject().put("action", "signup").put("id", rideId)
                .put("name", name).put("memberToken", token).put("cancelToken", cancelToken)
        )
        saveSecret(context, "signup-$rideId", cancelToken)
    }

    fun cancelSignup(context: Context, rideId: String) {
        val cancelToken = readSecret(context, "signup-$rideId")
            ?: throw IllegalStateException("Δεν βρέθηκε τοπικό κλειδί ακύρωσης σε αυτή τη συσκευή.")
        post(
            "rapid-responder",
            JSONObject().put("action", "cancelSignup").put("id", rideId)
                .put("cancelToken", cancelToken)
        )
        clearSecret(context, "signup-$rideId")
    }
}
