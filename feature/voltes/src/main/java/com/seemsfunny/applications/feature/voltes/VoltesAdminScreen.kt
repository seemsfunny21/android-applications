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

    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
        TextButton(onClick = onBack) { Text("← Προφίλ", color = Color(0xFFE1EDFF)) }
        Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF17365F))) {
            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Διαχείριση Ποδηλασίας", color = Color.White, fontWeight = FontWeight.Bold)
                if (!loggedIn) {
                    OutlinedTextField(value = pin, onValueChange = { if (it.length <= 256) pin = it }, label = { Text("PIN διαχειριστή") }, singleLine = true)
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
        }
    }
}
