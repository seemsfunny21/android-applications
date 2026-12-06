package com.seemsfunny.applications.feature.voltes

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.util.UUID

private val exPanel = Color(0xFF17365F)
private val exText = Color(0xFFE1EDFF)
private val exAccent = Color(0xFF307DDD)

@Composable
internal fun VoltesExtrasScreen(context: Context, memberName: String, tab: String, modifier: Modifier = Modifier, theme: String = "blue") {
    val scope = rememberCoroutineScope()
    val exPanel = when (theme) { "green" -> Color(0xFF204D32); "white" -> Color.White; "black" -> Color(0xFF191919); else -> Color(0xFF17365F) }
    val exText = when (theme) { "green" -> Color(0xFFE2F5E8); "white" -> Color(0xFF415970); "black" -> Color(0xFFDDDDDD); else -> Color(0xFFE1EDFF) }
    val exAccent = when (theme) { "green" -> Color(0xFF267E45); "white" -> Color(0xFF1F64A9); "black" -> Color(0xFF424242); else -> Color(0xFF307DDD) }
    val exForeground = if (theme == "white") Color(0xFF17283B) else Color.White
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var game by remember { mutableStateOf<JSONObject?>(null) }
    var bike by remember { mutableStateOf<JSONObject?>(null) }
    var sport by remember { mutableStateOf("bike") }
    val selectedParticipants = remember { mutableStateListOf<String>() }
    var amount by remember { mutableStateOf("") }
    var planTitle by remember { mutableStateOf("") }
    var planPlace by remember { mutableStateOf("") }
    var planTime by remember { mutableStateOf("18:00") }
    var planAmount by remember { mutableStateOf("20") }
    var planDuration by remember { mutableStateOf("90") }
    var chatDraft by remember { mutableStateOf("") }
    var chatRecipientId by remember { mutableStateOf("") }
    var giftRecipientId by remember { mutableStateOf("") }
    var giftVisible by remember { mutableStateOf(true) }
    var shopCategory by remember { mutableStateOf("all") }
    var previewProduct by remember { mutableStateOf<JSONObject?>(null) }
    var day by remember { mutableStateOf(LocalDate.now().toString()) }
    var bikeName by remember { mutableStateOf("") }
    var odometerValue by remember { mutableStateOf("") }
    var frameValue by remember { mutableStateOf("") }
    var tiresValue by remember { mutableStateOf("") }
    var frontPressure by remember { mutableStateOf("") }
    var rearPressure by remember { mutableStateOf("") }
    var work by remember { mutableStateOf("Γενικό σέρβις") }
    var serviceDay by remember { mutableStateOf(LocalDate.now().toString()) }
    var km by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var editingServiceId by remember { mutableStateOf("") }
    var editingServiceBikeId by remember { mutableStateOf("") }
    var taskName by remember { mutableStateOf("Λίπανση αλυσίδας") }
    var taskKm by remember { mutableStateOf("200") }
    var taskDays by remember { mutableStateOf("") }
    var taskLastKm by remember { mutableStateOf("") }
    var taskLastDate by remember { mutableStateOf("") }
    var taskNotes by remember { mutableStateOf("") }
    var editingTaskId by remember { mutableStateOf("") }

    suspend fun loadGame() {
        game = withContext(Dispatchers.IO) { VoltesRepository.gameAction(context, "state") }
    }
    suspend fun loadBike() {
        val loaded = withContext(Dispatchers.IO) {
            VoltesRepository.bikeAction(context, "state", JSONObject().put("memberName", memberName))
        }
        bike = loaded
        val rows = loaded.optJSONArray("bikes") ?: JSONArray()
        val chosen = (0 until rows.length()).mapNotNull { rows.optJSONObject(it) }.firstOrNull { it.optBoolean("is_default") }
            ?: (0 until rows.length()).mapNotNull { rows.optJSONObject(it) }.firstOrNull()
        if (chosen != null) {
            if (odometerValue.isBlank()) odometerValue = chosen.optString("odometer_km")
            val details = chosen.optJSONObject("bike_details") ?: JSONObject()
            if (frameValue.isBlank()) frameValue = details.optString("frame")
            if (tiresValue.isBlank()) tiresValue = details.optString("tires")
            if (frontPressure.isBlank()) frontPressure = details.optString("frontBar")
            if (rearPressure.isBlank()) rearPressure = details.optString("rearBar")
        }
    }

    fun defaultBike(rows: JSONArray): JSONObject? {
        val all = (0 until rows.length()).mapNotNull { rows.optJSONObject(it) }
        return all.firstOrNull { it.optBoolean("is_default") } ?: all.firstOrNull()
    }
    LaunchedEffect(tab, memberName) {
        busy = true
        try { if (tab == "bike") loadBike() else loadGame() }
        catch (e: Exception) { message = e.message ?: "Δεν ήταν δυνατή η φόρτωση." }
        finally { busy = false }
    }
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = exPanel)) {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text(when (tab) { "sport" -> "Άθληση"; "shop" -> "Κατάστημα"; "awards" -> "Επιτεύγματα"; else -> "Ποδήλατα και συντήρηση" }, color = exForeground, fontWeight = FontWeight.Bold)
                    if (busy) LinearProgressIndicator(Modifier.fillMaxWidth(), color = exAccent)
                    if (message.isNotBlank()) Text(message, color = exText)
                    if (tab != "bike") {
                        val status = game?.optString("status").orEmpty()
                        when (status) {
                            "pending" -> Text("Η αίτηση συμμετοχής περιμένει έγκριση Admin.", color = exText)
                            "rejected" -> Text("Η αίτηση συμμετοχής απορρίφθηκε.", color = exText)
                            "unregistered" -> {
                                Text("Δεν έχεις ενεργοποιήσει τη συμμετοχή σου.", color = exText)
                                Button(enabled = !busy, onClick = {
                                    scope.launch {
                                        busy = true
                                        try { game = withContext(Dispatchers.IO) { VoltesRepository.gameAction(context, "join") }; message = "Το αίτημα υποβλήθηκε." }
                                        catch (e: Exception) { message = e.message ?: "Η αίτηση απέτυχε." }
                                        finally { busy = false }
                                    }
                                }) { Text("Υποβολή αίτησης") }
                            }
                            "approved" -> Text("Πορτοφόλι: " + game?.optLong("coins") + " 🪙 · XP: " + game?.optLong("xp"), color = exText)
                            else -> Text("Σύνδεση με το σύστημα δραστηριοτήτων…", color = exText)
                        }
                    }
                }
            }
        }
        if (tab == "sport" && game?.optString("status") == "approved") {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = exPanel)) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Text("Καταχώριση δραστηριότητας", color = exForeground, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            listOf("bike" to "🚴", "run" to "🏃", "walk" to "🚶", "gym" to "🏋️").forEach { (key, icon) ->
                                FilterChip(selected = sport == key, onClick = { sport = key }, label = { Text(icon) })
                            }
                        }
                        OutlinedTextField(value = amount, onValueChange = { amount = it }, label = { Text(if (sport == "gym") "Λεπτά" else "Χιλιόμετρα") }, singleLine = true)
                        OutlinedTextField(value = day, onValueChange = { day = it }, label = { Text("Ημερομηνία YYYY-MM-DD") }, singleLine = true)
                        val members = game?.optJSONArray("members") ?: JSONArray()
                        if (members.length() > 1) {
                            Text("Ομαδική δραστηριότητα · επίλεξε συμμετέχοντες", color = exText, fontWeight = FontWeight.SemiBold)
                            (0 until members.length()).forEach { index ->
                                val person = members.optJSONObject(index) ?: JSONObject()
                                val id = person.optString("id")
                                if (id.isNotBlank() && person.optString("name") != memberName) {
                                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                                        Checkbox(
                                            checked = selectedParticipants.contains(id),
                                            onCheckedChange = { checked ->
                                                if (checked && !selectedParticipants.contains(id)) selectedParticipants.add(id)
                                                if (!checked) selectedParticipants.remove(id)
                                            }
                                        )
                                        Text(person.optString("name"), color = exText)
                                    }
                                }
                            }
                        }
                        val rates = game?.optJSONArray("rates") ?: JSONArray()
                        val currentRate = (0 until rates.length()).mapNotNull { rates.optJSONObject(it) }.firstOrNull { it.optString("sport") == sport }
                        val amountValue = amount.toDoubleOrNull()
                        val activityDate = runCatching { LocalDate.parse(day) }.getOrNull()
                        val validAmount = amountValue != null && amountValue > 0 && amountValue <= (currentRate?.optDouble("daily_cap") ?: 0.0) &&
                            amount.substringAfter('.', "").length <= 2 && (sport != "gym" || amountValue % 1.0 == 0.0)
                        Text("Αμοιβή: " + (currentRate?.optInt("rate") ?: 0) + " μάρκες ανά μονάδα · ημερήσιο όριο: " + (currentRate?.optDouble("daily_cap") ?: 0.0), color = exText, fontSize = 11.sp)
                        Button(enabled = !busy && validAmount && activityDate != null && activityDate >= LocalDate.now().minusDays(7) && activityDate <= LocalDate.now(), onClick = {
                            scope.launch {
                                busy = true
                                try {
                                    val participants = JSONArray().apply { selectedParticipants.forEach { put(it) } }
                                    val action = if (selectedParticipants.isEmpty()) "activity" else "group_activity"
                                    val p = JSONObject().put("sport", sport).put("amount", amount.toDouble()).put("day", day).put("participants", participants).put("requestId", UUID.randomUUID().toString())
                                    game = withContext(Dispatchers.IO) { VoltesRepository.gameAction(context, action, p) }
                                    selectedParticipants.clear()
                                    message = if (action == "group_activity") "Η ομαδική δραστηριότητα υποβλήθηκε και περιμένει επιβεβαιώσεις." else "Η δραστηριότητα καταχωρίστηκε και περιμένει έγκριση."
                                    amount = ""
                                } catch (e: Exception) { message = e.message ?: "Η καταχώριση απέτυχε." }
                                finally { busy = false }
                            }
                        }) { Text("Καταχώριση") }
                        Text("Τα βήματα συγχρονίζονται μέσω Health Connect. Η πίστωση γίνεται μετά από έγκριση.", color = exText)
                    }
                }
            }
            item {
                val totals = game?.optJSONObject("totals") ?: JSONObject()
                Card(colors = CardDefaults.cardColors(containerColor = exPanel)) {
                    Column(Modifier.fillMaxWidth().padding(14.dp)) {
                        Text("Σύνολα δραστηριοτήτων", color = exForeground, fontWeight = FontWeight.Bold)
                        listOf("bike" to "Ποδηλασία", "run" to "Τρέξιμο", "walk" to "Περπάτημα", "gym" to "Γυμναστήριο", "steps" to "Βήματα").forEach { (key, label) ->
                            Text(label + ": " + totals.optDouble(key, 0.0), color = exText)
                        }
                        val activities = game?.optJSONArray("activities") ?: JSONArray()
                        Text("Πρόσφατες δραστηριότητες", color = exForeground, fontWeight = FontWeight.SemiBold)
                        if (activities.length() == 0) Text("Δεν υπάρχουν ακόμη καταχωρίσεις.", color = exText)
                        (0 until activities.length()).take(15).forEach { index ->
                            val activity = activities.optJSONObject(index) ?: JSONObject()
                            Text(activity.optString("day") + " · " + activity.optString("sport") + " · " + activity.optDouble("amount") + " · " + activity.optString("status") + " · " + activity.optInt("reward") + " 🪙", color = exText, fontSize = 11.sp)
                        }
                        val groups = game?.optJSONArray("groups") ?: JSONArray()
                        (0 until groups.length()).forEach { index ->
                            val group = groups.optJSONObject(index) ?: JSONObject()
                            if (group.optString("my_status") == "invited") {
                                Text("Πρόσκληση ομαδικής δραστηριότητας · " + group.optString("organizer") + " · " + group.optString("day"), color = exText)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Button(enabled = !busy, onClick = {
                                        scope.launch {
                                            busy = true
                                            try {
                                                game = withContext(Dispatchers.IO) { VoltesRepository.gameAction(context, "confirm_group", JSONObject().put("target", group.optString("id"))) }
                                                message = "Επιβεβαιώθηκε η συμμετοχή σου."
                                            } catch (e: Exception) { message = e.message ?: "Η επιβεβαίωση απέτυχε." }
                                            finally { busy = false }
                                        }
                                    }) { Text("Συμμετέχω") }
                                    TextButton(enabled = !busy, onClick = {
                                        scope.launch {
                                            busy = true
                                            try {
                                                game = withContext(Dispatchers.IO) { VoltesRepository.gameAction(context, "decline_group", JSONObject().put("target", group.optString("id"))) }
                                                message = "Η πρόσκληση απορρίφθηκε."
                                            } catch (e: Exception) { message = e.message ?: "Η ενέργεια απέτυχε." }
                                            finally { busy = false }
                                        }
                                    }) { Text("Όχι") }
                                }
                            }
                        }
                    }
                }
            }
            item {
                Card(colors = CardDefaults.cardColors(containerColor = exPanel)) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Text("Προγραμματισμένες ομαδικές δραστηριότητες", color = exForeground, fontWeight = FontWeight.Bold)
                        OutlinedTextField(value = planTitle, onValueChange = { planTitle = it }, label = { Text("Τίτλος") }, singleLine = true)
                        OutlinedTextField(value = planPlace, onValueChange = { planPlace = it }, label = { Text("Σημείο συνάντησης") }, singleLine = true)
                        OutlinedTextField(value = day, onValueChange = { day = it }, label = { Text("Ημερομηνία YYYY-MM-DD") }, singleLine = true)
                        OutlinedTextField(value = planTime, onValueChange = { planTime = it }, label = { Text("Ώρα HH:MM") }, singleLine = true)
                        OutlinedTextField(value = planAmount, onValueChange = { planAmount = it }, label = { Text("Απόσταση km ή λεπτά γυμναστηρίου") }, singleLine = true)
                        OutlinedTextField(value = planDuration, onValueChange = { planDuration = it }, label = { Text("Διάρκεια σε λεπτά") }, singleLine = true)
                        Button(enabled = !busy && planTitle.trim().length in 2..100 && planPlace.trim().length in 2..120 && planAmount.toDoubleOrNull()?.let { it > 0 && it <= 1000 } == true && planDuration.toIntOrNull()?.let { it in 1..1440 } == true && Regex("^([01]\\d|2[0-3]):[0-5]\\d$").matches(planTime) && runCatching { LocalDate.parse(day) }.getOrNull()?.let { it >= LocalDate.now() && it <= LocalDate.now().plusDays(90) } == true, onClick = {
                            scope.launch {
                                busy = true
                                try {
                                    val p = JSONObject().put("sport", sport).put("title", planTitle.trim()).put("place", planPlace.trim()).put("day", day).put("time", planTime).put("amount", planAmount.toDouble()).put("duration", planDuration.toInt()).put("requestId", UUID.randomUUID().toString())
                                    game = withContext(Dispatchers.IO) { VoltesRepository.gameAction(context, "plan", p) }
                                    planTitle = ""; planPlace = ""; message = "Η δραστηριότητα προγραμματίστηκε."
                                } catch (e: Exception) { message = e.message ?: "Ο προγραμματισμός απέτυχε." }
                                finally { busy = false }
                            }
                        }) { Text("Δημιουργία δραστηριότητας") }
                        val plans = game?.optJSONArray("plans") ?: JSONArray()
                        val membersForPlans = game?.optJSONArray("members") ?: JSONArray()
                        val currentId = (0 until membersForPlans.length()).mapNotNull { membersForPlans.optJSONObject(it) }.firstOrNull { it.optString("name") == memberName }?.optString("id").orEmpty()
                        (0 until plans.length()).forEach { index ->
                            val plan = plans.optJSONObject(index) ?: JSONObject()
                            val attendees = plan.optJSONArray("participants") ?: JSONArray()
                            val isJoined = (0 until attendees.length()).any { attendees.optJSONObject(it)?.optString("id") == currentId }
                            Text(plan.optString("title") + " · " + plan.optString("day") + " " + plan.optString("start_time") + " · " + plan.optString("place"), color = exText, fontWeight = FontWeight.SemiBold)
                            Text("Διοργανωτής: " + plan.optString("organizer") + " · " + attendees.length() + " συμμετέχοντες", color = exText, fontSize = 11.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                if (plan.optString("organizer") != memberName && !isJoined) Button(enabled = !busy, onClick = {
                                    scope.launch {
                                        busy = true
                                        try { game = withContext(Dispatchers.IO) { VoltesRepository.gameAction(context, "rsvp", JSONObject().put("target", plan.optString("id"))) }; message = "Η συμμετοχή σου προστέθηκε." }
                                        catch (e: Exception) { message = e.message ?: "Η συμμετοχή απέτυχε." }
                                        finally { busy = false }
                                    }
                                }) { Text("Συμμετοχή") }
                                if (isJoined && plan.optString("organizer") != memberName) TextButton(enabled = !busy, onClick = {
                                    scope.launch {
                                        busy = true
                                        try { game = withContext(Dispatchers.IO) { VoltesRepository.gameAction(context, "leave_plan", JSONObject().put("target", plan.optString("id"))) }; message = "Αποχώρησες από τη δραστηριότητα." }
                                        catch (e: Exception) { message = e.message ?: "Η ενέργεια απέτυχε." }
                                        finally { busy = false }
                                    }
                                }) { Text("Αποχώρηση") }
                                if (plan.optString("organizer") == memberName) TextButton(enabled = !busy, onClick = {
                                    scope.launch {
                                        busy = true
                                        try { game = withContext(Dispatchers.IO) { VoltesRepository.gameAction(context, "cancel_plan", JSONObject().put("target", plan.optString("id"))) }; message = "Η δραστηριότητα ακυρώθηκε." }
                                        catch (e: Exception) { message = e.message ?: "Η ακύρωση απέτυχε." }
                                        finally { busy = false }
                                    }
                                }) { Text("Ακύρωση") }
                            }
                        }
                    }
                }
            }
            item {
                Card(colors = CardDefaults.cardColors(containerColor = exPanel)) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Text("Μηνύματα ομάδας", color = exForeground, fontWeight = FontWeight.Bold)
                        val members = game?.optJSONArray("members") ?: JSONArray()
                        Text("Παραλήπτης · κενό για δημόσιο μήνυμα", color = exText, fontSize = 11.sp)
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            (0 until members.length()).forEach { index ->
                                val person = members.optJSONObject(index) ?: JSONObject()
                                val id = person.optString("id")
                                if (id.isNotBlank() && person.optString("name") != memberName) {
                                    FilterChip(selected = chatRecipientId == id, onClick = { chatRecipientId = if (chatRecipientId == id) "" else id }, label = { Text(person.optString("name")) })
                                }
                            }
                        }
                        val messages = game?.optJSONArray("messages") ?: JSONArray()
                        (0 until messages.length()).forEach { index ->
                            val msg = messages.optJSONObject(index) ?: JSONObject()
                            Text(msg.optString("name") + ": " + msg.optString("body"), color = exText, fontSize = 12.sp)
                        }
                        OutlinedTextField(value = chatDraft, onValueChange = { if (it.length <= 500) chatDraft = it }, label = { Text(if (chatRecipientId.isBlank()) "Νέο δημόσιο μήνυμα" else "Ιδιωτικό μήνυμα") }, minLines = 2)
                        Button(enabled = !busy && chatDraft.isNotBlank(), onClick = {
                            scope.launch {
                                busy = true
                                try {
                                    val payload = JSONObject().put("body", chatDraft.trim())
                                    if (chatRecipientId.isNotBlank()) payload.put("target", chatRecipientId)
                                    game = withContext(Dispatchers.IO) { VoltesRepository.gameAction(context, "message", payload) }
                                    chatDraft = ""; chatRecipientId = ""; message = "Το μήνυμα στάλθηκε."
                                } catch (e: Exception) { message = e.message ?: "Η αποστολή απέτυχε." }
                                finally { busy = false }
                            }
                        }) { Text("Αποστολή μηνύματος") }
                    }
                }
            }
        }
        if (tab == "shop" && game?.optString("status") == "approved") {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = exPanel)) {
                    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Text("Επιλογή παραλήπτη δώρου", color = exForeground, fontWeight = FontWeight.Bold)
                        val members = game?.optJSONArray("members") ?: JSONArray()
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            (0 until members.length()).forEach { index ->
                                val person = members.optJSONObject(index) ?: JSONObject()
                                val id = person.optString("id")
                                if (id.isNotBlank() && person.optString("name") != memberName) {
                                    FilterChip(selected = giftRecipientId == id, onClick = { giftRecipientId = if (giftRecipientId == id) "" else id }, label = { Text(person.optString("name")) })
                                }
                            }
                        }
                        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                            Checkbox(checked = giftVisible, onCheckedChange = { giftVisible = it })
                            Text("Να εμφανίζεται δημόσια το δώρο", color = exText)
                        }
                    }
                }
            }
            val catalog = game?.optJSONArray("catalog") ?: JSONArray()
            val products = (0 until catalog.length()).mapNotNull { catalog.optJSONObject(it) }
            val categories = listOf("all") + products.map { it.optString("source_category").ifBlank { it.optString("category") } }
                .filter { it.isNotBlank() }.distinct().sorted()
            item {
                Text("Κατηγορίες καταστήματος", color = exForeground, fontWeight = FontWeight.SemiBold)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    categories.forEach { category ->
                        val label = when (category) {
                            "all" -> "Όλα"
                            "color" -> "Χρώματα"
                            "frame" -> "Πλαίσια"
                            "background" -> "Φόντα"
                            "effect" -> "Εφέ"
                            "title" -> "Τίτλοι"
                            "trophy" -> "Τρόπαια"
                            "gift" -> "Δώρα"
                            else -> category.replaceFirstChar { it.uppercase() }
                        }
                        FilterChip(selected = shopCategory == category, onClick = { shopCategory = category }, label = { Text(label) })
                    }
                }
            }
            items(products.filter { shopCategory == "all" || it.optString("source_category").ifBlank { it.optString("category") } == shopCategory }) { product ->
                Card(colors = CardDefaults.cardColors(containerColor = exPanel)) {
                    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(product.optString("name"), color = exForeground, fontWeight = FontWeight.Bold)
                        Text(product.optString("category") + " · " + product.optLong("price") + " 🪙", color = exText)
                        TextButton(onClick = { previewProduct = JSONObject(product.toString()) }) { Text("Προεπισκόπηση αντικειμένου") }
                        val owned = game?.optJSONArray("owned") ?: JSONArray()
                        val has = (0 until owned.length()).any { owned.optString(it) == product.optString("id") }
                        Button(enabled = !busy && !has && (game?.optLong("coins") ?: 0L) >= product.optLong("price"), onClick = {
                            scope.launch {
                                busy = true
                                try {
                                    val p = JSONObject().put("item", product.optString("id")).put("requestId", UUID.randomUUID().toString()).put("expectedPrice", product.optLong("price"))
                                    game = withContext(Dispatchers.IO) { VoltesRepository.gameAction(context, "buy", p) }
                                    message = "Η αγορά ολοκληρώθηκε."
                                } catch (e: Exception) { message = e.message ?: "Η αγορά απέτυχε." }
                                finally { busy = false }
                            }
                        }) { Text(if (has) "Αποκτήθηκε" else "Αγορά") }
                        val category = product.optString("source_category")
                        val appearance = game?.optJSONObject("appearance") ?: JSONObject()
                        val canEquip = category in setOf("color", "frame", "background", "effect", "title", "trophy")
                        if (giftRecipientId.isNotBlank()) {
                            Button(enabled = !busy && (game?.optLong("coins") ?: 0L) >= product.optLong("price"), onClick = {
                                scope.launch {
                                    busy = true
                                    try {
                                        val p = JSONObject().put("item", product.optString("id")).put("target", giftRecipientId).put("visible", giftVisible).put("expectedPrice", product.optLong("price")).put("requestId", UUID.randomUUID().toString())
                                        game = withContext(Dispatchers.IO) { VoltesRepository.gameAction(context, "gift", p) }
                                        message = "Το δώρο στάλθηκε."
                                    } catch (e: Exception) { message = e.message ?: "Η αποστολή δώρου απέτυχε." }
                                    finally { busy = false }
                                }
                            }) { Text("Αποστολή δώρου") }
                        }
                        if (has && canEquip) {
                            Button(enabled = !busy, onClick = {
                                scope.launch {
                                    busy = true
                                    try {
                                        game = withContext(Dispatchers.IO) { VoltesRepository.gameAction(context, "equip", JSONObject().put("item", product.optString("id"))) }
                                        message = "Η εμφάνιση εφαρμόστηκε."
                                    } catch (e: Exception) { message = e.message ?: "Δεν ήταν δυνατή η εφαρμογή." }
                                    finally { busy = false }
                                }
                            }) { Text(if (appearance.optString(category) == product.optString("id")) "Ενεργό" else "Εφαρμογή εμφάνισης") }
                            if (appearance.optString(category) == product.optString("id")) TextButton(enabled = !busy, onClick = {
                                scope.launch {
                                    busy = true
                                    try {
                                        game = withContext(Dispatchers.IO) { VoltesRepository.gameAction(context, "unequip", JSONObject().put("category", category)) }
                                        message = "Η εμφάνιση αφαιρέθηκε."
                                    } catch (e: Exception) { message = e.message ?: "Η ενέργεια απέτυχε." }
                                    finally { busy = false }
                                }
                            }) { Text("Αφαίρεση") }
                        }
                    }
                }
            }
        }
        if (tab == "shop" && game?.optString("status") == "approved") {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = exPanel)) {
                    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text("Δώρα που έλαβες", color = exForeground, fontWeight = FontWeight.Bold)
                        val gifts = game?.optJSONArray("gifts") ?: JSONArray()
                        if (gifts.length() == 0) Text("Δεν έχεις λάβει ακόμη δώρα.", color = exText)
                        (0 until gifts.length()).forEach { index ->
                            val gift = gifts.optJSONObject(index) ?: JSONObject()
                            Text(gift.optString("sender") + " · " + gift.optString("item") + if (gift.optBoolean("visible")) " · δημόσιο" else " · ιδιωτικό", color = exText)
                        }
                    }
                }
            }
        }
        if (tab == "awards" && game?.optString("status") == "approved") {
            item {
                val totals = game?.optJSONObject("totals") ?: JSONObject()
                val owned = game?.optJSONArray("owned") ?: JSONArray()
                val xp = game?.optInt("xp") ?: 0
                val milestones = listOf(
                    Triple("🚴 Ποδηλασία", totals.optDouble("bike"), listOf(100.0, 500.0, 1000.0, 5000.0)) to "km",
                    Triple("🏃 Τρέξιμο", totals.optDouble("run"), listOf(25.0, 100.0, 250.0, 1000.0)) to "km",
                    Triple("🚶 Περπάτημα", totals.optDouble("walk"), listOf(50.0, 200.0, 500.0, 1000.0)) to "km",
                    Triple("🏋️ Γυμναστήριο", totals.optDouble("gym") / 60.0, listOf(10.0, 50.0, 100.0, 250.0)) to "ώρες",
                    Triple("🏅 Επίπεδο", (1 + xp / 1000).toDouble(), listOf(5.0, 10.0, 25.0, 50.0)) to "",
                    Triple("🎁 Αποκτήματα", owned.length().toDouble(), listOf(5.0, 15.0, 30.0, 50.0)) to ""
                )
                Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    milestones.forEach { (milestone, unit) ->
                        val (title, rawValue, goals) = milestone
                        val value = rawValue.coerceAtLeast(0.0)
                        val done = goals.count { value >= it }
                        val next = goals.getOrElse(done) { goals.last() }
                        val progress = (value.coerceAtMost(next) / next).toFloat().coerceIn(0f, 1f)
                        Card(colors = CardDefaults.cardColors(containerColor = exPanel)) {
                            Column(Modifier.fillMaxWidth().padding(13.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Text(title, color = exForeground, fontWeight = FontWeight.Bold)
                                Text(value.coerceAtMost(next).toString() + " / " + next + " " + unit, color = exText, fontSize = 12.sp)
                                LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth(), color = exAccent)
                                Text(listOf("Χάλκινο", "Ασημένιο", "Χρυσό", "Πλατινένιο")[done.coerceAtMost(3)] + " · " + done + "/4 βαθμίδες", color = exText, fontSize = 10.sp)
                            }
                        }
                    }
                }
            }
        }

        if (tab == "bike") {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = exPanel)) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Text("Τα ποδήλατά μου", color = exForeground, fontWeight = FontWeight.Bold)
                        OutlinedTextField(value = bikeName, onValueChange = { bikeName = it }, label = { Text("Νέο ποδήλατο / όνομα") }, singleLine = true)
                        Button(enabled = !busy && bikeName.trim().length >= 2, onClick = {
                            scope.launch {
                                busy = true
                                try { withContext(Dispatchers.IO) { VoltesRepository.bikeAction(context, "createBike", JSONObject().put("name", bikeName.trim())) }; bikeName = ""; loadBike(); message = "Το ποδήλατο αποθηκεύτηκε." }
                                catch (e: Exception) { message = e.message ?: "Η αποθήκευση απέτυχε." }
                                finally { busy = false }
                            }
                        }) { Text("Αποθήκευση ποδηλάτου") }
                        val bikes = bike?.optJSONArray("bikes") ?: JSONArray()
                        (0 until bikes.length()).forEach { i ->
                            val b = bikes.optJSONObject(i) ?: JSONObject()
                            Text(b.optString("name") + " · " + (b.opt("odometer_km") ?: "—") + " km", color = exText)
                            if (!b.optBoolean("is_default")) TextButton(enabled = !busy, onClick = {
                                scope.launch {
                                    busy = true
                                    try { withContext(Dispatchers.IO) { VoltesRepository.bikeAction(context, "setDefault", JSONObject().put("bikeId", b.optString("id"))) }; loadBike() }
                                    catch (e: Exception) { message = e.message ?: "Η αλλαγή απέτυχε." }
                                    finally { busy = false }
                                }
                            }) { Text("Ορισμός προεπιλογής") }
                        }
                        val selectedBike = defaultBike(bikes)
                        if (selectedBike != null) {
                            OutlinedTextField(value = odometerValue, onValueChange = { odometerValue = it }, label = { Text("Συνολικά χιλιόμετρα ποδηλάτου") }, singleLine = true)
                            Button(enabled = !busy && odometerValue.toDoubleOrNull()?.let { it in 0.0..1000000.0 } == true, onClick = {
                                scope.launch {
                                    busy = true
                                    try {
                                        val p = JSONObject().put("bikeId", selectedBike.optString("id")).put("km", odometerValue.toDouble())
                                        withContext(Dispatchers.IO) { VoltesRepository.bikeAction(context, "setOdometer", p) }
                                        loadBike(); message = "Η ένδειξη χιλιομέτρων ενημερώθηκε."
                                    } catch (e: Exception) { message = e.message ?: "Η αποθήκευση απέτυχε." }
                                    finally { busy = false }
                                }
                            }) { Text("Αποθήκευση οδομέτρου") }
                            Text("Πληροφορίες ποδηλάτου", color = exForeground, fontWeight = FontWeight.SemiBold)
                            OutlinedTextField(value = frameValue, onValueChange = { frameValue = it }, label = { Text("Πλαίσιο / μοντέλο") }, singleLine = true)
                            OutlinedTextField(value = tiresValue, onValueChange = { tiresValue = it }, label = { Text("Ελαστικά") }, singleLine = true)
                            OutlinedTextField(value = frontPressure, onValueChange = { frontPressure = it }, label = { Text("Πίεση εμπρός (bar)") }, singleLine = true)
                            OutlinedTextField(value = rearPressure, onValueChange = { rearPressure = it }, label = { Text("Πίεση πίσω (bar)") }, singleLine = true)
                            Button(enabled = !busy && (frontPressure.isBlank() || frontPressure.replace(',', '.').toDoubleOrNull()?.let { it in 0.5..10.0 } == true) && (rearPressure.isBlank() || rearPressure.replace(',', '.').toDoubleOrNull()?.let { it in 0.5..10.0 } == true), onClick = {
                                scope.launch {
                                    busy = true
                                    try {
                                        val details = JSONObject()
                                        if (frameValue.isNotBlank()) details.put("frame", frameValue.trim())
                                        if (tiresValue.isNotBlank()) details.put("tires", tiresValue.trim())
                                        if (frontPressure.isNotBlank()) details.put("frontBar", frontPressure.replace(',', '.').toDouble())
                                        if (rearPressure.isNotBlank()) details.put("rearBar", rearPressure.replace(',', '.').toDouble())
                                        val p = JSONObject().put("bikeId", selectedBike.optString("id")).put("details", details)
                                        withContext(Dispatchers.IO) { VoltesRepository.bikeAction(context, "saveBikeDetails", p) }
                                        loadBike(); message = "Οι πληροφορίες και οι πιέσεις αποθηκεύτηκαν."
                                    } catch (e: Exception) { message = e.message ?: "Έλεγξε τις τιμές και δοκίμασε ξανά." }
                                    finally { busy = false }
                                }
                            }) { Text("Αποθήκευση πληροφοριών") }
                        }
                    }
                }
            }
            item {
                Card(colors = CardDefaults.cardColors(containerColor = exPanel)) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Text("Καταχώριση σέρβις", color = exForeground, fontWeight = FontWeight.Bold)
                        OutlinedTextField(value = work, onValueChange = { work = it }, label = { Text("Εργασία") }, singleLine = true)
                        OutlinedTextField(value = serviceDay, onValueChange = { serviceDay = it }, label = { Text("Ημερομηνία YYYY-MM-DD") }, singleLine = true)
                        OutlinedTextField(value = km, onValueChange = { km = it }, label = { Text("Χιλιόμετρα (προαιρετικά)") }, singleLine = true)
                        OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Παρατηρήσεις") }, minLines = 2)
                        Button(enabled = !busy && work.trim().length >= 2 && runCatching { LocalDate.parse(serviceDay) }.isSuccess && serviceDay <= LocalDate.now().toString() && (km.isBlank() || km.toIntOrNull()?.let { it >= 0 } == true), onClick = {
                            scope.launch {
                                busy = true
                                try {
                                    val bikes = bike?.optJSONArray("bikes") ?: JSONArray()
                                    val b = (0 until bikes.length()).mapNotNull { bikes.optJSONObject(it) }
                                        .firstOrNull { editingServiceId.isNotBlank() && it.optString("id") == editingServiceBikeId }
                                        ?: defaultBike(bikes)
                                        ?: throw IllegalStateException("Πρόσθεσε πρώτα ποδήλατο.")
                                    val p = JSONObject().put("bikeId", b.optString("id")).put("date", serviceDay).put("work", work.trim()).put("notes", notes.trim()).put("km", if (km.isBlank()) JSONObject.NULL else km.toInt())
                                    val action = if (editingServiceId.isBlank()) "addService" else "updateService"
                                    if (editingServiceId.isNotBlank()) p.put("id", editingServiceId)
                                    withContext(Dispatchers.IO) { VoltesRepository.bikeAction(context, action, p) }
                                    loadBike(); notes = ""; km = ""; editingServiceId = ""; editingServiceBikeId = ""
                                    message = if (action == "addService") "Το σέρβις αποθηκεύτηκε." else "Το σέρβις ενημερώθηκε."
                                } catch (e: Exception) { message = e.message ?: "Η καταχώριση απέτυχε." }
                                finally { busy = false }
                            }
                        }) { Text(if (editingServiceId.isBlank()) "Αποθήκευση σέρβις" else "Ενημέρωση σέρβις") }
                        if (editingServiceId.isNotBlank()) TextButton(onClick = { editingServiceId = ""; editingServiceBikeId = ""; work = "Γενικό σέρβις"; serviceDay = LocalDate.now().toString(); km = ""; notes = "" }) { Text("Ακύρωση επεξεργασίας") }
                    }
                }
            }
            item {
                Card(colors = CardDefaults.cardColors(containerColor = exPanel)) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text("Ιστορικό σέρβις", color = exForeground, fontWeight = FontWeight.Bold)
                        val services = bike?.optJSONArray("services") ?: JSONArray()
                        if (services.length() == 0) Text("Δεν υπάρχουν καταχωρίσεις.", color = exText)
                        (0 until services.length()).forEach { i ->
                            val x = services.optJSONObject(i) ?: JSONObject()
                            Text(x.optString("service_date") + " · " + x.optString("work") + " · " + (x.opt("km") ?: "—") + " km", color = exText)
                            TextButton(enabled = !busy, onClick = {
                                editingServiceId = x.optString("id")
                                editingServiceBikeId = x.optString("bike_id")
                                work = x.optString("work")
                                serviceDay = x.optString("service_date")
                                km = if (x.isNull("km")) "" else x.optString("km")
                                notes = x.optString("notes")
                                message = "Επεξεργασία καταχώρισης σέρβις."
                            }) { Text("Επεξεργασία σέρβις") }
                            TextButton(enabled = !busy, onClick = {
                                scope.launch {
                                    busy = true
                                    try {
                                        withContext(Dispatchers.IO) { VoltesRepository.bikeAction(context, "deleteService", JSONObject().put("bikeId", x.optString("bike_id")).put("id", x.optString("id"))) }
                                        loadBike(); message = "Η καταχώριση σέρβις διαγράφηκε."
                                    } catch (e: Exception) { message = e.message ?: "Η διαγραφή απέτυχε." }
                                    finally { busy = false }
                                }
                            }) { Text("Διαγραφή σέρβις", color = Color(0xFFFFB4B4)) }
                        }
                    }
                }
            }
            item {
                Card(colors = CardDefaults.cardColors(containerColor = exPanel)) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Text("Προγραμματισμένη συντήρηση", color = exForeground, fontWeight = FontWeight.Bold)
                        OutlinedTextField(value = taskName, onValueChange = { taskName = it }, label = { Text("Εργασία ελέγχου") }, singleLine = true)
                        OutlinedTextField(value = taskKm, onValueChange = { taskKm = it }, label = { Text("Κάθε Χ χιλιόμετρα") }, singleLine = true)
                        OutlinedTextField(value = taskDays, onValueChange = { taskDays = it }, label = { Text("Κάθε Χ ημέρες (προαιρετικά)") }, singleLine = true)
                        OutlinedTextField(value = taskLastKm, onValueChange = { taskLastKm = it }, label = { Text("Χιλιόμετρα τελευταίας εργασίας") }, singleLine = true)
                        OutlinedTextField(value = taskLastDate, onValueChange = { taskLastDate = it }, label = { Text("Ημερομηνία τελευταίας εργασίας YYYY-MM-DD") }, singleLine = true)
                        OutlinedTextField(value = taskNotes, onValueChange = { if (it.length <= 400) taskNotes = it }, label = { Text("Σημειώσεις") }, minLines = 2)
                        Button(enabled = !busy && taskName.trim().length >= 2 &&
                            (taskKm.toIntOrNull()?.let { it in 1..100000 } == true || taskDays.toIntOrNull()?.let { it in 1..3650 } == true) &&
                            (taskLastKm.isBlank() || taskLastKm.toDoubleOrNull()?.let { it in 0.0..1000000.0 } == true) &&
                            (taskLastDate.isBlank() || runCatching { LocalDate.parse(taskLastDate) }.isSuccess && taskLastDate <= LocalDate.now().toString()),
                            onClick = {
                            scope.launch {
                                busy = true
                                try {
                                    val bikes = bike?.optJSONArray("bikes") ?: JSONArray()
                                    val b = (0 until bikes.length()).mapNotNull { bikes.optJSONObject(it) }.firstOrNull() ?: throw IllegalStateException("Πρόσθεσε πρώτα ποδήλατο.")
                                    val p = JSONObject().put("bikeId", b.optString("id"))
                                        .put("label", taskName.trim())
                                        .put("intervalKm", taskKm.toIntOrNull() ?: JSONObject.NULL)
                                        .put("intervalDays", taskDays.toIntOrNull() ?: JSONObject.NULL)
                                        .put("lastKm", taskLastKm.toDoubleOrNull() ?: JSONObject.NULL)
                                        .put("lastDate", taskLastDate.ifBlank { JSONObject.NULL })
                                        .put("notes", taskNotes.trim())
                                    if (editingTaskId.isNotBlank()) p.put("id", editingTaskId)
                                    withContext(Dispatchers.IO) { VoltesRepository.bikeAction(context, "saveMaintenance", p) }
                                    loadBike(); editingTaskId = ""; taskName = "Λίπανση αλυσίδας"; taskKm = "200"; taskDays = ""; taskLastKm = ""; taskLastDate = ""; taskNotes = ""
                                    message = "Ο προγραμματισμένος έλεγχος αποθηκεύτηκε."
                                } catch (e: Exception) { message = e.message ?: "Η αποθήκευση απέτυχε." }
                                finally { busy = false }
                            }
                        }) { Text(if (editingTaskId.isBlank()) "Προσθήκη ελέγχου" else "Αποθήκευση αλλαγών") }
                        if (editingTaskId.isNotBlank()) TextButton(onClick = { editingTaskId = ""; taskName = "Λίπανση αλυσίδας"; taskKm = "200"; taskDays = ""; taskLastKm = ""; taskLastDate = ""; taskNotes = "" }) { Text("Ακύρωση επεξεργασίας") }
                        val tasks = bike?.optJSONArray("maintenance") ?: JSONArray()
                        (0 until tasks.length()).forEach { i ->
                            val t = tasks.optJSONObject(i) ?: JSONObject()
                            Text(t.optString("label") + " · " + (t.opt("interval_km") ?: "—") + " km / " + (t.opt("interval_days") ?: "—") + " ημέρες", color = exText)
                            TextButton(enabled = !busy, onClick = {
                                editingTaskId = t.optString("id")
                                taskName = t.optString("label")
                                taskKm = if (t.isNull("interval_km")) "" else t.optString("interval_km")
                                taskDays = if (t.isNull("interval_days")) "" else t.optString("interval_days")
                                taskLastKm = if (t.isNull("last_km")) "" else t.optString("last_km")
                                taskLastDate = t.optString("last_date")
                                taskNotes = t.optString("notes")
                                message = "Επεξεργασία προγραμματισμένης εργασίας."
                            }) { Text("Επεξεργασία") }
                            TextButton(enabled = !busy, onClick = {
                                scope.launch {
                                    busy = true
                                    try {
                                        val allBikes = bike?.optJSONArray("bikes") ?: JSONArray()
                                        val b = (0 until allBikes.length()).mapNotNull { allBikes.optJSONObject(it) }.firstOrNull { it.optString("id") == t.optString("bike_id") } ?: throw IllegalStateException("Δεν βρέθηκε το ποδήλατο.")
                                        withContext(Dispatchers.IO) { VoltesRepository.bikeAction(context, "deleteMaintenance", JSONObject().put("bikeId", b.optString("id")).put("id", t.optString("id"))) }
                                        loadBike(); message = "Ο προγραμματισμένος έλεγχος διαγράφηκε."
                                    } catch (e: Exception) { message = e.message ?: "Η διαγραφή απέτυχε." }
                                    finally { busy = false }
                                }
                            }) { Text("Διαγραφή ελέγχου", color = Color(0xFFFFB4B4)) }
                            Button(enabled = !busy, onClick = {
                                scope.launch {
                                    busy = true
                                    try {
                                        val allBikes = bike?.optJSONArray("bikes") ?: JSONArray()
                                        val b = (0 until allBikes.length()).mapNotNull { allBikes.optJSONObject(it) }.firstOrNull { it.optString("id") == t.optString("bike_id") } ?: throw IllegalStateException("Δεν βρέθηκε το ποδήλατο.")
                                        withContext(Dispatchers.IO) { VoltesRepository.bikeAction(context, "completeMaintenance", JSONObject().put("bikeId", b.optString("id")).put("id", t.optString("id"))) }
                                        loadBike(); message = "Ο έλεγχος καταχωρίστηκε."
                                    } catch (e: Exception) { message = e.message ?: "Η ενέργεια απέτυχε." }
                                    finally { busy = false }
                                }
                            }) { Text("Έγινε · Μηδενισμός") }
                        }
                    }
                }
            }
        }
    }
    previewProduct?.let { product ->
        AlertDialog(
            onDismissRequest = { previewProduct = null },
            title = { Text(product.optString("name"), color = exForeground) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(product.optString("description").ifBlank { product.optString("category") }, color = exText)
                    Text("Κατηγορία: " + product.optString("category"), color = exText)
                    Text("Τιμή: " + product.optLong("price") + " 🪙", color = exText)
                    Text("Τα αντικείμενα και οι αγορές είναι εικονικά και χρησιμοποιούν μόνο τις μάρκες του παιχνιδιού.", color = exText)
                }
            },
            confirmButton = { TextButton(onClick = { previewProduct = null }) { Text("Κλείσιμο") } },
            containerColor = exPanel
        )
    }
}
