package com.seemsfunny.applications.feature.dromologia

import gr.seemsfunny.activitybridge.*
import androidx.compose.ui.platform.LocalContext

import android.app.DatePickerDialog
import android.graphics.BitmapFactory
import android.util.Base64
import android.content.Context
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.Duration
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun DromologiaFeatureScreen(onBack: () -> Unit, onLogout: () -> Unit) {
    val context = LocalContext.current
    var state by remember { mutableStateOf<DromologiaState?>(null) }
    val history = remember { mutableStateListOf<DromologiaRun>() }
    val auditRows = remember { mutableStateListOf<DromologiaAuditEntry>() }
    var isAdmin by remember { mutableStateOf(false) }
    var tab by rememberSaveable { mutableStateOf("today") }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var auditBusy by remember { mutableStateOf(false) }
    var auditHasMore by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    var fromDate by rememberSaveable { mutableStateOf(LocalDate.now().minusDays(30).toString()) }
    var toDate by rememberSaveable { mutableStateOf(LocalDate.now().toString()) }
    var historyRouteFilter by rememberSaveable { mutableStateOf("") }
    var historyDriverFilter by rememberSaveable { mutableStateOf("") }
    var historyRouteMenuOpen by remember { mutableStateOf(false) }
    var historyDriverMenuOpen by remember { mutableStateOf(false) }
    var correctRun by remember { mutableStateOf<DromologiaRun?>(null) }
    var removeRun by remember { mutableStateOf<DromologiaRun?>(null) }
    var editDriver by remember { mutableStateOf("") }
    var editDeparture by remember { mutableStateOf("") }
    var editArrival by remember { mutableStateOf("") }
    var editReason by remember { mutableStateOf("") }
    var removeReason by remember { mutableStateOf("") }
    var pushEnabled by remember { mutableStateOf(false) }
    var pushBusy by remember { mutableStateOf(false) }
    var pushMessage by remember { mutableStateOf("") }
    var driverPhotos by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var combo2ExpandedDay by rememberSaveable { mutableStateOf("") }
    var statsMonth by rememberSaveable { mutableStateOf(YearMonth.now().toString()) }
    var statsRows by remember { mutableStateOf<List<DromologiaRun>>(emptyList()) }
    var statsLoading by remember { mutableStateOf(false) }
    var routeBestSeconds by remember { mutableStateOf<Map<String, Double>>(emptyMap()) }
    var routeBaselinesLoaded by remember { mutableStateOf(false) }
    var routeBaselinesError by remember { mutableStateOf(false) }
    var expandedStatRoute by rememberSaveable { mutableStateOf("") }
    var expandedStatDriver by rememberSaveable { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    fun loadRouteBaselines() {
        scope.launch {
            try {
                val response = withContext(Dispatchers.IO) { NativeDromologiaRepository.routeBaselines() }
                val rows = response.optJSONArray("routeBests") ?: org.json.JSONArray()
                routeBestSeconds = buildMap {
                    for (i in 0 until rows.length()) {
                        val row = rows.optJSONObject(i) ?: continue
                        val code = row.optString("route_code")
                        val seconds = row.optDouble("best_seconds", Double.NaN)
                        if (code.isNotBlank() && seconds.isFinite() && seconds > 0) put(code, seconds)
                    }
                }
                routeBaselinesLoaded = true
                routeBaselinesError = false
            } catch (_: Exception) {
                routeBaselinesLoaded = true
                routeBaselinesError = true
                routeBestSeconds = emptyMap()
            }
        }
    }

    fun refresh() {
        if (loading) return
        loading = true
        scope.launch {
            try {
                val fresh = withContext(Dispatchers.IO) { NativeDromologiaRepository.state() }
                state = fresh
                val access = runCatching { withContext(Dispatchers.IO) { NativeAuthRepository.workAccess(context) } }.getOrNull()
                isAdmin = access?.optBoolean("is_admin") == true
                driverPhotos = runCatching { withContext(Dispatchers.IO) { NativeWorkRepository.photos(context) } }.getOrDefault(emptyMap())
                status = "Ενημερώθηκε ${fresh.todayDate}."
                error = ""
            } catch (e: Exception) { error = e.message ?: "Δεν ήταν δυνατή η φόρτωση δρομολογίων." }
            finally { loading = false }
        }
    }

    fun loadHistory() {
        if (busy) return
        busy = true
        scope.launch {
            try {
                val rows = withContext(Dispatchers.IO) {
                    buildList {
                        var offset = 0
                        while (true) {
                            val page = NativeDromologiaRepository.history(fromDate, toDate, offset, 500)
                            addAll(page)
                            offset += page.size
                            if (page.size < 500) break
                            if (offset > 25_000) throw IllegalStateException("Πολύ μεγάλο εύρος. Επίλεξε μικρότερο διάστημα.")
                        }
                    }
                }
                history.clear()
                history.addAll(rows)
                error = ""
            } catch (e: Exception) { error = e.message ?: "Δεν ήταν δυνατή η φόρτωση ιστορικού." }
            finally { busy = false }
        }
    }

    fun loadStatsMonth() {
        if (statsLoading) return
        statsLoading = true
        scope.launch {
            try {
                val month = YearMonth.parse(statsMonth)
                val rows = withContext(Dispatchers.IO) {
                    buildList {
                        var offset = 0
                        while (true) {
                            val page = NativeDromologiaRepository.history(month.atDay(1).toString(), month.atEndOfMonth().toString(), offset, 500)
                            addAll(page)
                            offset += page.size
                            if (page.size < 500) break
                            if (offset > 25_000) throw IllegalStateException("Πολύ μεγάλο εύρος στατιστικών.")
                        }
                    }
                }
                statsRows = rows.filter { it.arrivalAt != null }
                error = ""
            } catch (e: Exception) {
                error = e.message ?: "Δεν ήταν δυνατή η φόρτωση μηνιαίων στατιστικών."
            } finally {
                statsLoading = false
            }
        }
    }
    fun loadAudit(reset: Boolean = true) {
        if (!isAdmin || auditBusy) return
        auditBusy = true
        scope.launch {
            try {
                val offset = if (reset) 0 else auditRows.size
                val rows = withContext(Dispatchers.IO) { NativeDromologiaRepository.adminAudit(context, offset) }
                if (reset) auditRows.clear()
                auditRows.addAll(rows)
                auditHasMore = rows.size == 100
                error = ""
            } catch (e: Exception) {
                error = e.message ?: "Δεν φορτώθηκε το ιστορικό αλλαγών."
            } finally { auditBusy = false }
        }
    }

    fun doAction(action: String, fields: JSONObject, success: String) {
        if (busy) return
        busy = true
        scope.launch {
            try {
                withContext(Dispatchers.IO) { if (action == "correct" || action == "remove") NativeDromologiaRepository.adminAction(context, action, fields) else NativeDromologiaRepository.action(action, fields) }
                status = success
                error = ""
                busy = false
                refresh()
                if (tab == "history") {
                    val rows = withContext(Dispatchers.IO) { NativeDromologiaRepository.history(fromDate, toDate) }
                    history.clear()
                    history.addAll(rows)
                }
            } catch (e: Exception) { error = e.message ?: "Η ενέργεια απέτυχε." }
            finally { busy = false }
        }
    }

    fun loadDromologiaPushStatus() {
        scope.launch {
            try {
                val status = withContext(Dispatchers.IO) { NativeVoltesRepository.fcm(context, "status") }
                pushEnabled = status.optBoolean("dromologiaEnabled")
            } catch (_: Exception) { pushEnabled = false }
        }
    }

    fun enableDromologiaPush() {
        if (pushBusy) return
        if (FirebaseApp.getApps(context).isEmpty()) {
            pushMessage = "Λείπει το Firebase Android configuration για το package gr.seemsfunny.applications.native."
            return
        }
        pushBusy = true
        FirebaseMessaging.getInstance().token
            .addOnSuccessListener { token ->
                scope.launch {
                    try {
                        withContext(Dispatchers.IO) {
                            NativeVoltesRepository.fcm(context, "register", token)
                            NativeVoltesRepository.fcm(context, "dromologiaEnabled", enabled = true)
                        }
                        pushEnabled = true
                        pushMessage = "Ενεργοποιήθηκαν οι ειδοποιήσεις αναχώρησης, άφιξης και καθυστερήσεων."
                    } catch (e: Exception) {
                        pushMessage = e.message ?: "Δεν ενεργοποιήθηκαν οι ειδοποιήσεις."
                    } finally { pushBusy = false }
                }
            }
            .addOnFailureListener { e ->
                pushBusy = false
                pushMessage = e.message ?: "Δεν λήφθηκε Firebase device token."
            }
    }

    val pushPermissionLauncher = rememberLauncherForActivityResult(RequestPermission()) { granted ->
        if (granted) enableDromologiaPush() else pushMessage = "Δεν δόθηκε άδεια ειδοποιήσεων Android."
    }

    fun requestDromologiaPush() {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            pushPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else enableDromologiaPush()
    }

    fun testDromologiaPush() {
        if (pushBusy) return
        pushBusy = true
        scope.launch {
            try {
                withContext(Dispatchers.IO) { NativeVoltesRepository.fcm(context, "dromologiaTest") }
                pushMessage = "Στάλθηκε δοκιμαστική ειδοποίηση Δρομολογίων."
            } catch (e: Exception) {
                pushMessage = e.message ?: "Η δοκιμή ειδοποιήσεων απέτυχε."
            } finally { pushBusy = false }
        }
    }

    fun disableDromologiaPush() {
        if (pushBusy) return
        pushBusy = true
        scope.launch {
            try {
                withContext(Dispatchers.IO) { NativeVoltesRepository.fcm(context, "dromologiaEnabled", enabled = false) }
                pushEnabled = false
                pushMessage = "Οι ειδοποιήσεις Δρομολογίων απενεργοποιήθηκαν."
            } catch (e: Exception) {
                pushMessage = e.message ?: "Δεν απενεργοποιήθηκαν οι ειδοποιήσεις."
            } finally { pushBusy = false }
        }
    }

    fun openCorrection(run: DromologiaRun) {
        correctRun = run
        editDriver = run.driverId
        editDeparture = dromologiaLocalDateTime(run.departureAt)
        editArrival = run.arrivalAt?.let { dromologiaLocalDateTime(it) }.orEmpty()
        editReason = ""
    }

    LaunchedEffect(Unit) { refresh(); loadDromologiaPushStatus(); loadRouteBaselines() }
    LaunchedEffect(tab, isAdmin) {
        if (tab == "history") loadHistory()
        if (tab == "audit" && isAdmin) loadAudit()
    }
    LaunchedEffect(tab, statsMonth) {
        if (tab == "stats") loadStatsMonth()
    }

    val snapshot = state
    val allDrivers = snapshot?.drivers.orEmpty()
    val drivers = allDrivers.filter { it.active }
    val driverNames = allDrivers.associate { it.id to it.name }

    Column(Modifier.fillMaxSize().background(Color(0xFF0B1220))) {
    Column(
        modifier = Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            gr.seemsfunny.activitybridge.ApplicationsBackButton(onClick = onBack)
            Text("Δρομολόγια", color = Color(0xFFF2F8FF), fontSize = 21.sp, fontWeight = FontWeight.Bold)
            Row {
                TextButton(onClick = { refresh() }, enabled = !loading) { Text("↻") }
                TextButton(onClick = { showSettings = true }) { Text("⚙") }
                TextButton(onClick = onLogout) { Text("Έξοδος") }
            }
        }

        if (error.isNotBlank()) Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF4A2935))) {
            Text(error, modifier = Modifier.padding(10.dp), color = Color(0xFFFFD6DE), fontSize = 11.sp)
        }
        if (status.isNotBlank()) Text(status, color = Color(0xFFD7E6FB), fontSize = 10.sp)
        if (loading) Text("Φόρτωση…", color = Color(0xFF80B8FF), fontSize = 11.sp)

        when (tab) {
            "today" -> {
                if (snapshot == null) {
                    Text("Δεν υπάρχουν δεδομένα.", color = Color(0xFFD7E6FB))
                } else {
                    val day = snapshot.todayDate
                    val workday = runCatching { LocalDate.parse(day).dayOfWeek.value in 1..5 }.getOrDefault(false)
                    val completedCount = snapshot.today.count { it.arrivalAt != null }
                    val openCount = snapshot.today.count { it.arrivalAt == null }
                    val busyDriverIds = snapshot.today.filter { it.arrivalAt == null }.map { it.driverId }.toSet()
                    Text("$day · $openCount στον δρόμο · $completedCount ολοκληρώθηκαν", color = Color(0xFFFFFFFF), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    if (!workday) Text("Σαββατοκύριακο — δεν υπάρχουν προγραμματισμένες αναχωρήσεις.", color = Color(0xFFD7E6FB), fontSize = 11.sp)
                    val visibleRoutes = snapshot.routes.filter { route ->
                        val hasRun = snapshot.today.any { it.routeCode == route.code }
                        hasRun || when (route.code) {
                            "BG" -> day < "2026-11-30"
                            "B", "G" -> day >= "2026-11-30"
                            else -> true
                        }
                    }.sortedBy { it.sortOrder }
                    visibleRoutes.forEach { route ->
                        val run = snapshot.today.firstOrNull { it.routeCode == route.code }
                        if (route.code == "COMBO2" && run == null && !workday) {
                            // Optional second Combo is only offered on working days.
                        } else if (route.code == "COMBO2" && run == null && combo2ExpandedDay != day) {
                            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF17365F))) {
                                Column(Modifier.fillMaxWidth().padding(11.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(route.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                        Text("Προαιρετικό", color = Color(0xFFD7E6FB), fontSize = 10.sp)
                                    }
                                    Button(onClick = { combo2ExpandedDay = day }, modifier = Modifier.fillMaxWidth()) { Text("+ Προσθήκη 2ου Combo") }
                                }
                            }
                        } else {
                            RouteRunCard(
                                route = route,
                                run = run,
                                drivers = drivers,
                                driverNames = driverNames,
                                driverPhotos = driverPhotos,
                                busyDriverIds = busyDriverIds,
                                canStart = workday,
                                showOptionalCollapse = route.code == "COMBO2" && run == null,
                                busy = busy,
                                isAdmin = isAdmin,
                                onStart = { driver ->
                                    doAction("start", JSONObject().put("p_route", route.code).put("p_driver", driver), "Η διαδρομή ${route.code} ξεκίνησε.")
                                },
                                onCollapseOptional = { combo2ExpandedDay = "" },
                                onArrive = { selected ->
                                    doAction("arrive", JSONObject().put("p_run", selected.id), "Καταχωρίστηκε άφιξη.")
                                },
                                onEdit = { openCorrection(it) },
                                onRemove = { removeRun = it; removeReason = "" }
                            )
                        }
                    }
                }
            }
            "history" -> {
                Text("Ιστορικό δρομολογίων", color = Color(0xFFFFFFFF), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(onClick = {
                        val d = runCatching { LocalDate.parse(fromDate) }.getOrDefault(LocalDate.now().minusDays(30))
                        DatePickerDialog(context, { _, y, m, day -> fromDate = LocalDate.of(y, m + 1, day).toString() }, d.year, d.monthValue - 1, d.dayOfMonth).show()
                    }) { Text("Από ${fromDate}") }
                    TextButton(onClick = {
                        val d = runCatching { LocalDate.parse(toDate) }.getOrDefault(LocalDate.now())
                        DatePickerDialog(context, { _, y, m, day -> toDate = LocalDate.of(y, m + 1, day).toString() }, d.year, d.monthValue - 1, d.dayOfMonth).show()
                    }) { Text("Έως ${toDate}") }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.weight(1f)) {
                        TextButton(onClick = { historyRouteMenuOpen = true }, modifier = Modifier.fillMaxWidth()) { Text("Δρομολόγιο: " + (snapshot?.routes?.firstOrNull { it.code == historyRouteFilter }?.name ?: "Όλα"), maxLines = 1) }
                        DropdownMenu(expanded = historyRouteMenuOpen, onDismissRequest = { historyRouteMenuOpen = false }) {
                            DropdownMenuItem(text = { Text("Όλα") }, onClick = { historyRouteFilter = ""; historyRouteMenuOpen = false })
                            snapshot?.routes?.sortedBy { it.sortOrder }?.forEach { route ->
                                DropdownMenuItem(text = { Text(route.name) }, onClick = { historyRouteFilter = route.code; historyRouteMenuOpen = false })
                            }
                        }
                    }
                    Box(Modifier.weight(1f)) {
                        TextButton(onClick = { historyDriverMenuOpen = true }, modifier = Modifier.fillMaxWidth()) { Text("Οδηγός: " + (driverNames[historyDriverFilter] ?: "Όλοι"), maxLines = 1) }
                        DropdownMenu(expanded = historyDriverMenuOpen, onDismissRequest = { historyDriverMenuOpen = false }) {
                            DropdownMenuItem(text = { Text("Όλοι") }, onClick = { historyDriverFilter = ""; historyDriverMenuOpen = false })
                            allDrivers.sortedBy { it.name }.forEach { driver ->
                                DropdownMenuItem(text = { Text(driver.name) }, onClick = { historyDriverFilter = driver.id; historyDriverMenuOpen = false })
                            }
                        }
                    }
                }
                Button(onClick = { loadHistory() }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text("Αναζήτηση") }
                val filteredHistory = history.filter { (historyRouteFilter.isBlank() || it.routeCode == historyRouteFilter) && (historyDriverFilter.isBlank() || it.driverId == historyDriverFilter) }
                Text(filteredHistory.size.toString() + " εγγραφές", color = Color(0xFFD7E6FB), fontSize = 10.sp)
                filteredHistory.forEach { run ->
                    val routeName = snapshot?.routes?.firstOrNull { it.code == run.routeCode }?.name ?: run.routeCode
                    val durationSeconds = run.arrivalAt?.let { end -> runCatching { Duration.between(Instant.parse(run.departureAt), Instant.parse(end)).seconds.toDouble() }.getOrNull() }
                    val routeBest = routeBestSeconds[run.routeCode]
                    val comparison = when {
                        durationSeconds == null || durationSeconds <= 0 -> "Αναμένεται η άφιξη"
                        !routeBaselinesLoaded -> "Φόρτωση σύγκρισης με ρεκόρ…"
                        routeBest == null -> if (routeBaselinesError) "Η σύγκριση με τα ρεκόρ δεν είναι διαθέσιμη." else "Χωρίς ρεκόρ δρομολογίου"
                        durationSeconds <= routeBest -> "Καλύτερος χρόνος διαδρομής"
                        durationSeconds - routeBest < 60 -> "Λιγότερο από 1λ πάνω από το ρεκόρ (" + formatDuration(routeBest) + ")"
                        else -> "+" + kotlin.math.round((durationSeconds - routeBest) / 60.0).toInt() + "λ από το ρεκόρ (" + formatDuration(routeBest) + ")"
                    }
                    Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF17365F))) {
                        Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(routeName + " · " + (driverNames[run.driverId] ?: run.driverId), color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                            Text(run.serviceDate + " · " + formatDromologiaTime(run.departureAt) + " → " + (run.arrivalAt?.let { formatDromologiaTime(it) } ?: "Σε εξέλιξη") + " · " + (durationSeconds?.let { formatDuration(it) } ?: "—"), color = Color(0xFFD7E6FB), fontSize = 10.sp)
                            Text(comparison, color = if (comparison == "Καλύτερος χρόνος διαδρομής") Color(0xFF70E1A3) else Color(0xFFB5DFFF), fontSize = 10.sp)
                            if (isAdmin) TextButton(onClick = { openCorrection(run) }) { Text("Διόρθωση") }
                        }
                    }
                }
                val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
                    if (uri != null) {
                        val csv = "\uFEFF" + buildString {
                            appendLine("Ημερομηνία;Δρομολόγιο;Οδηγός;Αναχώρηση;Άφιξη;Διάρκεια")
                            filteredHistory.forEach { row ->
                            val duration = row.arrivalAt?.let { end -> runCatching { Duration.between(Instant.parse(row.departureAt), Instant.parse(end)).seconds.toDouble() }.getOrNull() }?.let { formatDuration(it) }.orEmpty()
                            appendLine(listOf(row.serviceDate, row.routeCode, driverNames[row.driverId] ?: row.driverId, row.departureAt, row.arrivalAt.orEmpty(), duration)
                                .joinToString(";") { "\"" + it.replace("\"", "\"\"") + "\"" })
                            }
                        }
                        scope.launch { withContext(Dispatchers.IO) { context.contentResolver.openOutputStream(uri)?.use { it.write(csv.toByteArray()) } } }
                    }
                }
                TextButton(onClick = { exportLauncher.launch("dromologia-history.csv") }, enabled = filteredHistory.isNotEmpty()) { Text("Εξαγωγή CSV") }
            }
            "stats" -> {
                val month = runCatching { YearMonth.parse(statsMonth) }.getOrDefault(YearMonth.now())
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { statsMonth = month.minusMonths(1).toString(); expandedStatRoute = ""; expandedStatDriver = "" }, enabled = !statsLoading) { Text("‹") }
                    Text(month.atDay(1).format(DateTimeFormatter.ofPattern("LLLL yyyy", Locale("el"))), color = Color.White, fontWeight = FontWeight.Bold)
                    TextButton(onClick = { statsMonth = month.plusMonths(1).toString(); expandedStatRoute = ""; expandedStatDriver = "" }, enabled = !statsLoading) { Text("›") }
                }
                if (statsLoading) Text("Φόρτωση στατιστικών…", color = Color(0xFF80B8FF), fontSize = 11.sp)
                if (!statsLoading && statsRows.isEmpty()) Text("Χωρίς ολοκληρωμένες διαδρομές αυτόν τον μήνα.", color = Color(0xFFD7E6FB), fontSize = 11.sp)
                if (routeBaselinesError) Text("Η σύγκριση με τα ρεκόρ δεν είναι διαθέσιμη αυτή τη στιγμή.", color = Color(0xFFFFD7A6), fontSize = 10.sp)
                snapshot?.routes?.sortedBy { it.sortOrder }?.forEach { route ->
                    val routeRuns = statsRows.filter { it.routeCode == route.code }.sortedByDescending { it.departureAt }
                    val routeSeconds = routeRuns.mapNotNull { run -> run.arrivalAt?.let { end -> runCatching { Duration.between(Instant.parse(run.departureAt), Instant.parse(end)).seconds.toInt().coerceAtLeast(0) }.getOrNull() } }
                    val best = routeBestSeconds[route.code]
                    val average = routeSeconds.takeIf { it.isNotEmpty() }?.average()
                    Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF17365F))) {
                        Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            TextButton(onClick = { expandedStatRoute = if (expandedStatRoute == route.code) "" else route.code; expandedStatDriver = "" }) {
                                Column(Modifier.fillMaxWidth()) {
                                    Text(route.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    Text(routeRuns.size.toString() + " διαδρομές · Μ.Ο. " + (average?.let { formatDuration(it) } ?: "—") + " · Ρεκόρ " + (best?.let { formatDuration(it) } ?: "—"), color = Color(0xFFD7E6FB), fontSize = 10.sp)
                                }
                            }
                            if (expandedStatRoute == route.code) {
                                routeRuns.groupBy { it.driverId }.toList().sortedBy { driverNames[it.first] ?: it.first }.forEach { (driverId, driverRuns) ->
                                    val driverSeconds = driverRuns.mapNotNull { run -> run.arrivalAt?.let { end -> runCatching { Duration.between(Instant.parse(run.departureAt), Instant.parse(end)).seconds.toInt().coerceAtLeast(0) }.getOrNull() } }
                                    val driverAverage = driverSeconds.takeIf { it.isNotEmpty() }?.average()
                                    val key = route.code + "|" + driverId
                                    TextButton(onClick = { expandedStatDriver = if (expandedStatDriver == key) "" else key }) {
                                        Column(Modifier.fillMaxWidth()) {
                                            Text(driverNames[driverId] ?: driverId, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 11.sp)
                                            Text(driverRuns.size.toString() + " διαδρομές · Μ.Ο. " + (driverAverage?.let { formatDuration(it) } ?: "—"), color = Color(0xFFD7E6FB), fontSize = 10.sp)
                                        }
                                    }
                                    if (expandedStatDriver == key) {
                                        driverRuns.forEach { run ->
                                            val seconds = run.arrivalAt?.let { end -> runCatching { Duration.between(Instant.parse(run.departureAt), Instant.parse(end)).seconds.toInt().coerceAtLeast(0) }.getOrNull() }
                                            val difference = if (seconds != null && best != null) seconds - best.toInt() else null
                                            val delta = when { difference == null -> "—"; difference <= 0 -> "Καλύτερος χρόνος"; difference < 60 -> "+<1λ από ρεκόρ"; else -> "+" + kotlin.math.round(difference / 60.0).toInt() + "λ από ρεκόρ" }
                                            Text(run.serviceDate + " · " + formatDromologiaTime(run.departureAt) + "–" + (run.arrivalAt?.let { formatDromologiaTime(it) } ?: "—") + " · " + (seconds?.let { formatDuration(it.toDouble()) } ?: "—") + " · " + delta, color = Color(0xFFD7E6FB), fontSize = 10.sp, modifier = Modifier.padding(start = 8.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            "audit" -> {
                Text("Ιστορικό αλλαγών διαχειριστή", color = Color(0xFFFFFFFF), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text("Καταγράφονται διορθώσεις και αφαιρέσεις με αιτιολογία.", color = Color(0xFFD7E6FB), fontSize = 10.sp)
                if (auditBusy && auditRows.isEmpty()) Text("Φόρτωση…", color = Color(0xFF80B8FF), fontSize = 11.sp)
                auditRows.forEach { item ->
                    Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF17365F))) {
                        Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(item.action.uppercase() + " · " + item.runId.take(8), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                            Text(formatAuditTime(item.createdAt) + " · " + item.reason, color = Color(0xFFB5DFFF), fontSize = 10.sp)
                            if (item.oldValue.isNotBlank()) Text("Πριν: " + item.oldValue.take(240), color = Color(0xFFD7E6FB), fontSize = 9.sp)
                            if (item.newValue.isNotBlank()) Text("Μετά: " + item.newValue.take(240), color = Color(0xFFD7E6FB), fontSize = 9.sp)
                        }
                    }
                }
                if (auditRows.isEmpty() && !auditBusy) Text("Δεν υπάρχουν καταγεγραμμένες αλλαγές.", color = Color(0xFFD7E6FB), fontSize = 10.sp)
                if (auditHasMore) Button(onClick = { loadAudit(reset = false) }, enabled = !auditBusy, modifier = Modifier.fillMaxWidth()) { Text(if (auditBusy) "Φόρτωση…" else "Παλαιότερες αλλαγές") }
                TextButton(onClick = { loadAudit() }, enabled = !auditBusy) { Text("Ανανέωση") }
            }
        }
    }
    Row(
        Modifier.fillMaxWidth()
            .background(Color(0xF8122B50))
            .border(1.dp, Color(0xFF4B7DBF))
            .padding(horizontal = 9.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        listOf("today" to ("⌂" to "Σήμερα"), "history" to ("◷" to "Ιστορικό"), "stats" to ("▥" to "Στατιστικά")).forEach { (key, item) ->
            Column(
                Modifier.weight(1f).heightIn(min = 55.dp)
                    .background(if (tab == key) Color(0xFF285B9A) else Color.Transparent, RoundedCornerShape(12.dp))
                    .clickable { tab = key }
                    .padding(vertical = 5.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(item.first, color = if (tab == key) Color.White else Color(0xFFD0DFF7), fontSize = 23.sp, lineHeight = 24.sp)
                Text(item.second, color = if (tab == key) Color.White else Color(0xFFD0DFF7), fontSize = 11.sp, maxLines = 1)
            }
        }
    }
    }

    if (showSettings) {
        AlertDialog(
            onDismissRequest = { showSettings = false },
            title = { Text("Ρυθμίσεις") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    NativeModulePushCard(
                        title = "🔔 Ειδοποιήσεις δρομολογίων",
                        enabled = pushEnabled,
                        busy = pushBusy,
                        message = pushMessage,
                        prerequisite = "Απαιτείται Firebase Android configuration και ενεργή εγκεκριμένη σύνδεση εργασίας.",
                        onEnable = { requestDromologiaPush() },
                        onTest = { testDromologiaPush() },
                        onDisable = { disableDromologiaPush() }
                    )
                    if (isAdmin) {
                        TextButton(onClick = { tab = "audit"; showSettings = false }) { Text("Ιστορικό ελέγχου Admin") }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showSettings = false }) { Text("Κλείσιμο") } }
        )
    }

    correctRun?.let { run ->
        AlertDialog(
            onDismissRequest = { correctRun = null },
            title = { Text("Διόρθωση διαδρομής ${run.routeCode}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    OutlinedTextField(value = editDeparture, onValueChange = { editDeparture = it }, label = { Text("Αναχώρηση YYYY-MM-DDTHH:mm") }, singleLine = true)
                    OutlinedTextField(value = editArrival, onValueChange = { editArrival = it }, label = { Text("Άφιξη YYYY-MM-DDTHH:mm") }, singleLine = true)
                    OutlinedTextField(value = editReason, onValueChange = { editReason = it.take(500) }, label = { Text("Αιτιολογία αλλαγής") })
                    Text("Οδηγός: ${driverNames[editDriver] ?: editDriver}", color = Color(0xFFD7E6FB), fontSize = 10.sp)
                    TextButton(onClick = { editDriver = drivers.firstOrNull { it.id != editDriver }?.id ?: editDriver }) { Text("Επόμενος οδηγός") }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    try {
                        val departure = LocalDateTime.parse(editDeparture).atZone(ZoneId.of("Europe/Athens")).toInstant().toString()
                        val arrival = editArrival.trim().takeIf { it.isNotBlank() }?.let { LocalDateTime.parse(it).atZone(ZoneId.of("Europe/Athens")).toInstant().toString() } ?: JSONObject.NULL
                        if (editReason.trim().length < 4) error = "Συμπλήρωσε αιτιολογία (τουλάχιστον 4 χαρακτήρες)."
                        else {
                            correctRun = null
                            doAction("correct", JSONObject().put("p_run", run.id).put("p_driver", editDriver)
                                .put("p_departure", departure).put("p_arrival", arrival).put("p_reason", editReason.trim()), "Η διαδρομή διορθώθηκε.")
                        }
                    } catch (_: Exception) { error = "Έλεγξε τις ημερομηνίες και ώρες." }
                }) { Text("Αποθήκευση") }
            },
            dismissButton = { TextButton(onClick = { correctRun = null }) { Text("Άκυρο") } }
        )
    }

    removeRun?.let { run ->
        AlertDialog(
            onDismissRequest = { removeRun = null },
            title = { Text("Αφαίρεση δρομολογίου;") },
            text = { OutlinedTextField(value = removeReason, onValueChange = { removeReason = it.take(500) }, label = { Text("Αιτιολογία (υποχρεωτική)") }) },
            confirmButton = {
                TextButton(onClick = {
                    if (removeReason.trim().length < 4) error = "Συμπλήρωσε αιτιολογία (τουλάχιστον 4 χαρακτήρες)."
                    else {
                        removeRun = null
                        doAction("remove", JSONObject().put("p_run", run.id).put("p_reason", removeReason.trim()), "Το δρομολόγιο αφαιρέθηκε.")
                    }
                }) { Text("Αφαίρεση") }
            },
            dismissButton = { TextButton(onClick = { removeRun = null }) { Text("Άκυρο") } }
        )
    }
}

@Composable
private fun RouteRunCard(
    route: DromologiaRoute,
    run: DromologiaRun?,
    drivers: List<DromologiaDriver>,
    driverNames: Map<String, String>,
    driverPhotos: Map<String, String>,
    busyDriverIds: Set<String>,
    canStart: Boolean,
    showOptionalCollapse: Boolean,
    busy: Boolean,
    isAdmin: Boolean,
    onStart: (String) -> Unit,
    onCollapseOptional: () -> Unit,
    onArrive: (DromologiaRun) -> Unit,
    onEdit: (DromologiaRun) -> Unit,
    onRemove: (DromologiaRun) -> Unit
) {
    Card(colors = CardDefaults.cardColors(containerColor = if (run?.arrivalAt != null) Color(0xFF163A42) else Color(0xFF17365F))) {
        Column(Modifier.fillMaxWidth().padding(11.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(route.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text(
                    when { run == null && route.code == "COMBO2" -> "Προαιρετικό"; run == null -> "Αναμονή"; run.arrivalAt == null -> "Στον δρόμο"; else -> "Ολοκληρώθηκε" },
                    color = if (run?.arrivalAt != null) Color(0xFF70E1A3) else Color(0xFFD7E6FB), fontSize = 10.sp
                )
            }
            if (run == null) {
                if (showOptionalCollapse) TextButton(onClick = onCollapseOptional) { Text("Δεν θα γίνει") }
                Text("Αναχώρηση · επίλεξε οδηγό", color = Color(0xFFD7E6FB), fontSize = 11.sp)
                drivers.chunked(3).forEach { rowDrivers ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        rowDrivers.forEach { driver ->
                            Card(
                                modifier = Modifier.weight(1f).clickable(enabled = !busy && canStart && driver.id !in busyDriverIds) { onStart(driver.id) },
                                colors = CardDefaults.cardColors(containerColor = Color(0xFF245B90)),
                                shape = RoundedCornerShape(11.dp)
                            ) {
                                Column(
                                    Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 7.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    val photo = driverPhotos[driver.id]
                                    val avatar = remember(photo) {
                                        photo?.substringAfter(",", "")?.takeIf { it.isNotBlank() }?.let { encoded ->
                                            runCatching {
                                                val bytes = Base64.decode(encoded, Base64.DEFAULT)
                                                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                                            }.getOrNull()
                                        }
                                    }
                                    if (avatar != null) {
                                        Image(
                                            bitmap = avatar,
                                            contentDescription = null,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.size(32.dp).clip(CircleShape)
                                        )
                                    } else {
                                        val initials = driver.name.trim().split(Regex("\\s+")).take(2).mapNotNull { it.firstOrNull()?.uppercaseChar() }.joinToString("")
                                        Box(
                                            Modifier.size(32.dp).background(Color(0xFF356292), CircleShape),
                                            contentAlignment = Alignment.Center
                                        ) { Text(initials, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.sp) }
                                    }
                                    Text(driver.name, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 10.sp, maxLines = 1)
                                    if (driver.id in busyDriverIds) Text("Στον δρόμο", color = Color(0xFFFFD7A6), fontSize = 9.sp)
                                }
                            }
                        }
                        repeat(3 - rowDrivers.size) { Box(Modifier.weight(1f)) }
                    }
                }
                if (drivers.isEmpty()) Text("Δεν υπάρχουν ενεργοί οδηγοί. Ενημέρωσε το κοινό μητρώο Προσωπικού.", color = Color(0xFFD7E6FB), fontSize = 10.sp)
            } else {
                Text("Οδηγός: ${driverNames[run.driverId] ?: run.driverId}", color = Color(0xFFB5DFFF), fontSize = 11.sp)
                Text("Αναχώρηση: ${formatDromologiaTime(run.departureAt)}", color = Color(0xFFD7E6FB), fontSize = 10.sp)
                if (run.arrivalAt == null) {
                    Button(onClick = { onArrive(run) }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text("Καταχώριση άφιξης") }
                    if (run.estimatedReturnAt != null) Text("Εκτιμώμενη επιστροφή: ${formatDromologiaTime(run.estimatedReturnAt)} · ${run.estimationSamples} δείγματα", color = Color(0xFF80B8FF), fontSize = 10.sp)
                } else {
                    Text("Άφιξη: ${formatDromologiaTime(run.arrivalAt)}", color = Color(0xFF70E1A3), fontSize = 10.sp)
                    val elapsed = runCatching { Duration.between(Instant.parse(run.departureAt), Instant.parse(run.arrivalAt)).seconds.toDouble().coerceAtLeast(0.0) }.getOrNull()
                    Text("Διάρκεια: " + (elapsed?.let { formatDuration(it) } ?: "—"), color = Color(0xFFD7E6FB), fontSize = 10.sp)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    if (isAdmin) TextButton(onClick = { onEdit(run) }) { Text("Διόρθωση") }
                    if (isAdmin) TextButton(onClick = { onRemove(run) }) { Text("Αφαίρεση", color = Color(0xFFFFA8B5)) }
                }
            }
        }
    }
}

private fun dromologiaLocalDateTime(iso: String): String = runCatching {
    Instant.parse(iso).atZone(ZoneId.of("Europe/Athens")).format(DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm"))
}.getOrDefault("")

private fun formatAuditTime(iso: String): String = runCatching {
    Instant.parse(iso).atZone(ZoneId.of("Europe/Athens")).format(DateTimeFormatter.ofPattern("dd/MM HH:mm"))
}.getOrDefault(iso)

private fun formatDromologiaTime(iso: String): String = runCatching {
    Instant.parse(iso).atZone(ZoneId.of("Europe/Athens")).format(DateTimeFormatter.ofPattern("HH:mm"))
}.getOrDefault(iso)

private fun formatDuration(seconds: Double): String {
    val total = seconds.toInt().coerceAtLeast(0)
    return "${total / 3600}ω ${(total % 3600) / 60}λ"
}
