package com.seemsfunny.applications.feature.activity

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.time.TimeRangeFilter
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.security.KeyStore
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Member token is encrypted with an AES key held by Android Keystore.
 * No Supabase service-role or secret key is shipped in this client.
 */
object ActivityCloud {
    private const val BASE = "https://zrbmsziipzabnniqcpav.supabase.co/functions/v1/"
    private const val KEY_ALIAS = "seemsfunny.activity.member.v1"
    private const val PREFS = "activity-cloud-secure"
    private const val TOKEN = "member-token"
    private const val ZELDA_TOKEN = "zelda-device-token"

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

    private fun saveToken(context: Context, token: String) {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val encrypted = cipher.doFinal(token.toByteArray(Charsets.UTF_8))
        val packed = Base64.encodeToString(cipher.iv, Base64.NO_WRAP) + ":" +
            Base64.encodeToString(encrypted, Base64.NO_WRAP)
        check(
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putString(TOKEN, packed).commit()
        )
    }

    private fun readToken(context: Context): String? {
        val packed = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(TOKEN, null) ?: return null
        return try {
            val parts = packed.split(":", limit = 2)
            require(parts.size == 2)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(
                Cipher.DECRYPT_MODE,
                key(),
                GCMParameterSpec(128, Base64.decode(parts[0], Base64.NO_WRAP))
            )
            String(
                cipher.doFinal(Base64.decode(parts[1], Base64.NO_WRAP)),
                Charsets.UTF_8
            )
        } catch (_: Exception) {
            clearToken(context)
            null
        }
    }

    private fun saveZeldaToken(context: Context, token: String) {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val encrypted = cipher.doFinal(token.toByteArray(Charsets.UTF_8))
        val packed = Base64.encodeToString(cipher.iv, Base64.NO_WRAP) + ":" + Base64.encodeToString(encrypted, Base64.NO_WRAP)
        check(context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(ZELDA_TOKEN, packed).commit())
    }

