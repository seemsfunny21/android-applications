package com.seemsfunny.applications.feature.staff

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import java.text.Normalizer

private val workPanel = Color(0xFF173350)
private val workAccent = Color(0xFF80B8FF)
private val workMuted = Color(0xFFE1EDFF)
private val workRoles = listOf("driver" to "Οδηγοί", "warehouse" to "Αποθήκη", "accounting" to "Λογιστήριο", "other" to "Λοιπό προσωπικό")

@Composable
fun WorkAvatar(person: WorkStaff) {
    val bitmap = remember(person.avatar) {
        runCatching {
            val encoded = person.avatar.substringAfter("base64,", "")
            if (encoded.isBlank()) null else {
                val bytes = Base64.decode(encoded, Base64.DEFAULT)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
            }
        }.getOrNull()
    }
    if (bitmap != null) {
        Image(bitmap = bitmap, contentDescription = null, modifier = Modifier.size(42.dp).clip(CircleShape))
    } else {
        Box(Modifier.size(42.dp).clip(CircleShape).background(Color(0xFF345C86)), contentAlignment = androidx.compose.ui.Alignment.Center) {
            Text(person.name.take(1).uppercase(), color = Color.White)
        }
    }
}

private fun normalizeWorkSearch(value: String): String = Normalizer.normalize(value.trim(), Normalizer.Form.NFD)
    .replace(Regex("\\p{M}+"), "").lowercase().replace('ς', 'σ')

@Composable
fun WorkDirectoryLoginScreen(onBack: () -> Unit, onAuthenticated: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var profiles by remember { mutableStateOf<List<WorkProfile>>(emptyList()) }
    var selected by remember { mutableStateOf("") }
    var pin by remember { mutableStateOf("") }
    var credentialType by remember { mutableStateOf("pin") }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        loading = true
        try { profiles = WorkDirectoryClient.loginProfiles(context) } catch (e: Exception) { error = e.message ?: "Αποτυχία φόρτωσης προφίλ." }
        loading = false
    }

    Column(Modifier.fillMaxSize().background(Color(0xFF0D203B)).padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        NativeBackButton(onClick = onBack)
        Text("Σύνδεση προσωπικού", color = Color.White, style = MaterialTheme.typography.headlineSmall)
        Text("Επίλεξε το εγκεκριμένο προφίλ σου και πληκτρολόγησε το PIN ή τον κωδικό.", color = workMuted)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (credentialType == "pin") Button(onClick = { credentialType = "pin"; pin = "" }, modifier = Modifier.weight(1f)) { Text("PIN") }
            else OutlinedButton(onClick = { credentialType = "pin"; pin = "" }, modifier = Modifier.weight(1f)) { Text("PIN") }
            if (credentialType == "password") Button(onClick = { credentialType = "password"; pin = "" }, modifier = Modifier.weight(1f)) { Text("Κωδικός") }
            else OutlinedButton(onClick = { credentialType = "password"; pin = "" }, modifier = Modifier.weight(1f)) { Text("Κωδικός") }
        }
        profiles.forEach { profile ->
            OutlinedButton(onClick = { selected = profile.nickname }, modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    WorkAvatar(WorkStaff(profile.nickname, profile.nickname, "other", true, profile.avatar))
                    Text(if (selected == profile.nickname) "✓  " + profile.nickname else profile.nickname, color = Color.White)
                }
            }
        }
        OutlinedTextField(
            value = pin, onValueChange = { value ->
                pin = if (credentialType == "pin") value.filter(Char::isDigit).take(8) else value.take(15)
            }, modifier = Modifier.fillMaxWidth(),
            label = { Text(if (credentialType == "pin") "PIN (4–8 ψηφία)" else "Κωδικός (5–15 χαρακτήρες)") },
            singleLine = true, visualTransformation = PasswordVisualTransformation(),
                shape = RoundedCornerShape(9.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color(0xFFE5EFFF), unfocusedTextColor = Color(0xFFE5EFFF),
                    focusedContainerColor = Color(0xFF203E61), unfocusedContainerColor = Color(0xFF203E61),
                    focusedBorderColor = Color(0xFF76AEF0), unfocusedBorderColor = Color(0xFF5278A3),
                    focusedLabelColor = Color(0xFF76AEF0), unfocusedLabelColor = Color(0xFF76AEF0),
                    cursorColor = Color(0xFF76AEF0)
                ))
        Button(
            enabled = !loading && selected.isNotBlank() && (if (credentialType == "pin") pin.length in 4..8 else pin.length in 5..15),
            onClick = {
                scope.launch {
                    loading = true; error = ""
                    try { WorkDirectoryClient.login(context, selected, pin); pin = ""; onAuthenticated() }
                    catch (e: Exception) { error = e.message ?: "Αποτυχία σύνδεσης." }
                    loading = false
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text(if (loading) "Σύνδεση…" else "Σύνδεση") }
        if (error.isNotBlank()) Text(error, color = Color(0xFFFFB36B), fontSize = 12.sp)
    }
}

