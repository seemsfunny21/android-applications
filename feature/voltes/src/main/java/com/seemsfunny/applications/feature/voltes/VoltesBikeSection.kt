package com.seemsfunny.applications.feature.voltes

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.time.LocalDate

private val bikeBg = Color(0xFF0B0F0D)
private val bikePanel = Color(0xFF19251D)
private val bikeAccent = Color(0xFF4CAF50)
private val bikeMuted = Color(0xFFB3BBB6)
private val bikeWhite = Color(0xFFF1F3F2)

@Composable
fun VoltesBikeSection(member: VoltesMember?, serviceMode: Boolean, maintenanceMode: Boolean = false, onNeedLogin: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var state by remember { mutableStateOf(VoltesBikeState(emptyList(), emptyList(), emptyList(), 0.0)) }
    var loading by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var newBikeName by remember { mutableStateOf("") }
    var selectedBikeId by remember { mutableStateOf("") }
    var serviceDate by remember { mutableStateOf(LocalDate.now().toString()) }
    var serviceWork by remember { mutableStateOf("Γενικό σέρβις") }
    var serviceKm by remember { mutableStateOf("") }
    var serviceNotes by remember { mutableStateOf("") }
    var editingServiceId by remember { mutableStateOf("") }
    var maintenanceBikeId by remember { mutableStateOf("") }
    var maintenanceLabel by remember { mutableStateOf("") }
    var maintenanceIntervalKm by remember { mutableStateOf("") }
    var maintenanceIntervalDays by remember { mutableStateOf("") }
    var maintenanceLastKm by remember { mutableStateOf("") }
    var maintenanceLastDate by remember { mutableStateOf("") }
    var maintenanceNotes by remember { mutableStateOf("") }
    var maintenanceEditId by remember { mutableStateOf("") }
    var editingBikeId by remember { mutableStateOf("") }
    val detailDraft = remember { mutableStateMapOf<String, String>() }
    val detailFields = listOf(
        "frame" to "Πλαίσιο / σκελετός", "fork" to "Πιρούνι", "wheelset" to "Τροχοί / ζάντες",
        "tires" to "Ελαστικά", "valves" to "Βαλβίδες", "sealant" to "Υγρό tubeless",
        "groupset" to "Σύστημα ταχυτήτων", "crankset" to "Δισκοβραχίονας", "cassette" to "Κασέτα",
        "chain" to "Αλυσίδα", "brakes" to "Φρένα", "rotors" to "Δισκόπλακες",
        "handlebar" to "Τιμόνι / λαιμός", "saddle" to "Σέλα", "seatpost" to "Παλουκόσελο",
        "pedals" to "Πετάλια", "other" to "Άλλα εξαρτήματα", "frontBar" to "Πίεση εμπρός (bar)",
        "rearBar" to "Πίεση πίσω (bar)"
    )

    suspend fun refresh() {
        val current = member ?: return
        state = withContext(Dispatchers.IO) { VoltesRepository.loadBikeState(context, current.name) }
        if (selectedBikeId.isBlank() || state.bikes.none { it.id == selectedBikeId }) {
            selectedBikeId = state.bikes.firstOrNull { it.isDefault }?.id ?: state.bikes.firstOrNull()?.id.orEmpty()
        }
        if (maintenanceBikeId.isBlank() || state.bikes.none { it.id == maintenanceBikeId }) {
            maintenanceBikeId = state.bikes.firstOrNull { it.isDefault }?.id ?: state.bikes.firstOrNull()?.id.orEmpty()
        }
    }

    LaunchedEffect(member?.name) {
        if (member != null) {
            loading = true
            try { refresh() } catch (e: Exception) { message = e.message ?: "Δεν φορτώθηκαν τα ποδήλατα." }
            finally { loading = false }
        }
    }

    fun action(action: String, fields: JSONObject, success: String) {
        val current = member ?: return
        scope.launch {
            loading = true
            try {
                withContext(Dispatchers.IO) { VoltesRepository.bikeAction(context, current.name, action, fields) }
                refresh()
                message = success
            } catch (e: Exception) {
                message = e.message ?: "Η ενέργεια απέτυχε."
            } finally { loading = false }
        }
    }

    if (member == null) {
        Card(colors = CardDefaults.cardColors(containerColor = bikePanel)) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Text(if (maintenanceMode) "Προγραμματισμένοι έλεγχοι" else if (serviceMode) "Ιστορικό σέρβις" else "Τα ποδήλατά μου", color = bikeWhite, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                Text("Συνδέσου στο προσωπικό σου προφίλ για να δεις τα ποδήλατα και τις εργασίες συντήρησής σου.", color = bikeMuted)
                Button(onClick = onNeedLogin, colors = ButtonDefaults.buttonColors(containerColor = bikeAccent, contentColor = Color(0xFF07140A))) {
                    Text("Σύνδεση μέλους")
                }
            }
        }
        return
    }

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(if (maintenanceMode) "Προγραμματισμένοι έλεγχοι" else if (serviceMode) "Ιστορικό συντήρησης" else "Πληροφορίες ποδηλάτου", color = bikeWhite, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            TextButton(enabled = !loading, onClick = {
                scope.launch {
                    loading = true
                    try { refresh(); message = "Τα δεδομένα ενημερώθηκαν." }
                    catch (e: Exception) { message = e.message ?: "Αποτυχία ανανέωσης." }
                    finally { loading = false }
                }
            }) { Text("↻", color = bikeAccent) }
        }
        if (loading) LinearProgressIndicator(Modifier.fillMaxWidth(), color = bikeAccent)
        if (message.isNotBlank()) Text(message, color = bikeMuted, fontSize = 11.sp)

        if (!serviceMode) {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(9.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = bikePanel)) {
                        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Προσθήκη ποδηλάτου", color = bikeWhite, fontWeight = FontWeight.Bold)
                            OutlinedTextField(value = newBikeName, onValueChange = { newBikeName = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Όνομα / μοντέλο ποδηλάτου") }, singleLine = true)
                            Button(enabled = !loading && newBikeName.trim().length in 2..90, onClick = {
                                action("createBike", JSONObject().put("name", newBikeName.trim()), "Το ποδήλατο προστέθηκε.")
                                newBikeName = ""
                            }, colors = ButtonDefaults.buttonColors(containerColor = bikeAccent, contentColor = Color(0xFF07140A))) { Text("Αποθήκευση ποδηλάτου") }
                        }
                    }
                }
                if (state.bikes.isEmpty()) item {
                    BikeEmpty("Δεν έχεις καταχωρίσει ακόμη ποδήλατο.")
                }
                items(state.bikes, key = { it.id }) { bike ->
                    var odometer by remember(bike.id, bike.odometerKm) { mutableStateOf(if (bike.odometerKm > 0) bike.odometerKm.toLong().toString() else "") }
                    Card(colors = CardDefaults.cardColors(containerColor = bikePanel)) {
                        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(bike.name, color = bikeWhite, fontWeight = FontWeight.Bold, fontSize = 17.sp, modifier = Modifier.weight(1f))
                                if (bike.isDefault) Text("★ Προεπιλογή", color = bikeAccent, fontSize = 11.sp)
                            }
                            Text("Καταγεγραμμένα χιλιόμετρα: ${bike.odometerKm.toLong()} km", color = bikeMuted, fontSize = 12.sp)
                            if (!bike.isDefault) OutlinedButton(enabled = !loading, onClick = {
                                action("setDefault", JSONObject().put("bikeId", bike.id), "Το προεπιλεγμένο ποδήλατο ενημερώθηκε.")
                            }) { Text("Ορισμός ως προεπιλογή") }
                            OutlinedTextField(value = odometer, onValueChange = { odometer = it.filter(Char::isDigit).take(7) }, modifier = Modifier.fillMaxWidth(), label = { Text("Συνολικά χιλιόμετρα") }, singleLine = true)
                            TextButton(enabled = !loading && odometer.isNotBlank(), onClick = {
                                action("setOdometer", JSONObject().put("bikeId", bike.id).put("km", odometer.toLongOrNull() ?: -1), "Τα χιλιόμετρα ενημερώθηκαν.")
                            }) { Text("Αποθήκευση χιλιομέτρων", color = bikeAccent) }
                            Divider(color = Color(0xFF304735))
                            Text("Εξαρτήματα και πιέσεις", color = bikeWhite, fontWeight = FontWeight.SemiBold)
                            detailFields.filter { bike.details.has(it.first) && bike.details.optString(it.first).isNotBlank() }.forEach { (key, label) ->
                                val value = bike.details.optString(key)
                                Text("$label: ${if (key.endsWith("Bar")) "$value bar" else value}", color = bikeMuted, fontSize = 12.sp)
                            }
                            if (detailFields.none { bike.details.has(it.first) && bike.details.optString(it.first).isNotBlank() }) {
                                Text("Δεν έχουν καταχωριστεί ακόμη εξαρτήματα ή πιέσεις.", color = bikeMuted, fontSize = 12.sp)
                            }
                            OutlinedButton(enabled = !loading, onClick = {
                                detailDraft.clear()
                                detailFields.forEach { (key, _) -> if (bike.details.has(key)) detailDraft[key] = bike.details.optString(key) }
                                editingBikeId = bike.id
                            }) { Text("Επεξεργασία εξαρτημάτων / πιέσεων") }
                        }
                    }
                }
            }
        } else if (serviceMode) {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(9.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = bikePanel)) {
                        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(if (editingServiceId.isBlank()) "Νέο σέρβις" else "Διόρθωση σέρβις", color = bikeWhite, fontWeight = FontWeight.Bold)
                            if (state.bikes.isEmpty()) {
                                Text("Πρόσθεσε πρώτα ένα ποδήλατο στην καρτέλα Ποδήλατο.", color = bikeMuted)
                            } else {
                                Text("Ποδήλατο", color = bikeMuted, fontSize = 12.sp)
                                state.bikes.forEach { bike ->
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
                                        RadioButton(selected = selectedBikeId == bike.id, onClick = { selectedBikeId = bike.id }, colors = RadioButtonDefaults.colors(selectedColor = bikeAccent))
                                        Text(bike.name, color = bikeWhite, modifier = Modifier.padding(top = 12.dp))
                                    }
                                }
                                OutlinedTextField(value = serviceDate, onValueChange = { serviceDate = it.take(10) }, modifier = Modifier.fillMaxWidth(), label = { Text("Ημερομηνία (YYYY-MM-DD)") }, singleLine = true)
                                OutlinedTextField(value = serviceWork, onValueChange = { serviceWork = it.take(80) }, modifier = Modifier.fillMaxWidth(), label = { Text("Εργασία / είδος σέρβις") }, singleLine = true)
                                OutlinedTextField(value = serviceKm, onValueChange = { serviceKm = it.filter(Char::isDigit).take(7) }, modifier = Modifier.fillMaxWidth(), label = { Text("Χιλιόμετρα (προαιρετικά)") }, singleLine = true)
                                OutlinedTextField(value = serviceNotes, onValueChange = { serviceNotes = it.take(600) }, modifier = Modifier.fillMaxWidth(), label = { Text("Παρατηρήσεις") }, minLines = 2)
                                Button(enabled = !loading && selectedBikeId.isNotBlank() && serviceDate.matches(Regex("^\\d{4}-\\d{2}-\\d{2}$")) && serviceWork.trim().isNotEmpty(), onClick = {
                                    val fields = JSONObject()
                                        .put("bikeId", selectedBikeId)
                                        .put("date", serviceDate)
                                        .put("work", serviceWork.trim())
                                        .put("notes", serviceNotes.trim())
                                        .put("km", serviceKm)
                                    if (editingServiceId.isNotBlank()) fields.put("id", editingServiceId)
                                    action(if (editingServiceId.isBlank()) "addService" else "updateService", fields, if (editingServiceId.isBlank()) "Το σέρβις αποθηκεύτηκε." else "Το σέρβις διορθώθηκε.")
                                    serviceNotes = ""
                                    serviceKm = ""
                                    editingServiceId = ""
                                }, colors = ButtonDefaults.buttonColors(containerColor = bikeAccent, contentColor = Color(0xFF07140A))) { Text("Καταχώριση σέρβις") }
                            }
                        }
                    }
                }
                val sorted = state.services.sortedByDescending { it.date }
                if (sorted.isEmpty()) item { BikeEmpty("Δεν υπάρχουν καταχωρισμένα σέρβις.") }
                items(sorted, key = { it.id }) { service ->
                    val bikeName = state.bikes.find { it.id == service.bikeId }?.name ?: "Ποδήλατο"
                    Card(colors = CardDefaults.cardColors(containerColor = bikePanel)) {
                        Column(Modifier.fillMaxWidth().padding(13.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text(bikeName, color = bikeWhite, fontWeight = FontWeight.Bold)
                            Text("🔧 ${service.work}", color = bikeWhite)
                            Text("📅 ${service.date}${service.km?.let { " · ${it.toLong()} km" } ?: ""}", color = bikeMuted, fontSize = 12.sp)
                            if (service.notes.isNotBlank()) Text(service.notes, color = bikeMuted, fontSize = 12.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                OutlinedButton(enabled = !loading, onClick = {
                                    selectedBikeId = service.bikeId
                                    serviceDate = service.date
                                    serviceWork = service.work
                                    serviceKm = service.km?.toLong()?.toString() ?: ""
                                    serviceNotes = service.notes
                                    editingServiceId = service.id
                                }) { Text("Διόρθωση") }
                                OutlinedButton(enabled = !loading, onClick = {
                                    action("deleteService", JSONObject().put("bikeId", service.bikeId).put("id", service.id), "Η καταχώριση διαγράφηκε.")
                                }) { Text("Διαγραφή") }
                            }
                        }
                    }
                }
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(9.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = bikePanel)) {
                        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(if (maintenanceEditId.isBlank()) "Νέα προγραμματισμένη εργασία" else "Ρύθμιση εργασίας", color = bikeWhite, fontWeight = FontWeight.Bold)
                            if (state.bikes.isEmpty()) {
                                Text("Πρόσθεσε πρώτα ένα ποδήλατο.", color = bikeMuted)
                            } else {
                                state.bikes.forEach { bike ->
                                    Row(Modifier.fillMaxWidth()) {
                                        RadioButton(selected = maintenanceBikeId == bike.id, onClick = { maintenanceBikeId = bike.id }, colors = RadioButtonDefaults.colors(selectedColor = bikeAccent))
                                        Text(bike.name, color = bikeWhite, modifier = Modifier.padding(top = 12.dp))
                                    }
                                }
                                OutlinedTextField(value = maintenanceLabel, onValueChange = { maintenanceLabel = it.take(100) }, modifier = Modifier.fillMaxWidth(), label = { Text("Εργασία") }, singleLine = true)
                                OutlinedTextField(value = maintenanceIntervalKm, onValueChange = { maintenanceIntervalKm = it.filter(Char::isDigit).take(6) }, modifier = Modifier.fillMaxWidth(), label = { Text("Κάθε πόσα χιλιόμετρα (προαιρετικό)") }, singleLine = true)
                                OutlinedTextField(value = maintenanceIntervalDays, onValueChange = { maintenanceIntervalDays = it.filter(Char::isDigit).take(4) }, modifier = Modifier.fillMaxWidth(), label = { Text("Κάθε πόσες ημέρες (προαιρετικό)") }, singleLine = true)
                                OutlinedTextField(value = maintenanceLastKm, onValueChange = { maintenanceLastKm = it.filter(Char::isDigit).take(7) }, modifier = Modifier.fillMaxWidth(), label = { Text("Χιλιόμετρα τελευταίας εργασίας") }, singleLine = true)
                                OutlinedTextField(value = maintenanceLastDate, onValueChange = { maintenanceLastDate = it.take(10) }, modifier = Modifier.fillMaxWidth(), label = { Text("Ημερομηνία τελευταίας εργασίας (YYYY-MM-DD)") }, singleLine = true)
                                OutlinedTextField(value = maintenanceNotes, onValueChange = { maintenanceNotes = it.take(400) }, modifier = Modifier.fillMaxWidth(), label = { Text("Σημειώσεις") }, minLines = 2)
                                Button(enabled = !loading && maintenanceBikeId.isNotBlank() && maintenanceLabel.trim().isNotEmpty() && (maintenanceIntervalKm.isNotBlank() || maintenanceIntervalDays.isNotBlank()), onClick = {
                                    val fields = JSONObject()
                                        .put("bikeId", maintenanceBikeId)
                                        .put("label", maintenanceLabel.trim())
                                        .put("intervalKm", maintenanceIntervalKm)
                                        .put("intervalDays", maintenanceIntervalDays)
                                        .put("lastKm", maintenanceLastKm)
                                        .put("lastDate", maintenanceLastDate)
                                        .put("notes", maintenanceNotes.trim())
                                    if (maintenanceEditId.isNotBlank()) fields.put("id", maintenanceEditId)
                                    action("saveMaintenance", fields, if (maintenanceEditId.isBlank()) "Ο προγραμματισμένος έλεγχος αποθηκεύτηκε." else "Η εργασία ενημερώθηκε.")
                                    maintenanceLabel = ""; maintenanceIntervalKm = ""; maintenanceIntervalDays = ""
                                    maintenanceLastKm = ""; maintenanceLastDate = ""; maintenanceNotes = ""; maintenanceEditId = ""
                                }, colors = ButtonDefaults.buttonColors(containerColor = bikeAccent, contentColor = Color(0xFF07140A))) { Text("Αποθήκευση ελέγχου") }
                            }
                        }
                    }
                }
                items(state.bikes, key = { it.id }) { bike ->
                    val tasks = state.maintenance.filter { it.bikeId == bike.id }
                    Card(colors = CardDefaults.cardColors(containerColor = bikePanel)) {
                        Column(Modifier.fillMaxWidth().padding(13.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            Text(bike.name, color = bikeWhite, fontWeight = FontWeight.Bold)
                            if (tasks.isEmpty()) Text("Δεν υπάρχουν προγραμματισμένοι έλεγχοι.", color = bikeMuted, fontSize = 12.sp)
                            tasks.forEach { task ->
                                val elapsedKm = if (task.lastKm != null) (bike.odometerKm - task.lastKm).coerceAtLeast(0.0) else null
                                val remainingKm = if (task.intervalKm != null && elapsedKm != null) task.intervalKm - elapsedKm else null
                                val elapsedDays = if (task.lastDate.matches(Regex("^\\d{4}-\\d{2}-\\d{2}$"))) runCatching { java.time.temporal.ChronoUnit.DAYS.between(java.time.LocalDate.parse(task.lastDate), java.time.LocalDate.now()).toInt().coerceAtLeast(0) }.getOrNull() else null
                                val remainingDays = if (task.intervalDays != null && elapsedDays != null) task.intervalDays - elapsedDays else null
                                val overdue = (remainingKm != null && remainingKm <= 0) || (remainingDays != null && remainingDays <= 0)
                                Text(task.label + if (overdue) " · ΕΛΕΓΧΟΣ ΤΩΡΑ" else "", color = if (overdue) Color(0xFFE89F39) else bikeWhite, fontWeight = FontWeight.SemiBold)
                                if (remainingKm != null) Text(if (remainingKm > 0) "Απομένουν ${remainingKm.toInt()} km" else "Έφτασε το όριο χιλιομέτρων", color = bikeMuted, fontSize = 12.sp)
                                if (remainingDays != null) Text(if (remainingDays > 0) "Απομένουν $remainingDays ημέρες" else "Έφτασε η ημερομηνία ελέγχου", color = bikeMuted, fontSize = 12.sp)
                                if (task.notes.isNotBlank()) Text(task.notes, color = bikeMuted, fontSize = 12.sp)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedButton(enabled = !loading, onClick = {
                                        maintenanceBikeId = bike.id
                                        maintenanceLabel = task.label
                                        maintenanceIntervalKm = task.intervalKm?.toInt()?.toString() ?: ""
                                        maintenanceIntervalDays = task.intervalDays?.toString() ?: ""
                                        maintenanceLastKm = task.lastKm?.toInt()?.toString() ?: ""
                                        maintenanceLastDate = task.lastDate
                                        maintenanceNotes = task.notes
                                        maintenanceEditId = task.id
                                    }) { Text("Ρύθμιση") }
                                    OutlinedButton(enabled = !loading, onClick = {
                                        action("completeMaintenance", JSONObject().put("bikeId", bike.id).put("id", task.id), "Η εργασία καταχωρίστηκε στο ιστορικό.")
                                    }) { Text("Έγινε · Μηδενισμός") }
                                    OutlinedButton(enabled = !loading, onClick = {
                                        action("deleteMaintenance", JSONObject().put("bikeId", bike.id).put("id", task.id), "Η εργασία διαγράφηκε.")
                                    }) { Text("Διαγραφή") }
                                }
                                Divider(color = Color(0xFF304735))
                            }
                        }
                    }
                }
            }
        }
        val editingBike = state.bikes.find { it.id == editingBikeId }
        if (editingBike != null) {
            AlertDialog(
                onDismissRequest = { editingBikeId = "" },
                title = { Text("Πληροφορίες ποδηλάτου", color = bikeWhite) },
                text = {
                    Column(
                        Modifier.fillMaxWidth().heightIn(max = 480.dp).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        detailFields.forEach { (key, label) ->
                            OutlinedTextField(
                                value = detailDraft[key] ?: "",
                                onValueChange = { detailDraft[key] = it.take(if (key.endsWith("Bar")) 5 else 160) },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text(label) },
                                singleLine = true
                            )
                        }
                    }
                },
                confirmButton = {
                    TextButton(enabled = !loading, onClick = {
                        val invalidPressure = detailFields.filter { it.first.endsWith("Bar") }.any { (key, _) ->
                            val raw = detailDraft[key]?.trim().orEmpty()
                            if (raw.isBlank()) false else {
                                val value = raw.replace(',', '.').toDoubleOrNull()
                                value == null || value !in 0.5..10.0 || kotlin.math.abs(value * 10 - kotlin.math.round(value * 10)) > 1e-8
                            }
                        }
                        if (invalidPressure) {
                            message = "Η πίεση πρέπει να είναι 0,5–10 bar με ένα δεκαδικό."
                            return@TextButton
                        }
                        val details = JSONObject()
                        detailFields.forEach { (key, _) ->
                            val raw = detailDraft[key]?.trim().orEmpty()
                            if (raw.isNotBlank()) {
                                if (key.endsWith("Bar")) details.put(key, raw.replace(',', '.').toDouble())
                                else details.put(key, raw)
                            }
                        }
                        action("saveBikeDetails", JSONObject().put("bikeId", editingBike.id).put("details", details), "Οι πληροφορίες ποδηλάτου αποθηκεύτηκαν.")
                        editingBikeId = ""
                    }) { Text("Αποθήκευση", color = bikeAccent) }
                },
                dismissButton = { TextButton(onClick = { editingBikeId = "" }) { Text("Ακύρωση") } },
                containerColor = bikePanel
            )
        }
    }
}

@Composable
private fun BikeEmpty(label: String) {
    Card(colors = CardDefaults.cardColors(containerColor = bikePanel)) {
        Text(label, color = bikeMuted, modifier = Modifier.fillMaxWidth().padding(16.dp))
    }
}
