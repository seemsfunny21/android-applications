package com.seemsfunny.applications.feature.reminders

import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

private val backupRepeats = setOf("once", "daily", "weekdays", "weekly", "monthly")
private val backupCategories = setOf("general", "bike", "work", "home", "health")

internal fun exportReminderBackup(records: List<ReminderRecord>): String {
    val date = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT)
    val time = SimpleDateFormat("HH:mm", Locale.ROOT)
    return JSONObject().apply {
        put("version", 1)
        put("exportedAt", SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.ROOT).format(Date()))
        put("reminders", JSONArray().apply {
            records.forEach { record ->
                put(JSONObject().apply {
                    put("id", record.id.toString())
                    put("title", record.title)
                    put("notes", record.notes)
                    put("date", date.format(Date(record.at)))
                    put("time", time.format(Date(record.at)))
                    put("repeat", record.repeat)
                    put("category", record.category)
                    put("enabled", record.enabled)
                    put("completed", record.completed)
                    put("lastFiredAt", record.lastFiredAt ?: JSONObject.NULL)
                })
            }
        })
    }.toString(2)
}

internal fun parseReminderBackup(raw: String): List<ReminderRecord> {
    val trimmed = raw.trim()
    val array = if (trimmed.startsWith("[")) JSONArray(trimmed)
        else JSONObject(trimmed).optJSONArray("reminders") ?: throw IllegalArgumentException("Μη έγκυρη μορφή αντιγράφου.")
    val usedIds = mutableSetOf<Long>()
    val parsed = (0 until array.length()).mapNotNull { index ->
        val item = array.optJSONObject(index) ?: return@mapNotNull null
        val title = item.optString("title").trim().take(110)
        if (title.isBlank()) return@mapNotNull null
        val at = if (item.optLong("at", 0L) > 0L) item.optLong("at") else {
            val date = item.optString("date")
            val time = item.optString("time")
            if (!date.matches(Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$")) ||
                !time.matches(Regex("^(?:[01][0-9]|2[0-3]):[0-5][0-9]$"))) return@mapNotNull null
            try {
                SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.ROOT).apply { isLenient = false }
                    .parse("$date $time")?.time ?: return@mapNotNull null
            } catch (_: Exception) { return@mapNotNull null }
        }
        val rawId = item.optString("id")
        var id = rawId.toLongOrNull() ?: abs(rawId.hashCode().toLong()).coerceAtLeast(1L) + index
        while (id <= 0L || id in usedIds) id++
        usedIds.add(id)
        ReminderRecord(
            id = id,
            title = title,
            notes = item.optString("notes").take(500),
            at = at,
            repeat = item.optString("repeat", "once").takeIf { it in backupRepeats } ?: "once",
            enabled = item.optBoolean("enabled", true),
            completed = item.optBoolean("completed", false),
            category = item.optString("category", "general").takeIf { it in backupCategories } ?: "general",
            lastFiredAt = if (item.isNull("lastFiredAt")) null else item.optLong("lastFiredAt")
        )
    }
    if (array.length() > 0 && parsed.isEmpty()) throw IllegalArgumentException("Δεν βρέθηκαν έγκυρες υπενθυμίσεις.")
    return parsed
}
