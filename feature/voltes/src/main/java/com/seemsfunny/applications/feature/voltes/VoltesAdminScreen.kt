package com.seemsfunny.applications.feature.voltes

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import java.time.LocalDate
import java.util.UUID

@Composable
internal fun VoltesAdminScreen(context: Context, onBack: () -> Unit, theme: String = "blue", modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    val adminPanel = when (theme) { "green" -> Color(0xFF204D32); "white" -> Color.White; "black" -> Color(0xFF191919); else -> Color(0xFF17365F) }
    val adminText = when (theme) { "green" -> Color(0xFFE2F5E8); "white" -> Color(0xFF415970); "black" -> Color(0xFFDDDDDD); else -> Color(0xFFE1EDFF) }
    val adminAccent = when (theme) { "green" -> Color(0xFF267E45); "white" -> Color(0xFF1F64A9); "black" -> Color(0xFF424242); else -> Color(0xFF307DDD) }
    val adminForeground = if (theme == "white") Color(0xFF17283B) else Color.White
    var pin by remember { mutableStateOf("") }
    var loggedIn by remember { mutableStateOf(VoltesRepository.adminToken(context) != null) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var state by remember { mutableStateOf<JSONObject?>(null) }
    var rideState by remember { mutableStateOf<JSONObject?>(null) }
    var trashItems by remember { mutableStateOf(JSONArray()) }
    var editingRideId by remember { mutableStateOf("") }
    var rideDate by remember { mutableStateOf(LocalDate.now().plusDays(1).toString()) }
    var rideTime by remember { mutableStateOf("09:00") }
    var rideTitle by remember { mutableStateOf("Ποδηλατική βόλτα") }
    var ridePlace by remember { mutableStateOf("") }
    var rideKm by remember { mutableStateOf("") }
    var rideRouteType by remember { mutableStateOf("flat") }
    var rideTemplateId by remember { mutableStateOf("") }
    var routeName by remember { mutableStateOf("") }
    var routePoints by remember { mutableStateOf("") }
    var routeType by remember { mutableStateOf("flat") }
    var routeKm by remember { mutableStateOf("") }
    var editingRouteId by remember { mutableStateOf("") }
    var riderName by remember { mutableStateOf("") }
    var riderIsMember by remember { mutableStateOf(true) }
    var historicalDate by remember { mutableStateOf(LocalDate.now().minusDays(1).toString()) }
    var historicalTime by remember { mutableStateOf("09:00") }
    var historicalTitle by remember { mutableStateOf("Ιστορική βόλτα") }
    var historicalKm by remember { mutableStateOf("") }
    var historicalMinutes by remember { mutableStateOf("") }
    var editingCompletedRideId by remember { mutableStateOf("") }
    var historicalRouteType by remember { mutableStateOf("flat") }
    var historicalPoints by remember { mutableStateOf("") }
    var historicalTemplateId by remember { mutableStateOf("") }
    val historicalAttendees = remember { mutableStateListOf<String>() }
    var selectedSport by remember { mutableStateOf("bike") }
    var rateValue by remember { mutableStateOf("") }
    var capValue by remember { mutableStateOf("") }
    var multiplierPeople by remember { mutableStateOf("2") }
    var multiplierValue by remember { mutableStateOf("1.0") }
    var priceItemId by remember { mutableStateOf("") }
    var priceValue by remember { mutableStateOf("") }
    var rewardFactor by remember { mutableStateOf("1.00") }
    var paceFactor by remember { mutableStateOf("1.00") }
    var economyPreview by remember { mutableStateOf<JSONObject?>(null) }
    var seasonState by remember { mutableStateOf<JSONObject?>(null) }
    var finishRideId by remember { mutableStateOf("") }
    var finishKm by remember { mutableStateOf("") }
    var finishSpeed by remember { mutableStateOf("") }
    var finishElevation by remember { mutableStateOf("0") }
    var finishMovingTime by remember { mutableStateOf("") }
    var finishStrava by remember { mutableStateOf("") }
    var finishNotes by remember { mutableStateOf("") }
    val finishAttendees = remember { mutableStateListOf<String>() }
    val finishSlowed = remember { mutableStateListOf<String>() }
    var confirmDeleteRideId by remember { mutableStateOf("") }

    suspend fun refresh() {
        val result = withContext(Dispatchers.IO) {
            Pair(
                VoltesRepository.adminGameAction(context, "admin_state"),
                VoltesRepository.adminRideAction(context, "state")
            )
        }
        state = result.first
        rideState = result.second
    }

    suspend fun refreshTrash() {
        val result = withContext(Dispatchers.IO) { VoltesRepository.adminRideAction(context, "trashList") }
        trashItems = result.optJSONArray("items") ?: JSONArray()
    }

    val backupExportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch {
            busy = true
            try {
                val backup = withContext(Dispatchers.IO) { VoltesRepository.adminRideAction(context, "backupExport").optJSONObject("backup") ?: throw IllegalStateException("Δεν δημιουργήθηκε αντίγραφο.") }
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { it.write(backup.toString().toByteArray(Charsets.UTF_8)) }
                        ?: throw IllegalStateException("Δεν ήταν δυνατή η εγγραφή του αρχείου.")
                }
                message = "Το αντίγραφο ασφαλείας αποθηκεύτηκε."
            } catch (e: Exception) { message = e.message ?: "Η εξαγωγή απέτυχε." }
            finally { busy = false }
        }
    }

    val backupImportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            busy = true
            try {
                val backup = withContext(Dispatchers.IO) {
                    val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: throw IllegalStateException("Δεν ήταν δυνατή η ανάγνωση του αρχείου.")
                    require(bytes.size <= 5 * 1024 * 1024) { "Το αρχείο υπερβαίνει τα 5 MB." }
                    JSONObject(String(bytes, Charsets.UTF_8)).let { root -> root.optJSONObject("backup") ?: root }
                }
                state = withContext(Dispatchers.IO) { VoltesRepository.adminRideAction(context, "backupRestore", JSONObject().put("backup", backup)) }
                refresh()
                message = "Η επαναφορά ολοκληρώθηκε."
            } catch (e: Exception) { message = e.message ?: "Η επαναφορά ακυρώθηκε." }
            finally { busy = false }
        }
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
                Text("Διαχείριση Ποδηλασίας", color = adminForeground, fontWeight = FontWeight.Bold)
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
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth(), color = adminAccent)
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

            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF17365F))) {
                Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text("Κατάλογος ποδηλατών", color = Color.White, fontWeight = FontWeight.Bold)
                    OutlinedTextField(value = riderName, onValueChange = { riderName = it }, label = { Text("Νέος ποδηλάτης") }, singleLine = true)
                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Checkbox(checked = riderIsMember, onCheckedChange = { riderIsMember = it })
                        Text("Μέλος ομάδας", color = Color(0xFFE1EDFF))
                    }
                    Button(enabled = !busy && riderName.trim().length >= 2, onClick = {
                        scope.launch {
                            busy = true
                            try {
                                withContext(Dispatchers.IO) { VoltesRepository.adminRideAction(context, "addRider", JSONObject().put("name", riderName.trim()).put("member", riderIsMember)) }
                                riderName = ""; refresh(); message = "Ο ποδηλάτης προστέθηκε."
                            } catch (e: Exception) { message = e.message ?: "Η προσθήκη απέτυχε." }
                            finally { busy = false }
                        }
                    }) { Text("Προσθήκη ποδηλάτη") }
                    val riders = rideState?.optJSONArray("riders") ?: JSONArray()
                    (0 until riders.length()).forEach { index ->
                        val rider = riders.optJSONObject(index) ?: JSONObject()
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column {
                                Text(rider.optString("name"), color = Color.White, fontWeight = FontWeight.SemiBold)
                                Text(if (rider.optBoolean("member")) "Μέλος" else "Επισκέπτης", color = Color(0xFFE1EDFF), style = MaterialTheme.typography.bodySmall)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                TextButton(enabled = !busy, onClick = {
                                    scope.launch {
                                        busy = true
                                        try { withContext(Dispatchers.IO) { VoltesRepository.adminRideAction(context, "toggleMember", JSONObject().put("id", rider.optString("id"))) }; refresh(); message = "Η ιδιότητα μέλους ενημερώθηκε." }
                                        catch (e: Exception) { message = e.message ?: "Η αλλαγή απέτυχε." }
                                        finally { busy = false }
                                    }
                                }) { Text("Μέλος") }
                                TextButton(enabled = !busy, onClick = {
                                    scope.launch {
                                        busy = true
                                        try { withContext(Dispatchers.IO) { VoltesRepository.adminRideAction(context, "deleteRider", JSONObject().put("id", rider.optString("id"))) }; refresh(); message = "Ο ποδηλάτης διαγράφηκε." }
                                        catch (e: Exception) { message = e.message ?: "Η διαγραφή απέτυχε." }
                                        finally { busy = false }
                                    }
                                }) { Text("Διαγραφή", color = Color(0xFFFFB4B4)) }
                            }
                        }
                    }
                }
            }

            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF17365F))) {
                Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text("Προγραμματισμένες βόλτες · " + (rideState?.optJSONArray("rides")?.length() ?: 0), color = Color.White, fontWeight = FontWeight.Bold)
                    OutlinedTextField(value = rideTitle, onValueChange = { rideTitle = it }, label = { Text("Τίτλος") }, singleLine = true)
                    OutlinedTextField(value = rideDate, onValueChange = { rideDate = it }, label = { Text("Ημερομηνία YYYY-MM-DD") }, singleLine = true)
                    OutlinedTextField(value = rideTime, onValueChange = { rideTime = it }, label = { Text("Ώρα HH:MM") }, singleLine = true)
                    OutlinedTextField(value = ridePlace, onValueChange = { ridePlace = it }, label = { Text("Σημείο συνάντησης") }, singleLine = true)
                    OutlinedTextField(value = rideKm, onValueChange = { rideKm = it }, label = { Text("Εκτιμώμενα χιλιόμετρα") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        listOf("flat", "mixed", "mountain").forEach { type ->
                            FilterChip(selected = rideRouteType == type, onClick = { rideRouteType = type }, label = { Text(type) })
                        }
                    }
                    val routeTemplates = rideState?.optJSONArray("templates") ?: JSONArray()
                    if (routeTemplates.length() > 0) {
                        Text("Πρότυπη διαδρομή", color = Color(0xFFE1EDFF), style = MaterialTheme.typography.bodySmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            TextButton(onClick = { rideTemplateId = "" }) { Text("Χωρίς πρότυπο") }
                            (0 until routeTemplates.length()).forEach { index ->
                                val route = routeTemplates.optJSONObject(index) ?: JSONObject()
                                FilterChip(selected = rideTemplateId == route.optString("id"), onClick = { rideTemplateId = route.optString("id"); rideRouteType = route.optString("route_type") }, label = { Text(route.optString("name")) })
                            }
                        }
                    }
                    Button(enabled = !busy && rideTitle.trim().length >= 2 && ridePlace.trim().length >= 2 && runCatching { LocalDate.parse(rideDate) }.isSuccess && Regex("^([01]\\d|2[0-3]):[0-5]\\d$").matches(rideTime) && (rideKm.isBlank() || rideKm.toDoubleOrNull()?.let { it in 0.1..1000.0 } == true), onClick = {
                        scope.launch {
                            busy = true
                            try {
                                val p = JSONObject().put("title", rideTitle.trim()).put("date", rideDate).put("time", rideTime).put("place", ridePlace.trim()).put("estimate", rideKm.toDoubleOrNull() ?: JSONObject.NULL).put("routeType", rideRouteType).put("routeTemplateId", if (rideTemplateId.isBlank()) JSONObject.NULL else rideTemplateId)
                                val action = if (editingRideId.isBlank()) "create" else "editPlannedRide"
                                if (editingRideId.isNotBlank()) p.put("id", editingRideId).put("keepRoute", rideTemplateId.isBlank())
                                withContext(Dispatchers.IO) { VoltesRepository.adminRideAction(context, action, p) }
                                refresh(); editingRideId = ""; message = if (action == "create") "Η βόλτα δημιουργήθηκε." else "Η βόλτα ενημερώθηκε."
                            } catch (e: Exception) { message = e.message ?: "Η δημιουργία απέτυχε." }
                            finally { busy = false }
                        }
                    }) { Text(if (editingRideId.isBlank()) "Δημιουργία βόλτας" else "Ενημέρωση βόλτας") }
                    if (finishRideId.isNotBlank()) {
                        Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF102B4C))) {
                            Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                Text("Ολοκλήρωση βόλτας", color = Color.White, fontWeight = FontWeight.Bold)
                                OutlinedTextField(value = finishKm, onValueChange = { finishKm = it }, label = { Text("Πραγματική απόσταση (km)") }, singleLine = true)
                                OutlinedTextField(value = finishSpeed, onValueChange = { finishSpeed = it }, label = { Text("Κοινή μέση ταχύτητα (km/h)") }, singleLine = true)
                                OutlinedTextField(value = finishElevation, onValueChange = { finishElevation = it }, label = { Text("Υψομετρική ανάβαση (m)") }, singleLine = true)
                                OutlinedTextField(value = finishMovingTime, onValueChange = { finishMovingTime = it }, label = { Text("Χρόνος κίνησης (ώρες:λεπτά, π.χ. 1:40)") }, singleLine = true)
                                OutlinedTextField(value = finishStrava, onValueChange = { finishStrava = it }, label = { Text("Σύνδεσμος Strava (προαιρετικά)") }, singleLine = true)
                                OutlinedTextField(value = finishNotes, onValueChange = { if (it.length <= 2000) finishNotes = it }, label = { Text("Ιδιωτική παρατήρηση Admin") }, minLines = 2)
                                val ride = (0 until (rideState?.optJSONArray("rides")?.length() ?: 0))
                                    .mapNotNull { rideState?.optJSONArray("rides")?.optJSONObject(it) }
                                    .firstOrNull { it.optString("id") == finishRideId }
                                val signups = ride?.optJSONArray("signups") ?: JSONArray()
                                val riders = rideState?.optJSONArray("riders") ?: JSONArray()
                                val eligible = buildList {
                                    (0 until signups.length()).forEach { i -> signups.optJSONObject(i)?.optString("name")?.takeIf { it.isNotBlank() }?.let { add(it) } }
                                    (0 until riders.length()).forEach { i -> riders.optJSONObject(i)?.optString("name")?.takeIf { it.isNotBlank() }?.let { add(it) } }
                                }.distinct()
                                Text("Πραγματικοί συμμετέχοντες", color = Color(0xFFE1EDFF), fontWeight = FontWeight.SemiBold)
                                eligible.forEach { person ->
                                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                                        Checkbox(checked = person in finishAttendees, onCheckedChange = { checked ->
                                            if (checked && person !in finishAttendees) finishAttendees.add(person)
                                            if (!checked) { finishAttendees.remove(person); finishSlowed.remove(person) }
                                        })
                                        Text(person, color = Color(0xFFE1EDFF))
                                    }
                                }
                                Text("Ποιος δυσκολεύτηκε να ακολουθήσει;", color = Color(0xFFE1EDFF), fontWeight = FontWeight.SemiBold)
                                finishAttendees.forEach { person ->
                                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                                        Checkbox(checked = person in finishSlowed, onCheckedChange = { checked ->
                                            if (checked && person !in finishSlowed) finishSlowed.add(person)
                                            if (!checked) finishSlowed.remove(person)
                                        })
                                        Text(person, color = Color(0xFFE1EDFF))
                                    }
                                }
                                val kmValue = finishKm.toDoubleOrNull()
                                val speedValue = finishSpeed.toDoubleOrNull()
                                val elevationValue = finishElevation.toIntOrNull()
                                val timeMatch = Regex("^([0-9]{1,3}):([0-5][0-9])$").matchEntire(finishMovingTime.trim())
                                val minutes = timeMatch?.groupValues?.get(1)?.toIntOrNull()?.times(60)
                                    ?.plus(timeMatch.groupValues[2].toIntOrNull() ?: 0)
                                val stravaValid = finishStrava.isBlank() || runCatching {
                                    val uri = java.net.URI(finishStrava.trim())
                                    uri.scheme == "https" && uri.host in setOf("strava.com", "www.strava.com") &&
                                        uri.userInfo == null && (uri.port == -1 || uri.port == 443)
                                }.getOrDefault(false)
                                val valid = kmValue != null && kmValue in 0.1..1000.0 &&
                                    speedValue != null && speedValue in 1.0..100.0 &&
                                    elevationValue != null && elevationValue in 0..50000 &&
                                    minutes != null && minutes > 0 && finishAttendees.isNotEmpty() &&
                                    finishSlowed.all { it in finishAttendees } &&
                                    finishNotes.length <= 2000 && stravaValid
                                Button(enabled = !busy && valid, onClick = {
                                    scope.launch {
                                        busy = true
                                        try {
                                            val payload = JSONObject()
                                                .put("id", finishRideId)
                                                .put("km", kmValue!!)
                                                .put("speed", speedValue!!)
                                                .put("elevationGain", elevationValue!!)
                                                .put("movingMinutes", minutes!!)
                                                .put("attendees", JSONArray().apply { finishAttendees.forEach { put(it) } })
                                                .put("slowed", JSONArray().apply { finishSlowed.forEach { put(it) } })
                                                .put("slowdownNotes", finishNotes.trim())
                                                .put("strava", finishStrava.trim())
                                            withContext(Dispatchers.IO) { VoltesRepository.adminRideAction(context, "finish", payload) }
                                            finishRideId = ""; finishAttendees.clear(); finishSlowed.clear()
                                            finishKm = ""; finishSpeed = ""; finishElevation = "0"; finishMovingTime = ""; finishStrava = ""; finishNotes = ""
                                            refresh(); message = "Η βόλτα ολοκληρώθηκε και μεταφέρθηκε στο ιστορικό."
                                        } catch (e: Exception) { message = e.message ?: "Η ολοκλήρωση απέτυχε." }
                                        finally { busy = false }
                                    }
                                }) { Text("Αποθήκευση στο ιστορικό") }
                                TextButton(enabled = !busy, onClick = { finishRideId = "" }) { Text("Ακύρωση") }
                            }
                        }
                    }
                    val rides = rideState?.optJSONArray("rides") ?: JSONArray()
                    (0 until rides.length()).forEach { index ->
                        val ride = rides.optJSONObject(index) ?: JSONObject()
                        if (!ride.optBoolean("done")) {
                            Text(ride.optString("title") + " · " + ride.optString("date") + " " + ride.optString("time") + " · " + ride.optString("place"), color = Color(0xFFE1EDFF))
                            TextButton(enabled = !busy, onClick = {
                                editingRideId = ride.optString("id")
                                rideTitle = ride.optString("title")
                                rideDate = ride.optString("date")
                                rideTime = ride.optString("time")
                                ridePlace = ride.optString("place")
                                rideKm = ride.optString("estimate")
                                rideRouteType = ride.optString("route_type", "flat")
                                rideTemplateId = ride.optString("route_template_id")
                                message = "Επεξεργασία προγραμματισμένης βόλτας."
                            }) { Text("Επεξεργασία βόλτας") }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Button(enabled = !busy, onClick = {
                                    finishRideId = ride.optString("id")
                                    finishKm = ride.optString("estimate")
                                    finishSpeed = ""; finishElevation = "0"; finishMovingTime = ""; finishStrava = ""; finishNotes = ""
                                    finishAttendees.clear(); finishSlowed.clear()
                                    val signups = ride.optJSONArray("signups") ?: JSONArray()
                                    (0 until signups.length()).forEach { i ->
                                        val n = signups.optJSONObject(i)?.optString("name").orEmpty()
                                        if (n.isNotBlank() && n !in finishAttendees) finishAttendees.add(n)
                                    }
                                    message = "Συμπλήρωσε τα πραγματικά στοιχεία ολοκλήρωσης."
                                }) { Text("Ολοκλήρωση") }
                                TextButton(enabled = !busy, onClick = { confirmDeleteRideId = ride.optString("id") }) {
                                    Text("Διαγραφή", color = Color(0xFFFFB4B4))
                                }
                            }
                        }
                    }
                }
            }

            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF17365F))) {
                Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text("Προσθήκη ιστορικής βόλτας", color = Color.White, fontWeight = FontWeight.Bold)
                    OutlinedTextField(value = historicalTitle, onValueChange = { historicalTitle = it }, label = { Text("Τίτλος διαδρομής") }, singleLine = true)
                    OutlinedTextField(value = historicalDate, onValueChange = { historicalDate = it }, label = { Text("Ημερομηνία YYYY-MM-DD") }, singleLine = true)
                    OutlinedTextField(value = historicalTime, onValueChange = { historicalTime = it }, label = { Text("Ώρα HH:MM") }, singleLine = true)
                    OutlinedTextField(value = historicalKm, onValueChange = { historicalKm = it }, label = { Text("Χιλιόμετρα") }, singleLine = true)
                    OutlinedTextField(value = historicalMinutes, onValueChange = { historicalMinutes = it }, label = { Text("Χρόνος κίνησης σε λεπτά") }, singleLine = true)
                    Text("Συμμετέχοντες", color = Color(0xFFE1EDFF), fontWeight = FontWeight.SemiBold)
                    val historicalRiders = rideState?.optJSONArray("riders") ?: JSONArray()
                    (0 until historicalRiders.length()).forEach { index ->
                        val rider = historicalRiders.optJSONObject(index) ?: JSONObject()
                        val name = rider.optString("name")
                        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                            Checkbox(checked = historicalAttendees.contains(name), onCheckedChange = { checked ->
                                if (checked && !historicalAttendees.contains(name)) historicalAttendees.add(name)
                                if (!checked) historicalAttendees.remove(name)
                            })
                            Text(name, color = Color(0xFFE1EDFF))
                        }
                    }
                    val kmValue = historicalKm.toDoubleOrNull()
                    val minuteValue = historicalMinutes.toIntOrNull()
                    val historicDay = runCatching { LocalDate.parse(historicalDate) }.getOrNull()
                    val validHistoricalTiming = historicDay != null && historicDay >= LocalDate.parse("2000-01-01") && historicDay <= LocalDate.now() && Regex("^([01]\\d|2[0-3]):[0-5]\\d$").matches(historicalTime)
                    val validHistoricalNumbers = kmValue != null && kmValue in 0.1..1000.0 && minuteValue != null && minuteValue in 1..59999
                    OutlinedTextField(value = historicalPoints, onValueChange = { historicalPoints = it }, label = { Text("Σημεία διαδρομής (κόμμα)") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        listOf("flat", "mixed", "mountain").forEach { type ->
                            FilterChip(selected = historicalRouteType == type, onClick = { historicalRouteType = type }, label = { Text(type) })
                        }
                    }
                    Button(enabled = !busy && historicalTitle.trim().length >= 2 && historicalAttendees.isNotEmpty() && (editingCompletedRideId.isNotBlank() || (validHistoricalTiming && validHistoricalNumbers)) && (historicalPoints.isBlank() || historicalPoints.split(",").map { it.trim() }.count { it.length >= 2 } in 2..6), onClick = {
                        scope.launch {
                            busy = true
                            try {
                                val attendees = JSONArray().apply { historicalAttendees.forEach { put(it) } }
                                if (editingCompletedRideId.isBlank()) {
                                    val speed = kmValue!! * 60.0 / minuteValue!!
                                    val p = JSONObject().put("date", historicalDate).put("time", historicalTime).put("title", historicalTitle.trim())
                                        .put("km", kmValue).put("speed", speed).put("movingMinutes", minuteValue)
                                        .put("attendees", attendees).put("slowed", JSONArray()).put("strava", false).put("elevationGain", 0).put("slowdownNotes", "")
                                    withContext(Dispatchers.IO) { VoltesRepository.adminRideAction(context, "addHistoricalRide", p) }
                                    message = "Η ιστορική βόλτα προστέθηκε."
                                } else {
                                    val points = JSONArray().apply { historicalPoints.split(",").map { it.trim() }.filter { it.length >= 2 }.forEach { put(it) } }
                                    val p = JSONObject().put("id", editingCompletedRideId).put("title", historicalTitle.trim())
                                        .put("attendees", attendees).put("points", points).put("routeType", historicalRouteType)
                                         .put("routeTemplateId", if (historicalTemplateId.isBlank()) JSONObject.NULL else historicalTemplateId)
                                    withContext(Dispatchers.IO) { VoltesRepository.adminRideAction(context, "editCompletedRide", p) }
                                    message = "Η ολοκληρωμένη βόλτα ενημερώθηκε."
                                }
                                historicalAttendees.clear(); historicalKm = ""; historicalMinutes = ""; historicalPoints = ""; editingCompletedRideId = ""
                                refresh()
                            } catch (e: Exception) { message = e.message ?: "Η καταχώριση απέτυχε." }
                            finally { busy = false }
                        }
                    }) { Text(if (editingCompletedRideId.isBlank()) "Προσθήκη στο ιστορικό" else "Ενημέρωση ιστορικής βόλτας") }
                }
            }

            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF17365F))) {
                Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Ολοκληρωμένες βόλτες", color = Color.White, fontWeight = FontWeight.Bold)
                    val completedRides = rideState?.optJSONArray("rides") ?: JSONArray()
                    (0 until completedRides.length()).forEach { index ->
                        val ride = completedRides.optJSONObject(index) ?: JSONObject()
                        if (ride.optBoolean("done")) {
                            Text(ride.optString("title") + " · " + ride.optString("date") + " · " + ride.optDouble("km") + " km", color = Color(0xFFE1EDFF))
                            TextButton(enabled = !busy, onClick = {
                                editingCompletedRideId = ride.optString("id")
                                historicalTitle = ride.optString("title")
                                historicalDate = ride.optString("date")
                                historicalTime = ride.optString("time")
                                historicalKm = ride.optString("km")
                                historicalMinutes = ride.optString("moving_minutes")
                                historicalRouteType = ride.optString("route_type", "flat")
                                historicalTemplateId = ride.optString("route_template_id")
                                val points = ride.optJSONArray("route_points") ?: JSONArray()
                                historicalPoints = (0 until points.length()).map { points.optString(it) }.joinToString(", ")
                                historicalAttendees.clear()
                                val attendees = ride.optJSONArray("attendees") ?: JSONArray()
                                (0 until attendees.length()).forEach { historicalAttendees.add(attendees.optString(it)) }
                                message = "Επεξεργασία ολοκληρωμένης βόλτας."
                            }) { Text("Επεξεργασία ολοκληρωμένης") }
                            TextButton(enabled = !busy, onClick = { confirmDeleteRideId = ride.optString("id") }) {
                                Text("Διαγραφή ολοκληρωμένης", color = Color(0xFFFFB4B4))
                            }
                        }
                    }
                }
            }

            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF17365F))) {
                Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text("Στατιστικά ποδηλατών", color = Color.White, fontWeight = FontWeight.Bold)
                    val completed = (0 until (rideState?.optJSONArray("rides")?.length() ?: 0))
                        .mapNotNull { rideState?.optJSONArray("rides")?.optJSONObject(it) }
                        .filter { it.optBoolean("done") }
                    val ridersForStats = rideState?.optJSONArray("riders") ?: JSONArray()
                    val rows = (0 until ridersForStats.length()).mapNotNull { ridersForStats.optJSONObject(it) }
                        .map { rider ->
                            val riderName = rider.optString("name")
                            val ridesForPerson = completed.filter { ride ->
                                val attendees = ride.optJSONArray("attendees") ?: JSONArray()
                                (0 until attendees.length()).any { attendees.optString(it) == riderName }
                            }
                            val km = ridesForPerson.sumOf { it.optDouble("km", 0.0) }
                            val elevation = ridesForPerson.sumOf { it.optDouble("elevation_gain", it.optDouble("elevationGain", 0.0)) }
                            val moving = ridesForPerson.sumOf { it.optInt("moving_minutes", 0) }
                            Triple(riderName, ridesForPerson.size, km) to Pair(elevation, moving)
                        }.sortedByDescending { it.first.third }
                    if (rows.isEmpty()) Text("Δεν υπάρχουν ακόμη στοιχεία ποδηλατών.", color = Color(0xFFE1EDFF))
                    rows.forEachIndexed { index, row ->
                        val (name, count, km) = row.first
                        val (elevation, moving) = row.second
                        Text("${index + 1}. $name", color = Color.White, fontWeight = FontWeight.SemiBold)
                        Text("$count βόλτες · ${"%.1f".format(java.util.Locale.US, km)} km · ${elevation.toInt()} m ανάβαση · ${moving / 60}:${(moving % 60).toString().padStart(2, '0')} χρόνος κίνησης", color = Color(0xFFE1EDFF), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF17365F))) {
                Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text("Αποθηκευμένες διαδρομές", color = Color.White, fontWeight = FontWeight.Bold)
                    OutlinedTextField(value = routeName, onValueChange = { routeName = it }, label = { Text("Όνομα διαδρομής") }, singleLine = true)
                    OutlinedTextField(value = routePoints, onValueChange = { routePoints = it }, label = { Text("Σημεία · χωρισμένα με κόμμα") }, minLines = 2)
                    OutlinedTextField(value = routeKm, onValueChange = { routeKm = it }, label = { Text("Εκτιμώμενα χιλιόμετρα") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        listOf("flat", "mixed", "mountain").forEach { type ->
                            FilterChip(selected = routeType == type, onClick = { routeType = type }, label = { Text(type) })
                        }
                    }
                    Button(enabled = !busy && routeName.trim().length >= 2 && routePoints.split(",").map { it.trim() }.count { it.length >= 2 } in 2..6 && routeKm.toDoubleOrNull()?.let { it in 0.1..1000.0 } == true, onClick = {
                        scope.launch {
                            busy = true
                            try {
                                val points = JSONArray().apply { routePoints.split(",").map { it.trim() }.filter { it.length >= 2 }.forEach { put(it) } }
                                val p = JSONObject().put("name", routeName.trim()).put("routeType", routeType).put("points", points).put("estimate", routeKm.toDouble())
                                val action = if (editingRouteId.isBlank()) "saveRoute" else "editRoute"
                                if (editingRouteId.isNotBlank()) p.put("id", editingRouteId)
                                withContext(Dispatchers.IO) { VoltesRepository.adminRideAction(context, action, p) }
                                refresh(); routeName = ""; routePoints = ""; routeKm = ""; editingRouteId = ""; message = "Η διαδρομή αποθηκεύτηκε."
                            } catch (e: Exception) { message = e.message ?: "Η αποθήκευση απέτυχε." }
                            finally { busy = false }
                        }
                    }) { Text(if (editingRouteId.isBlank()) "Αποθήκευση διαδρομής" else "Ενημέρωση διαδρομής") }
                    val templates = rideState?.optJSONArray("templates") ?: JSONArray()
                    (0 until templates.length()).forEach { index ->
                        val template = templates.optJSONObject(index) ?: JSONObject()
                        Text(template.optString("name") + " · " + template.optString("route_type") + " · " + template.optDouble("estimate") + " km", color = Color(0xFFE1EDFF))
                        TextButton(enabled = !busy, onClick = {
                            editingRouteId = template.optString("id")
                            routeName = template.optString("name")
                            routeType = template.optString("route_type")
                            routeKm = template.optString("estimate")
                            val points = template.optJSONArray("points") ?: JSONArray()
                            routePoints = (0 until points.length()).map { points.optString(it) }.joinToString(", ")
                            message = "Επεξεργασία αποθηκευμένης διαδρομής."
                        }) { Text("Επεξεργασία") }
                        TextButton(enabled = !busy, onClick = {
                            scope.launch {
                                busy = true
                                try { withContext(Dispatchers.IO) { VoltesRepository.adminRideAction(context, "deleteRoute", JSONObject().put("id", template.optString("id"))) }; refresh(); message = "Η διαδρομή διαγράφηκε." }
                                catch (e: Exception) { message = e.message ?: "Η διαγραφή απέτυχε." }
                                finally { busy = false }
                            }
                        }) { Text("Διαγραφή") }
                    }
                }
            }

            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF17365F))) {
                Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text("Κάδος διαγραφών · " + trashItems.length(), color = Color.White, fontWeight = FontWeight.Bold)
                    Button(enabled = !busy, onClick = {
                        scope.launch {
                            busy = true
                            try { refreshTrash(); message = "Ο κάδος ενημερώθηκε." }
                            catch (e: Exception) { message = e.message ?: "Δεν φορτώθηκε ο κάδος." }
                            finally { busy = false }
                        }
                    }) { Text("Φόρτωση κάδου") }
                    (0 until trashItems.length()).forEach { index ->
                        val item = trashItems.optJSONObject(index) ?: JSONObject()
                        Text(item.optString("label") + " · " + item.optString("kind"), color = Color(0xFFE1EDFF))
                        TextButton(enabled = !busy, onClick = {
                            scope.launch {
                                busy = true
                                try {
                                    withContext(Dispatchers.IO) { VoltesRepository.adminRideAction(context, "trashRestore", JSONObject().put("id", item.optString("id"))) }
                                    refreshTrash(); refresh(); message = "Η εγγραφή επαναφέρθηκε."
                                } catch (e: Exception) { message = e.message ?: "Η επαναφορά απέτυχε." }
                                finally { busy = false }
                            }
                        }) { Text("Επαναφορά") }
                    }
                }
            }

            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF17365F))) {
                Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text("Οικονομία · προεπισκόπηση αλλαγών", color = Color.White, fontWeight = FontWeight.Bold)
                    OutlinedTextField(value = rewardFactor, onValueChange = { rewardFactor = it }, label = { Text("Συντελεστής ανταμοιβών 0.50–3.00") }, singleLine = true)
                    OutlinedTextField(value = paceFactor, onValueChange = { paceFactor = it }, label = { Text("Συντελεστής τιμών 1.00–3.00") }, singleLine = true)
                    Button(enabled = !busy && rewardFactor.toDoubleOrNull()?.let { it in 0.5..3.0 } == true && rewardFactor.substringAfter('.', "").length <= 2 && paceFactor.toDoubleOrNull()?.let { it in 1.0..3.0 } == true && paceFactor.substringAfter('.', "").length <= 2, onClick = {
                        scope.launch {
                            busy = true
                            try {
                                economyPreview = withContext(Dispatchers.IO) {
                                    VoltesRepository.adminGameAction(context, "economy_plan", JSONObject().put("reward", rewardFactor.toDouble()).put("pace", paceFactor.toDouble()))
                                }
                                message = "Η προεπισκόπηση δημιουργήθηκε. Δεν άλλαξαν ακόμη οι τιμές."
                            } catch (e: Exception) { message = e.message ?: "Η προεπισκόπηση απέτυχε." }
                            finally { busy = false }
                        }
                    }) { Text("Προεπισκόπηση οικονομίας") }
                    economyPreview?.let { preview ->
                        Text("Αντικείμενα: " + preview.optInt("item_count") + " · Σύνολο τιμών: " + preview.optLong("old_total") + " → " + preview.optLong("new_total"), color = Color(0xFFE1EDFF))
                        Text("Μέλη με δραστηριότητα 28 ημερών: " + preview.optInt("sample_members") + " · Διάμεση εβδομαδιαία ανταμοιβή: " + preview.optDouble("median_weekly_earned"), color = Color(0xFFE1EDFF), style = MaterialTheme.typography.bodySmall)
                        val previewRates = preview.optJSONArray("rates") ?: JSONArray()
                        (0 until previewRates.length()).forEach { index ->
                            val row = previewRates.optJSONObject(index) ?: JSONObject()
                            Text(row.optString("sport") + " · " + row.optInt("old_rate") + " → " + row.optInt("new_rate") + " · όριο " + row.optInt("daily_cap"), color = Color(0xFFE1EDFF), style = MaterialTheme.typography.bodySmall)
                        }
                        Button(enabled = !busy && preview.optString("fingerprint").isNotBlank(), onClick = {
                            scope.launch {
                                busy = true
                                try {
                                    val p = JSONObject().put("reward", rewardFactor.toDouble()).put("pace", paceFactor.toDouble()).put("expected", preview.optString("fingerprint"))
                                    withContext(Dispatchers.IO) { VoltesRepository.adminGameAction(context, "economy_apply", p) }
                                    economyPreview = null; refresh(); message = "Οι αλλαγές οικονομίας εφαρμόστηκαν."
                                } catch (e: Exception) { message = e.message ?: "Η εφαρμογή απέτυχε. Δημιούργησε νέα προεπισκόπηση." }
                                finally { busy = false }
                            }
                        }) { Text("Εφαρμογή αλλαγών") }
                    }
                }
            }

            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF17365F))) {
                Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text("Σεζόν", color = Color.White, fontWeight = FontWeight.Bold)
                    Button(enabled = !busy, onClick = {
                        scope.launch {
                            busy = true
                            try {
                                seasonState = withContext(Dispatchers.IO) { VoltesRepository.adminGameAction(context, "season_state") }
                                message = "Η κατάσταση της σεζόν ενημερώθηκε."
                            } catch (e: Exception) { message = e.message ?: "Δεν φορτώθηκε η σεζόν." }
                            finally { busy = false }
                        }
                    }) { Text("Προβολή κατάστασης σεζόν") }
                    seasonState?.let { data ->
                        val current = data.optJSONObject("current") ?: JSONObject()
                        Text("Σεζόν " + current.optInt("season_no") + " · έναρξη " + current.optString("started_on"), color = Color(0xFFE1EDFF))
                        Text("Εκκρεμείς παλιές δραστηριότητες: " + data.optInt("pending_old"), color = Color(0xFFE1EDFF))
                        Button(enabled = !busy && data.optInt("pending_old") == 0, onClick = {
                            scope.launch {
                                busy = true
                                try {
                                    val p = JSONObject().put("expected", current.optInt("season_no"))
                                    seasonState = withContext(Dispatchers.IO) { VoltesRepository.adminGameAction(context, "season_start", p) }
                                    message = "Η νέα σεζόν ξεκίνησε."
                                    refresh()
                                } catch (e: Exception) { message = e.message ?: "Η αλλαγή σεζόν δεν ολοκληρώθηκε." }
                                finally { busy = false }
                            }
                        }) { Text("Έναρξη νέας σεζόν") }
                    }
                    val archives = seasonState?.optJSONArray("archives") ?: JSONArray()
                    (0 until archives.length()).forEach { index ->
                        val archive = archives.optJSONObject(index) ?: JSONObject()
                        Text("Αρχείο σεζόν " + archive.optInt("season_no") + " · " + archive.optString("started_on") + "–" + archive.optString("ended_on"), color = Color(0xFFE1EDFF), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF17365F))) {
                Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text("Αντίγραφο ασφαλείας", color = Color.White, fontWeight = FontWeight.Bold)
                    Button(enabled = !busy, onClick = { backupExportLauncher.launch("voltes-backup.json") }) { Text("Εξαγωγή πλήρους backup") }
                    Button(enabled = !busy, onClick = { backupImportLauncher.launch(arrayOf("application/json", "text/json")) }) { Text("Επαναφορά backup JSON") }
                    Text("Η επαναφορά είναι ατομική και ελέγχεται από τον server πριν αποθηκευτούν δεδομένα.", color = Color(0xFFE1EDFF), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
    if (confirmDeleteRideId.isNotBlank()) {
        AlertDialog(
            onDismissRequest = { if (!busy) confirmDeleteRideId = "" },
            title = { Text("Διαγραφή βόλτας;") },
            text = { Text("Η εγγραφή θα διαγραφεί από την ενεργή λίστα και θα ακολουθήσει τους κανόνες διατήρησης του κάδου του server.") },
            confirmButton = {
                TextButton(enabled = !busy, onClick = {
                    scope.launch {
                        busy = true
                        try {
                            withContext(Dispatchers.IO) { VoltesRepository.adminRideAction(context, "delete", JSONObject().put("id", confirmDeleteRideId)) }
                            if (finishRideId == confirmDeleteRideId) finishRideId = ""
                            confirmDeleteRideId = ""
                            refresh(); message = "Η βόλτα διαγράφηκε."
                        } catch (e: Exception) { message = e.message ?: "Η διαγραφή απέτυχε." }
                        finally { busy = false }
                    }
                }) { Text("Διαγραφή", color = Color(0xFFB3261E)) }
            },
            dismissButton = { TextButton(enabled = !busy, onClick = { confirmDeleteRideId = "" }) { Text("Ακύρωση") } }
        )
    }
}
