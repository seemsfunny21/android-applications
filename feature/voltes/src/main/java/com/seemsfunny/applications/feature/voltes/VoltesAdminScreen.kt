package com.seemsfunny.applications.feature.voltes

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

@Composable
internal fun VoltesAdminScreen(context: Context, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    var pin by remember { mutableStateOf("") }
    var loggedIn by remember { mutableStateOf(VoltesRepository.adminToken(context) != null) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var state by remember { mutableStateOf<JSONObject?>(null) }
    var selectedSport by remember { mutableStateOf("bike") }
    var rateValue by remember { mutableStateOf("") }
    var capValue by remember { mutableStateOf("") }
    var multiplierPeople by remember { mutableStateOf("2") }
    var multiplierValue by remember { mutableStateOf("1.0") }
    var priceItemId by remember { mutableStateOf("") }
    var priceValue by remember { mutableStateOf("") }

    suspend fun refresh() {
        state = withContext(Dispatchers.IO) { VoltesRepository.adminGameAction(context, "admin_state") }
    }
    LaunchedEffect(Unit) {
        if (loggedIn) {
            busy = true
            try { refresh() } catch (e: Exception) { message = e.message ?: "Η συνεδρία έληξε."; loggedIn = false }
            finally { busy = false }
        }
    }

    LaunchedEffect(state, selectedSport) {
        val rates = state?.optJSONArray("rates") ?: JSONArray()
        val rate = (0 until rates.length()).mapNotNull { rates.optJSONObject(it) }.firstOrNull { it.optString("sport") == selectedSport }
        rateValue = rate?.optInt("rate")?.toString().orEmpty()
        capValue = rate?.optInt("daily_cap")?.toString().orEmpty()
    }

    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
        TextButton(onClick = onBack) { Text("← Προφίλ", color = Color(0xFFE1EDFF)) }
        Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF17365F))) {
            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Διαχείριση Ποδηλασίας", color = Color.White, fontWeight = FontWeight.Bold)
                if (!loggedIn) {
                    OutlinedTextField(value = pin, onValueChange = { if (it.length <= 256) pin = it }, label = { Text("PIN διαχειριστή") }, singleLine = true, visualTransformation = PasswordVisualTransformation())
                    Button(enabled = !busy && pin.length in 4..256, onClick = {
                        scope.launch {
                            busy = true
                            try {
                                withContext(Dispatchers.IO) { VoltesRepository.adminLogin(context, pin) }
                                pin = ""; loggedIn = true; refresh(); message = "Η σύνδεση διαχειριστή ολοκληρώθηκε."
                            } catch (e: Exception) { message = e.message ?: "Η σύνδεση απέτυχε." }
                            finally { busy = false }
                        }
                    }) { Text("Σύνδεση διαχειριστή") }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        Button(enabled = !busy, onClick = {
                            scope.launch {
                                busy = true
                                try { refresh(); message = "Τα στοιχεία ενημερώθηκαν." }
                                catch (e: Exception) { message = e.message ?: "Η ανανέωση απέτυχε." }
                                finally { busy = false }
                            }
                        }) { Text("Ανανέωση") }
                        TextButton(enabled = !busy, onClick = {
                            scope.launch {
                                busy = true
                                try { withContext(Dispatchers.IO) { VoltesRepository.adminLogout(context) }; state = null; loggedIn = false; message = "Έγινε αποσύνδεση." }
                                catch (e: Exception) { message = e.message ?: "Η αποσύνδεση απέτυχε." }
                                finally { busy = false }
                            }
                        }) { Text("Έξοδος") }
                    }
                }
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth(), color = Color(0xFF9BCAFF))
                if (message.isNotBlank()) Text(message, color = Color(0xFFE1EDFF), fontSize = MaterialTheme.typography.bodySmall.fontSize)
            }
        }

        if (loggedIn) {
            val members = state?.optJSONArray("pendingMembers") ?: JSONArray()
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF17365F))) {
                Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Αιτήσεις μελών · " + members.length(), color = Color.White, fontWeight = FontWeight.Bold)
                    if (members.length() == 0) Text("Δεν υπάρχουν εκκρεμείς αιτήσεις.", color = Color(0xFFE1EDFF))
                    (0 until members.length()).forEach { index ->
                        val row = members.optJSONObject(index) ?: JSONObject()
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(row.optString("name"), color = Color.White)
                            Button(enabled = !busy, onClick = {
                                scope.launch {
                                    busy = true
                                    try { state = withContext(Dispatchers.IO) { VoltesRepository.adminGameAction(context, "approve_member", JSONObject().put("target", row.optString("id"))) }; message = "Το μέλος εγκρίθηκε." }
                                    catch (e: Exception) { message = e.message ?: "Η έγκριση απέτυχε." }
                                    finally { busy = false }
                                }
                            }) { Text("Έγκριση") }
                        }
                    }
                }
            }

            val activities = state?.optJSONArray("pendingActivities") ?: JSONArray()
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF17365F))) {
                Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text("Εκκρεμείς δραστηριότητες · " + activities.length(), color = Color.White, fontWeight = FontWeight.Bold)
                    (0 until activities.length()).forEach { index ->
                        val row = activities.optJSONObject(index) ?: JSONObject()
                        Text(row.optString("name") + " · " + row.optString("sport") + " · " + row.optDouble("amount") + " · " + row.optString("day"), color = Color(0xFFE1EDFF))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Button(enabled = !busy, onClick = {
                                scope.launch {
                                    busy = true
                                    try { state = withContext(Dispatchers.IO) { VoltesRepository.adminGameAction(context, "approve_activity", JSONObject().put("target", row.optString("id"))) }; message = "Η δραστηριότητα εγκρίθηκε." }
                                    catch (e: Exception) { message = e.message ?: "Η έγκριση απέτυχε." }
                                    finally { busy = false }
                                }
                            }) { Text("Έγκριση") }
                            TextButton(enabled = !busy, onClick = {
                                scope.launch {
                                    busy = true
                                    try { state = withContext(Dispatchers.IO) { VoltesRepository.adminGameAction(context, "reject_activity", JSONObject().put("target", row.optString("id"))) }; message = "Η δραστηριότητα απορρίφθηκε." }
                                    catch (e: Exception) { message = e.message ?: "Η απόρριψη απέτυχε." }
                                    finally { busy = false }
                                }
                            }) { Text("Απόρριψη") }
                        }
                    }
                    if (activities.length() == 0) Text("Δεν υπάρχουν εκκρεμείς δραστηριότητες.", color = Color(0xFFE1EDFF))
                }
            }

            val groups = state?.optJSONArray("pendingGroups") ?: JSONArray()
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF17365F))) {
                Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text("Ομαδικές δραστηριότητες · " + groups.length(), color = Color.White, fontWeight = FontWeight.Bold)
                    (0 until groups.length()).forEach { index ->
                        val row = groups.optJSONObject(index) ?: JSONObject()
                        Text(row.optString("name") + " · " + row.optString("sport") + " · " + row.optDouble("amount") + " · " + row.optString("day"), color = Color(0xFFE1EDFF))
                        Text("Επιβεβαιωμένοι: " + row.optInt("people") + " · Αναμένονται: " + row.optInt("waiting"), color = Color(0xFFE1EDFF), fontSize = MaterialTheme.typography.bodySmall.fontSize)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Button(enabled = !busy && row.optInt("waiting") == 0 && row.optInt("people") > 0, onClick = {
                                scope.launch {
                                    busy = true
                                    try { state = withContext(Dispatchers.IO) { VoltesRepository.adminGameAction(context, "approve_group", JSONObject().put("target", row.optString("id"))) }; message = "Η ομαδική δραστηριότητα εγκρίθηκε." }
                                    catch (e: Exception) { message = e.message ?: "Η έγκριση απέτυχε." }
                                    finally { busy = false }
                                }
                            }) { Text("Έγκριση") }
                            TextButton(enabled = !busy, onClick = {
                                scope.launch {
                                    busy = true
                                    try { state = withContext(Dispatchers.IO) { VoltesRepository.adminGameAction(context, "reject_group", JSONObject().put("target", row.optString("id"))) }; message = "Η ομαδική δραστηριότητα απορρίφθηκε." }
                                    catch (e: Exception) { message = e.message ?: "Η απόρριψη απέτυχε." }
                                    finally { busy = false }
                                }
                            }) { Text("Απόρριψη") }
                        }
                    }
                    if (groups.length() == 0) Text("Δεν υπάρχουν εκκρεμείς ομαδικές δραστηριότητες.", color = Color(0xFFE1EDFF))
                }
            }

            val rates = state?.optJSONArray("rates") ?: JSONArray()
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF17365F))) {
                Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text("Ρυθμίσεις ανταμοιβών", color = Color.White, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        listOf("bike", "run", "walk", "gym", "steps").forEach { sport ->
                            FilterChip(selected = selectedSport == sport, onClick = {
                                selectedSport = sport
                                val rate = (0 until rates.length()).mapNotNull { rates.optJSONObject(it) }.firstOrNull { it.optString("sport") == sport }
                                rateValue = rate?.optInt("rate")?.toString().orEmpty()
                                capValue = rate?.optInt("daily_cap")?.toString().orEmpty()
                            }, label = { Text(sport) })
                        }
                    }
                    val selectedRate = (0 until rates.length()).mapNotNull { rates.optJSONObject(it) }.firstOrNull { it.optString("sport") == selectedSport }
                    Text("Τρέχουσα τιμή: " + (selectedRate?.optInt("rate") ?: 0) + " · όριο: " + (selectedRate?.optInt("daily_cap") ?: 0), color = Color(0xFFE1EDFF))
                    OutlinedTextField(value = rateValue, onValueChange = { rateValue = it }, label = { Text("Μάρκες ανά μονάδα") }, singleLine = true)
                    OutlinedTextField(value = capValue, onValueChange = { capValue = it }, label = { Text("Ημερήσιο όριο") }, singleLine = true)
                    Button(enabled = !busy && rateValue.toIntOrNull()?.let { it in 1..100000 } == true && capValue.toIntOrNull()?.let { it in 1..100000 } == true, onClick = {
                        scope.launch {
                            busy = true
                            try {
                                val p = JSONObject().put("sport", selectedSport).put("rate", rateValue.toInt()).put("cap", capValue.toInt())
                                state = withContext(Dispatchers.IO) { VoltesRepository.adminGameAction(context, "set_rate", p) }
                                message = "Η ανταμοιβή ενημερώθηκε."
                            } catch (e: Exception) { message = e.message ?: "Η ενημέρωση απέτυχε." }
                            finally { busy = false }
                        }
                    }) { Text("Αποθήκευση ανταμοιβής") }
                }
            }

            val multipliers = state?.optJSONArray("multipliers") ?: JSONArray()
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF17365F))) {
                Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text("Πολλαπλασιαστές ομάδας", color = Color.White, fontWeight = FontWeight.Bold)
                    (0 until multipliers.length()).forEach { index ->
                        val row = multipliers.optJSONObject(index) ?: JSONObject()
                        Text(row.optInt("people").toString() + " άτομα · x" + row.optDouble("multiplier"), color = Color(0xFFE1EDFF))
                    }
                    OutlinedTextField(value = multiplierPeople, onValueChange = { multiplierPeople = it }, label = { Text("Αριθμός συμμετεχόντων") }, singleLine = true)
                    OutlinedTextField(value = multiplierValue, onValueChange = { multiplierValue = it }, label = { Text("Πολλαπλασιαστής") }, singleLine = true)
                    Button(enabled = !busy && multiplierPeople.toIntOrNull()?.let { it in 2..50 } == true && multiplierValue.toDoubleOrNull()?.let { it in 0.1..10.0 } == true, onClick = {
                        scope.launch {
                            busy = true
                            try {
                                val p = JSONObject().put("people", multiplierPeople.toInt()).put("multiplier", multiplierValue.toDouble())
                                state = withContext(Dispatchers.IO) { VoltesRepository.adminGameAction(context, "set_multiplier", p) }
                                message = "Ο πολλαπλασιαστής ενημερώθηκε."
                            } catch (e: Exception) { message = e.message ?: "Η ενημέρωση απέτυχε." }
                            finally { busy = false }
                        }
                    }) { Text("Αποθήκευση πολλαπλασιαστή") }
                }
            }

            val catalog = state?.optJSONArray("catalog") ?: JSONArray()
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF17365F))) {
                Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text("Τιμές καταστήματος", color = Color.White, fontWeight = FontWeight.Bold)
                    (0 until catalog.length()).forEach { index ->
                        val item = catalog.optJSONObject(index) ?: JSONObject()
                        Text(item.optString("name") + " · " + item.optInt("price") + " 🪙 · id: " + item.optString("id"), color = Color(0xFFE1EDFF), fontSize = MaterialTheme.typography.bodySmall.fontSize)
                    }
                    OutlinedTextField(value = priceItemId, onValueChange = { priceItemId = it }, label = { Text("ID αντικειμένου") }, singleLine = true)
                    OutlinedTextField(value = priceValue, onValueChange = { priceValue = it }, label = { Text("Νέα τιμή") }, singleLine = true)
                    Button(enabled = !busy && priceItemId.isNotBlank() && priceValue.toIntOrNull()?.let { it >= 0 } == true, onClick = {
                        scope.launch {
                            busy = true
                            try {
                                state = withContext(Dispatchers.IO) { VoltesRepository.adminGameAction(context, "set_price", JSONObject().put("item", priceItemId.trim()).put("price", priceValue.toInt())) }
                                message = "Η τιμή ενημερώθηκε."
                            } catch (e: Exception) { message = e.message ?: "Η ενημέρωση απέτυχε." }
                            finally { busy = false }
                        }
                    }) { Text("Αποθήκευση τιμής") }
                }
            }
        }
    }
}
