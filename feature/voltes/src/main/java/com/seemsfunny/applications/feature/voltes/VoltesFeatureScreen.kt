package com.seemsfunny.applications.feature.voltes

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val bg = Color(0xFF0B1220)
private val panel = Color(0xFF17365F)
private val accent = Color(0xFF307DDD)
private val muted = Color(0xFFE1EDFF)

@Composable
fun VoltesFeatureScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var state by remember { mutableStateOf(VoltesState(emptyList(), 0)) }
    var member by remember { mutableStateOf<VoltesMember?>(null) }
    var tab by remember { mutableStateOf("rides") }
    var loading by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("Φόρτωση δεδομένων…") }
    var name by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var register by remember { mutableStateOf(false) }
    var bootstrapName by remember { mutableStateOf<String?>(null) }
    var bootstrapPassword by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirmNew by remember { mutableStateOf("") }

    suspend fun refresh() { state = withContext(Dispatchers.IO) { VoltesRepository.loadState() } }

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
                    Button(onClick = onBack) { Text("‹ Εφαρμογές", color = Color.White) }
                    TextButton(enabled = !loading, onClick = {
                        scope.launch {
                            loading = true
                            try { refresh(); message = "Η λίστα ανανεώθηκε." }
                            catch (e: Exception) { message = e.message ?: "Αποτυχία ανανέωσης." }
                            finally { loading = false }
                        }
                    }) { Text("Ανανέωση", color = accent) }
                }
                Text("Ποδηλασία στα Ιωάννινα", color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                Text("Η παρέα μας, οι διαδρομές μας", color = muted, fontSize = 13.sp)
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    listOf("rides" to "Βόλτες", "history" to "Ιστορικό", "profile" to "Προφίλ").forEach { (key, label) ->
                        Button(onClick = { tab = key }, colors = ButtonDefaults.buttonColors(
                            containerColor = if (tab == key) accent else panel,
                            contentColor = if (tab == key) bg else Color.White
                        )) { Text(label, fontSize = 12.sp) }
                    }
                }
                Spacer(Modifier.height(8.dp))
                if (loading) LinearProgressIndicator(Modifier.fillMaxWidth(), color = accent)
                Text(message, color = muted, fontSize = 12.sp, modifier = Modifier.padding(vertical = 5.dp))

                when (tab) {
                    "profile" -> {
                        if (member != null) {
                            Card(colors = CardDefaults.cardColors(containerColor = panel)) {
                                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text("Το προφίλ σου", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                                    Text(member!!.name, color = accent, fontSize = 18.sp)
                                    Text("Η συνεδρία αποθηκεύεται κρυπτογραφημένα στη συσκευή.", color = muted, fontSize = 12.sp)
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
                        } else if (bootstrapName != null) {
                            Card(colors = CardDefaults.cardColors(containerColor = panel)) {
                                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                                    Text("Ορισμός προσωπικού κωδικού", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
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
                                    Text(if (register) "Νέα εγγραφή μέλους" else "Σύνδεση μέλους", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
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
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(9.dp)) {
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
                                        Text(ride.title, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                                        Text(listOf(ride.date, ride.time).filter { it.isNotBlank() }.joinToString(" · "), color = accent, fontSize = 13.sp)
                                        if (ride.place.isNotBlank()) Text("📍 " + ride.place, color = muted, fontSize = 13.sp)
                                        Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                                            Text("🚴 " + (if (ride.done) ride.distanceKm else ride.estimateKm) + " km", color = Color.White)
                                            Text("👥 " + ride.participants, color = muted)
                                        }
                                        if (!ride.done) Button(enabled = !loading && member != null, onClick = {
                                            scope.launch {
                                                loading = true
                                                try {
                                                    withContext(Dispatchers.IO) { VoltesRepository.signup(context, ride.id, member!!.name) }
                                                    refresh(); message = "Η συμμετοχή σου δηλώθηκε."
                                                } catch (e: Exception) { message = e.message ?: "Η δήλωση απέτυχε." }
                                                finally { loading = false }
                                            }
                                        }, colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = bg)) {
                                            Text(if (member == null) "Συνδέσου από το Προφίλ για συμμετοχή" else "Δήλωση συμμετοχής")
                                        }
                                    }
                                }
                            }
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
