package com.seemsfunny.applications.feature.voltes

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import org.json.JSONArray
import org.json.JSONObject
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val adminBg = Color(0xFF0B0F0D)
private val adminPanel = Color(0xFF19251D)
private val adminGreen = Color(0xFF4CAF50)
private val adminText = Color(0xFFF1F3F2)
private val adminMuted = Color(0xFFB3BBB6)

@Composable
fun VoltesAdminSection(state: VoltesState, onRefresh: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var section by remember { mutableStateOf("rides") }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var dialog by remember { mutableStateOf("") }
    var selectedRide by remember { mutableStateOf<VoltesRide?>(null) }
    var selectedRoute by remember { mutableStateOf<VoltesRouteTemplate?>(null) }
    var selectedRider by remember { mutableStateOf<VoltesAdminRider?>(null) }
    var title by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(java.time.LocalDate.now().toString()) }
    var time by remember { mutableStateOf("09:00") }
    var timePeriod by remember { mutableStateOf("morning") }
    var place by remember { mutableStateOf("") }
    var estimate by remember { mutableStateOf("") }
    var routeType by remember { mutableStateOf("flat") }
    var routeId by remember { mutableStateOf("") }
    var plannedRouteChoice by remember { mutableStateOf("keep") }
    var routeName by remember { mutableStateOf("") }
    var routePoints by remember { mutableStateOf("") }
    var riderName by remember { mutableStateOf("") }
    var memberFlag by remember { mutableStateOf(true) }
    var finishKm by remember { mutableStateOf("") }
    var finishSpeed by remember { mutableStateOf("") }
    var finishMinutes by remember { mutableStateOf("") }
    var finishElevation by remember { mutableStateOf("0") }
    var finishAttendees by remember { mutableStateOf("") }
    var finishSlowed by remember { mutableStateOf("") }
    var finishStrava by remember { mutableStateOf("") }
    var finishNotes by remember { mutableStateOf("") }
    var backupText by remember { mutableStateOf("") }
    var trashItems by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var historyTitle by remember { mutableStateOf("") }
    var historyDate by remember { mutableStateOf(java.time.LocalDate.now().toString()) }
    var historyTime by remember { mutableStateOf("09:00") }
    var historyKm by remember { mutableStateOf("") }
    var historySpeed by remember { mutableStateOf("") }
    var historyMinutes by remember { mutableStateOf("") }
    var historyElevation by remember { mutableStateOf("0") }
    var historyAttendees by remember { mutableStateOf("") }
    var historySlowed by remember { mutableStateOf("") }
    var historyStrava by remember { mutableStateOf("") }
    var historyRouteId by remember { mutableStateOf("") }
    var ocrTarget by remember { mutableStateOf("finish") }
    var ocrStatus by remember { mutableStateOf("") }
    var ocrBusy by remember { mutableStateOf(false) }
    var editCompletedTitle by remember { mutableStateOf("") }
    var editCompletedAttendees by remember { mutableStateOf("") }
    var editCompletedPoints by remember { mutableStateOf("") }
    var editCompletedType by remember { mutableStateOf("flat") }

    val stravaImageLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                ocrBusy = true
                ocrStatus = "Ανάγνωση screenshot Strava…"
                try {
                    val metrics = withContext(Dispatchers.IO) { readVoltesStravaMetrics(context, uri) }
                    val found = mutableListOf<String>()
                    if (ocrTarget == "finish") {
                        metrics.distanceKm?.let { finishKm = "%.2f".format(java.util.Locale.US, it); found += "Απόσταση" }
                        metrics.averageSpeed?.let { finishSpeed = "%.1f".format(java.util.Locale.US, it); found += "Μέση ταχύτητα" }
                        metrics.movingMinutes?.let { finishMinutes = it.toString(); found += "Χρόνος κίνησης" }
                        metrics.elevationGain?.let { finishElevation = it.toString(); found += "Υψομετρικά" }
                    } else {
                        metrics.distanceKm?.let { historyKm = "%.2f".format(java.util.Locale.US, it); found += "Απόσταση" }
                        metrics.averageSpeed?.let { historySpeed = "%.1f".format(java.util.Locale.US, it); found += "Μέση ταχύτητα" }
                        metrics.movingMinutes?.let { historyMinutes = it.toString(); found += "Χρόνος κίνησης" }
                        metrics.elevationGain?.let { historyElevation = it.toString(); found += "Υψομετρικά" }
                    }
                    ocrStatus = if (found.isEmpty()) "Δεν αναγνωρίστηκαν με ασφάλεια οι μετρήσεις. Συμπλήρωσέ τες χειροκίνητα."
                        else "Αναγνωρίστηκαν: " + found.joinToString(", ") + ". Έλεγξε όλες τις τιμές πριν αποθηκεύσεις."
                } catch (e: Exception) {
                    ocrStatus = e.message ?: "Η ανάγνωση απέτυχε. Συμπλήρωσε τις τιμές χειροκίνητα."
                } finally { ocrBusy = false }
            }
        }
    }

    val saveBackupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { it.write(backupText.toByteArray(Charsets.UTF_8)) }
                            ?: throw IllegalStateException("Δεν ήταν δυνατή η εγγραφή του αρχείου.")
                    }
                    message = "Το backup αποθηκεύτηκε ως αρχείο JSON."
                } catch (e: Exception) { message = e.message ?: "Αποτυχία αποθήκευσης backup." }
            }
        }
    }
    val openBackupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    backupText = withContext(Dispatchers.IO) {
                        context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { descriptor ->
                            if (descriptor.length > 5_000_000L) throw IllegalStateException("Το backup υπερβαίνει το όριο των 5 MB.")
                        }
                        context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                            ?: throw IllegalStateException("Δεν ήταν δυνατή η ανάγνωση του αρχείου.")
                    }
                    dialog = "restoreBackup"
                    message = "Το αρχείο backup φορτώθηκε. Έλεγξε το πριν από την επαναφορά."
                } catch (e: Exception) { message = e.message ?: "Αποτυχία ανάγνωσης backup." }
            }
        }
    }

    fun run(action: String, fields: JSONObject = JSONObject(), success: String, after: Boolean = true) {
        if (busy) return
        scope.launch {
            busy = true
            message = ""
            try {
                withContext(Dispatchers.IO) { VoltesRepository.adminAction(context, action, fields) }
                message = success
                if (after) onRefresh()
            } catch (e: Exception) {
                message = e.message ?: "Η ενέργεια απέτυχε."
            } finally { busy = false }
        }
    }

    fun parseNames(value: String) = JSONArray().also { a ->
        value.split(",", "\n").map { it.trim() }.filter { it.length >= 2 }.distinct().forEach(a::put)
    }

    fun startFinish(ride: VoltesRide) {
        selectedRide = ride
        finishKm = if (ride.estimateKm > 0) ride.estimateKm.toString() else ""
        finishSpeed = "20"
        finishMinutes = ""
        finishElevation = "0"
        finishAttendees = ride.signups.distinct().joinToString(", ")
        finishSlowed = ""
        finishStrava = ""
        finishNotes = ""
        dialog = "finish"
    }

    fun openPlanned(ride: VoltesRide) {
        selectedRide = ride
        title = ride.title
        date = ride.date
        time = ride.time
        timePeriod = ride.timePeriod
        place = ride.place
        estimate = if (ride.estimateKm > 0) ride.estimateKm.toString() else ""
        routeType = ride.routeType
        plannedRouteChoice = "keep"
        dialog = "editPlanned"
    }
    fun openCompleted(ride: VoltesRide) {
        selectedRide = ride
        editCompletedTitle = ride.title
        editCompletedAttendees = ride.attendees.joinToString(", ")
        editCompletedPoints = ride.routePoints.joinToString("\n")
        editCompletedType = ride.routeType
        dialog = "editCompleted"
    }

    fun openRoute(route: VoltesRouteTemplate?) {
        selectedRoute = route
        routeName = route?.name.orEmpty()
        routePoints = route?.points?.joinToString("\n").orEmpty()
        routeType = route?.routeType ?: "flat"
        estimate = route?.estimateKm?.toString().orEmpty()
        dialog = "route"
    }

    fun createRide() {
        val fields = JSONObject()
            .put("date", date).put("time", time).put("timePeriod", timePeriod)
            .put("place", place.trim()).put("title", title.trim())
            .put("estimate", estimate.toDoubleOrNull())
            .put("routeType", routeType)
            .put("routeTemplateId", if (routeId.isBlank()) JSONObject.NULL else routeId)
        run("create", fields, "Η βόλτα δημιουργήθηκε.")
        dialog = ""
    }

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Πλήρης διαχείριση Ποδηλασίας", color = adminText, fontSize = 19.sp, fontWeight = FontWeight.Bold)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("rides" to "Βόλτες", "routes" to "Διαδρομές", "members" to "Μέλη", "stats" to "Στατιστικά", "data" to "Backup / Κάδος").forEach { (key, label) ->
                FilterChip(selected = section == key, onClick = { section = key }, label = { Text(label, fontSize = 11.sp) }, enabled = !busy)
            }
        }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth(), color = adminGreen)
        if (message.isNotBlank()) Text(message, color = adminMuted, fontSize = 12.sp)
        when (section) {
            "rides" -> {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
                    item {
                        AdminCard {
                            Text("Νέα βόλτα", color = adminText, fontWeight = FontWeight.Bold)
                            AdminField("Τίτλος", title) { title = it }
                            AdminField("Ημερομηνία (YYYY-MM-DD)", date) { date = it }
                            AdminField("Ώρα (HH:MM)", time) { time = it }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("morning" to "Πρωί", "noon" to "Μεσημέρι", "afternoon" to "Απόγευμα").forEach { (v, label) ->
                                    FilterChip(selected = timePeriod == v, onClick = { timePeriod = v }, label = { Text(label) })
                                }
                            }
                            AdminField("Σημείο συνάντησης", place) { place = it }
                            AdminField("Εκτιμώμενα χιλιόμετρα", estimate) { estimate = it }
                            AdminTypePicker(routeType) { routeType = it }
                            Text("Προαιρετικά: επίλεξε αποθηκευμένη διαδρομή", color = adminMuted, fontSize = 11.sp)
                            state.routeTemplates.forEach { route ->
                                FilterChip(selected = routeId == route.id, onClick = { routeId = if (routeId == route.id) "" else route.id }, label = { Text(route.name) })
                            }
                            Button(enabled = !busy && date.matches(Regex("\\d{4}-\\d{2}-\\d{2}")) && place.isNotBlank() && (time.matches(Regex("([01]\\d|2[0-3]):[0-5]\\d")) || timePeriod.isNotBlank()), onClick = { createRide() }, colors = ButtonDefaults.buttonColors(containerColor = adminGreen, contentColor = Color.Black)) { Text("Δημιουργία βόλτας") }
                        }
                    }
                    item { Text("Προγραμματισμένες βόλτες", color = adminText, fontWeight = FontWeight.Bold) }
                    items(state.rides.filter { !it.done }, key = { "upcoming-${it.id}" }) { ride ->
                        AdminCard {
                            Text(ride.title, color = adminText, fontWeight = FontWeight.Bold)
                            Text("${ride.date} · ${ride.time.ifBlank { ride.timePeriod }} · ${ride.place}", color = adminMuted, fontSize = 12.sp)
                            Text("Δηλώσεις: ${ride.participants} · Εκτίμηση: ${ride.estimateKm} km", color = adminMuted, fontSize = 12.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Button(enabled = !busy, onClick = { startFinish(ride) }) { Text("Ολοκλήρωση") }
                                OutlinedButton(enabled = !busy, onClick = { openPlanned(ride) }) { Text("Επεξεργασία") }
                                OutlinedButton(enabled = !busy, onClick = { selectedRide = ride; dialog = "deleteRide" }) { Text("Διαγραφή") }
                            }
                        }
                    }
                    item {
                        AdminCard {
                            Text("Προσθήκη παλαιότερης βόλτας", color = adminText, fontWeight = FontWeight.Bold)
                            AdminField("Τίτλος", historyTitle) { historyTitle = it }
                            Button(enabled = !busy && !ocrBusy, onClick = {
                                ocrTarget = "history"; ocrStatus = ""
                                stravaImageLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            }) { Text(if (ocrBusy && ocrTarget == "history") "Ανάγνωση…" else "📷 Ανάγνωση screenshot Strava") }
                            if (ocrTarget == "history" && ocrStatus.isNotBlank()) Text(ocrStatus, color = adminMuted, fontSize = 11.sp)
                            Text("Η εικόνα αναλύεται τοπικά στη συσκευή και δεν αποστέλλεται.", color = adminMuted, fontSize = 10.sp)
                            AdminField("Ημερομηνία (YYYY-MM-DD)", historyDate) { historyDate = it }
                            AdminField("Ώρα (HH:MM)", historyTime) { historyTime = it }
                            AdminField("Χιλιόμετρα", historyKm) { historyKm = it }
                            AdminField("Μέση ταχύτητα km/h", historySpeed) { historySpeed = it }
                            AdminField("Χρόνος κίνησης σε λεπτά", historyMinutes) { historyMinutes = it }
                            AdminField("Υψομετρικά μέτρα", historyElevation) { historyElevation = it }
                            AdminField("Συμμετέχοντες (χωρισμένοι με κόμμα)", historyAttendees, minLines = 2) { historyAttendees = it }
                            AdminField("Ποιοι δυσκολεύτηκαν (προαιρετικό)", historySlowed) { historySlowed = it }
                            AdminField("Σύνδεσμος Strava (προαιρετικό)", historyStrava) { historyStrava = it }
                            Text("Αποθηκευμένη διαδρομή (προαιρετικά)", color = adminMuted, fontSize = 11.sp)
                            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                FilterChip(selected = historyRouteId.isBlank(), onClick = { historyRouteId = ""; }, label = { Text("Χωρίς διαδρομή") })
                                state.routeTemplates.forEach { route ->
                                    FilterChip(selected = historyRouteId == route.id, onClick = {
                                        historyRouteId = if (historyRouteId == route.id) "" else route.id
                                        if (historyRouteId == route.id && historyTitle.isBlank()) historyTitle = route.name
                                    }, label = { Text(route.name) })
                                }
                            }
                            state.routeTemplates.firstOrNull { it.id == historyRouteId }?.let { route ->
                                Text("Σημεία: " + route.points.joinToString(" → "), color = adminMuted, fontSize = 11.sp)
                            }
                            Button(enabled = !busy && historyDate.matches(Regex("\\d{4}-\\d{2}-\\d{2}")) && historyTime.matches(Regex("([01]\\d|2[0-3]):[0-5]\\d")) && historyKm.toDoubleOrNull() != null && historySpeed.toDoubleOrNull() != null && historyMinutes.toIntOrNull() != null && parseNames(historyAttendees).length() > 0, onClick = {
                                val fields = JSONObject().put("date", historyDate).put("time", historyTime).put("title", historyTitle.ifBlank { "Ιστορική βόλτα" })
                                    .put("km", historyKm.toDoubleOrNull()).put("speed", historySpeed.toDoubleOrNull())
                                    .put("movingMinutes", historyMinutes.toIntOrNull()).put("elevationGain", historyElevation.toIntOrNull())
                                    .put("attendees", parseNames(historyAttendees)).put("slowed", parseNames(historySlowed)).put("strava", historyStrava.trim())
                                    .put("routeTemplateId", if (historyRouteId.isBlank()) JSONObject.NULL else historyRouteId)
                                run("addHistoricalRide", fields, "Η παλαιότερη βόλτα προστέθηκε.")
                            }, colors = ButtonDefaults.buttonColors(containerColor = adminGreen, contentColor = Color.Black)) { Text("Προσθήκη στο ιστορικό") }
                        }
                    }
                    item { Text("Ολοκληρωμένες βόλτες", color = adminText, fontWeight = FontWeight.Bold) }
                    items(state.rides.filter { it.done }, key = { "done-${it.id}" }) { ride ->
                        AdminCard {
                            Text(ride.title, color = adminText, fontWeight = FontWeight.Bold)
                            Text("${ride.date} · ${ride.distanceKm} km · ${ride.movingMinutes ?: 0} λεπτά", color = adminMuted, fontSize = 12.sp)
                            Text("Συμμετέχοντες: ${ride.attendees.joinToString().ifBlank { "—" }}", color = adminMuted, fontSize = 11.sp)
                            OutlinedButton(onClick = { openCompleted(ride) }, enabled = !busy) { Text("Επεξεργασία") }
                        }
                    }
                    item { OutlinedButton(onClick = onRefresh, enabled = !busy) { Text("Ανανέωση δεδομένων") } }
                }
            }
            "routes" -> {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
                    item {
                        AdminCard {
                            Text("Νέα αποθηκευμένη διαδρομή", color = adminText, fontWeight = FontWeight.Bold)
                            AdminField("Όνομα", routeName) { routeName = it }
                            AdminField("Σημεία (ένα ανά γραμμή)", routePoints, minLines = 3) { routePoints = it }
                            AdminTypePicker(routeType) { routeType = it }
                            AdminField("Εκτιμώμενα km", estimate) { estimate = it }
                            Button(enabled = !busy && routeName.trim().length >= 2 && routePoints.lines().count { it.trim().length >= 2 } in 2..6, onClick = {
                                val fields = JSONObject().put("name", routeName.trim()).put("points", JSONArray(routePoints.lines().map { it.trim() }.filter { it.length >= 2 })).put("routeType", routeType).put("estimate", estimate.toDoubleOrNull())
                                run("saveRoute", fields, "Η διαδρομή αποθηκεύτηκε.")
                                routeName = ""; routePoints = ""; estimate = ""
                            }, colors = ButtonDefaults.buttonColors(containerColor = adminGreen, contentColor = Color.Black)) { Text("Αποθήκευση διαδρομής") }
                        }
                    }
                    items(state.routeTemplates, key = { "route-${it.id}" }) { route ->
                        AdminCard {
                            Text(route.name, color = adminText, fontWeight = FontWeight.Bold)
                            Text(route.points.joinToString(" → "), color = adminMuted, fontSize = 12.sp)
                            Text("${route.estimateKm ?: "—"} km · ${route.routeType}", color = adminMuted, fontSize = 11.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(onClick = { openRoute(route) }, enabled = !busy) { Text("Επεξεργασία") }
                                OutlinedButton(onClick = { selectedRoute = route; dialog = "deleteRoute" }, enabled = !busy) { Text("Διαγραφή") }
                            }
                        }
                    }
                }
            }
            "members" -> {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
                    item {
                        AdminCard {
                            Text("Προσθήκη ποδηλάτη", color = adminText, fontWeight = FontWeight.Bold)
                            AdminField("Ονοματεπώνυμο", riderName) { riderName = it }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Checkbox(checked = memberFlag, onCheckedChange = { memberFlag = it })
                                Text("Μέλος ομάδας", color = adminText, modifier = Modifier.padding(top = 12.dp))
                            }
                            Button(enabled = !busy && riderName.trim().length >= 2, onClick = {
                                run("addRider", JSONObject().put("name", riderName.trim()).put("member", memberFlag), "Ο ποδηλάτης προστέθηκε.")
                                riderName = ""
                            }) { Text("Προσθήκη") }
                        }
                    }
                    items(state.adminRiders, key = { "rider-${it.id}" }) { rider ->
                        AdminCard {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Column(Modifier.weight(1f)) {
                                    Text(rider.name, color = adminText, fontWeight = FontWeight.SemiBold)
                                    Text(if (rider.isMember) "Μέλος" else "Επισκέπτης", color = adminMuted, fontSize = 11.sp)
                                }
                                TextButton(enabled = !busy, onClick = { run("toggleMember", JSONObject().put("id", rider.id), "Η ιδιότητα μέλους ενημερώθηκε.") }) { Text(if (rider.isMember) "Επισκέπτης" else "Μέλος") }
                                TextButton(enabled = !busy, onClick = { selectedRider = rider; dialog = "deleteRider" }) { Text("Διαγραφή", color = Color(0xFFFF8A80)) }
                            }
                        }
                    }
                }
            }
            "stats" -> {
                val completed = state.rides.filter { it.done }
                val totalKm = completed.sumOf { it.distanceKm }
                val totalMinutes = completed.sumOf { it.movingMinutes ?: 0 }
                val attendees = completed.flatMap { it.attendees }.distinct()
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    item { AdminCard { Text("Συνολική εικόνα", color = adminText, fontWeight = FontWeight.Bold); AdminMetric("Βόλτες", completed.size.toString()); AdminMetric("Συνολικά χιλιόμετρα", "%.1f km".format(totalKm)); AdminMetric("Χρόνος κίνησης", "${totalMinutes / 60} ώρες ${totalMinutes % 60} λεπτά"); AdminMetric("Ενεργοί συμμετέχοντες", attendees.size.toString()); AdminMetric("Καταχωρισμένοι ποδηλάτες", state.adminRiders.size.toString()) } }
                    items(attendees.sorted()) { name -> AdminCard { Text(name, color = adminText); Text("${completed.count { ride -> ride.attendees.any { it.equals(name, true) } }} συμμετοχές · %.1f km".format(completed.filter { ride -> ride.attendees.any { it.equals(name, true) } }.sumOf { it.distanceKm }), color = adminMuted, fontSize = 12.sp) } }
                }
            }
            else -> {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
                    item {
                        AdminCard {
                            Text("Αντίγραφο ασφαλείας", color = adminText, fontWeight = FontWeight.Bold)
                            Text("Το export δημιουργεί το επίσημο JSON backup του backend. Αποθήκευσέ το σε αρχείο και φύλαξέ το εκτός συσκευής.", color = adminMuted, fontSize = 12.sp)
                            Button(enabled = !busy, onClick = {
                                scope.launch {
                                    busy = true
                                    try {
                                        val result = withContext(Dispatchers.IO) { VoltesRepository.adminAction(context, "backupExport") }
                                        backupText = result.optJSONObject("backup")?.toString(2) ?: throw IllegalStateException("Δεν επιστράφηκε backup.")
                                        saveBackupLauncher.launch("voltes-backup-${java.time.LocalDate.now()}.json")
                                        message = "Το backup δημιουργήθηκε. Επίλεξε πού θα αποθηκευτεί."
                                    } catch (e: Exception) { message = e.message ?: "Αποτυχία backup." }
                                    finally { busy = false }
                                }
                            }) { Text("Δημιουργία και αποθήκευση backup") }
                            OutlinedButton(enabled = !busy, onClick = { openBackupLauncher.launch(arrayOf("application/json", "text/*")) }) { Text("Επιλογή αρχείου backup") }
                            Text(if (backupText.isBlank()) "Δεν έχει επιλεγεί αρχείο backup." else "✓ Έχει φορτωθεί αρχείο backup για επαναφορά.", color = adminMuted, fontSize = 11.sp)
                            OutlinedButton(enabled = !busy && backupText.isNotBlank(), onClick = { dialog = "restoreBackup" }) { Text("Επαναφορά backup") }
                        }
                    }
                    item {
                        AdminCard {
                            Text("Κάδος ανακύκλωσης", color = adminText, fontWeight = FontWeight.Bold)
                            OutlinedButton(enabled = !busy, onClick = {
                                scope.launch {
                                    busy = true
                                    try {
                                        val result = withContext(Dispatchers.IO) { VoltesRepository.adminAction(context, "trashList") }
                                        val items = result.optJSONArray("items") ?: JSONArray()
                                        trashItems = (0 until items.length()).mapNotNull { items.optJSONObject(it) }
                                        message = "Φορτώθηκαν ${trashItems.size} εγγραφές από τον κάδο."
                                    } catch (e: Exception) { message = e.message ?: "Αποτυχία φόρτωσης κάδου." }
                                    finally { busy = false }
                                }
                            }) { Text("Φόρτωση κάδου") }
                            if (trashItems.isEmpty()) Text("Δεν υπάρχουν φορτωμένες εγγραφές.", color = adminMuted, fontSize = 12.sp)
                            trashItems.forEach { item ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Column(Modifier.weight(1f)) {
                                        Text(item.optString("label"), color = adminText, fontSize = 12.sp)
                                        Text("${item.optString("kind")} · ${item.optString("deleted_at")}", color = adminMuted, fontSize = 10.sp)
                                    }
                                    TextButton(enabled = !busy, onClick = { run("trashRestore", JSONObject().put("id", item.optString("id")), "Η εγγραφή επαναφέρθηκε.") }) { Text("Επαναφορά") }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (dialog == "editPlanned" && selectedRide != null) {
        AlertDialog(onDismissRequest = { dialog = "" }, title = { Text("Επεξεργασία προγραμματισμένης βόλτας") }, text = {
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                AdminField("Τίτλος", title) { title = it }
                AdminField("Ημερομηνία (YYYY-MM-DD)", date) { date = it }
                AdminField("Ώρα (HH:MM)", time) { time = it }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = timePeriod.isBlank(), onClick = { timePeriod = "" }, label = { Text("Χωρίς επιλογή") })
                    listOf("morning" to "Πρωί", "noon" to "Μεσημέρι", "afternoon" to "Απόγευμα").forEach { (v, label) -> FilterChip(selected = timePeriod == v, onClick = { timePeriod = v }, label = { Text(label) }) }
                }
                AdminField("Σημείο συνάντησης", place) { place = it }
                AdminField("Εκτιμώμενα χιλιόμετρα", estimate) { estimate = it }
                Text("Διαδρομή", color = adminMuted, fontSize = 11.sp)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    FilterChip(selected = plannedRouteChoice == "keep", onClick = { plannedRouteChoice = "keep" }, label = { Text("Διατήρηση") })
                    FilterChip(selected = plannedRouteChoice.isBlank(), onClick = { plannedRouteChoice = "" }, label = { Text("Χωρίς διαδρομή") })
                    state.routeTemplates.forEach { route ->
                        FilterChip(selected = plannedRouteChoice == route.id, onClick = {
                            plannedRouteChoice = route.id
                            routeType = route.routeType
                            if (route.estimateKm != null) estimate = route.estimateKm.toString()
                        }, label = { Text(route.name) })
                    }
                }
                state.routeTemplates.firstOrNull { it.id == plannedRouteChoice }?.let { route ->
                    Text("Σημεία: " + route.points.joinToString(" → "), color = adminMuted, fontSize = 10.sp)
                }
                AdminTypePicker(routeType) { routeType = it }
            }
        }, confirmButton = {
            TextButton(enabled = !busy && date.matches(Regex("\\d{4}-\\d{2}-\\d{2}")) && place.isNotBlank() && (time.matches(Regex("([01]\\d|2[0-3]):[0-5]\\d")) || timePeriod.isNotBlank()), onClick = {
                val fields = JSONObject().put("id", selectedRide!!.id).put("title", title.trim()).put("date", date).put("time", time)
                    .put("timePeriod", timePeriod).put("place", place.trim()).put("estimate", estimate.toDoubleOrNull())
                    .put("routeType", routeType)
                    .put("routeTemplateId", if (plannedRouteChoice.isBlank() || plannedRouteChoice == "keep") JSONObject.NULL else plannedRouteChoice)
                    .put("keepRoute", plannedRouteChoice == "keep")
                run("editPlannedRide", fields, "Η προγραμματισμένη βόλτα ενημερώθηκε.")
                dialog = ""
            }) { Text("Αποθήκευση") }
        }, dismissButton = { TextButton(onClick = { dialog = "" }) { Text("Άκυρο") } })
    }
    if (dialog == "finish" && selectedRide != null) {
        AlertDialog(onDismissRequest = { dialog = "" }, title = { Text("Ολοκλήρωση βόλτας") }, text = {
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(selectedRide!!.title)
                Button(enabled = !busy && !ocrBusy, onClick = {
                    ocrTarget = "finish"; ocrStatus = ""
                    stravaImageLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }) { Text(if (ocrBusy && ocrTarget == "finish") "Ανάγνωση…" else "📷 Ανάγνωση screenshot Strava") }
                if (ocrTarget == "finish" && ocrStatus.isNotBlank()) Text(ocrStatus, color = adminMuted, fontSize = 11.sp)
                Text("Η εικόνα αναλύεται τοπικά στη συσκευή και δεν αποστέλλεται.", color = adminMuted, fontSize = 10.sp)
                AdminField("Πραγματικά km", finishKm) { finishKm = it }
                AdminField("Μέση ταχύτητα km/h", finishSpeed) { finishSpeed = it }
                AdminField("Χρόνος κίνησης σε λεπτά", finishMinutes) { finishMinutes = it }
                AdminField("Υψομετρικά μέτρα", finishElevation) { finishElevation = it }
                AdminField("Συμμετέχοντες (χωρισμένοι με κόμμα)", finishAttendees, minLines = 2) { finishAttendees = it }
                AdminField("Πιο αργοί συμμετέχοντες (προαιρετικό)", finishSlowed) { finishSlowed = it }
                AdminField("Σύνδεσμος Strava (προαιρετικό)", finishStrava) { finishStrava = it }
                AdminField("Ιδιωτική σημείωση (προαιρετικό)", finishNotes, minLines = 2) { finishNotes = it }
            }
        }, confirmButton = {
            TextButton(enabled = !busy, onClick = {
                val attendees = parseNames(finishAttendees)
                val fields = JSONObject().put("id", selectedRide!!.id).put("km", finishKm.toDoubleOrNull())
                    .put("speed", finishSpeed.toDoubleOrNull()).put("movingMinutes", finishMinutes.toIntOrNull())
                    .put("elevationGain", finishElevation.toIntOrNull()).put("attendees", attendees)
                    .put("slowed", parseNames(finishSlowed)).put("strava", finishStrava.trim()).put("slowdownNotes", finishNotes)
                run("finish", fields, "Η βόλτα ολοκληρώθηκε.")
                dialog = ""
            }) { Text("Ολοκλήρωση") }
        }, dismissButton = { TextButton(onClick = { dialog = "" }) { Text("Άκυρο") } })
    }
    if (dialog == "editCompleted" && selectedRide != null) {
        AlertDialog(onDismissRequest = { dialog = "" }, title = { Text("Επεξεργασία ολοκληρωμένης βόλτας") }, text = {
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                AdminField("Τίτλος", editCompletedTitle) { editCompletedTitle = it }
                AdminField("Συμμετέχοντες (χωρισμένοι με κόμμα)", editCompletedAttendees, minLines = 2) { editCompletedAttendees = it }
                AdminField("Σημεία διαδρομής (ένα ανά γραμμή, κενό για κανένα)", editCompletedPoints, minLines = 3) { editCompletedPoints = it }
                AdminTypePicker(editCompletedType) { editCompletedType = it }
            }
        }, confirmButton = {
            TextButton(enabled = !busy, onClick = {
                val fields = JSONObject().put("id", selectedRide!!.id).put("title", editCompletedTitle.trim())
                    .put("attendees", parseNames(editCompletedAttendees))
                    .put("points", JSONArray(editCompletedPoints.lines().map { it.trim() }.filter { it.length >= 2 }))
                    .put("routeType", editCompletedType)
                    .put("routeTemplateId", selectedRide!!.routeTemplateId ?: JSONObject.NULL)
                run("editCompletedRide", fields, "Η βόλτα ενημερώθηκε.")
                dialog = ""
            }) { Text("Αποθήκευση") }
        }, dismissButton = { TextButton(onClick = { dialog = "" }) { Text("Άκυρο") } })
    }
    if (dialog == "route") {
        AlertDialog(onDismissRequest = { dialog = "" }, title = { Text("Επεξεργασία διαδρομής") }, text = {
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                AdminField("Όνομα", routeName) { routeName = it }
                AdminField("Σημεία (ένα ανά γραμμή)", routePoints, minLines = 3) { routePoints = it }
                AdminTypePicker(routeType) { routeType = it }
                AdminField("Εκτιμώμενα km", estimate) { estimate = it }
            }
        }, confirmButton = {
            TextButton(enabled = !busy, onClick = {
                val fields = JSONObject().put("id", selectedRoute?.id).put("name", routeName.trim())
                    .put("points", JSONArray(routePoints.lines().map { it.trim() }.filter { it.length >= 2 }))
                    .put("routeType", routeType).put("estimate", estimate.toDoubleOrNull())
                run("editRoute", fields, "Η διαδρομή ενημερώθηκε.")
                dialog = ""
            }) { Text("Αποθήκευση") }
        }, dismissButton = { TextButton(onClick = { dialog = "" }) { Text("Άκυρο") } })
    }
    if (dialog == "deleteRoute" && selectedRoute != null) {
        AlertDialog(onDismissRequest = { dialog = "" }, title = { Text("Διαγραφή αποθηκευμένης διαδρομής") },
            text = { Text("Να διαγραφεί η διαδρομή «${selectedRoute!!.name}»; Οι παλιές βόλτες διατηρούν τα σημεία τους.") },
            confirmButton = { TextButton(enabled = !busy, onClick = { run("deleteRoute", JSONObject().put("id", selectedRoute!!.id), "Η διαδρομή διαγράφηκε."); dialog = "" }) { Text("Διαγραφή") } },
            dismissButton = { TextButton(onClick = { dialog = "" }) { Text("Άκυρο") } })
    }
    if (dialog == "deleteRide" && selectedRide != null) {
        AlertDialog(onDismissRequest = { dialog = "" }, title = { Text("Διαγραφή βόλτας") }, text = { Text("Να διαγραφεί η βόλτα «${selectedRide!!.title}»;") }, confirmButton = { TextButton(onClick = { run("delete", JSONObject().put("id", selectedRide!!.id), "Η βόλτα διαγράφηκε."); dialog = "" }) { Text("Διαγραφή") } }, dismissButton = { TextButton(onClick = { dialog = "" }) { Text("Άκυρο") } })
    }
    if (dialog == "deleteRider" && selectedRider != null) {
        AlertDialog(onDismissRequest = { dialog = "" }, title = { Text("Διαγραφή ποδηλάτη") }, text = { Text("Να διαγραφεί ο/η ${selectedRider!!.name}; Αν έχει συνδεδεμένο ποδήλατο ή δεδομένα, ο server θα απορρίψει τη διαγραφή.") }, confirmButton = { TextButton(onClick = { run("deleteRider", JSONObject().put("id", selectedRider!!.id), "Ο ποδηλάτης διαγράφηκε."); dialog = "" }) { Text("Διαγραφή") } }, dismissButton = { TextButton(onClick = { dialog = "" }) { Text("Άκυρο") } })
    }
    if (dialog == "restoreBackup") {
        AlertDialog(onDismissRequest = { dialog = "" }, title = { Text("Επαναφορά backup") }, text = { Text("Η επαναφορά αντικαθιστά δεδομένα στο backend. Συνέχισε μόνο αν είσαι βέβαιος ότι το αρχείο είναι το σωστό backup.") }, confirmButton = { TextButton(enabled = !busy, onClick = {
            try {
                val backup = JSONObject(backupText)
                run("backupRestore", JSONObject().put("backup", backup), "Η επαναφορά backup ολοκληρώθηκε.")
                dialog = ""
            } catch (e: Exception) { message = e.message ?: "Μη έγκυρο JSON backup."; dialog = "" }
        }) { Text("Επιβεβαίωση επαναφοράς") } }, dismissButton = { TextButton(onClick = { dialog = "" }) { Text("Άκυρο") } })
    }
}

@Composable
private fun AdminCard(content: @Composable ColumnScope.() -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = adminPanel), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(13.dp), verticalArrangement = Arrangement.spacedBy(7.dp), content = content)
    }
}

@Composable
private fun AdminField(label: String, value: String, minLines: Int = 1, change: (String) -> Unit) {
    OutlinedTextField(value = value, onValueChange = change, label = { Text(label) }, modifier = Modifier.fillMaxWidth(),
        singleLine = minLines == 1, minLines = minLines, maxLines = if (minLines == 1) 1 else 5)
}

@Composable
private fun AdminTypePicker(value: String, change: (String) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        listOf("flat" to "Επίπεδη", "mixed" to "Μικτή", "mountain" to "Ορεινή").forEach { (key, label) ->
            FilterChip(selected = value == key, onClick = { change(key) }, label = { Text(label, fontSize = 11.sp) })
        }
    }
}

@Composable
private fun AdminMetric(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = adminMuted, fontSize = 12.sp)
        Text(value, color = adminGreen, fontWeight = FontWeight.Bold)
    }
}
