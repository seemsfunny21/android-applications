package com.seemsfunny.applications.feature.adeies

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.seemsfunny.applications.feature.staff.WorkAvatar
import com.seemsfunny.applications.feature.staff.WorkDirectoryClient
import com.seemsfunny.applications.feature.staff.WorkDirectoryLoginScreen
import com.seemsfunny.applications.feature.staff.WorkLeave
import com.seemsfunny.applications.feature.staff.WorkSnapshot
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

private val leavePanel = Color(0xFF173350)
private val leaveAccent = Color(0xFF286BB2)
private val leaveMuted = Color(0xFFE1EDFF)

private fun leaveDateLabel(value: String): String = try {
    val date = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).apply { timeZone = TimeZone.getTimeZone("UTC") }.parse(value) ?: Date()
    SimpleDateFormat("d MMM yyyy", Locale.forLanguageTag("el-GR")).apply { timeZone = TimeZone.getTimeZone("Europe/Athens") }.format(date)
} catch (_: Exception) { value }

@Composable
fun AdeiesFeatureScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var snapshot by remember { mutableStateOf<WorkSnapshot?>(null) }
    var loading by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var refresh by remember { mutableStateOf(0) }
    var selectedStaffId by remember { mutableStateOf("") }
    var kind by remember { mutableStateOf("week") }
    var deleteTarget by remember { mutableStateOf<WorkLeave?>(null) }
    var confirmCreate by remember { mutableStateOf(false) }

    LaunchedEffect(refresh) {
        if (!WorkDirectoryClient.hasSession(context)) { snapshot = null; return@LaunchedEffect }
        loading = true
        try { snapshot = WorkDirectoryClient.load(context); message = "" }
        catch (e: Exception) { WorkDirectoryClient.clearSession(context); snapshot = null; message = e.message ?: "Η σύνδεση έληξε." }
        loading = false
    }

    val data = snapshot
    if (data == null) {
        WorkDirectoryLoginScreen(onBack = onBack) { refresh++ }
        return
    }

    val serverDate = data.serverDate.ifBlank { SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(Date()) }
    val staffById = data.staff.associateBy { it.id }
    val onLeave = data.leaves.filter { it.startDate <= serverDate && it.endDate >= serverDate }
    val activeStaff = data.staff.filter { it.active }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(Color(0xFF0D203B)).padding(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            NativeBackButton(onClick = onBack)
            Text("Άδειες", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text("Σήμερα · " + leaveDateLabel(serverDate), color = leaveMuted)
            if (data.syncPending) Text("Ο συγχρονισμός με τις Προβλέψεις εκκρεμεί. Πάτησε Ανανέωση.", color = Color(0xFFFFB36B), fontSize = 12.sp)
        }
        item {
            NativeCard() {
                Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Σήμερα σε άδεια", color = Color.White, style = MaterialTheme.typography.titleMedium)
                    if (onLeave.isEmpty()) Text("Κανείς σε άδεια σήμερα.", color = leaveMuted)
                    onLeave.forEach { leave ->
                        val person = staffById[leave.staffId]
                        if (person == null) Text("Παλαιά εγγραφή", color = leaveMuted)
                        else Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            WorkAvatar(person)
                            Text(person.name, color = leaveAccent)
                        }
                    }
                }
            }
        }
        item {
            NativeCard() {
                Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Νέα άδεια", color = Color.White, style = MaterialTheme.typography.titleMedium)
                    activeStaff.forEach { person ->
                        OutlinedButton(onClick = { selectedStaffId = person.id }, modifier = Modifier.fillMaxWidth()) {
                            Text(if (selectedStaffId == person.id) "✓ " + person.name else person.name)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (kind == "week") Button(onClick = { kind = "week" }, modifier = Modifier.weight(1f)) { Text("✓ 5 ημέρες") }
                        else OutlinedButton(onClick = { kind = "week" }, modifier = Modifier.weight(1f)) { Text("5 ημέρες") }
                        if (kind == "day") Button(onClick = { kind = "day" }, modifier = Modifier.weight(1f)) { Text("✓ 1 ημέρα") }
                        else OutlinedButton(onClick = { kind = "day" }, modifier = Modifier.weight(1f)) { Text("1 ημέρα") }
                    }
                    Text(if (kind == "week") "Δευτέρα έως Παρασκευή · αυτόματη εβδομάδα" else "Μία ημέρα · σήμερα (" + leaveDateLabel(serverDate) + ")", color = leaveMuted, fontSize = 11.sp)
                    Button(
                        enabled = selectedStaffId.isNotBlank() && !loading,
                        onClick = { confirmCreate = true },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(if (loading) "Καταχώριση…" else "Καταχώριση άδειας") }
                }
            }
        }
        item { Text("Ιστορικό αδειών", color = Color.White, style = MaterialTheme.typography.titleLarge) }
        if (data.leaves.isEmpty()) item { Text("Δεν έχουν καταχωριστεί άδειες.", color = leaveMuted) }
        items(data.leaves.sortedByDescending { it.startDate }, key = { it.id }) { leave ->
            NativeCard() {
                Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(staffById[leave.staffId]?.name ?: "Παλαιά εγγραφή", color = Color.White)
                        Text(leaveDateLabel(leave.startDate) + if (leave.endDate != leave.startDate) " – " + leaveDateLabel(leave.endDate) else "", color = leaveMuted, fontSize = 11.sp)
                        Text(leave.daysCount.toString() + " ημέρες", color = leaveAccent, fontSize = 11.sp)
                    }
                    if (data.isAdmin) TextButton(onClick = { deleteTarget = leave }) { Text("Διαγραφή") }
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = { scope.launch { WorkDirectoryClient.logout(context); snapshot = null } }) { Text("Αποσύνδεση") }
                TextButton(onClick = { refresh++ }, enabled = !loading) { Text("Ανανέωση") }
            }
            if (message.isNotBlank()) Text(message, color = leaveMuted, fontSize = 12.sp)
        }
    }

    if (confirmCreate) {
        val selectedPerson = activeStaff.firstOrNull { it.id == selectedStaffId }
        AlertDialog(
            onDismissRequest = { confirmCreate = false },
            title = { Text("Επιβεβαίωση άδειας") },
            text = { Text("Να καταχωριστεί άδεια για " + (selectedPerson?.name ?: "τον επιλεγμένο εργαζόμενο") + (if (kind == "week") " από Δευτέρα έως Παρασκευή;" else " για σήμερα;")) },
            confirmButton = {
                Button(enabled = selectedPerson != null && !loading, onClick = {
                    scope.launch {
                        loading = true
                        try {
                            WorkDirectoryClient.addLeave(context, selectedStaffId, kind)
                            selectedStaffId = ""
                            confirmCreate = false
                            message = "Η άδεια καταχωρίστηκε."
                            refresh++
                        } catch (e: Exception) { message = e.message ?: "Αποτυχία καταχώρισης." }
                        loading = false
                    }
                }) { Text("Καταχώριση") }
            },
            dismissButton = { TextButton(onClick = { confirmCreate = false }) { Text("Άκυρο") } }
        ,
            modifier = Modifier.border(1.dp, Color(0xFF365C84), RoundedCornerShape(12.dp)),
            shape = RoundedCornerShape(12.dp),
            containerColor = Color(0xFF173350),
            titleContentColor = Color(0xFFE5EFFF),
            textContentColor = Color(0xFFB8CDE6),
            tonalElevation = 0.dp)
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Διαγραφή άδειας") },
            text = { Text("Να διαγραφεί η συγκεκριμένη καταχώριση;") },
            confirmButton = {
                Button(onClick = {
                    scope.launch {
                        loading = true
                        try { WorkDirectoryClient.deleteLeave(context, target.id); deleteTarget = null; refresh++ }
                        catch (e: Exception) { message = e.message ?: "Αποτυχία διαγραφής." }
                        loading = false
                    }
                }) { Text("Διαγραφή") }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Άκυρο") } }
        ,
            modifier = Modifier.border(1.dp, Color(0xFF365C84), RoundedCornerShape(12.dp)),
            shape = RoundedCornerShape(12.dp),
            containerColor = Color(0xFF173350),
            titleContentColor = Color(0xFFE5EFFF),
            textContentColor = Color(0xFFB8CDE6),
            tonalElevation = 0.dp)
    }
}