@Composable
fun StaffFeatureScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var snapshot by remember { mutableStateOf<WorkSnapshot?>(null) }
    var loading by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var refresh by remember { mutableStateOf(0) }
    var search by remember { mutableStateOf("") }
    var editorOpen by remember { mutableStateOf(false) }
    var editingId by remember { mutableStateOf<String?>(null) }
    var editName by remember { mutableStateOf("") }
    var editRole by remember { mutableStateOf("other") }
    var editActive by remember { mutableStateOf(true) }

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

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(Color(0xFF0D203B)).padding(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            NativeBackButton(onClick = onBack)
            Text("Προσωπικό", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text(data.staff.count { it.active }.toString() + " ενεργοί εργαζόμενοι", color = workMuted)
            if (data.syncPending) Text("Ο συγχρονισμός με τις Προβλέψεις εκκρεμεί. Πάτησε Ανανέωση.", color = Color(0xFFFFB36B), fontSize = 12.sp)
            OutlinedTextField(value = search, onValueChange = { search = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Αναζήτηση ονόματος") }, singleLine = true,
                shape = RoundedCornerShape(9.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color(0xFFE5EFFF), unfocusedTextColor = Color(0xFFE5EFFF),
                    focusedContainerColor = Color(0xFF203E61), unfocusedContainerColor = Color(0xFF203E61),
                    focusedBorderColor = Color(0xFF76AEF0), unfocusedBorderColor = Color(0xFF5278A3),
                    focusedLabelColor = Color(0xFF76AEF0), unfocusedLabelColor = Color(0xFF76AEF0),
                    cursorColor = Color(0xFF76AEF0)
                ))
            if (data.isAdmin) Button(onClick = {
                editingId = null; editName = ""; editRole = "other"; editActive = true; editorOpen = true
            }, modifier = Modifier.fillMaxWidth()) { Text("+ Νέος εργαζόμενος") }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = { scope.launch { WorkDirectoryClient.logout(context); snapshot = null } }) { Text("Αποσύνδεση") }
                TextButton(onClick = { refresh++ }, enabled = !loading) { Text("Ανανέωση") }
            }
        }
        workRoles.forEach { (role, title) ->
            val members = data.staff.filter { it.active && it.role == role && normalizeWorkSearch(it.name).contains(normalizeWorkSearch(search)) }
            if (members.isNotEmpty()) {
                item { Text(title + " · " + members.size, color = Color.White, style = MaterialTheme.typography.titleMedium) }
                items(members, key = { it.id }) { person ->
                    NativeCard() {
                        Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            WorkAvatar(person)
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(person.name, color = Color.White, style = MaterialTheme.typography.titleMedium)
                                Text(if (person.active) "Ενεργός" else "Ανενεργός", color = if (person.active) workAccent else workMuted, fontSize = 11.sp)
                            }
                            if (data.isAdmin) TextButton(onClick = {
                                editingId = person.id; editName = person.name; editRole = person.role; editActive = person.active; editorOpen = true
                            }) { Text("Επεξεργασία") }
                        }
                    }
                }
            }
        }
        val inactiveMembers = data.staff.filter { !it.active && normalizeWorkSearch(it.name).contains(normalizeWorkSearch(search)) }
        if (inactiveMembers.isNotEmpty()) {
            item { Text("Ανενεργοί · " + inactiveMembers.size, color = Color.White, style = MaterialTheme.typography.titleMedium) }
            items(inactiveMembers, key = { it.id }) { person ->
                NativeCard() {
                    Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        WorkAvatar(person)
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(person.name, color = Color.White, style = MaterialTheme.typography.titleMedium)
                            Text("Ανενεργός", color = workMuted, fontSize = 11.sp)
                        }
                        if (data.isAdmin) TextButton(onClick = {
                            editingId = person.id; editName = person.name; editRole = person.role; editActive = person.active; editorOpen = true
                        }) { Text("Επεξεργασία") }
                    }
                }
            }
        }
    }

    if (editorOpen) {
        AlertDialog(
            onDismissRequest = { editorOpen = false },
            title = { Text(if (editingId == null) "Νέος εργαζόμενος" else "Επεξεργασία προσωπικού") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = editName, onValueChange = { editName = it.take(70) }, label = { Text("Ονοματεπώνυμο") }, singleLine = true,
                shape = RoundedCornerShape(9.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color(0xFFE5EFFF), unfocusedTextColor = Color(0xFFE5EFFF),
                    focusedContainerColor = Color(0xFF203E61), unfocusedContainerColor = Color(0xFF203E61),
                    focusedBorderColor = Color(0xFF76AEF0), unfocusedBorderColor = Color(0xFF5278A3),
                    focusedLabelColor = Color(0xFF76AEF0), unfocusedLabelColor = Color(0xFF76AEF0),
                    cursorColor = Color(0xFF76AEF0)
                ))
                    workRoles.forEach { (role, title) ->
                        OutlinedButton(onClick = { editRole = role }, modifier = Modifier.fillMaxWidth()) {
                            Text(if (editRole == role) "✓ " + title else title)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Ενεργός", color = Color.White)
                        Checkbox(checked = editActive, onCheckedChange = { editActive = it })
                    }
                }
            },
            confirmButton = {
                Button(enabled = editName.isNotBlank(), onClick = {
                    scope.launch {
                        loading = true
                        try { WorkDirectoryClient.saveStaff(context, editingId, editName.trim(), editRole, editActive); editorOpen = false; refresh++ }
                        catch (e: Exception) { message = e.message ?: "Αποτυχία αποθήκευσης." }
                        loading = false
                    }
                }) { Text("Αποθήκευση") }
            },
            dismissButton = { TextButton(onClick = { editorOpen = false }) { Text("Άκυρο") } }
        ,
            modifier = Modifier.border(1.dp, Color(0xFF365C84), RoundedCornerShape(12.dp)),
            shape = RoundedCornerShape(12.dp),
            containerColor = Color(0xFF173350),
            titleContentColor = Color(0xFFE5EFFF),
            textContentColor = Color(0xFFB8CDE6),
            tonalElevation = 0.dp)
    }
}
