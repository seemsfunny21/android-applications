package com.seemsfunny.applications.feature.voltes

import androidx.compose.foundation.layout.*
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
fun VoltesBikeSection(member: VoltesMember?, serviceMode: Boolean, onNeedLogin: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var state by remember { mutableStateOf(VoltesBikeState(emptyList(), emptyList(), 0.0)) }
    var loading by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var newBikeName by remember { mutableStateOf("") }
    var selectedBikeId by remember { mutableStateOf("") }
    var serviceDate by remember { mutableStateOf(LocalDate.now().toString()) }
    var serviceWork by remember { mutableStateOf("Γενικό σέρβις") }
    var serviceKm by remember { mutableStateOf("") }
    var serviceNotes by remember { mutableStateOf("") }

    suspend fun refresh() {
        val current = member ?: return
        state = withContext(Dispatchers.IO) { VoltesRepository.loadBikeState(context, current.name) }
        if (selectedBikeId.isBlank() || state.bikes.none { it.id == selectedBikeId }) {
            selectedBikeId = state.bikes.firstOrNull { it.isDefault }?.id ?: state.bikes.firstOrNull()?.id.orEmpty()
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
                Text(if (serviceMode) "Ιστορικό σέρβις" else "Τα ποδήλατά μου", color = bikeWhite, fontSize = 19.sp, fontWeight = FontWeight.Bold)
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
            Text(if (serviceMode) "Ιστορικό συντήρησης" else "Πληροφορίες ποδηλάτου", color = bikeWhite, fontSize = 18.sp, fontWeight = FontWeight.Bold)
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
                            if (bike.details.length() > 0) {
                                Divider(color = Color(0xFF304735))
                                Text("Εξαρτήματα και πιέσεις", color = bikeWhite, fontWeight = FontWeight.SemiBold)
                                val keys = listOf("frame" to "Πλαίσιο", "fork" to "Πιρούνι", "wheelset" to "Τροχοί", "tires" to "Ελαστικά", "groupset" to "Ταχύτητες", "brakes" to "Φρένα", "frontBar" to "Πίεση εμπρός", "rearBar" to "Πίεση πίσω")
                                keys.filter { bike.details.has(it.first) }.forEach { (key, label) ->
                                    val value = bike.details.optString(key)
                                    Text("$label: ${if (key.endsWith("Bar")) "$value bar" else value}", color = bikeMuted, fontSize = 12.sp)
                                }
                            } else {
                                Text("Δεν έχουν καταχωριστεί ακόμη εξαρτήματα ή πιέσεις.", color = bikeMuted, fontSize = 12.sp)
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
                            Text("Νέο σέρβις", color = bikeWhite, fontWeight = FontWeight.Bold)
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
                                    action("addService", fields, "Το σέρβις αποθηκεύτηκε.")
                                    serviceNotes = ""
                                    serviceKm = ""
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
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BikeEmpty(label: String) {
    Card(colors = CardDefaults.cardColors(containerColor = bikePanel)) {
        Text(label, color = bikeMuted, modifier = Modifier.fillMaxWidth().padding(16.dp))
    }
}
