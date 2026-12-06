package com.seemsfunny.applications.feature.parking

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class NativeParkingPosition(
    val id: Long,
    val latitude: Double,
    val longitude: Double,
    val accuracy: Float,
    val savedAt: Long,
    val address: String,
    val addressLookedUp: Boolean
)

class ParkingLocalStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("native-parking-history-v1", Context.MODE_PRIVATE)

    @Synchronized
    fun parkingPositions(limit: Int = 5): List<NativeParkingPosition> {
        val raw = prefs.getString("positions", "[]") ?: "[]"
        val rows = runCatching { JSONArray(raw) }.getOrElse { JSONArray() }
        return (0 until rows.length()).mapNotNull { i ->
            val o = rows.optJSONObject(i) ?: return@mapNotNull null
            val lat = o.optDouble("latitude", Double.NaN)
            val lon = o.optDouble("longitude", Double.NaN)
            val id = o.optLong("id", 0L)
            if (!lat.isFinite() || lat !in -90.0..90.0 || !lon.isFinite() || lon !in -180.0..180.0 || id <= 0L) null
            else NativeParkingPosition(id, lat, lon, o.optDouble("accuracy").toFloat(),
                o.optLong("savedAt"), o.optString("address"), o.optBoolean("addressLookedUp"))
        }.sortedByDescending { it.savedAt }.take(limit.coerceIn(1, 5))
    }

    @Synchronized
    fun saveParkingPosition(latitude: Double, longitude: Double, accuracy: Float, savedAt: Long = System.currentTimeMillis(), address: String = "", addressLookedUp: Boolean = false): Long {
        require(latitude.isFinite() && latitude in -90.0..90.0)
        require(longitude.isFinite() && longitude in -180.0..180.0)
        require(accuracy.isFinite() && accuracy >= 0f)
        val current = parkingPositions(5).toMutableList()
        val minimumNext = (current.maxOfOrNull { it.id } ?: 0L) + 1L
        val id = prefs.getLong("next_id", minimumNext).coerceAtLeast(minimumNext)
        current.add(0, NativeParkingPosition(id, latitude, longitude, accuracy, savedAt, address.take(250), addressLookedUp))
        write(current.take(5))
        return id
    }

    @Synchronized
    fun updateParkingAddress(id: Long, address: String, lookedUp: Boolean) {
        write(parkingPositions(5).map { if (it.id == id) it.copy(address = address.take(250), addressLookedUp = lookedUp) else it })
    }

    @Synchronized
    fun deleteParkingPosition(id: Long) {
        write(parkingPositions(5).filterNot { it.id == id })
    }

    private fun write(items: List<NativeParkingPosition>) {
        val rows = JSONArray()
        items.forEach { p ->
            rows.put(JSONObject().put("id", p.id).put("latitude", p.latitude).put("longitude", p.longitude)
                .put("accuracy", p.accuracy.toDouble()).put("savedAt", p.savedAt)
                .put("address", p.address).put("addressLookedUp", p.addressLookedUp))
        }
        val nextId = maxOf(prefs.getLong("next_id", 1L), (items.maxOfOrNull { it.id } ?: 0L) + 1L)
        check(prefs.edit().putString("positions", rows.toString()).putLong("next_id", nextId).commit())
    }
}
