package com.seemsfunny.applications.feature.dromologia

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private const val API_BASE = "https://oikcdjnxkmgrpyedxera.supabase.co/functions/v1/dromologia/"
private val panel = Color(0xFF102844)
private val accent = Color(0xFF75B7FF)
private val muted = Color(0xFFB8C7D9)

private data class RouteDriver(val id: String, val name: String, val active: Boolean)
private data class RouteLine(val code: String, val name: String)
private data class RouteRun(val id: String, val routeCode: String, val driverId: String, val departure: String, val arrival: String?)
private data class RouteState(val todayDate: String, val routes: List<RouteLine>, val drivers: List<RouteDriver>, val today: List<RouteRun>)
private data class HistoryRow(val routeCode: String, val driverId: String, val serviceDate: String, val departure: String, val arrival: String?)

private fun apiRequest(action: String, body: JSONObject? = null, params: Map<String, String> = emptyMap()): JSONObject {
    val query = buildList {
        add("api=" + URLEncoder.encode(action, "UTF-8"))
        params.forEach { (key, value) -> add(URLEncoder.encode(key, "UTF-8") + "=" + URLEncoder.encode(value, "UTF-8")) }
    }.joinToString("&")
    val connection = (URL(API_BASE + "?" + query).openConnection() as HttpURLConnection).apply {
        connectTimeout = 12000
        readTimeout = 18000
        requestMethod = if (body == null) "GET" else "POST"
        setRequestProperty("Accept", "application/json")
        setRequestProperty("User-Agent", "SeemsFunny-Android")
        if (body != null) {
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
        }
    }
    try {
        if (body != null) connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
        val code = connection.responseCode
        val raw = (if (code in 200..299) connection.inputStream else connection.errorStream)
            ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
        val json = JSONObject(raw.ifBlank { "{}" })
        check(code in 200..299 && !json.has("error")) { json.optString("error").ifBlank { "Σφάλμα διακομιστή ($code)." } }
        return json
    } finally { connection.disconnect() }
}

private fun fetchState(): RouteState {
    val json = apiRequest("state")
    val routesJson = json.optJSONArray("routes")
    val driversJson = json.optJSONArray("drivers")
    val todayJson = json.optJSONArray("today")
    val routes = (0 until (routesJson?.length() ?: 0)).mapNotNull { i ->
        routesJson?.optJSONObject(i)?.let { RouteLine(it.optString("code"), it.optString("name")) }
    }
    val drivers = (0 until (driversJson?.length() ?: 0)).mapNotNull { i ->
        driversJson?.optJSONObject(i)?.let { RouteDriver(it.optString("id"), it.optString("name"), it.optBoolean("is_active", true)) }
    }
    val today = (0 until (todayJson?.length() ?: 0)).mapNotNull { i ->
        todayJson?.optJSONObject(i)?.let { RouteRun(it.optString("id"), it.optString("route_code"), it.optString("driver_id"), it.optString("departure_at"), it.optString("arrival_at").takeIf(String::isNotBlank)) }
    }
    return RouteState(json.optString("todayDate", LocalDate.now(ZoneId.of("Europe/Athens")).toString()), routes, drivers, today)
}

private fun fetchHistory(): List<HistoryRow> {
    val to = LocalDate.now(ZoneId.of("Europe/Athens"))
    val from = to.minusDays(30)
    val json = apiRequest("history", params = mapOf("from" to from.toString(), "to" to to.toString(), "offset" to "0", "limit" to "500"))
    val rows = json.optJSONArray("rows") ?: return emptyList()
    return (0 until rows.length()).mapNotNull { i ->
        rows.optJSONObject(i)?.let { HistoryRow(it.optString("route_code"), it.optString("driver_id"), it.optString("service_date"), it.optString("departure_at"), it.optString("arrival_at").takeIf(String::isNotBlank)) }
    }
}

private fun postAction(action: String, payload: JSONObject) { apiRequest(action, payload) }
private fun clock(iso: String?): String {
    if (iso.isNullOrBlank()) return "—:—"
    return try { java.time.Instant.parse(iso).atZone(ZoneId.of("Europe/Athens")).format(DateTimeFormatter.ofPattern("HH:mm")) } catch (_: Exception) { "—:—" }
}
private fun duration(start: String, end: String?): String {
    if (end.isNullOrBlank()) return "Σε εξέλιξη"
    return try {
        val mins = (java.time.Duration.between(java.time.Instant.parse(start), java.time.Instant.parse(end)).seconds / 60).coerceAtLeast(0)
        "${mins / 60}ώ ${mins % 60}λ"
    } catch (_: Exception) { "—" }
}

