package com.seemsfunny.applications.feature.parking

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.net.HttpURLConnection
import java.net.URL
import kotlin.coroutines.resume
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.mylocation.GpsMyLocationProvider
import org.osmdroid.views.overlay.mylocation.MyLocationNewOverlay

private val parkingPanel = Color(0xFF17365F)
private val parkingAccent = Color(0xFF80B8FF)
private val parkingMuted = Color(0xFFE1EDFF)
private const val PARKING_PREFS = "seemsfunny.parking.native"
private const val PARKING_HISTORY = "history"
private const val HISTORY_LIMIT = 5

private data class ParkingRecord(
    val lat: Double,
    val lon: Double,
    val accuracy: Float,
    val timestamp: Long,
    val address: String,
    val addressLookedUp: Boolean = false
) {
    fun same(other: ParkingRecord) = timestamp == other.timestamp && lat == other.lat && lon == other.lon
}

private fun readParkingHistory(context: Context): List<ParkingRecord> {
    val raw = context.getSharedPreferences(PARKING_PREFS, Context.MODE_PRIVATE).getString(PARKING_HISTORY, "[]") ?: "[]"
    return try {
        val array = JSONArray(raw)
        (0 until array.length()).mapNotNull { i ->
            val item = array.optJSONObject(i) ?: return@mapNotNull null
            val lat = item.optDouble("lat", Double.NaN)
            val lon = item.optDouble("lon", Double.NaN)
            val timestamp = item.optLong("timestamp", 0L)
            if (!lat.isFinite() || !lon.isFinite() || kotlin.math.abs(lat) > 90 || kotlin.math.abs(lon) > 180 || timestamp <= 0) null
            else ParkingRecord(lat, lon, item.optDouble("accuracy", 0.0).toFloat(), timestamp, item.optString("address"), item.optBoolean("addressLookedUp", item.optString("address").isNotBlank()))
        }.distinctBy { "${it.timestamp}:${it.lat}:${it.lon}" }.take(HISTORY_LIMIT)
    } catch (_: Exception) { emptyList() }
}

private fun writeParkingHistory(context: Context, records: List<ParkingRecord>) {
    val array = JSONArray()
    records.take(HISTORY_LIMIT).forEach { record ->
        array.put(JSONObject().apply {
            put("lat", record.lat)
            put("lon", record.lon)
            put("accuracy", record.accuracy.toDouble())
            put("timestamp", record.timestamp)
            put("address", record.address)
            put("addressLookedUp", record.addressLookedUp)
        })
    }
    context.getSharedPreferences(PARKING_PREFS, Context.MODE_PRIVATE).edit().putString(PARKING_HISTORY, array.toString()).apply()
}

private suspend fun captureParkingLocation(context: Context): Location? = suspendCancellableCoroutine { continuation ->
    val manager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    var best: Location? = null
    var finished = false
    val handler = Handler(Looper.getMainLooper())
    lateinit var listener: LocationListener
    fun finish() {
        if (finished) return
        finished = true
        try { manager.removeUpdates(listener) } catch (_: Exception) { }
        handler.removeCallbacksAndMessages(null)
        if (continuation.isActive) continuation.resume(best)
    }
    listener = LocationListener { location ->
        val accuracy = if (location.hasAccuracy()) location.accuracy else Float.MAX_VALUE
        if (best == null || accuracy < (if (best!!.hasAccuracy()) best!!.accuracy else Float.MAX_VALUE)) best = Location(location)
        if (accuracy <= 35f) finish()
    }
    continuation.invokeOnCancellation {
        handler.post {
            try { manager.removeUpdates(listener) } catch (_: Exception) { }
            handler.removeCallbacksAndMessages(null)
        }
    }
    try {
        val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
            .filter { runCatching { manager.isProviderEnabled(it) }.getOrDefault(false) }
        if (providers.isEmpty()) { finish(); return@suspendCancellableCoroutine }
        providers.forEach { provider ->
            try { manager.requestLocationUpdates(provider, 1000L, 0f, listener, Looper.getMainLooper()) } catch (_: SecurityException) { }
        }
        handler.postDelayed({ finish() }, 5000L)
    } catch (_: Exception) { finish() }
}

