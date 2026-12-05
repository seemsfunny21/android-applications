package com.seemsfunny.applications.feature.voltes

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val gameBg = Color(0xFF0B0F0D)
private val gamePanel = Color(0xFF19251D)
private val gameAccent = Color(0xFF4CAF50)
private val gameMuted = Color(0xFFB3BBB6)
private val gameWhite = Color(0xFFF1F3F2)

@Composable
fun VoltesGameSection(member: VoltesMember?, isAdmin: Boolean = false, onNeedLogin: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var data by remember { mutableStateOf<JSONObject?>(null) }
    var adminData by remember { mutableStateOf<JSONObject?>(null) }
    var seasonState by remember { mutableStateOf<JSONObject?>(null) }
    var economyPreview by remember { mutableStateOf<JSONObject?>(null) }
    var rewardFactor by remember { mutableStateOf("1.0") }
    var paceFactor by remember { mutableStateOf("1.0") }
    var confirmSeason by remember { mutableStateOf(false) }
    var rateDrafts by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var capDrafts by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var multiplierDrafts by remember { mutableStateOf<Map<Int, String>>(emptyMap()) }
    var priceDrafts by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var tab by remember { mutableStateOf("activity") }
    var sport by remember { mutableStateOf("bike") }
    var amount by remember { mutableStateOf("") }
    var day by remember { mutableStateOf(java.time.LocalDate.now().toString()) }
    var planTitle by remember { mutableStateOf("") }
    var planPlace by remember { mutableStateOf("") }
    var planTime by remember { mutableStateOf("10:00") }
    var planAmount by remember { mutableStateOf("20") }
    var planDuration by remember { mutableStateOf("90") }
    var messageText by remember { mutableStateOf("") }
    var recipient by remember { mutableStateOf("") }
    var giftVisible by remember { mutableStateOf(false) }
    var groupMode by remember { mutableStateOf(false) }
    val selectedParticipants = remember { mutableStateListOf<String>() }
    var busy by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf("Φόρτωση παιχνιδιού…") }

    fun refresh() {
        scope.launch {
            busy = true
            try {
                data = withContext(Dispatchers.IO) { VoltesRepository.gameAction(context, "state") }
                notice = "Τα στοιχεία ενημερώθηκαν."
            } catch (e: Exception) { notice = e.message ?: "Αποτυχία φόρτωσης." }
            finally { busy = false }
        }
    }
    fun adminRefresh() {
        scope.launch {
            try {
                adminData = withContext(Dispatchers.IO) { VoltesRepository.gameAction(context, "admin_state", admin = true) }
                seasonState = withContext(Dispatchers.IO) { VoltesRepository.gameAction(context, "season_state", admin = true) }
            } catch (e: Exception) { notice = e.message ?: "Δεν φορτώθηκε η διαχείριση." }
        }
    }
    fun adminChange(action: String, fields: JSONObject, success: String) {
        scope.launch {
            busy = true
            try {
                withContext(Dispatchers.IO) { VoltesRepository.gameAction(context, action, fields, admin = true) }
                adminData = withContext(Dispatchers.IO) { VoltesRepository.gameAction(context, "admin_state", admin = true) }
                notice = success
            } catch (e: Exception) { notice = e.message ?: "Η ρύθμιση δεν αποθηκεύτηκε." }
            finally { busy = false }
        }
    }

    fun adminAct(action: String, id: String) {
        scope.launch {
            busy = true
            try {
                withContext(Dispatchers.IO) { VoltesRepository.gameAction(context, action, JSONObject().put("target", id), admin = true) }
                adminData = withContext(Dispatchers.IO) { VoltesRepository.gameAction(context, "admin_state", admin = true) }
                data = withContext(Dispatchers.IO) { VoltesRepository.gameAction(context, "state") }
                notice = "Η διαχείριση ενημερώθηκε."
            } catch (e: Exception) { notice = e.message ?: "Η ενέργεια απέτυχε." }
            finally { busy = false }
        }
    }
    fun act(action: String, fields: JSONObject = JSONObject(), success: String = "Η ενέργεια ολοκληρώθηκε.") {
        scope.launch {
            busy = true
            try {
                withContext(Dispatchers.IO) { VoltesRepository.gameAction(context, action, fields) }
                data = withContext(Dispatchers.IO) { VoltesRepository.gameAction(context, "state") }
                notice = success
            } catch (e: Exception) { notice = e.message ?: "Η ενέργεια απέτυχε." }
            finally { busy = false }
        }
    }

    LaunchedEffect(member?.name) {
        data = null
        if (member != null) {
            busy = true
            try {
                data = withContext(Dispatchers.IO) { VoltesRepository.gameAction(context, "state") }
                notice = "Έτοιμο."
            } catch (e: Exception) { notice = e.message ?: "Δεν φορτώθηκε το παιχνίδι." }
            finally { busy = false }
        }
    }

    if (member == null) {
        GameCard {
            Text("Δραστηριότητες & ανταμοιβές", color = gameWhite, fontSize = 19.sp, fontWeight = FontWeight.Bold)
            Text("Συνδέσου στο προφίλ Ποδηλασίας για να συμμετάσχεις στο παιχνίδι της ομάδας.", color = gameMuted)
            Button(onClick = onNeedLogin) { Text("Σύνδεση μέλους") }
        }
        return
    }

    val current = data
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("🏆 Δραστηριότητες", color = gameWhite, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            TextButton(enabled = !busy, onClick = { refresh() }) { Text("↻ Ανανέωση", color = gameAccent) }
        }
        Text(notice, color = gameMuted, fontSize = 11.sp)
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth(), color = gameAccent)
        if (current == null) {
            GameCard { Text("Δεν υπάρχουν διαθέσιμα στοιχεία.", color = gameMuted); Button(onClick = { refresh() }) { Text("Δοκιμή ξανά") } }
            return@Column
        }
        val status = current.optString("status")
        if (status != "approved") {
            GameCard {
                Text(if (status == "pending") "Αναμονή έγκρισης Admin" else if (status == "rejected") "Η αίτηση δεν εγκρίθηκε" else "Συμμετοχή στο παιχνίδι", color = gameWhite, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text(if (status == "pending") "Η αίτησή σου είναι σε αναμονή. Θα ενεργοποιηθεί μόλις εγκριθεί." else "Η συμμετοχή γίνεται με το υπάρχον προφίλ της ομάδας.", color = gameMuted)
                if (status == "unregistered" || status == "rejected") Button(enabled = !busy, onClick = { act("join", success = "Η αίτηση υποβλήθηκε.") }) { Text("Υποβολή αίτησης") }
            }
            return@Column
        }

        val tabs = listOf("activity" to "Άθληση", "shop" to "Κατάστημα", "gift" to "Δώρα", "appearance" to "Εμφάνιση", "plans" to "Ομαδικά", "awards" to "Επιτεύγματα", "members" to "Κατάταξη", "chat" to "Chat", "private" to "Μηνύματα") + if (isAdmin) listOf("admin" to "Admin") else emptyList()
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            tabs.forEach { (key, label) ->
                Button(onClick = { tab = key }, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = if (tab == key) gameAccent else gamePanel, contentColor = if (tab == key) Color(0xFF07140A) else gameWhite)) {
                    Text(label, fontSize = 12.sp)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        when (tab) {
            "admin" -> {
                LaunchedEffect(tab, isAdmin) {
                    if (isAdmin && tab == "admin") {
                        if (adminData == null) adminRefresh()
                        runCatching { seasonState = withContext(Dispatchers.IO) { VoltesRepository.gameAction(context, "season_state", admin = true) } }
                    }
                }
                val a = adminData
                if (a == null) {
                    GameCard { Text("Φόρτωση διαχείρισης…", color = gameMuted); Button(onClick = { adminRefresh() }) { Text("Ανανέωση") } }
                } else {
                    GameCard {
                        Text("Εκκρεμείς εγκρίσεις", color = gameWhite, fontWeight = FontWeight.Bold)
                        Text("Έγκρινε μέλη και δραστηριότητες πριν πιστωθούν οι ανταμοιβές.", color = gameMuted, fontSize = 12.sp)
                        Button(enabled = !busy, onClick = { adminRefresh() }) { Text("↻ Ανανέωση") }
                    }
                    val pendingMembers = a.optJSONArray("pendingMembers") ?: JSONArray()
                    GameCard {
                        Text("Νέα μέλη · ${pendingMembers.length()}", color = gameWhite, fontWeight = FontWeight.Bold)
                        if (pendingMembers.length() == 0) Text("Δεν υπάρχουν αιτήσεις.", color = gameMuted)
                        for (i in 0 until pendingMembers.length()) {
                            val m = pendingMembers.optJSONObject(i) ?: continue
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(m.optString("name"), color = gameWhite)
                                Button(enabled = !busy, onClick = { adminAct("approve_member", m.optString("id")) }) { Text("Έγκριση") }
                            }
                        }
                    }
                    val pendingActivities = a.optJSONArray("pendingActivities") ?: JSONArray()
                    GameCard {
                        Text("Δραστηριότητες · ${pendingActivities.length()}", color = gameWhite, fontWeight = FontWeight.Bold)
                        if (pendingActivities.length() == 0) Text("Δεν υπάρχουν εκκρεμείς καταχωρίσεις.", color = gameMuted)
                        for (i in 0 until pendingActivities.length()) {
                            val v = pendingActivities.optJSONObject(i) ?: continue
                            Text(v.optString("name") + " · " + v.optString("sport") + " · " + v.optString("amount") + " · " + v.optString("day"), color = gameMuted, fontSize = 12.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(enabled = !busy, onClick = { adminAct("approve_activity", v.optString("id")) }) { Text("Έγκριση") }
                                TextButton(enabled = !busy, onClick = { adminAct("reject_activity", v.optString("id")) }) { Text("Απόρριψη", color = Color(0xFFFF7777)) }
                            }
                        }
                    }
                    val pendingGroups = a.optJSONArray("pendingGroups") ?: JSONArray()
                    GameCard {
                        Text("Ομαδικές δραστηριότητες · ${pendingGroups.length()}", color = gameWhite, fontWeight = FontWeight.Bold)
                        if (pendingGroups.length() == 0) Text("Δεν υπάρχουν εκκρεμείς ομαδικές δραστηριότητες.", color = gameMuted)
                        for (i in 0 until pendingGroups.length()) {
                            val g = pendingGroups.optJSONObject(i) ?: continue
                            Text(g.optString("name") + " · " + g.optString("sport") + " · " + g.optString("amount") + " · " + g.optString("day") + " · " + g.optInt("people") + " συμμετέχοντες · " + g.optInt("waiting") + " αναμονή", color = gameMuted, fontSize = 12.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(enabled = !busy && g.optInt("waiting") == 0, onClick = { adminAct("approve_group", g.optString("id")) }) { Text("Έγκριση") }
                                TextButton(enabled = !busy, onClick = { adminAct("reject_group", g.optString("id")) }) { Text("Απόρριψη", color = Color(0xFFFF7777)) }
                            }
                        }
                    }
                    val rates = a.optJSONArray("rates") ?: JSONArray()
                    GameCard {
                        Text("Ρυθμίσεις ανταμοιβών", color = gameWhite, fontWeight = FontWeight.Bold)
                        for (i in 0 until rates.length()) {
                            val r = rates.optJSONObject(i) ?: continue
                            val key = r.optString("sport")
                            val rateValue = rateDrafts[key] ?: r.optString("rate")
                            val capValue = capDrafts[key] ?: r.optString("daily_cap")
                            Text(key, color = gameAccent, fontWeight = FontWeight.SemiBold)
                            OutlinedTextField(value = rateValue, onValueChange = { rateDrafts = rateDrafts + (key to it) }, label = { Text("Νομίσματα ανά μονάδα") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                            OutlinedTextField(value = capValue, onValueChange = { capDrafts = capDrafts + (key to it) }, label = { Text("Ημερήσιο όριο") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                            Button(enabled = !busy && rateValue.toIntOrNull() != null && capValue.toIntOrNull() != null, onClick = { adminChange("set_rate", JSONObject().put("sport", key).put("rate", rateValue.toInt()).put("cap", capValue.toInt()), "Η ανταμοιβή ενημερώθηκε.") }) { Text("Αποθήκευση $key") }
                        }
                    }
                    val multipliers = a.optJSONArray("multipliers") ?: JSONArray()
                    GameCard {
                        Text("Πολλαπλασιαστές ομαδικών δραστηριοτήτων", color = gameWhite, fontWeight = FontWeight.Bold)
                        for (i in 0 until multipliers.length()) {
                            val m = multipliers.optJSONObject(i) ?: continue
                            val people = m.optInt("people")
                            val value = multiplierDrafts[people] ?: m.optString("multiplier")
                            Text("$people άτομα", color = gameMuted)
                            OutlinedTextField(value = value, onValueChange = { multiplierDrafts = multiplierDrafts + (people to it) }, label = { Text("Πολλαπλασιαστής") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                            Button(enabled = !busy && value.toDoubleOrNull() != null, onClick = { adminChange("set_multiplier", JSONObject().put("people", people).put("multiplier", value.toDouble()), "Ο πολλαπλασιαστής ενημερώθηκε.") }) { Text("Αποθήκευση") }
                        }
                    }
                    val adminCatalog = a.optJSONArray("catalog") ?: JSONArray()
                    GameCard {
                        Text("Τιμές καταστήματος", color = gameWhite, fontWeight = FontWeight.Bold)
                        for (i in 0 until adminCatalog.length()) {
                            val item = adminCatalog.optJSONObject(i) ?: continue
                            val id = item.optString("id")
                            val value = priceDrafts[id] ?: item.optString("price")
                            Text(item.optString("name"), color = gameMuted)
                            OutlinedTextField(value = value, onValueChange = { priceDrafts = priceDrafts + (id to it) }, label = { Text("Τιμή σε νομίσματα") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                            Button(enabled = !busy && value.toIntOrNull() != null && value.toInt() >= 0, onClick = { adminChange("set_price", JSONObject().put("item", id).put("price", value.toInt()), "Η τιμή ενημερώθηκε.") }) { Text("Αποθήκευση τιμής") }
                        }
                    }
                    GameCard {
                        Text("Προεπισκόπηση οικονομίας", color = gameWhite, fontWeight = FontWeight.Bold)
                        Text("Οι αλλαγές εφαρμόζονται μόνο μετά από ξεχωριστή επιβεβαίωση.", color = gameMuted, fontSize = 12.sp)
                        OutlinedTextField(value = rewardFactor, onValueChange = { rewardFactor = it }, label = { Text("Συντελεστής ανταμοιβών (0.5–3)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                        OutlinedTextField(value = paceFactor, onValueChange = { paceFactor = it }, label = { Text("Συντελεστής τιμών (1–3)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                        Button(enabled = !busy && rewardFactor.toDoubleOrNull()?.let { it in 0.5..3.0 } == true && paceFactor.toDoubleOrNull()?.let { it in 1.0..3.0 } == true, onClick = {
                            scope.launch {
                                busy = true
                                try { economyPreview = withContext(Dispatchers.IO) { VoltesRepository.gameAction(context, "economy_plan", JSONObject().put("reward", rewardFactor.toDouble()).put("pace", paceFactor.toDouble()), admin = true) }; notice = "Η προεπισκόπηση ετοιμάστηκε." }
                                catch (e: Exception) { notice = e.message ?: "Αποτυχία προεπισκόπησης." }
                                finally { busy = false }
                            }
                        }) { Text("Υπολογισμός πλάνου") }
                        economyPreview?.let { preview ->
                            Text("Προϊόντα: ${preview.optInt("item_count")} · συνολική αξία ${preview.optLong("old_total")} → ${preview.optLong("new_total")} νομίσματα", color = gameMuted, fontSize = 12.sp)
                            Button(enabled = !busy, onClick = {
                                scope.launch {
                                    busy = true
                                    try {
                                        withContext(Dispatchers.IO) { VoltesRepository.gameAction(context, "economy_apply", JSONObject().put("reward", preview.optDouble("reward")).put("pace", preview.optDouble("pace")).put("expected", preview.optString("fingerprint")), admin = true) }
                                        economyPreview = null
                                        adminData = withContext(Dispatchers.IO) { VoltesRepository.gameAction(context, "admin_state", admin = true) }
                                        notice = "Το πλάνο οικονομίας εφαρμόστηκε."
                                    } catch (e: Exception) { notice = e.message ?: "Δεν εφαρμόστηκε το πλάνο." }
                                    finally { busy = false }
                                }
                            }) { Text("Εφαρμογή αλλαγών") }
                        }
                    }
                    val season = seasonState?.optJSONObject("current")
                    GameCard {
                        Text("Διαχείριση σεζόν", color = gameWhite, fontWeight = FontWeight.Bold)
                        if (season == null) Text("Δεν φορτώθηκαν τα στοιχεία σεζόν.", color = gameMuted)
                        else {
                            Text("Σεζόν #${season.optInt("season_no")} · έναρξη ${season.optString("started_on")}", color = gameAccent)
                            Text("Εκκρεμείς παλιές δραστηριότητες: ${seasonState?.optInt("pending_old") ?: 0}", color = gameMuted)
                            Button(enabled = !busy && (seasonState?.optInt("pending_old") ?: 1) == 0, onClick = { confirmSeason = true }) { Text("Έναρξη νέας σεζόν") }
                        }
                    }
                    if (confirmSeason) AlertDialog(onDismissRequest = { confirmSeason = false }, title = { Text("Νέα σεζόν") }, text = { Text("Η τρέχουσα κατάταξη θα αρχειοθετηθεί. Οι παλιές δραστηριότητες δεν διαγράφονται.") }, confirmButton = { TextButton(enabled = !busy, onClick = {
                        scope.launch {
                            busy = true
                            try {
                                val currentSeason = seasonState?.optJSONObject("current") ?: throw IllegalStateException("Δεν βρέθηκε ενεργή σεζόν.")
                                withContext(Dispatchers.IO) { VoltesRepository.gameAction(context, "season_start", JSONObject().put("expected", currentSeason.optInt("season_no")), admin = true) }
                                seasonState = withContext(Dispatchers.IO) { VoltesRepository.gameAction(context, "season_state", admin = true) }
                                data = withContext(Dispatchers.IO) { VoltesRepository.gameAction(context, "state") }
                                notice = "Η νέα σεζόν ξεκίνησε."
                            } catch (e: Exception) { notice = e.message ?: "Δεν ξεκίνησε νέα σεζόν." }
                            finally { busy = false; confirmSeason = false }
                        }
                    }) { Text("Επιβεβαίωση") } }, dismissButton = { TextButton(onClick = { confirmSeason = false }) { Text("Άκυρο") } })
                }
            }
            "activity" -> {
                val sports = listOf("bike" to "🚴 Ποδηλασία", "run" to "🏃 Τρέξιμο", "walk" to "🚶 Περπάτημα", "gym" to "🏋️ Γυμναστήριο", "steps" to "👣 Βήματα")
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    sports.forEach { (key, label) -> FilterChip(selected = sport == key, onClick = { sport = key }, label = { Text(label, fontSize = 11.sp) }) }
                }
                if (sport == "steps") {
                    GameCard {
                        Text("Αυτόματος συγχρονισμός βημάτων", color = gameWhite, fontWeight = FontWeight.Bold)
                        Text("Τα βήματα καταχωρίζονται από το Activity μέσω Health Connect. Ο συγχρονισμός και οι ανταμοιβές εμφανίζονται εδώ μετά την ενημέρωση.", color = gameMuted)
                        val totals = current.optJSONObject("totals") ?: JSONObject()
                        val stepActivities = current.optJSONArray("activities") ?: JSONArray()
                        val syncedDays = (0 until stepActivities.length()).count { stepActivities.optJSONObject(it)?.optString("sport") == "steps" }
                        Text("Σύνολο βημάτων: ${totals.optString("steps", "0")}", color = gameAccent)
                        Text("Ημέρες με συγχρονισμό: $syncedDays", color = gameMuted, fontSize = 11.sp)
                    }
                } else {
                    GameCard {
                        Text("Νέα δραστηριότητα", color = gameWhite, fontWeight = FontWeight.Bold)
                        OutlinedTextField(value = amount, onValueChange = { amount = it }, label = { Text(if (sport == "gym") "Λεπτά" else "Χιλιόμετρα") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                        OutlinedTextField(value = day, onValueChange = { day = it }, label = { Text("Ημερομηνία (YYYY-MM-DD)") }, singleLine = true)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Ομαδική δραστηριότητα", color = gameWhite)
                            Switch(checked = groupMode, onCheckedChange = { groupMode = it; selectedParticipants.clear() })
                        }
                        if (groupMode) {
                            val people = current.optJSONArray("members") ?: JSONArray()
                            Text("Επίλεξε τα μέλη που συμμετείχαν μαζί σου:", color = gameMuted, fontSize = 12.sp)
                            for (i in 0 until people.length()) {
                                val p = people.optJSONObject(i) ?: continue
                                if (p.optString("name") == member.name) continue
                                val id = p.optString("id")
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(p.optString("name"), color = gameWhite)
                                    Checkbox(checked = selectedParticipants.contains(id), onCheckedChange = { checked ->
                                        if (checked && id.isNotBlank() && !selectedParticipants.contains(id)) selectedParticipants.add(id)
                                        else selectedParticipants.remove(id)
                                    })
                                }
                            }
                        }
                        Text("Η καταχώριση χρειάζεται έγκριση Admin. Ισχύει ημερήσιο όριο ανά άθλημα.", color = gameMuted, fontSize = 11.sp)
                        Button(enabled = !busy && amount.toDoubleOrNull()?.let { it > 0 } == true && (!groupMode || selectedParticipants.isNotEmpty()) && runCatching { java.time.LocalDate.parse(day) }.isSuccess, onClick = {
                            val fields = JSONObject().put("requestId", UUID.randomUUID().toString()).put("sport", sport).put("amount", amount.toDouble()).put("day", day)
                            if (groupMode) fields.put("participants", JSONArray(selectedParticipants.toList()))
                            act(if (groupMode) "group_activity" else "activity", fields, if (groupMode) "Η ομαδική δραστηριότητα στάλθηκε για επιβεβαίωση." else "Η δραστηριότητα καταχωρίστηκε για έγκριση.")
                            amount = ""; selectedParticipants.clear(); groupMode = false
                        }) { Text(if (groupMode) "Υποβολή ομαδικής δραστηριότητας" else "Καταχώριση") }
                    }
                }
                val groups = current.optJSONArray("groups") ?: JSONArray()
                for (i in 0 until groups.length()) {
                    val g = groups.optJSONObject(i) ?: continue
                    if (g.optString("my_status") == "invited") GameCard {
                        Text("Πρόσκληση ομαδικής δραστηριότητας", color = gameWhite, fontWeight = FontWeight.Bold)
                        Text(g.optString("organizer") + " · " + g.optString("sport") + " · " + g.optString("day") + " · " + g.optString("amount"), color = gameMuted)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(enabled = !busy, onClick = { act("confirm_group", JSONObject().put("target", g.optString("id")), "Η συμμετοχή επιβεβαιώθηκε.") }) { Text("Αποδοχή") }
                            TextButton(enabled = !busy, onClick = { act("decline_group", JSONObject().put("target", g.optString("id")), "Η πρόσκληση απορρίφθηκε.") }) { Text("Άρνηση", color = Color(0xFFFF7777)) }
                        }
                    }
                }
                GameCard {
                    Text("Σύνολα εγκεκριμένων δραστηριοτήτων", color = gameWhite, fontWeight = FontWeight.Bold)
                    val totals = current.optJSONObject("totals") ?: JSONObject()
                    sports.forEach { (key, label) -> Text("$label: ${totals.optString(key, "0")} ${if (key == "gym") "λεπτά" else if (key == "steps") "βήματα" else "km"}", color = gameMuted) }
                }
                val activities = current.optJSONArray("activities") ?: JSONArray()
                GameCard {
                    Text("Ιστορικό", color = gameWhite, fontWeight = FontWeight.Bold)
                    if (activities.length() == 0) Text("Δεν υπάρχουν καταχωρίσεις.", color = gameMuted)
                    for (i in 0 until activities.length()) {
                        val a = activities.optJSONObject(i) ?: continue
                        Text("${a.optString("day")} · ${a.optString("sport")} · ${a.optString("amount")} · ${a.optString("status")} · +${a.optInt("reward")} 🪙", color = gameMuted, fontSize = 12.sp)
                    }
                }
            }
            "shop" -> {
                val coins = current.optInt("coins")
                GameCard { Text("Πορτοφόλι", color = gameMuted); Text("$coins 🪙", color = gameAccent, fontSize = 25.sp, fontWeight = FontWeight.Bold); Text("XP: ${current.optInt("xp")}", color = gameMuted) }
                val catalog = current.optJSONArray("catalog") ?: JSONArray()
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
                    items((0 until catalog.length()).mapNotNull { catalog.optJSONObject(it) }) { item ->
                        GameCard {
                            Text(item.optString("icon") + " " + item.optString("name"), color = gameWhite, fontWeight = FontWeight.Bold)
                            Text("${item.optString("category")} · ${item.optInt("price")} 🪙", color = gameMuted)
                            Button(enabled = !busy && coins >= item.optInt("price") && !isOwned(current, item.optString("id")), onClick = { act("buy", JSONObject().put("requestId", UUID.randomUUID().toString()).put("item", item.optString("id")).put("expectedPrice", item.optInt("price")), "Το αντικείμενο αγοράστηκε.") }) { Text(if (isOwned(current, item.optString("id"))) "Αποκτήθηκε" else "Αγορά") }
                        }
                    }
                }
            }
            "plans" -> {
                GameCard {
                    Text("Νέα ομαδική δραστηριότητα", color = gameWhite, fontWeight = FontWeight.Bold)
                    OutlinedTextField(value = planTitle, onValueChange = { planTitle = it }, label = { Text("Τίτλος") }, singleLine = true)
                    OutlinedTextField(value = planPlace, onValueChange = { planPlace = it }, label = { Text("Σημείο συνάντησης") }, singleLine = true)
                    OutlinedTextField(value = day, onValueChange = { day = it }, label = { Text("Ημερομηνία") }, singleLine = true)
                    OutlinedTextField(value = planTime, onValueChange = { planTime = it }, label = { Text("Ώρα") }, singleLine = true)
                    OutlinedTextField(value = planAmount, onValueChange = { planAmount = it }, label = { Text("Απόσταση / διάρκεια") }, singleLine = true)
                    OutlinedTextField(value = planDuration, onValueChange = { planDuration = it }, label = { Text("Διάρκεια σε λεπτά") }, singleLine = true)
                    Button(enabled = !busy && planTitle.length >= 2 && planPlace.length >= 2 && planAmount.toDoubleOrNull() != null && planDuration.toIntOrNull() != null, onClick = {
                        act("plan", JSONObject().put("requestId", UUID.randomUUID().toString()).put("sport", "bike").put("title", planTitle).put("place", planPlace).put("day", day).put("time", planTime).put("amount", planAmount.toDouble()).put("duration", planDuration.toInt()), "Η δραστηριότητα προγραμματίστηκε.")
                        planTitle = ""; planPlace = ""
                    }) { Text("Δημιουργία") }
                }
                val plans = current.optJSONArray("plans") ?: JSONArray()
                for (i in 0 until plans.length()) {
                    val plan = plans.optJSONObject(i) ?: continue
                    GameCard {
                        Text(plan.optString("title"), color = gameWhite, fontWeight = FontWeight.Bold)
                        Text("${plan.optString("day")} · ${plan.optString("start_time")} · ${plan.optString("place")}", color = gameMuted)
                        Text("Διοργανωτής: ${plan.optString("organizer")}", color = gameMuted, fontSize = 12.sp)
                        val people = plan.optJSONArray("participants") ?: JSONArray()
                        val joined = (0 until people.length()).any { people.optJSONObject(it)?.optString("name") == member.name }
                        if (plan.optString("organizer") != member.name && !joined) Button(enabled = !busy, onClick = { act("rsvp", JSONObject().put("target", plan.optString("id")), "Η συμμετοχή δηλώθηκε.") }) { Text("Συμμετοχή") }
                        if (plan.optString("organizer") == member.name) TextButton(enabled = !busy, onClick = { act("cancel_plan", JSONObject().put("target", plan.optString("id")), "Η δραστηριότητα ακυρώθηκε.") }) { Text("Ακύρωση", color = Color(0xFFFF7777)) }
                        else if (joined) TextButton(enabled = !busy, onClick = { act("leave_plan", JSONObject().put("target", plan.optString("id")), "Αποχώρησες από τη δραστηριότητα.") }) { Text("Αποχώρηση") }
                    }
                }
            }
            "gift" -> {
                val coins = current.optInt("coins")
                val people = current.optJSONArray("members") ?: JSONArray()
                GameCard {
                    Text("Στείλε δώρο σε μέλος", color = gameWhite, fontWeight = FontWeight.Bold)
                    Text("Διαθέσιμα νομίσματα: $coins 🪙", color = gameAccent)
                    for (i in 0 until people.length()) {
                        val p = people.optJSONObject(i) ?: continue
                        if (p.optString("name") == member.name) continue
                        FilterChip(selected = recipient == p.optString("id"), onClick = { recipient = p.optString("id") }, label = { Text(p.optString("name")) })
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Εμφάνιση δώρου στο προφίλ", color = gameMuted)
                        Switch(checked = giftVisible, onCheckedChange = { giftVisible = it })
                    }
                }
                val catalog = current.optJSONArray("catalog") ?: JSONArray()
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
                    items((0 until catalog.length()).mapNotNull { catalog.optJSONObject(it) }) { item ->
                        GameCard {
                            Text(item.optString("icon") + " " + item.optString("name"), color = gameWhite, fontWeight = FontWeight.Bold)
                            Text("${item.optInt("price")} 🪙", color = gameMuted)
                            Button(enabled = !busy && recipient.isNotBlank() && coins >= item.optInt("price"), onClick = {
                                act("gift", JSONObject().put("requestId", UUID.randomUUID().toString()).put("item", item.optString("id")).put("target", recipient).put("visible", giftVisible).put("expectedPrice", item.optInt("price")), "Το δώρο στάλθηκε.")
                            }) { Text("Αποστολή δώρου") }
                        }
                    }
                }
            }
            "appearance" -> {
                val owned = current.optJSONArray("owned") ?: JSONArray()
                val catalog = current.optJSONArray("catalog") ?: JSONArray()
                val appearance = current.optJSONObject("appearance") ?: JSONObject()
                GameCard {
                    Text("Εμφάνιση προφίλ", color = gameWhite, fontWeight = FontWeight.Bold)
                    Text("Ενεργό θέμα: ${current.optString("style", "blue")}", color = gameAccent)
                    listOf("blue", "gold", "green").forEach { style ->
                        Button(enabled = !busy && (style == "blue" || isOwned(current, style)), onClick = { act("style", JSONObject().put("style", style), "Το θέμα προφίλ άλλαξε.") }) { Text(style) }
                    }
                }
                for (i in 0 until owned.length()) {
                    val id = owned.optString(i)
                    val item = (0 until catalog.length()).mapNotNull { catalog.optJSONObject(it) }.firstOrNull { it.optString("id") == id } ?: continue
                    val category = item.optString("source_category")
                    if (category !in listOf("color", "frame", "background", "effect", "title", "trophy")) continue
                    val equipped = appearance.optString(category) == id
                    GameCard {
                        Text(item.optString("name"), color = gameWhite, fontWeight = FontWeight.Bold)
                        Text(category, color = gameMuted)
                        Button(enabled = !busy, onClick = {
                            if (equipped) act("unequip", JSONObject().put("category", category), "Η εμφάνιση αφαιρέθηκε.")
                            else act("equip", JSONObject().put("item", id), "Η εμφάνιση εφαρμόστηκε.")
                        }) { Text(if (equipped) "Αφαίρεση" else "Εφαρμογή") }
                    }
                }
            }
            "private" -> {
                val people = current.optJSONArray("members") ?: JSONArray()
                GameCard {
                    Text("Προσωπικά μηνύματα", color = gameWhite, fontWeight = FontWeight.Bold)
                    for (i in 0 until people.length()) {
                        val p = people.optJSONObject(i) ?: continue
                        if (p.optString("name") == member.name) continue
                        FilterChip(selected = recipient == p.optString("id"), onClick = { recipient = p.optString("id") }, label = { Text(p.optString("name")) })
                    }
                    OutlinedTextField(value = messageText, onValueChange = { messageText = it.take(500) }, label = { Text("Μήνυμα") })
                    Button(enabled = !busy && recipient.isNotBlank() && messageText.isNotBlank(), onClick = {
                        act("message", JSONObject().put("body", messageText).put("target", recipient), "Το προσωπικό μήνυμα στάλθηκε.")
                        messageText = ""
                    }) { Text("Αποστολή") }
                }
                val messages = current.optJSONArray("messages") ?: JSONArray()
                for (i in 0 until messages.length()) {
                    val m = messages.optJSONObject(i) ?: continue
                    if (m.optString("sender") != recipient && m.optString("recipient") != recipient) continue
                    GameCard { Text(m.optString("name"), color = gameAccent, fontWeight = FontWeight.Bold); Text(m.optString("body"), color = gameWhite); Text(m.optString("created_at"), color = gameMuted, fontSize = 10.sp) }
                }
            }
            "awards" -> {
                GameCard {
                    Text("Επίπεδο & επιτεύγματα", color = gameWhite, fontWeight = FontWeight.Bold)
                    Text("XP: ${current.optInt("xp")} · Νομίσματα: ${current.optInt("coins")} 🪙", color = gameAccent)
                    Text("Τα XP αυξάνονται από τις εγκεκριμένες δραστηριότητες. Τα αποκτήματα παραμένουν στο προφίλ σου.", color = gameMuted)
                }
                val owned = current.optJSONArray("owned") ?: JSONArray()
                GameCard {
                    Text("Τα αποκτήματά μου (${owned.length()})", color = gameWhite, fontWeight = FontWeight.Bold)
                    for (i in 0 until owned.length()) Text("• ${owned.optString(i)}", color = gameMuted)
                }
            }
            "members" -> {
                val members = current.optJSONArray("members") ?: JSONArray()
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
                    items((0 until members.length()).mapNotNull { members.optJSONObject(it) }) { m ->
                        GameCard {
                            Text(m.optString("name"), color = gameWhite, fontWeight = FontWeight.Bold)
                            Text("XP ${m.optInt("xp")} · ${m.optInt("coins")} 🪙", color = gameAccent)
                            val totals = m.optJSONObject("totals") ?: JSONObject()
                            Text("🚴 ${totals.optString("bike","0")} km · 🏃 ${totals.optString("run","0")} km · 🚶 ${totals.optString("walk","0")} km · 🏋️ ${totals.optString("gym","0")} λεπτά", color = gameMuted, fontSize = 11.sp)
                        }
                    }
                }
            }
            "chat" -> {
                GameCard {
                    Text("Ομαδική συνομιλία", color = gameWhite, fontWeight = FontWeight.Bold)
                    OutlinedTextField(value = messageText, onValueChange = { messageText = it.take(500) }, label = { Text("Μήνυμα") })
                    Button(enabled = !busy && messageText.isNotBlank(), onClick = { act("message", JSONObject().put("body", messageText), "Το μήνυμα στάλθηκε."); messageText = "" }) { Text("Αποστολή") }
                }
                val messages = current.optJSONArray("messages") ?: JSONArray()
                for (i in 0 until messages.length()) {
                    val m = messages.optJSONObject(i) ?: continue
                    GameCard { Text(m.optString("name"), color = gameAccent, fontWeight = FontWeight.Bold); Text(m.optString("body"), color = gameWhite); Text(m.optString("created_at"), color = gameMuted, fontSize = 10.sp) }
                }
            }
        }
    }
}

private fun isOwned(data: JSONObject, id: String): Boolean {
    val owned = data.optJSONArray("owned") ?: return false
    return (0 until owned.length()).any { owned.optString(it) == id }
}

@Composable
private fun GameCard(content: @Composable ColumnScope.() -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = gamePanel), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(13.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}