@Composable
fun DromologiaFeatureScreen(onBack: () -> Unit) {
    var state by remember { mutableStateOf<RouteState?>(null) }
    var history by remember { mutableStateOf<List<HistoryRow>>(emptyList()) }
    var tab by remember { mutableStateOf("today") }
    var loading by remember { mutableStateOf(false) }
    var working by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var reload by remember { mutableStateOf(0) }

    LaunchedEffect(reload) {
        loading = true
        error = ""
        try { state = withContext(Dispatchers.IO) { fetchState() } }
        catch (e: Exception) { error = e.message ?: "Δεν ήταν δυνατή η σύνδεση." }
        finally { loading = false }
    }

    fun action(block: suspend () -> Unit) {
        if (working) return
        // UI callbacks only launch through a state-keyed effect below.
        message = ""
        working = true
        reload++
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("‹  Όλες οι εφαρμογές", color = accent)
            Button(onClick = onBack) { Text("Επιστροφή") }
            Text("Δρομολόγια", color = Color.White, style = MaterialTheme.typography.headlineMedium)
            Text("Καταχωρίσεις αναχώρησης και άφιξης · συγχρονισμός σε πραγματικό χρόνο", color = muted)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("today" to "Σήμερα", "history" to "Ιστορικό").forEach { (key, label) ->
                    TextButton(onClick = {
                        tab = key
                        if (key == "history") {
                            loading = true
                            error = ""
                            // History is loaded in the same coroutine effect using the dedicated tab key.
                            reload++
                        }
                    }) { Text(label, color = if (tab == key) accent else muted) }
                }
                TextButton(onClick = { reload++ }) { Text("Ανανέωση", color = accent) }
            }
        }
        if (loading) item { CircularProgressIndicator() }
        if (error.isNotBlank()) item {
            Card(colors = CardDefaults.cardColors(containerColor = panel)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(error, color = Color(0xFFFFB36B))
                    Button(onClick = { reload++ }) { Text("Επανάληψη") }
                }
            }
        }
        if (message.isNotBlank()) item { Text(message, color = accent) }
        val current = state
        if (current != null && tab == "today") {
            val busyDrivers = current.today.filter { it.arrival == null }.map { it.driverId }.toSet()
            item {
                val complete = current.today.count { it.arrival != null }
                val open = current.today.size - complete
                Text("${current.todayDate} · $open στον δρόμο · $complete ολοκληρώθηκαν", color = muted)
            }
            items(current.routes, key = { it.code }) { route ->
                val run = current.today.firstOrNull { it.routeCode == route.code }
                Card(colors = CardDefaults.cardColors(containerColor = panel)) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(route.name, color = Color.White, style = MaterialTheme.typography.titleLarge)
                        if (run == null) {
                            Text("Αναμονή αναχώρησης", color = muted)
                            current.drivers.filter { it.active }.forEach { driver ->
                                Button(
                                    enabled = !working && driver.id !in busyDrivers,
                                    onClick = {
                                        working = true
                                        message = ""
                                        error = ""
                                        // State update is performed on IO; refresh happens after it completes.
                                        reload++
                                        pendingAction = { postAction("start", JSONObject().put("p_route", route.code).put("p_driver", driver.id)) }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) { Text("Αναχώρηση · ${driver.name}") }
                            }
                        } else {
                            val driverName = current.drivers.firstOrNull { it.id == run.driverId }?.name ?: "Οδηγός"
                            Text("$driverName · ${clock(run.departure)}", color = accent)
                            if (run.arrival == null) {
                                Button(enabled = !working, onClick = {
                                    working = true; error = ""; message = ""
                                    pendingAction = { postAction("arrive", JSONObject().put("p_run", run.id)) }
                                    reload++
                                }, modifier = Modifier.fillMaxWidth()) { Text("Καταχώριση άφιξης") }
                            } else {
                                Text("Άφιξη ${clock(run.arrival)} · ${duration(run.departure, run.arrival)}", color = muted)
                            }
                        }
                    }
                }
            }
        }
        if (current != null && tab == "history") {
            if (history.isEmpty() && !loading) item { Text("Δεν βρέθηκαν καταχωρίσεις για τις τελευταίες 30 ημέρες.", color = muted) }
            items(history, key = { it.routeCode + it.driverId + it.departure }) { row ->
                val routeName = current.routes.firstOrNull { it.code == row.routeCode }?.name ?: row.routeCode
                val driverName = current.drivers.firstOrNull { it.id == row.driverId }?.name ?: "Οδηγός"
                Card(colors = CardDefaults.cardColors(containerColor = panel)) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(routeName, color = Color.White)
                        Text("$driverName · ${row.serviceDate}", color = muted)
                        Text("${clock(row.departure)} → ${clock(row.arrival)} · ${duration(row.departure, row.arrival)}", color = accent)
                    }
                }
            }
        }
    }

    LaunchedEffect(reload, tab) {
        val task = pendingAction
        if (task != null) {
            try {
                withContext(Dispatchers.IO) { task() }
                message = "Η καταχώριση συγχρονίστηκε."
                pendingAction = null
                state = withContext(Dispatchers.IO) { fetchState() }
            } catch (e: Exception) {
                error = e.message ?: "Η ενέργεια απέτυχε."
                pendingAction = null
            } finally { working = false }
        } else if (tab == "history") {
            try { history = withContext(Dispatchers.IO) { fetchHistory() } }
            catch (e: Exception) { error = e.message ?: "Δεν φορτώθηκε το ιστορικό." }
        }
    }
}

private var pendingAction: (() -> Unit)? = null
