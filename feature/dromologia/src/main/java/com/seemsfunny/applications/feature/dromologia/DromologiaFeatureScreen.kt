package com.seemsfunny.applications.feature.dromologia

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.ui.platform.LocalContext
import java.time.YearMonth
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private const val API_BASE = "https://oikcdjnxkmgrpyedxera.supabase.co/functions/v1/dromologia/"
private val panel = Color(0xFF102B4B)
private val dromologiaBackground=Brush.radialGradient(listOf(Color(0xFF153D68),Color(0xFF061428)))
private val accent = Color(0xFF80B8FF)
private val muted = Color(0xFFE1EDFF)

private data class RouteDriver(val id: String, val name: String, val active: Boolean)
private data class RouteLine(val code: String, val name: String)
private data class RouteRun(val id: String, val routeCode: String, val driverId: String, val departure: String, val arrival: String?)
private data class RouteState(val todayDate: String, val routes: List<RouteLine>, val drivers: List<RouteDriver>, val today: List<RouteRun>)
private data class HistoryRow(val id: String, val routeCode: String, val driverId: String, val serviceDate: String, val departure: String, val arrival: String?)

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

private fun fetchHistory(from: String = LocalDate.now(ZoneId.of("Europe/Athens")).minusDays(30).toString(), to: String = LocalDate.now(ZoneId.of("Europe/Athens")).toString()): List<HistoryRow> {
    val result = mutableListOf<HistoryRow>()
    var offset = 0
    while (true) {
        val json = apiRequest("history", params = mapOf("from" to from, "to" to to, "offset" to offset.toString(), "limit" to "500"))
        val rows = json.optJSONArray("rows") ?: break
        for (i in 0 until rows.length()) {
            rows.optJSONObject(i)?.let {
                result += HistoryRow(it.optString("id"), it.optString("route_code"), it.optString("driver_id"), it.optString("service_date"), it.optString("departure_at"), it.optString("arrival_at").takeIf(String::isNotBlank))
            }
        }
        if (rows.length() < 500) break
        offset += 500
        check(offset <= 25000) { "Πολύ μεγάλο εύρος ιστορικού. Επίλεξε μικρότερο διάστημα." }
    }
    return result
}
private fun durationSeconds(seconds: Long?): String {
    if (seconds == null || seconds < 0) return "—"
    val minutes = seconds / 60
    return if (minutes / 60 > 0) "${minutes / 60}ώ ${minutes % 60}λ" else "${minutes}λ"
}
private fun csvField(value: String): String = "\"" + value.replace("\"", "\"\"") + "\""
private fun localDateTimeInput(iso: String?): String = try {
    java.time.Instant.parse(iso).atZone(ZoneId.of("Europe/Athens")).toLocalDateTime()
        .format(DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm"))
} catch (_: Exception) { "" }
private fun localDateTimeIso(value: String): String =
    LocalDateTime.parse(value, DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm"))
        .atZone(ZoneId.of("Europe/Athens")).toInstant().toString()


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
    var pendingAction by remember { mutableStateOf<Pair<String, JSONObject>?>(null) }
    var combo2Expanded by remember { mutableStateOf(false) }
    val today = LocalDate.now(ZoneId.of("Europe/Athens"))
    var fromDate by remember { mutableStateOf(today.minusDays(30).toString()) }
    var toDate by remember { mutableStateOf(today.toString()) }
    var routeFilter by remember { mutableStateOf("") }
    var driverFilter by remember { mutableStateOf("") }
    var statsMonth by remember { mutableStateOf(YearMonth.from(today).toString()) }
    var statsRows by remember { mutableStateOf<List<HistoryRow>>(emptyList()) }
    var editingRow by remember { mutableStateOf<HistoryRow?>(null) }
    var editDriverId by remember { mutableStateOf("") }
    var editDeparture by remember { mutableStateOf("") }
    var editArrival by remember { mutableStateOf("") }
    var editReason by remember { mutableStateOf("") }
    var deleteDialog by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val csvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            runCatching {
                val rows = history.filter {
                    (routeFilter.isBlank() || it.routeCode == routeFilter) &&
                        (driverFilter.isBlank() || it.driverId == driverFilter)
                }
                val lines = buildList {
                    add(listOf("Ημερομηνία", "Δρομολόγιο", "Οδηγός", "Αναχώρηση", "Άφιξη", "Διάρκεια").joinToString(",") { csvField(it) })
                    rows.forEach { row ->
                        val routeName = state?.routes?.firstOrNull { it.code == row.routeCode }?.name ?: row.routeCode
                        val driverName = state?.drivers?.firstOrNull { it.id == row.driverId }?.name ?: row.driverId
                        add(listOf(row.serviceDate, routeName, driverName, clock(row.departure), clock(row.arrival), duration(row.departure, row.arrival)).joinToString(",") { csvField(it) })
                    }
                }
                val output = context.contentResolver.openOutputStream(uri) ?: error("Δεν ήταν δυνατή η δημιουργία του αρχείου.")
                output.bufferedWriter(Charsets.UTF_8).use {
                    it.write("\uFEFF")
                    it.write(lines.joinToString("\r\n"))
                }
                message = "Εξήχθησαν ${rows.size} εγγραφές σε CSV."
                error = ""
            }.onFailure {
                error = it.message ?: "Η εξαγωγή CSV απέτυχε."
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(dromologiaBackground).padding(horizontal = 16.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            NativeBackButton(onClick = onBack)
            Text("Δρομολόγια", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text("Καταχωρίσεις αναχώρησης και άφιξης · συγχρονισμός σε πραγματικό χρόνο", color = muted)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("today" to "Σήμερα", "history" to "Ιστορικό", "stats" to "Στατιστικά").forEach { (key, label) ->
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
            NativeCard() {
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
            val isWorkday = runCatching { LocalDate.parse(current.todayDate).dayOfWeek.value in 1..5 }.getOrDefault(true)
            val visibleRoutes = current.routes.filter { route ->
                when (route.code) {
                    "BG" -> current.todayDate < "2026-11-30"
                    "B", "G" -> current.todayDate >= "2026-11-30"
                    "COMBO2" -> current.today.any { it.routeCode == route.code } || combo2Expanded
                    else -> true
                }
            }
            if (!isWorkday) item { Text("Σαββατοκύριακο — δεν υπάρχουν προγραμματισμένες αναχωρήσεις.", color = muted) }
            if (current.routes.any { it.code == "COMBO2" } && current.today.none { it.routeCode == "COMBO2" } && !combo2Expanded && isWorkday) {
                item {
                    Button(onClick = { combo2Expanded = true }, modifier = Modifier.fillMaxWidth()) { Text("+ Προσθήκη 2ου Combo") }
                }
            }
            item {
                val complete = current.today.count { it.arrival != null }
                val open = current.today.size - complete
                Text("${current.todayDate} · $open στον δρόμο · $complete ολοκληρώθηκαν", color = muted)
            }
            items(visibleRoutes, key = { it.code }) { route ->
                val run = current.today.firstOrNull { it.routeCode == route.code }
                NativeCard() {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(route.name, color = Color.White, style = MaterialTheme.typography.titleLarge)
                        if (run == null) {
                            Text("Αναμονή αναχώρησης", color = muted)
                            current.drivers.filter { it.active }.forEach { driver ->
                                Button(
                                    enabled = !working && isWorkday && driver.id !in busyDrivers,
                                    onClick = {
                                        working = true
                                        message = ""
                                        error = ""
                                        // State update is performed on IO; refresh happens after it completes.
                                        reload++
                                        pendingAction = "start" to JSONObject().put("p_route", route.code).put("p_driver", driver.id)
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
                                    pendingAction = "arrive" to JSONObject().put("p_run", run.id)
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
            item {
                Text("Ιστορικό · φίλτρα", color = Color.White, style = MaterialTheme.typography.titleLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(fromDate, { fromDate = it }, label = { Text("Από") }, singleLine = true, modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(11.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color(0xFFFFFFFF), unfocusedTextColor = Color(0xFFFFFFFF),
                    focusedContainerColor = Color(0xFF0B213B), unfocusedContainerColor = Color(0xFF0B213B),
                    focusedBorderColor = Color(0xFF8DC3FF), unfocusedBorderColor = Color(0xFF5079AA),
                    focusedLabelColor = Color(0xFF8DC3FF), unfocusedLabelColor = Color(0xFF8DC3FF),
                    cursorColor = Color(0xFF8DC3FF)
                ))
                    OutlinedTextField(toDate, { toDate = it }, label = { Text("Έως") }, singleLine = true, modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(11.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color(0xFFFFFFFF), unfocusedTextColor = Color(0xFFFFFFFF),
                    focusedContainerColor = Color(0xFF0B213B), unfocusedContainerColor = Color(0xFF0B213B),
                    focusedBorderColor = Color(0xFF8DC3FF), unfocusedBorderColor = Color(0xFF5079AA),
                    focusedLabelColor = Color(0xFF8DC3FF), unfocusedLabelColor = Color(0xFF8DC3FF),
                    cursorColor = Color(0xFF8DC3FF)
                ))
                }
                Text("Δρομολόγιο", color = muted)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = routeFilter.isBlank(), onClick = { routeFilter = "" }, label = { Text("Όλα") })
                    current.routes.forEach { route -> FilterChip(selected = routeFilter == route.code, onClick = { routeFilter = route.code }, label = { Text(route.name) }) }
                }
                Text("Οδηγός", color = muted)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = driverFilter.isBlank(), onClick = { driverFilter = "" }, label = { Text("Όλοι") })
                    current.drivers.forEach { driver -> FilterChip(selected = driverFilter == driver.id, onClick = { driverFilter = driver.id }, label = { Text(driver.name) }) }
                }
                Button(enabled = !loading && fromDate.matches(Regex("\\d{4}-\\d{2}-\\d{2}")) && toDate.matches(Regex("\\d{4}-\\d{2}-\\d{2}")) && fromDate <= toDate, onClick = { reload++ }, modifier = Modifier.fillMaxWidth()) { Text("Αναζήτηση") }
                Button(enabled = history.isNotEmpty(), onClick = { csvLauncher.launch("dromologia-history-${LocalDate.now()}.csv") }, modifier = Modifier.fillMaxWidth()) { Text("Εξαγωγή ιστορικού CSV") }
            }
            val filtered = history.filter { (routeFilter.isBlank() || it.routeCode == routeFilter) && (driverFilter.isBlank() || it.driverId == driverFilter) }
            if (filtered.isEmpty() && !loading) item { Text("Δεν βρέθηκαν καταχωρίσεις.", color = muted) }
            items(filtered, key = { it.id.ifBlank { it.routeCode + it.driverId + it.departure } }) { row ->
                val routeName = current.routes.firstOrNull { it.code == row.routeCode }?.name ?: row.routeCode
                val driverName = current.drivers.firstOrNull { it.id == row.driverId }?.name ?: "Οδηγός"
                NativeCard() {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(routeName, color = Color.White)
                        Text("$driverName · ${row.serviceDate}", color = muted)
                        Text("${clock(row.departure)} → ${clock(row.arrival)} · ${duration(row.departure, row.arrival)}", color = accent)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(enabled = !working, onClick = {
                                editingRow = row
                                editDriverId = row.driverId
                                editDeparture = localDateTimeInput(row.departure)
                                editArrival = localDateTimeInput(row.arrival)
                                editReason = ""
                                deleteDialog = false
                            }) { Text("Διόρθωση") }
                            TextButton(enabled = !working, onClick = {
                                editingRow = row
                                editReason = ""
                                deleteDialog = true
                            }) { Text("Διαγραφή") }
                        }
                    }
                }
            }
        }
        if (current != null && tab == "stats") {
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Στατιστικά μήνα", color = Color.White, style = MaterialTheme.typography.titleLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(onClick = { statsMonth = YearMonth.parse(statsMonth).minusMonths(1).toString(); reload++ }) { Text("‹") }
                        Text(statsMonth, color = accent)
                        TextButton(onClick = { statsMonth = YearMonth.parse(statsMonth).plusMonths(1).toString(); reload++ }) { Text("›") }
                    }
                }
            }
            items(current.routes, key = { it.code }) { route ->
                val rows = statsRows.filter { it.routeCode == route.code && !it.arrival.isNullOrBlank() }
                val seconds = rows.mapNotNull { row -> runCatching { java.time.Duration.between(java.time.Instant.parse(row.departure), java.time.Instant.parse(row.arrival)).seconds }.getOrNull()?.takeIf { it > 0 } }
                val avg = seconds.takeIf { it.isNotEmpty() }?.average()?.toLong()
                NativeCard() {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(route.name, color = Color.White, style = MaterialTheme.typography.titleMedium)
                        Text("${rows.size} καταγραφές · Μ.Ο. ${durationSeconds(avg)} · Ρεκόρ ${durationSeconds(seconds.minOrNull())}", color = accent)
                    }
                }
            }
        }
    }


    val rowToEdit = editingRow
    if (rowToEdit != null && !deleteDialog) {
        AlertDialog(
            onDismissRequest = { if (!working) editingRow = null },
            title = { Text("Διόρθωση δρομολογίου") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Οδηγός", color = muted)
                    state?.drivers?.forEach { driver ->
                        FilterChip(
                            selected = editDriverId == driver.id,
                            onClick = { editDriverId = driver.id },
                            label = { Text(driver.name) }
                        )
                    }
                    OutlinedTextField(editDeparture, { editDeparture = it }, label = { Text("Αναχώρηση (YYYY-MM-DDTHH:MM)") }, singleLine = true,
                shape = RoundedCornerShape(11.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color(0xFFFFFFFF), unfocusedTextColor = Color(0xFFFFFFFF),
                    focusedContainerColor = Color(0xFF0B213B), unfocusedContainerColor = Color(0xFF0B213B),
                    focusedBorderColor = Color(0xFF8DC3FF), unfocusedBorderColor = Color(0xFF5079AA),
                    focusedLabelColor = Color(0xFF8DC3FF), unfocusedLabelColor = Color(0xFF8DC3FF),
                    cursorColor = Color(0xFF8DC3FF)
                ))
                    OutlinedTextField(editArrival, { editArrival = it }, label = { Text("Άφιξη (κενό = σε εξέλιξη)") }, singleLine = true,
                shape = RoundedCornerShape(11.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color(0xFFFFFFFF), unfocusedTextColor = Color(0xFFFFFFFF),
                    focusedContainerColor = Color(0xFF0B213B), unfocusedContainerColor = Color(0xFF0B213B),
                    focusedBorderColor = Color(0xFF8DC3FF), unfocusedBorderColor = Color(0xFF5079AA),
                    focusedLabelColor = Color(0xFF8DC3FF), unfocusedLabelColor = Color(0xFF8DC3FF),
                    cursorColor = Color(0xFF8DC3FF)
                ))
                    OutlinedTextField(editReason, { editReason = it }, label = { Text("Αιτιολογία υποχρεωτική") }, minLines = 2,
                shape = RoundedCornerShape(11.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color(0xFFFFFFFF), unfocusedTextColor = Color(0xFFFFFFFF),
                    focusedContainerColor = Color(0xFF0B213B), unfocusedContainerColor = Color(0xFF0B213B),
                    focusedBorderColor = Color(0xFF8DC3FF), unfocusedBorderColor = Color(0xFF5079AA),
                    focusedLabelColor = Color(0xFF8DC3FF), unfocusedLabelColor = Color(0xFF8DC3FF),
                    cursorColor = Color(0xFF8DC3FF)
                ))
                }
            },
            confirmButton = {
                Button(
                    enabled = !working && editDriverId.isNotBlank() && editReason.trim().length >= 4 &&
                        editDeparture.matches(Regex("""\d{4}-\d{2}-\d{2}T\d{2}:\d{2}""")) &&
                        (editArrival.isBlank() || editArrival.matches(Regex("""\d{4}-\d{2}-\d{2}T\d{2}:\d{2}"""))),
                    onClick = {
                        runCatching {
                            val payload = JSONObject()
                                .put("p_run", rowToEdit.id)
                                .put("p_driver", editDriverId)
                                .put("p_departure", localDateTimeIso(editDeparture))
                                .put("p_arrival", if (editArrival.isBlank()) JSONObject.NULL else localDateTimeIso(editArrival))
                                .put("p_reason", editReason.trim())
                            pendingAction = "correct" to payload
                            working = true
                            editingRow = null
                            reload++
                        }.onFailure { error = it.message ?: "Μη έγκυρες ημερομηνίες." }
                    }
                ) { Text("Αποθήκευση") }
            },
            dismissButton = { TextButton(onClick = { editingRow = null }) { Text("Άκυρο") } }
        ,
            modifier = Modifier.border(1.dp, Color(0xFF74BCEC), RoundedCornerShape(19.dp)),
            shape = RoundedCornerShape(19.dp),
            containerColor = Color(0xFF143963),
            titleContentColor = Color(0xFFFFFFFF),
            textContentColor = Color(0xFFC9DFF5),
            tonalElevation = 0.dp)
    }
    if (rowToEdit != null && deleteDialog) {
        AlertDialog(
            onDismissRequest = { if (!working) { editingRow = null; deleteDialog = false } },
            title = { Text("Διαγραφή καταχώρισης") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Η διαγραφή καταγράφεται στο ιστορικό αλλαγών.", color = muted)
                    OutlinedTextField(editReason, { editReason = it }, label = { Text("Αιτιολογία υποχρεωτική") }, minLines = 2,
                shape = RoundedCornerShape(11.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color(0xFFFFFFFF), unfocusedTextColor = Color(0xFFFFFFFF),
                    focusedContainerColor = Color(0xFF0B213B), unfocusedContainerColor = Color(0xFF0B213B),
                    focusedBorderColor = Color(0xFF8DC3FF), unfocusedBorderColor = Color(0xFF5079AA),
                    focusedLabelColor = Color(0xFF8DC3FF), unfocusedLabelColor = Color(0xFF8DC3FF),
                    cursorColor = Color(0xFF8DC3FF)
                ))
                }
            },
            confirmButton = {
                Button(enabled = !working && editReason.trim().length >= 4, onClick = {
                    pendingAction = "remove" to JSONObject().put("p_run", rowToEdit.id).put("p_reason", editReason.trim())
                    working = true
                    editingRow = null
                    deleteDialog = false
                    reload++
                }) { Text("Διαγραφή") }
            },
            dismissButton = { TextButton(onClick = { editingRow = null; deleteDialog = false }) { Text("Άκυρο") } }
        ,
            modifier = Modifier.border(1.dp, Color(0xFF74BCEC), RoundedCornerShape(19.dp)),
            shape = RoundedCornerShape(19.dp),
            containerColor = Color(0xFF143963),
            titleContentColor = Color(0xFFFFFFFF),
            textContentColor = Color(0xFFC9DFF5),
            tonalElevation = 0.dp)
    }

    LaunchedEffect(reload, tab) {
        loading = true
        error = ""
        val action = pendingAction
        try {
            if (action != null) withContext(Dispatchers.IO) { postAction(action.first, action.second) }
            state = withContext(Dispatchers.IO) { fetchState() }
            if (tab == "history") history = withContext(Dispatchers.IO) { fetchHistory(fromDate, toDate) }
            if (tab == "stats") {
                val month = YearMonth.parse(statsMonth)
                statsRows = withContext(Dispatchers.IO) { fetchHistory(month.atDay(1).toString(), month.atEndOfMonth().toString()) }
            }
            if (action != null) message = "Η καταχώριση συγχρονίστηκε."
        } catch (e: Exception) {
            error = e.message ?: "Η ενέργεια απέτυχε."
        } finally {
            pendingAction = null
            loading = false
            working = false
        }
    }
}
