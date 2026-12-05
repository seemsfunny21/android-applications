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