private suspend fun resolveParkingAddress(context: Context, lat: Double, lon: Double, accuracy: Float): String = withContext(Dispatchers.IO) {
    fun label(road: String?, house: String?, city: String?): String {
        val street = road.orEmpty().trim()
        if (street.isBlank()) return ""
        val number = house.orEmpty().trim()
        val locality = city.orEmpty().trim()
        return street + (if (accuracy <= 40f && number.isNotBlank()) " $number" else "") +
            (if (locality.isNotBlank()) ", $locality" else "")
    }
    try {
        if (Geocoder.isPresent()) {
            @Suppress("DEPRECATION")
            val native = Geocoder(context, Locale.forLanguageTag("el-GR")).getFromLocation(lat, lon, 1)
                ?.firstOrNull()?.let { a -> label(a.thoroughfare, a.subThoroughfare, a.locality ?: a.subAdminArea) }.orEmpty()
            if (native.isNotBlank()) return@withContext native
        }
    } catch (_: Exception) { }
    fun getJson(url: String): JSONObject {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 8000
            readTimeout = 10000
            requestMethod = "GET"
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "SeemsFunny-Android-Parking/1.0")
        }
        try {
            check(connection.responseCode in 200..299) { "Reverse geocoding failed" }
            return JSONObject(connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() })
        } finally { connection.disconnect() }
    }
    try {
        val photon = getJson("https://photon.komoot.io/reverse?lat=$lat&lon=$lon&lang=el&limit=5")
        val features = photon.optJSONArray("features") ?: org.json.JSONArray()
        for (i in 0 until features.length()) {
            val p = features.optJSONObject(i)?.optJSONObject("properties") ?: continue
            val road = p.optString("street").ifBlank {
                if (p.optString("osm_key") == "highway") p.optString("name") else ""
            }
            val result = label(road, p.optString("housenumber"), p.optString("city").ifBlank { p.optString("locality").ifBlank { p.optString("district") } })
            if (result.isNotBlank()) return@withContext result
        }
    } catch (_: Exception) { }
    try {
        val nominatim = getJson("https://nominatim.openstreetmap.org/reverse?format=jsonv2&addressdetails=1&zoom=18&accept-language=el&lat=$lat&lon=$lon")
        val a = nominatim.optJSONObject("address") ?: JSONObject()
        val road = listOf("road", "pedestrian", "residential", "living_street", "footway", "path")
            .firstNotNullOfOrNull { key -> a.optString(key).takeIf { it.isNotBlank() } }.orEmpty()
        return@withContext label(road, a.optString("house_number"), listOf("city", "town", "village", "municipality").firstNotNullOfOrNull { key -> a.optString(key).takeIf { it.isNotBlank() } })
    } catch (_: Exception) { }
    ""
}

private fun openParkingMap(context: Context, record: ParkingRecord) {
    val uri = Uri.parse("https://www.openstreetmap.org/?mlat=${record.lat}&mlon=${record.lon}#map=18/${record.lat}/${record.lon}")
    context.startActivity(Intent(Intent.ACTION_VIEW, uri))
}

private fun navigateToParking(context: Context, record: ParkingRecord) {
    val uri = Uri.parse("https://www.google.com/maps/dir/?api=1&destination=${record.lat},${record.lon}")
    context.startActivity(Intent(Intent.ACTION_VIEW, uri))
}

@Composable
private fun ParkingMapView(record: ParkingRecord?) {
    val context = LocalContext.current
    val mapView = remember(context) {
        Configuration.getInstance().userAgentValue = context.packageName
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            setBuiltInZoomControls(true)
            controller.setZoom(13.0)
            controller.setCenter(GeoPoint(39.665, 20.853))
        }
    }

    LaunchedEffect(record?.timestamp, record?.lat, record?.lon) {
        mapView.overlays.removeAll { it is Marker }
        if (record != null) {
            val point = GeoPoint(record.lat, record.lon)
            mapView.controller.setZoom(17.0)
            mapView.controller.setCenter(point)
            mapView.overlays.add(Marker(mapView).apply {
                position = point
                title = record.address.ifBlank { "Σταθμευμένο αυτοκίνητο" }
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
            })
        } else {
            mapView.controller.setZoom(13.0)
            mapView.controller.setCenter(GeoPoint(39.665, 20.853))
        }
        mapView.invalidate()
    }

    val locationPermissionGranted =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
    val locationOverlay = remember(mapView) {
        MyLocationNewOverlay(GpsMyLocationProvider(context), mapView).also {
            mapView.overlays.add(0, it)
        }
    }

    LaunchedEffect(locationPermissionGranted) {
        if (locationPermissionGranted) locationOverlay.enableMyLocation()
        else locationOverlay.disableMyLocation()
    }

    AndroidView(factory = { mapView }, modifier = Modifier.fillMaxWidth().height(250.dp))
    if (locationPermissionGranted) {
        OutlinedButton(onClick = { locationOverlay.enableFollowLocation() }, modifier = Modifier.fillMaxWidth()) {
            Text("⌖  Η θέση μου")
        }
    }

    DisposableEffect(mapView) {
        mapView.onResume()
        onDispose {
            locationOverlay.disableMyLocation()
            mapView.onPause()
            mapView.onDetach()
        }
    }
}

