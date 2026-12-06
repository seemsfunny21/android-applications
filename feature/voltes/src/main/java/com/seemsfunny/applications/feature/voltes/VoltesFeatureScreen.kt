package com.seemsfunny.applications.feature.voltes

import android.Manifest
import android.graphics.BitmapFactory
import android.util.Base64
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import gr.seemsfunny.activitybridge.NativeModulePushCard
import gr.seemsfunny.activitybridge.NativeVoltesRepository
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

private val bg = Color(0xFF0B1220)
private val panel = Color(0xFF17365F)
private val accent = Color(0xFF307DDD)
private val muted = Color(0xFFE1EDFF)

@Composable
fun VoltesFeatureScreen(onBack: () -> Unit, onOpenActivity: () -> Unit = {}) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var theme by remember { mutableStateOf(context.getSharedPreferences("voltes-native-ui", 0).getString("theme", "blue") ?: "blue") }
    val bg = when (theme) { "green" -> Color(0xFF09140F); "white" -> Color(0xFFF4F7FB); "black" -> Color(0xFF050505); else -> Color(0xFF0B1220) }
    val panel = when (theme) { "green" -> Color(0xFF204D32); "white" -> Color.White; "black" -> Color(0xFF191919); else -> Color(0xFF17365F) }
    val accent = when (theme) { "green" -> Color(0xFF267E45); "white" -> Color(0xFF1F64A9); "black" -> Color(0xFF424242); else -> Color(0xFF307DDD) }
    val muted = when (theme) { "green" -> Color(0xFFE2F5E8); "white" -> Color(0xFF415970); "black" -> Color(0xFFDDDDDD); else -> Color(0xFFE1EDFF) }
    val foreground = if (theme == "white") Color(0xFF17283B) else Color.White
    val navColor = when (theme) { "green" -> Color(0xFF163921); "white" -> Color(0xFFE6EEF7); "black" -> Color(0xFF111111); else -> Color(0xF7122B50) }
    val activeColor = when (theme) { "green" -> Color(0xFF327B4A); "white" -> Color(0xFFC4DAEF); "black" -> Color(0xFF353535); else -> Color(0xFF285B9A) }
    var state by remember { mutableStateOf(VoltesState(emptyList(), 0)) }
    var member by remember { mutableStateOf<VoltesMember?>(null) }
    var tab by remember { mutableStateOf("rides") }
    var directoryMode by rememberSaveable { mutableStateOf("members") }
    var selectedDirectoryMember by rememberSaveable { mutableStateOf<String?>(null) }
    var gameDirectoryState by remember { mutableStateOf<JSONObject?>(null) }
    var directoryBusy by remember { mutableStateOf(false) }
    var rankingSport by rememberSaveable { mutableStateOf("xp") }
    var rankingPeriod by rememberSaveable { mutableStateOf("all") }
    var loading by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("Φόρτωση δεδομένων…") }
    var pushEnabled by remember { mutableStateOf(false) }
    var pushBusy by remember { mutableStateOf(false) }
    var pushMessage by remember { mutableStateOf("") }

    fun loadGameDirectoryRanking() {
        if (member == null || directoryBusy) return
        directoryBusy = true
        scope.launch {
            try {
                gameDirectoryState = withContext(Dispatchers.IO) { VoltesRepository.gameAction(context, "state") }
            } catch (e: Exception) {
                message = e.message ?: "Δεν φορτώθηκε η αθλητική κατάταξη."
            } finally {
                directoryBusy = false
            }
        }
    }

    fun registerVoltesPush() {
        if (FirebaseApp.getApps(context).isEmpty()) {
            pushMessage = "Δεν έχει προστεθεί google-services.json για το gr.seemsfunny.applications.native."
            return
        }
        pushBusy = true
        FirebaseMessaging.getInstance().token
            .addOnSuccessListener { token ->
                scope.launch {
                    try {
                        withContext(Dispatchers.IO) {
                            NativeVoltesRepository.fcm(context, "register", fcmToken = token)
                            NativeVoltesRepository.fcm(context, "voltesEnabled", enabled = true)
                        }
                        pushEnabled = true
                        pushMessage = "Ενεργοποιήθηκαν οι ειδοποιήσεις νέων βολτών και προειδοποιήσεων βροχής."
                    } catch (e: Exception) {
                        pushMessage = e.message ?: "Δεν ήταν δυνατή η ενεργοποίηση."
                    } finally { pushBusy = false }
                }
            }
            .addOnFailureListener { error ->
                pushBusy = false
                pushMessage = error.message ?: "Δεν ήταν δυνατή η λήψη FCM token."
            }
    }

    val pushPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) registerVoltesPush()
        else pushMessage = "Χρειάζεται άδεια ειδοποιήσεων Android για να εμφανίζονται τα μηνύματα."
    }

    fun enableVoltesPush() {
        if (FirebaseApp.getApps(context).isEmpty()) {
            pushMessage = "Λείπει το google-services.json για το gr.seemsfunny.applications.native."
            return
        }
        if (Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            pushPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else registerVoltesPush()
    }

    fun updateVoltesPush(enabled: Boolean) {
        scope.launch {
            pushBusy = true
            try {
                withContext(Dispatchers.IO) {
                    NativeVoltesRepository.fcm(context, "voltesEnabled", enabled = enabled)
                }
                pushEnabled = enabled
                pushMessage = if (enabled) "Οι ειδοποιήσεις Ποδηλασίας ενεργοποιήθηκαν." else "Οι ειδοποιήσεις Ποδηλασίας απενεργοποιήθηκαν. Οι ειδοποιήσεις των άλλων εφαρμογών δεν επηρεάζονται."
            } catch (e: Exception) { pushMessage = e.message ?: "Η αλλαγή απέτυχε." }
            finally { pushBusy = false }
        }
    }

    fun testVoltesPush() {
        scope.launch {
            pushBusy = true
            try {
                withContext(Dispatchers.IO) { NativeVoltesRepository.fcm(context, "voltesTest") }
                pushMessage = "Στάλθηκε δοκιμαστική ειδοποίηση."
            } catch (e: Exception) { pushMessage = e.message ?: "Η δοκιμή απέτυχε." }
            finally { pushBusy = false }
        }
    }
    var name by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var register by remember { mutableStateOf(false) }
    var bootstrapName by remember { mutableStateOf<String?>(null) }
    var bootstrapPassword by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirmNew by remember { mutableStateOf("") }

    suspend fun refresh() { state = withContext(Dispatchers.IO) { VoltesRepository.loadState() } }

    LaunchedEffect(tab, member?.name) {
        if (tab == "profile") {
            try {
                val status = withContext(Dispatchers.IO) { NativeVoltesRepository.fcm(context, "status") }
                pushEnabled = status.optBoolean("voltesEnabled", false)
            } catch (_: Exception) { pushEnabled = false }
        }
    }
    LaunchedEffect(tab, directoryMode, member?.name) {
        if (tab == "directory" && directoryMode == "ranking" && member != null) loadGameDirectoryRanking()
    }

    LaunchedEffect(Unit) {
        loading = true
        try {
            member = withContext(Dispatchers.IO) { VoltesRepository.restoreSession(context) }
            refresh()
            message = "Τα δεδομένα της ομάδας ενημερώθηκαν."
        } catch (e: Exception) { message = e.message ?: "Δεν ήταν δυνατή η φόρτωση." }
        finally { loading = false }
    }

    MaterialTheme {
        Surface(Modifier.fillMaxSize(), color = bg) {
            Column(Modifier.fillMaxSize().background(bg).padding(16.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    gr.seemsfunny.activitybridge.ApplicationsBackButton(onClick = onBack)
                    TextButton(enabled = !loading, onClick = {
                        scope.launch {
                            loading = true
                            try { refresh(); message = "Η λίστα ανανεώθηκε." }
                            catch (e: Exception) { message = e.message ?: "Αποτυχία ανανέωσης." }
                            finally { loading = false }
                        }
                    }) { Text("Ανανέωση", color = accent) }
                }
                Text("Ποδηλασία στα Ιωάννινα", color = foreground, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                Text("Η παρέα μας, οι διαδρομές μας", color = muted, fontSize = 13.sp)
                Spacer(Modifier.height(12.dp))
                if (loading) LinearProgressIndicator(Modifier.fillMaxWidth(), color = accent)
                Text(message, color = muted, fontSize = 12.sp, modifier = Modifier.padding(vertical = 5.dp))

                when (tab) {
                    "directory" -> {
                        val orderedMembers = state.publicMembers.sortedWith(compareByDescending<VoltesPublicMember> { it.activityCount }.thenBy { it.name })
                        val total = orderedMembers.firstOrNull()?.activityTotal ?: 0
                        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                            item {
                                Card(colors = CardDefaults.cardColors(containerColor = panel)) {
                                    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text("Μέλη & κατάταξη", color = foreground, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            FilterChip(selected = directoryMode == "members", onClick = { directoryMode = "members"; selectedDirectoryMember = null }, label = { Text("Μέλη ομάδας") })
                                            FilterChip(selected = directoryMode == "ranking", onClick = { directoryMode = "ranking"; selectedDirectoryMember = null }, label = { Text("Κατάταξη") })
                                        }
                                        if (directoryMode == "members") Text(if (total > 0) "Κατάταξη βάσει συμμετοχών σε όλες τις " + total + " ολοκληρωμένες βόλτες της ομάδας." else "Η κατάταξη θα εμφανιστεί μετά την πρώτη ολοκληρωμένη βόλτα.", color = muted, fontSize = 11.sp)
                                        if (directoryMode == "ranking" && member == null) Text("Συνδέσου από το Προφίλ για την αθλητική κατάταξη.", color = muted, fontSize = 11.sp)
                                    }
                                }
                            }
                            if (selectedDirectoryMember != null) {
                                val selected = orderedMembers.firstOrNull { it.name == selectedDirectoryMember }
                                if (selected != null) item {
                                    Card(colors = CardDefaults.cardColors(containerColor = panel)) {
                                        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                            TextButton(onClick = { selectedDirectoryMember = null }) { Text("← Πίσω", color = accent) }
                                            Text(selected.name, color = foreground, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                                            Text("Συμμετοχές: " + selected.activityCount + "/" + selected.activityTotal, color = muted)
                                            Text("Χιλιόμετρα ομάδας: " + selected.activityKm, color = muted)
                                        }
                                    }
                                }
                            } else if (directoryMode == "ranking") {
                                if (member == null) {
                                    item { Text("Συνδέσου για να δεις την αθλητική κατάταξη.", color = muted, modifier = Modifier.padding(12.dp)) }
                                } else if (directoryBusy) {
                                    item { LinearProgressIndicator(Modifier.fillMaxWidth(), color = accent) }
                                } else if (gameDirectoryState?.optString("status") != "approved") {
                                    item { Text("Η συμμετοχή σου περιμένει έγκριση ή δεν υπάρχουν διαθέσιμα στοιχεία κατάταξης.", color = muted, modifier = Modifier.padding(12.dp)) }
                                } else {
                                    val gameMembersJson = gameDirectoryState?.optJSONArray("members") ?: JSONArray()
                                    val gameMembers = (0 until gameMembersJson.length()).mapNotNull { gameMembersJson.optJSONObject(it) }
                                    fun rankingValue(person: JSONObject): Double {
                                        if (rankingSport == "xp") return person.optDouble("xp")
                                        val totals = if (rankingPeriod == "all") person.optJSONObject("totals") else person.optJSONObject("period_totals")?.optJSONObject(rankingPeriod)
                                        return totals?.optDouble(rankingSport) ?: 0.0
                                    }
                                    val rankedMembers = gameMembers.sortedWith(compareByDescending<JSONObject> { rankingValue(it) }.thenBy { it.optString("name") })
                                    val sportOptions = listOf("xp" to "XP", "bike" to "Ποδηλασία", "run" to "Τρέξιμο", "walk" to "Περπάτημα", "gym" to "Γυμναστήριο", "steps" to "Βήματα")
                                    item {
                                        Card(colors = CardDefaults.cardColors(containerColor = panel)) {
                                            Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                                sportOptions.chunked(3).forEach { rowOptions ->
                                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                        rowOptions.forEach { (key, label) -> FilterChip(selected = rankingSport == key, onClick = { rankingSport = key }, label = { Text(label, fontSize = 10.sp) }) }
                                                    }
                                                }
                                                if (rankingSport != "xp") {
                                                    listOf("day" to "Σήμερα", "week" to "Εβδομάδα", "month" to "Μήνας", "year" to "Έτος", "season" to "Σεζόν", "all" to "Σύνολο").chunked(3).forEach { rowOptions ->
                                                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                            rowOptions.forEach { (key, label) -> FilterChip(selected = rankingPeriod == key, onClick = { rankingPeriod = key }, label = { Text(label, fontSize = 10.sp) }) }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    if (rankedMembers.isEmpty()) item { Text("Δεν υπάρχουν ακόμη δεδομένα κατάταξης.", color = muted, modifier = Modifier.padding(12.dp)) }
                                    items(rankedMembers, key = { it.optString("id").ifBlank { it.optString("name") } }) { person ->
                                        val name = person.optString("name")
                                        val xp = person.optInt("xp")
                                        val coins = person.optLong("coins")
                                        val totals = person.optJSONObject("totals") ?: JSONObject()
                                        val value = rankingValue(person)
                                        val unit = when (rankingSport) { "xp" -> "XP"; "bike", "run", "walk" -> "km"; "gym" -> "λεπτά"; else -> "χιλ. βήματα" }
                                        val publicAvatar = state.publicMembers.firstOrNull { it.name == name }?.avatarDataUrl.orEmpty()
                                        val avatar = remember(publicAvatar) {
                                            publicAvatar.substringAfter(",", "").takeIf { it.isNotBlank() }?.let { encoded ->
                                                runCatching { val bytes = Base64.decode(encoded, Base64.DEFAULT); BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap() }.getOrNull()
                                            }
                                        }
                                        Card(colors = CardDefaults.cardColors(containerColor = panel)) {
                                            Row(Modifier.fillMaxWidth().padding(10.dp), horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                                                Text(if (rankedMembers.indexOf(person) == 0) "🥇" else if (rankedMembers.indexOf(person) == 1) "🥈" else if (rankedMembers.indexOf(person) == 2) "🥉" else (rankedMembers.indexOf(person) + 1).toString(), color = foreground, fontWeight = FontWeight.Bold)
                                                if (avatar != null) Image(bitmap = avatar, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.size(38.dp).clip(CircleShape))
                                                else Box(Modifier.size(38.dp).background(activeColor, CircleShape), contentAlignment = androidx.compose.ui.Alignment.Center) { Text(name.take(1), color = foreground, fontWeight = FontWeight.Bold) }
                                                Column(Modifier.weight(1f)) {
                                                    Text(name, color = foreground, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                                    Text("Επίπεδο " + (1 + xp / 1000) + " · " + coins + " 🪙", color = muted, fontSize = 10.sp)
                                                    Text("🚴 " + totals.optDouble("bike") + " · 🏃 " + totals.optDouble("run") + " · 🚶 " + totals.optDouble("walk"), color = muted, fontSize = 9.sp)
                                                }
                                                Column(horizontalAlignment = androidx.compose.ui.Alignment.End) {
                                                    Text((if (value % 1.0 == 0.0) value.toLong().toString() else String.format(java.util.Locale("el"), "%.1f", value)) + " " + unit, color = accent, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                                    TextButton(onClick = { selectedDirectoryMember = name }) { Text("Προφίλ", color = accent, fontSize = 10.sp) }
                                                }
                                            }
                                        }
                                    }
                                }                            } else if (orderedMembers.isEmpty()) {
                                item { Text("Δεν έχουν προστεθεί μέλη ακόμη.", color = muted, modifier = Modifier.padding(12.dp)) }
                            } else {
                                items(orderedMembers, key = { it.name }) { person ->
                                    val percent = if (person.activityTotal > 0) (person.activityCount * 100 / person.activityTotal).coerceIn(0, 100) else 0
                                    val avatar = remember(person.avatarDataUrl) {
                                        person.avatarDataUrl.substringAfter(",", "").takeIf { it.isNotBlank() }?.let { encoded ->
                                            runCatching {
                                                val bytes = Base64.decode(encoded, Base64.DEFAULT)
                                                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                                            }.getOrNull()
                                        }
                                    }
                                    Card(colors = CardDefaults.cardColors(containerColor = panel)) {
                                        Row(Modifier.fillMaxWidth().padding(10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                                            if (avatar != null) Image(bitmap = avatar, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.size(42.dp).clip(CircleShape))
                                            else Box(Modifier.size(42.dp).background(activeColor, CircleShape), contentAlignment = androidx.compose.ui.Alignment.Center) {
                                                Text(person.name.trim().split(" ").take(2).mapNotNull { it.firstOrNull()?.uppercaseChar() }.joinToString(""), color = foreground, fontWeight = FontWeight.Bold)
                                            }
                                            Column(Modifier.weight(1f)) {
                                                Text(person.name, color = foreground, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                                Text("Συμμετοχές " + person.activityCount + "/" + person.activityTotal + " · " + percent + "%", color = muted, fontSize = 10.sp)
                                                Text("Χλμ. ομάδας: " + person.activityKm, color = muted, fontSize = 10.sp)
                                            }
                                            TextButton(onClick = { selectedDirectoryMember = person.name }) { Text("Προφίλ", color = accent) }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    "more" -> {
                        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                            item {
                                Card(colors = CardDefaults.cardColors(containerColor = panel)) {
                                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                                        Text("Περισσότερα", color = foreground, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                                        Button(onClick = { tab = "history" }, modifier = Modifier.fillMaxWidth()) { Text("📜 Ιστορικό βόλτας") }
                                        Button(onClick = { tab = "directory"; directoryMode = "members"; selectedDirectoryMember = null }, modifier = Modifier.fillMaxWidth()) { Text("👥 Μέλη & κατάταξη") }
                                        Button(onClick = { tab = "awards" }, modifier = Modifier.fillMaxWidth()) { Text("🏅 Επιτεύγματα") }
                                        Button(onClick = { tab = "sport" }, modifier = Modifier.fillMaxWidth()) { Text("📅 Ομαδικά & δραστηριότητες") }
                                        Button(onClick = { tab = "shop" }, modifier = Modifier.fillMaxWidth()) { Text("🎁 Δώρα & κατάστημα") }
                                        Button(onClick = { tab = "bike" }, modifier = Modifier.fillMaxWidth()) { Text("🔧 Ποδήλατα & συντήρηση") }
                                        Button(onClick = onOpenActivity, modifier = Modifier.fillMaxWidth()) { Text("⌚ Προσωπικές μετρήσεις") }
                                        Button(onClick = { tab = "profile" }, modifier = Modifier.fillMaxWidth()) { Text("⚙️ Ρυθμίσεις & ειδοποιήσεις") }
                                        if (member != null) Button(onClick = { tab = "admin" }, modifier = Modifier.fillMaxWidth()) { Text("🛡️ Διαχείριση Ποδηλασίας") }
                                    }
                                }
                            }
                        }
                    }
                    "admin" -> {
                        VoltesAdminScreen(context, onBack = { tab = "profile" }, theme = theme, modifier = Modifier.weight(1f))
                    }
                    "sport", "shop", "bike", "awards" -> {
                        if (member == null) {
                            Card(colors = CardDefaults.cardColors(containerColor = panel)) {
                                Column(Modifier.fillMaxWidth().padding(14.dp)) {
                                    Text(when (tab) { "sport" -> "Άθληση"; "shop" -> "Κατάστημα"; "awards" -> "Επιτεύγματα"; else -> "Ποδήλατα & συντήρηση" }, color = foreground, fontWeight = FontWeight.Bold)
                                    Text("Συνδέσου από το Προφίλ για να συνεχίσεις.", color = muted)
                                    Button(onClick = { tab = "profile" }) { Text("Σύνδεση μέλους") }
                                }
                            }
                        } else {
                            VoltesExtrasScreen(context, member!!.name, tab, Modifier.weight(1f), theme)
                        }
                    }
                    "profile" -> {
                        if (member != null) {
                            Card(colors = CardDefaults.cardColors(containerColor = panel)) {
                                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text("Το προφίλ σου", color = foreground, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                                    Text(member!!.name, color = accent, fontSize = 18.sp)
                                    Text("Η συνεδρία αποθηκεύεται κρυπτογραφημένα στη συσκευή.", color = muted, fontSize = 12.sp)
                                    Text("Εμφάνιση εφαρμογής", color = foreground, fontWeight = FontWeight.SemiBold)
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        listOf("blue" to "Μπλε", "green" to "Πράσινο", "white" to "Λευκό", "black" to "Μαύρο").forEach { (key, label) ->
                                            FilterChip(selected = theme == key, onClick = {
                                                theme = key
                                                context.getSharedPreferences("voltes-native-ui", 0).edit().putString("theme", key).apply()
                                            }, label = { Text(label, color = foreground, fontSize = 10.sp) })
                                        }
                                    }
                                    Button(onClick = { tab = "bike" }, modifier = Modifier.fillMaxWidth()) { Text("Ποδήλατα & συντήρηση") }
                                    Button(onClick = { tab = "admin" }, modifier = Modifier.fillMaxWidth()) { Text("Διαχείριση Ποδηλασίας") }
                                    Button(enabled = !loading, onClick = {
                                        scope.launch {
                                            loading = true
                                            try {
                                                withContext(Dispatchers.IO) { VoltesRepository.logout(context) }
                                                member = null; message = "Αποσυνδέθηκες."
                                            } catch (e: Exception) { message = e.message ?: "Η αποσύνδεση απέτυχε." }
                                            finally { loading = false }
                                        }
                                    }, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB94A55))) { Text("Αποσύνδεση") }
                                }
                            }
                            NativeModulePushCard(
                                title = "Ειδοποιήσεις Ποδηλασίας",
                                enabled = pushEnabled,
                                busy = pushBusy,
                                message = pushMessage,
                                prerequisite = if (FirebaseApp.getApps(context).isEmpty())
                                    "Απαιτείται google-services.json για το Android package gr.seemsfunny.applications.native."
                                else "Απαιτείται άδεια ειδοποιήσεων Android 13+. Η απενεργοποίηση αφορά μόνο την Ποδηλασία.",
                                onEnable = { enableVoltesPush() },
                                onTest = { testVoltesPush() },
                                onDisable = { updateVoltesPush(false) }
                            )
                        } else if (bootstrapName != null) {
                            Card(colors = CardDefaults.cardColors(containerColor = panel)) {
                                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                                    Text("Ορισμός προσωπικού κωδικού", color = foreground, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                                    Text("Αρχικός λογαριασμός: $bootstrapName", color = muted)
                                    VoltesField("Αρχικός κωδικός", bootstrapPassword, { bootstrapPassword = it }, true)
                                    VoltesField("Νέος κωδικός", newPassword, { newPassword = it }, true)
                                    VoltesField("Επιβεβαίωση", confirmNew, { confirmNew = it }, true)
                                    Button(enabled = !loading, onClick = {
                                        scope.launch {
                                            if (!validCredential(newPassword) || newPassword != confirmNew) {
                                                message = "Ο νέος κωδικός πρέπει να είναι PIN 4–8 ψηφίων ή κωδικός 5–15 χαρακτήρων."
                                                return@launch
                                            }
                                            loading = true
                                            try {
                                                val result = withContext(Dispatchers.IO) {
                                                    VoltesRepository.login(context, bootstrapName!!, bootstrapPassword, newPassword)
                                                }
                                                member = result.optJSONObject("member")?.optString("name")
                                                    ?.takeIf { it.isNotBlank() }?.let(::VoltesMember)
                                                bootstrapName = null; bootstrapPassword = ""; newPassword = ""; confirmNew = ""
                                                refresh(); message = "Ο προσωπικός κωδικός αποθηκεύτηκε."
                                            } catch (e: Exception) { message = e.message ?: "Η αλλαγή απέτυχε." }
                                            finally { loading = false }
                                        }
                                    }) { Text("Αποθήκευση") }
                                }
                            }
                        } else {
                            Card(colors = CardDefaults.cardColors(containerColor = panel)) {
                                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                                    Text(if (register) "Νέα εγγραφή μέλους" else "Σύνδεση μέλους", color = foreground, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                                    Text("Χρησιμοποίησε το υπάρχον προφίλ της ομάδας. Δεν απαιτείται email.", color = muted, fontSize = 12.sp)
                                    VoltesField("Όνομα ή ψευδώνυμο", name, { name = it })
                                    VoltesField("PIN ή προσωπικός κωδικός", password, { password = it }, true)
                                    if (register) VoltesField("Επιβεβαίωση κωδικού", confirm, { confirm = it }, true)
                                    Button(enabled = !loading, onClick = {
                                        scope.launch {
                                            val clean = name.trim()
                                            val nameOkay = clean.length in 2..70 && (!register || clean.split(Regex("\\s+")).size >= 2)
                                            val passwordOkay = if (register) validCredential(password) && password == confirm else password.length in 4..64
                                            if (!nameOkay || !passwordOkay) {
                                                message = "Έλεγξε το όνομα και τον κωδικό. Για νέα εγγραφή χρειάζεται ονοματεπώνυμο."
                                                return@launch
                                            }
                                            loading = true
                                            try {
                                                val result = withContext(Dispatchers.IO) {
                                                    if (register) VoltesRepository.register(context, clean, password)
                                                    else VoltesRepository.login(context, clean, password)
                                                }
                                                if (result.optBoolean("mustChangePassword")) {
                                                    bootstrapName = clean; bootstrapPassword = password
                                                } else {
                                                    member = result.optJSONObject("member")?.optString("name")
                                                        ?.takeIf { it.isNotBlank() }?.let(::VoltesMember)
                                                    refresh(); message = if (register) "Το προφίλ δημιουργήθηκε." else "Η σύνδεση ολοκληρώθηκε."
                                                }
                                                password = ""; confirm = ""
                                            } catch (e: Exception) { message = e.message ?: "Η σύνδεση απέτυχε." }
                                            finally { loading = false }
                                        }
                                    }) { Text(if (register) "Δημιουργία προφίλ" else "Σύνδεση") }
                                    TextButton(onClick = { register = !register; password = ""; confirm = "" }) {
                                        Text(if (register) "Έχω ήδη λογαριασμό · Σύνδεση" else "Νέο μέλος · Εγγραφή", color = accent)
                                    }
                                    Text("Τα ήδη καταχωρισμένα μέλη χρειάζονται αρχικό κωδικό από τον Admin.", color = muted, fontSize = 11.sp)
                                }
                            }
                        }
                    }
                    else -> {
                        val rides = state.rides.filter { it.done == (tab == "history") }
                            .sortedWith(if (tab == "history") compareByDescending<VoltesRide> { it.date + it.time } else compareBy { it.date + it.time })
                        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                            item {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Metric("Βόλτες", state.rides.count { it.done }.toString())
                                    Metric("Χιλιόμετρα", state.rides.filter { it.done }.sumOf { it.distanceKm }.toInt().toString())
                                    Metric("Μέλη", state.memberCount.toString())
                                }
                            }
                            if (rides.isEmpty()) item {
                                Card(colors = CardDefaults.cardColors(containerColor = panel)) {
                                    Text(if (tab == "history") "Δεν υπάρχουν ολοκληρωμένες βόλτες." else "Δεν υπάρχουν προγραμματισμένες βόλτες.", color = muted, modifier = Modifier.padding(16.dp))
                                }
                            }
                            items(rides, key = { it.id }) { ride ->
                                Card(colors = CardDefaults.cardColors(containerColor = panel)) {
                                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                        Text(ride.title, color = foreground, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                                        Text(listOf(ride.date, ride.time).filter { it.isNotBlank() }.joinToString(" · "), color = accent, fontSize = 13.sp)
                                        if (ride.place.isNotBlank()) Text("📍 " + ride.place, color = muted, fontSize = 13.sp)
                                        Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                                            Text("🚴 " + (if (ride.done) ride.distanceKm else ride.estimateKm) + " km", color = foreground)
                                            Text("👥 " + ride.participants, color = muted)
                                        }
                                        if (!ride.done) {
                                            val signedUpHere = member != null && VoltesRepository.hasLocalSignup(context, ride.id)
                                            Button(enabled = !loading && member != null, onClick = {
                                                scope.launch {
                                                    loading = true
                                                    try {
                                                        withContext(Dispatchers.IO) {
                                                            if (signedUpHere) VoltesRepository.cancelSignup(context, ride.id)
                                                            else VoltesRepository.signup(context, ride.id, member!!.name)
                                                        }
                                                        refresh()
                                                        message = if (signedUpHere) "Η συμμετοχή ακυρώθηκε." else "Η συμμετοχή σου δηλώθηκε."
                                                    } catch (e: Exception) { message = e.message ?: "Η ενέργεια απέτυχε." }
                                                    finally { loading = false }
                                                }
                                            }, colors = ButtonDefaults.buttonColors(containerColor = if (signedUpHere) Color(0xFFB94A55) else accent, contentColor = bg)) {
                                                Text(if (member == null) "Συνδέσου από το Προφίλ για συμμετοχή" else if (signedUpHere) "Ακύρωση συμμετοχής" else "Δήλωση συμμετοχής")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.weight(1f))
                Row(
                    Modifier.fillMaxWidth().background(navColor, RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
                        .border(1.dp, if (theme == "white") Color(0xFFB9CADB) else Color(0xFF4B7DBF), RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
                        .padding(horizontal = 6.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                ) {
                    val selectedNav = when (tab) { "history", "more", "admin", "directory", "awards" -> "more"; "bike" -> "profile"; else -> tab }
                    listOf("rides" to ("⌂" to "Αρχική"), "profile" to ("●" to "Προφίλ"), "shop" to ("🛒" to "Κατάστημα"), "sport" to ("🏃" to "Άθληση"), "more" to ("☰" to "Περισσότερα")).forEach { (key, item) ->
                        Column(
                            Modifier.weight(1f).heightIn(min = 54.dp)
                                .background(if (selectedNav == key) activeColor else Color.Transparent, RoundedCornerShape(12.dp))
                                .clickable { tab = key }
                                .padding(vertical = 5.dp),
                            horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(item.first, color = if (selectedNav == key) foreground else muted, fontSize = 22.sp, lineHeight = 24.sp)
                            Text(item.second, color = if (selectedNav == key) foreground else muted, fontSize = 10.sp, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VoltesField(label: String, value: String, change: (String) -> Unit, secret: Boolean = false) {
    OutlinedTextField(
        value = value, onValueChange = change, modifier = Modifier.fillMaxWidth(),
        label = { Text(label) }, singleLine = true,
        visualTransformation = if (secret) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = Color.White, unfocusedTextColor = Color.White,
            focusedLabelColor = accent, unfocusedLabelColor = muted,
            focusedBorderColor = accent, unfocusedBorderColor = muted
        )
    )
}

@Composable
private fun RowScope.Metric(label: String, value: String) {
    Card(modifier = Modifier.weight(1f), colors = CardDefaults.cardColors(containerColor = panel)) {
        Column(Modifier.fillMaxWidth().padding(8.dp)) {
            Text(value, color = accent, fontSize = 19.sp, fontWeight = FontWeight.Bold)
            Text(label, color = muted, fontSize = 10.sp)
        }
    }
}

private fun validCredential(value: String) =
    value.matches(Regex("^[0-9]{4,8}$")) || value.length in 5..15
