package com.seemsfunny.applications.feature.apothiki

import com.seemsfunny.applications.feature.staff.WorkStaff
import org.json.JSONObject

internal data class WarehouseStats(val person: WorkStaff, val counts: Map<String, Int>)

internal fun warehouseHistoryLines(
    record: JSONObject,
    snapshot: JSONObject?,
    staff: List<WorkStaff>
): List<String> {
    val names = snapshot?.optJSONObject("people")
    val lines = mutableListOf<String>()
    val entries = record.optJSONObject("entries") ?: JSONObject()
    val skipped = record.optJSONObject("skipped") ?: JSONObject()
    tasks.forEach { task ->
        val groups = entries.optJSONObject(task.key) ?: JSONObject()
        val keys = groups.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            val ids = groups.optJSONArray(key) ?: continue
            val resolved = (0 until ids.length()).map { ids.optString(it) }.distinct().mapNotNull { id ->
                names?.optString(id)?.takeIf { it.isNotBlank() } ?: staff.firstOrNull { it.id == id }?.name
            }
            if (resolved.isNotEmpty()) {
                val group = when {
                    key == "@job" -> ""
                    key.startsWith(PUTAWAY_PREFIX) -> " · " + key.removePrefix(PUTAWAY_PREFIX)
                    else -> " · Δρομολόγιο " + key
                }
                lines.add(task.title + group + ": " + resolved.joinToString(", "))
            }
        }
        val skippedGroups = skipped.optJSONObject(task.key) ?: JSONObject()
        val skippedKeys = skippedGroups.keys()
        while (skippedKeys.hasNext()) {
            val key = skippedKeys.next()
            if (skippedGroups.optBoolean(key) && groups.optJSONArray(key) == null) {
                val group = when {
                    key == "@job" -> ""
                    key.startsWith(PUTAWAY_PREFIX) -> " · " + key.removePrefix(PUTAWAY_PREFIX)
                    else -> " · Δρομολόγιο " + key
                }
                lines.add(task.title + group + ": Δεν χρειάστηκε")
            }
        }
    }
    return lines
}

internal fun warehouseStats(
    days: List<Pair<String, JSONObject>>,
    people: List<WorkStaff>,
    selectedTasks: List<Task>
): List<WarehouseStats> = people.map { person ->
    val counts = selectedTasks.associate { task ->
        var count = 0
        days.forEach { (_, record) ->
            val groups = record.optJSONObject("entries")?.optJSONObject(task.key) ?: return@forEach
            val keys = groups.keys()
            while (keys.hasNext()) {
                val ids = groups.optJSONArray(keys.next()) ?: continue
                if ((0 until ids.length()).map { ids.optString(it) }.distinct().contains(person.id)) count++
            }
        }
        task.key to count
    }
    WarehouseStats(person, counts)
}.sortedByDescending { it.counts.values.sum() }
internal fun warehouseFilteredDays(
    snapshot: JSONObject?,
    period: String,
    anchor: String
): List<Pair<String, JSONObject>> {
    val days = snapshot?.optJSONObject("days") ?: return emptyList()
    val anchorDate = runCatching { java.time.LocalDate.parse(anchor) }.getOrNull()
        ?: java.time.LocalDate.now()
    val start = when (period) {
        "day" -> anchorDate
        "week" -> anchorDate.with(java.time.DayOfWeek.MONDAY)
        "month" -> anchorDate.withDayOfMonth(1)
        "year" -> anchorDate.withDayOfYear(1)
        else -> null
    }
    val end = when (period) {
        "day" -> anchorDate
        "week" -> anchorDate.with(java.time.DayOfWeek.MONDAY).plusDays(6)
        "month" -> anchorDate.withDayOfMonth(1).plusMonths(1).minusDays(1)
        "year" -> anchorDate.withDayOfYear(1).plusYears(1).minusDays(1)
        else -> null
    }
    val result = mutableListOf<Pair<String, JSONObject>>()
    val keys = days.keys()
    while (keys.hasNext()) {
        val date = keys.next()
        val parsed = runCatching { java.time.LocalDate.parse(date) }.getOrNull() ?: continue
        if (start != null && parsed < start) continue
        if (end != null && parsed > end) continue
        val record = days.optJSONObject(date) ?: continue
        result.add(date to record)
    }
    return result.sortedBy { it.first }
}

internal fun warehouseCsvExport(
    days: List<Pair<String, JSONObject>>,
    snapshot: JSONObject?,
    staff: List<WorkStaff>
): String {
    val names = snapshot?.optJSONObject("people")
    fun cell(value: String): String {
        val first = value.firstOrNull()
        val safe = if (first != null && first in listOf('=', '+', '-', '@', '\t', '\r')) "'$value" else value
        return "\"" + safe.replace("\"", "\"\"") + "\""
    }
    val lines = mutableListOf(listOf("Ημερομηνία", "Δρομολόγιο", "Κατηγορία", "Εργαζόμενος"))
    days.sortedBy { it.first }.forEach { (date, record) ->
        val entries = record.optJSONObject("entries") ?: JSONObject()
        tasks.forEach { task ->
            val groups = entries.optJSONObject(task.key) ?: return@forEach
            val keys = groups.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val ids = groups.optJSONArray(key) ?: continue
                val route = when {
                    key == "@job" -> ""
                    key.startsWith(PUTAWAY_PREFIX) -> key.removePrefix(PUTAWAY_PREFIX)
                    else -> key
                }
                val category = if (task.key == "putaway" && key.startsWith(PUTAWAY_PREFIX)) {
                    task.title + " · " + key.removePrefix(PUTAWAY_PREFIX)
                } else task.title
                (0 until ids.length()).map { ids.optString(it) }.distinct().forEach { id ->
                    val name = names?.optString(id)?.takeIf { it.isNotBlank() }
                        ?: staff.firstOrNull { it.id == id }?.name.orEmpty()
                    if (name.isNotBlank()) lines.add(listOf(date, route, category, name))
                }
            }
        }
    }
    return "\uFEFF" + lines.joinToString("\r\n") { row -> row.joinToString(";") { cell(it) } }
}