private fun openParkingStreetView(context: Context, record: ParkingRecord) {
    val uri = Uri.parse("https://www.google.com/maps/@?api=1&map_action=pano&viewpoint=${record.lat},${record.lon}")
    context.startActivity(Intent(Intent.ACTION_VIEW, uri))
}

@Composable
fun ParkingFeatureScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val history = remember { mutableStateListOf<ParkingRecord>() }
    var capturing by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var historyExpanded by remember { mutableStateOf(false) }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        if (result[Manifest.permission.ACCESS_FINE_LOCATION] == true || result[Manifest.permission.ACCESS_COARSE_LOCATION] == true) {
            scope.launch {
                capturing = true
                message = "Εντοπισμός θέσης για 5 δευτερόλεπτα…"
                val location = captureParkingLocation(context)
                if (location == null) {
                    message = "Δεν βρέθηκε θέση. Η προηγούμενη αποθηκευμένη θέση παραμένει."
                } else {
                    val address = resolveParkingAddress(context, location.latitude, location.longitude, if (location.hasAccuracy()) location.accuracy else Float.MAX_VALUE)
                    val record = ParkingRecord(location.latitude, location.longitude, if (location.hasAccuracy()) location.accuracy else 0f, System.currentTimeMillis(), address, true)
                    val updated = (listOf(record) + history).distinctBy { "${it.timestamp}:${it.lat}:${it.lon}" }.take(HISTORY_LIMIT)
                    writeParkingHistory(context, updated)
                    history.clear(); history.addAll(updated)
                    message = if (address.isBlank()) "Η θέση αποθηκεύτηκε. Δεν βρέθηκε οδός." else "✓ Η θέση αποθηκεύτηκε."
                }
                capturing = false
            }
        } else {
            message = "Δεν δόθηκε άδεια τοποθεσίας. Μπορείς να την ενεργοποιήσεις από τις ρυθμίσεις."
        }
    }

    LaunchedEffect(Unit) {
        history.clear()
        history.addAll(readParkingHistory(context))
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("‹  Όλες οι εφαρμογές", color = parkingAccent)
            Button(onClick = onBack) { Text("Επιστροφή") }
            Text("Πάρκινγκ", color = Color.White, style = MaterialTheme.typography.headlineMedium)
            Text("Αποθήκευσε τη θέση του αυτοκινήτου σου και βρες την ξανά εύκολα.", color = parkingMuted)
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = parkingPanel)) {
                Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Χάρτης θέσης", color = Color.White, style = MaterialTheme.typography.titleMedium)
                    ParkingMapView(history.firstOrNull())
                    Text("© OpenStreetMap contributors", color = parkingMuted, fontSize = 10.sp)
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = parkingPanel)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(if (history.isEmpty()) "Δεν υπάρχει αποθηκευμένη θέση" else "Τελευταία αποθηκευμένη θέση", color = Color.White, style = MaterialTheme.typography.titleLarge)
                    val current = history.firstOrNull()
                    if (current != null) {
                        Text(current.address.ifBlank { "Η θέση έχει αποθηκευτεί" }, color = parkingAccent, style = MaterialTheme.typography.titleMedium)
                        Text(SimpleDateFormat("EEE d MMM yyyy · HH:mm", Locale.forLanguageTag("el-GR")).format(Date(current.timestamp)), color = parkingMuted)
                        Text("${"%.5f".format(Locale.US, current.lat)}, ${"%.5f".format(Locale.US, current.lon)} · ακρίβεια ${current.accuracy.toInt()} m", color = parkingMuted, fontSize = 12.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { openParkingMap(context, current) }) { Text("Χάρτης") }
                            Button(onClick = { navigateToParking(context, current) }) { Text("Πλοήγηση") }
                            OutlinedButton(onClick = { openParkingStreetView(context, current) }) { Text("Street View") }
                        }
                        if (current.address.isBlank() && current.addressLookedUp) {
                            OutlinedButton(
                                enabled = !capturing,
                                onClick = {
                                    scope.launch {
                                        capturing = true
                                        message = "Νέα αναζήτηση οδού…"
                                        val address = resolveParkingAddress(context, current.lat, current.lon, current.accuracy)
                                        val updated = history.map { record ->
                                            if (record.same(current)) record.copy(address = address, addressLookedUp = true) else record
                                        }
                                        writeParkingHistory(context, updated)
                                        history.clear()
                                        history.addAll(updated)
                                        message = if (address.isBlank()) "Δεν βρέθηκε οδός. Μπορείς να δοκιμάσεις ξανά." else "✓ Η διεύθυνση ενημερώθηκε."
                                        capturing = false
                                    }
                                }
                            ) { Text("↻ Επανάληψη αναζήτησης οδού") }
                        }
                    } else {
                        Text("Πάτησε «Αποθήκευση θέσης» όταν σταθμεύσεις.", color = parkingMuted)
                    }
                    Button(
                        enabled = !capturing,
                        onClick = {
                            val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                            val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                            if (fine || coarse) {
                                scope.launch {
                                    capturing = true
                                    message = "Εντοπισμός θέσης για 5 δευτερόλεπτα…"
                                    val location = captureParkingLocation(context)
                                    if (location == null) message = "Δεν βρέθηκε θέση. Η προηγούμενη αποθηκευμένη θέση παραμένει."
                                    else {
                                        val address = resolveParkingAddress(context, location.latitude, location.longitude, if (location.hasAccuracy()) location.accuracy else Float.MAX_VALUE)
                                        val record = ParkingRecord(location.latitude, location.longitude, if (location.hasAccuracy()) location.accuracy else 0f, System.currentTimeMillis(), address, true)
                                        val updated = (listOf(record) + history).distinctBy { "${it.timestamp}:${it.lat}:${it.lon}" }.take(HISTORY_LIMIT)
                                        writeParkingHistory(context, updated)
                                        history.clear(); history.addAll(updated)
                                        message = if (address.isBlank()) "Η θέση αποθηκεύτηκε. Δεν βρέθηκε οδός." else "✓ Η θέση αποθηκεύτηκε."
                                    }
                                    capturing = false
                                }
                            } else {
                                permissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (capturing) CircularProgressIndicator() else Text("⌖  Αποθήκευση θέσης")
                    }
                    if (capturing) Text("Καταγραφή GPS σε εξέλιξη…", color = parkingAccent)
                    if (message.isNotBlank()) Text(message, color = parkingMuted)
                }
            }
        }
        if (history.isNotEmpty()) {
            item {
                OutlinedButton(onClick = { historyExpanded = !historyExpanded }, modifier = Modifier.fillMaxWidth()) {
                    Text(if (historyExpanded) "⌃ Απόκρυψη ιστορικού" else "⌄ Ιστορικό θέσεων (${history.size}/$HISTORY_LIMIT)")
                }
            }
            if (historyExpanded) items(history.drop(1), key = { it.timestamp }) { record ->
                Card(colors = CardDefaults.cardColors(containerColor = parkingPanel)) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Text(record.address.ifBlank { "Αποθηκευμένη θέση" }, color = Color.White, style = MaterialTheme.typography.titleMedium)
                        Text(SimpleDateFormat("d/M/yyyy · HH:mm", Locale.forLanguageTag("el-GR")).format(Date(record.timestamp)), color = parkingMuted, fontSize = 12.sp)
                        Text("${"%.5f".format(Locale.US, record.lat)}, ${"%.5f".format(Locale.US, record.lon)}", color = parkingMuted, fontSize = 12.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { openParkingMap(context, record) }) { Text("Χάρτης") }
                            Button(onClick = { navigateToParking(context, record) }) { Text("Πλοήγηση") }
                            OutlinedButton(onClick = { openParkingStreetView(context, record) }) { Text("Street View") }
                        }
                    }
                }
            }
        }
    }
}