    private fun readZeldaToken(context: Context): String? {
        val packed = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(ZELDA_TOKEN, null) ?: return null
        return try {
            val parts = packed.split(":", limit = 2)
            require(parts.size == 2)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, Base64.decode(parts[0], Base64.NO_WRAP)))
            String(cipher.doFinal(Base64.decode(parts[1], Base64.NO_WRAP)), Charsets.UTF_8)
        } catch (_: Exception) {
            clearZeldaToken(context)
            null
        }
    }

    fun hasToken(context: Context): Boolean = !readToken(context).isNullOrBlank()
    fun hasZeldaToken(context: Context): Boolean = !readZeldaToken(context).isNullOrBlank()
    fun clearZeldaToken(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(ZELDA_TOKEN).apply()
    }

    fun clearToken(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().remove(TOKEN).apply()
    }

    private fun request(path: String, body: JSONObject, token: String? = null): JSONObject {
        val connection = (URL(BASE + path).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15000
            readTimeout = 20000
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Cache-Control", "no-store")
            if (token != null) setRequestProperty("Authorization", "Bearer $token")
        }
        try {
            connection.outputStream.use {
                it.write(body.toString().toByteArray(Charsets.UTF_8))
            }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val raw = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            val result = if (raw.isBlank()) JSONObject() else JSONObject(raw)
            if (code == 401) {
                throw SecurityException(
                    result.optString("error").ifBlank { "Η σύνδεση έληξε. Συνδέσου ξανά." }
                )
            }
            if (code !in 200..299 || result.optBoolean("ok") == false || result.has("error")) {
                throw IllegalStateException(
                    result.optString("error").ifBlank { "Η υπηρεσία δεν απάντησε σωστά ($code)." }
                )
            }
            return result
        } finally {
            connection.disconnect()
        }
    }

    fun exchangePairCode(context: Context, code: String): String {
        require(code.matches(Regex("^[0-9a-f]{64}$"))) {
            "Ο σύνδεσμος σύνδεσης δεν είναι έγκυρος."
        }
        val result = request(
            "member-accounts",
            JSONObject().put("action", "exchangeActivityPairCode").put("pairCode", code)
        )
        val token = result.optString("memberToken")
        require(token.matches(Regex("^[0-9a-f]{64}$"))) {
            "Η σύνδεση δεν επέστρεψε έγκυρο token."
        }
        saveToken(context, token)
        return result.optJSONObject("member")?.optString("name").orEmpty()
    }

    fun exchangeZeldaPairCode(context: Context, code: String): String {
        require(code.matches(Regex("^[0-9a-f]{64}$"))) { "Ο σύνδεσμος Zelda δεν είναι έγκυρος." }
        val result = request("activity-sync", JSONObject().put("action", "exchangeZeldaDevicePairCode").put("pairCode", code))
        val token = result.optString("zeldaDeviceToken")
        require(token.matches(Regex("^[0-9a-f]{64}$"))) { "Η σύνδεση Zelda δεν επέστρεψε έγκυρο token." }
        saveZeldaToken(context, token)
        return result.optString("playerName")
    }

    fun logoutZelda(context: Context) {
        val token = readZeldaToken(context)
        try {
            if (token != null) request("activity-sync", JSONObject().put("action", "zeldaDeviceLogout"), token)
        } finally { clearZeldaToken(context) }
    }

    fun logout(context: Context) {
        val token = readToken(context)
        try {
            if (token != null) {
                request(
                    "member-accounts",
                    JSONObject().put("action", "logout").put("memberToken", token)
                )
            }
        } finally {
            clearToken(context)
        }
    }

    /**
     * Read Health Connect's aggregated daily total, not raw records from one
     * app package. Health Connect applies its source-priority/deduplication
     * rules when aggregating overlapping step records from the watch and phone.
     * This keeps GloryFit and the phone as valid inputs without adding the same
     * walk twice or silently dropping the phone's steps.
     */
    private suspend fun readHealthConnectDailySteps(
        client: HealthConnectClient,
        startDate: LocalDate,
        endDate: LocalDate,
        zone: ZoneId
    ): Map<LocalDate, Long> {
        val totals = linkedMapOf<LocalDate, Long>()
        val now = java.time.Instant.now()
        var date = startDate
        while (!date.isAfter(endDate)) {
            val dayStart = date.atStartOfDay(zone).toInstant()
            val nextDayStart = date.plusDays(1).atStartOfDay(zone).toInstant()
            val dayEnd = if (nextDayStart.isAfter(now)) now else nextDayStart
            val count = if (dayStart.isBefore(dayEnd)) {
                val result = client.aggregate(
                    AggregateRequest(
                        metrics = setOf(StepsRecord.COUNT_TOTAL),
                        timeRangeFilter = TimeRangeFilter.between(dayStart, dayEnd)
                    )
                )
                result[StepsRecord.COUNT_TOTAL] ?: 0L
            } else 0L
            totals[date] = count.coerceIn(0L, 100000L)
            date = date.plusDays(1)
        }
        return totals
    }

    suspend fun readHealthConnectTodaySteps(client: HealthConnectClient): Long {
        val zone = ZoneId.of("Europe/Athens")
        val today = ZonedDateTime.now(zone).toLocalDate()
        return (readHealthConnectDailySteps(client, today, today, zone)[today] ?: 0L)
            .coerceIn(0L, 100000L)
    }

    private fun buildHealthConnectDailyRows(
        startDate: LocalDate,
        endDate: LocalDate,
        totals: Map<LocalDate, Long>
    ): JSONArray {
        val daily = JSONArray()
        var date = startDate
        while (!date.isAfter(endDate)) {
            daily.put(
                JSONObject()
                    .put("date", date.toString())
                    .put("steps", (totals[date] ?: 0L).coerceIn(0L, 100000L))
            )
            date = date.plusDays(1)
        }
        check(totals.values.sum() > 0L) {
            "Δεν βρέθηκαν βήματα στο Health Connect. Άνοιξε το GloryFit για συγχρονισμό του ρολογιού και έλεγξε ότι το Health Connect έχει άδεια ανάγνωσης βημάτων."
        }
        return daily
    }

    suspend fun syncDailySteps(
        context: Context,
        client: HealthConnectClient,
        days: Long = 7
    ): JSONObject {
        require(days in 1..60)
        val token = readToken(context)
            ?: throw IllegalStateException("Σύνδεσε πρώτα το προφίλ της Ποδηλασίας.")
        // Use absolute instants for the Health Connect range. Mixing local
        // LocalDateTime boundaries with the provider's current clock can
        // produce an invalid range on devices with clock/time-zone changes.
        val zone = ZoneId.of("Europe/Athens")
        val today = ZonedDateTime.now(zone).toLocalDate()
        val startDate = today.minusDays(days - 1)
        val start = startDate.atStartOfDay(zone).toInstant()
        val end = java.time.Instant.now()
        require(start.isBefore(end)) {
            "Μη έγκυρο χρονικό διάστημα συγχρονισμού. Έλεγξε ημερομηνία και ώρα συσκευής."
        }
        val totals = readHealthConnectDailySteps(client, startDate, today, zone)
        val daily = buildHealthConnectDailyRows(startDate, today, totals)
        return request(
            "activity-sync",
            JSONObject().put("action", "sync").put("days", daily),
            token
        )
    }

    suspend fun syncZeldaDailySteps(context: Context, client: HealthConnectClient, days: Long = 7): JSONObject {
        require(days in 1..60)
        val token = readZeldaToken(context) ?: throw IllegalStateException("Σύνδεσε πρώτα το Zelda από τις Ρυθμίσεις του παιχνιδιού.")
        val zone = ZoneId.of("Europe/Athens")
        val today = ZonedDateTime.now(zone).toLocalDate()
        val startDate = today.minusDays(days - 1)
        val start = startDate.atStartOfDay(zone).toInstant()
        val end = java.time.Instant.now()
        require(start.isBefore(end)) { "Μη έγκυρο χρονικό διάστημα συγχρονισμού." }
        val totals = readHealthConnectDailySteps(client, startDate, today, zone)
        val daily = buildHealthConnectDailyRows(startDate, today, totals)
        return request("activity-sync", JSONObject().put("action", "zeldaDeviceSync").put("days", daily), token)
    }
}
