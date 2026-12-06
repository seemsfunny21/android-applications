package com.seemsfunny.applications.feature.reminders

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val panel = Color(0xFF112B50)
private val reminderBackground=Brush.linearGradient(listOf(Color(0xFF0A172B),Color(0xFF081222),Color(0xFF081426)))
private val accent = Color(0xFF4B9CFF)
private val muted = Color(0xFF98B4D7)
private val repeats = listOf("once" to "Μία φορά", "daily" to "Καθημερινά", "weekdays" to "Δευ.–Παρ.", "weekly" to "Εβδομαδιαία", "monthly" to "Μηνιαία")
private val categories = listOf("general" to "Γενικά", "bike" to "Ποδήλατο", "work" to "Εργασία", "home" to "Σπίτι", "health" to "Προσωπικά")
private val reminderFilters = listOf("active" to "Η λίστα μου", "today" to "Σήμερα", "upcoming" to "Προσεχώς", "completed" to "Έγιναν / Πέρασαν")

private fun nextReminderAt(record: ReminderRecord, now: Long): Long? {
    if (!record.enabled || record.completed) return null
    if (record.repeat == "once") return record.at
    return if (record.at > now) record.at else ReminderScheduler.nextAt(record, now)
}

@Composable
fun RemindersFeatureScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val records = remember { mutableStateListOf<ReminderRecord>() }
    val scope = rememberCoroutineScope()
    var backupMessage by remember { mutableStateOf("") }
    var pendingImport by remember { mutableStateOf<List<ReminderRecord>?>(null) }
    var editorOpen by remember { mutableStateOf(false) }
    var editingId by remember { mutableStateOf<Long?>(null) }
    var title by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var repeat by remember { mutableStateOf("once") }
    var category by remember { mutableStateOf("general") }
    var filter by remember { mutableStateOf("active") }
    var selectedAt by remember { mutableStateOf(System.currentTimeMillis() + 60 * 60 * 1000L) }
    var error by remember { mutableStateOf("") }

    fun reload() {
        records.clear()
        records.addAll(ReminderStore.read(context).sortedBy { it.at })
    }
    fun openEditor(record: ReminderRecord?) {
        editingId = record?.id
        title = record?.title ?: ""
        notes = record?.notes ?: ""
        repeat = record?.repeat ?: "once"
        category = record?.category ?: "general"
        selectedAt = record?.at ?: (System.currentTimeMillis() + 60 * 60 * 1000L)
        error = ""
        editorOpen = true
    }
    fun save() {
        val clean = title.trim()
        if (clean.isBlank()) { error = "Συμπλήρωσε τίτλο."; return }
        if (selectedAt <= System.currentTimeMillis()) { error = "Διάλεξε μελλοντική ημερομηνία και ώρα."; return }
        val previous = records.firstOrNull { it.id == editingId }
        val record = ReminderRecord(editingId ?: System.currentTimeMillis(), clean, notes.trim(), selectedAt, repeat, true, false, category, previous?.lastFiredAt)
        val updated = if (editingId == null) records.toList() + record else records.map { if (it.id == editingId) record else it }
        ReminderStore.write(context, updated)
        ReminderScheduler.schedule(context, record)
        reload()
        editorOpen = false
    }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch {
            try {
                val snapshot = records.toList()
                withContext(Dispatchers.IO) {
                    val stream = context.contentResolver.openOutputStream(uri)
                        ?: throw IllegalStateException("Δεν ήταν δυνατή η εγγραφή του αρχείου.")
                    stream.bufferedWriter(Charsets.UTF_8).use { it.write(exportReminderBackup(snapshot)) }
                }
                backupMessage = "Το αντίγραφο εξήχθη επιτυχώς."
            } catch (e: Exception) {
                backupMessage = e.message ?: "Αποτυχία εξαγωγής."
            }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            try {
                val imported = withContext(Dispatchers.IO) {
                    val input = context.contentResolver.openInputStream(uri)
                        ?: throw IllegalStateException("Δεν ήταν δυνατή η ανάγνωση του αρχείου.")
                    val output = java.io.ByteArrayOutputStream()
                    input.use { stream ->
                        val buffer = ByteArray(8192)
                        var total = 0
                        while (true) {
                            val count = stream.read(buffer)
                            if (count < 0) break
                            total += count
                            require(total <= 2_000_000) { "Το αρχείο είναι πολύ μεγάλο." }
                            output.write(buffer, 0, count)
                        }
                    }
                    parseReminderBackup(String(output.toByteArray(), Charsets.UTF_8))
                }
                pendingImport = imported
                backupMessage = ""
            } catch (e: Exception) {
                backupMessage = e.message ?: "Το αρχείο δεν είναι έγκυρο αντίγραφο."
            }
        }
    }

    LaunchedEffect(Unit) { reload() }

    val now = System.currentTimeMillis()
    val visibleRecords = records.filter { record ->
        val pastOnce = record.enabled && !record.completed && record.repeat == "once" && record.at <= now
        val next = nextReminderAt(record, now)
        when (filter) {
            "today" -> next != null && Calendar.getInstance().apply { timeInMillis = next }.let { target ->
                Calendar.getInstance().let { today -> target.get(Calendar.YEAR) == today.get(Calendar.YEAR) && target.get(Calendar.DAY_OF_YEAR) == today.get(Calendar.DAY_OF_YEAR) }
            }
            "upcoming" -> next != null && next > now && Calendar.getInstance().apply { timeInMillis = next }.let { target ->
                Calendar.getInstance().let { today -> target.get(Calendar.YEAR) != today.get(Calendar.YEAR) || target.get(Calendar.DAY_OF_YEAR) != today.get(Calendar.DAY_OF_YEAR) }
            }
            "completed" -> record.completed || pastOnce
            else -> !record.completed && !pastOnce
        }
    }.sortedBy { nextReminderAt(it, now) ?: Long.MAX_VALUE }

    Scaffold(
        containerColor = Color.Transparent,
        bottomBar = {
            Row(
                Modifier.fillMaxWidth()
                    .background(Color(0xF20B1C32))
                    .border(1.dp, Color(0xFF315487), RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp))
                    .navigationBarsPadding()
                    .padding(horizontal = 5.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                reminderFilters.forEach { (key, label) ->
                    val active = filter == key
                    val symbol = when (key) { "active" -> "☷"; "today" -> "▣"; "upcoming" -> "◷"; else -> "✓" }
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(11.dp))
                            .background(if (active) Color(0x70245B9C) else Color.Transparent)
                            .clickable { filter = key }
                            .padding(vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(symbol, fontSize = 18.sp, color = if (active) Color(0xFFCCEFFF) else Color(0xFF98B4D7))
                        Text(label, fontSize = 10.sp, color = if (active) Color(0xFFCCEFFF) else Color(0xFF98B4D7), maxLines = 1)
                    }
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding).background(reminderBackground).padding(horizontal = 16.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
        item {
            NativeBackButton(onClick = onBack)
            Text("Υπενθυμίσεις", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text("Οι ειδοποιήσεις προγραμματίζονται στη συσκευή και λειτουργούν και όταν η εφαρμογή είναι κλειστή.", color = muted)
            Button(onClick = { openEditor(null) }, modifier = Modifier.fillMaxWidth()) { Text("＋ Νέα υπενθύμιση") }
            NativeCard() {
                Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Αντίγραφο ασφαλείας", color = Color.White, style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = {
                            exportLauncher.launch("reminder-backup-" + SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(Date()) + ".json")
                        }) { Text("Εξαγωγή") }
                        TextButton(onClick = {
                            importLauncher.launch(arrayOf("application/json", "text/json", "application/octet-stream"))
                        }) { Text("Εισαγωγή") }
                    }
                    if (backupMessage.isNotBlank()) Text(backupMessage, color = muted, fontSize = 11.sp)
                }
            }
            if (android.os.Build.VERSION.SDK_INT >= 31) {
                TextButton(onClick = {
                    try {
                        context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}")))
                    } catch (_: Exception) { }
                }) { Text("Ρυθμίσεις ακριβών ειδοποιήσεων") }
            }
        }
        if (records.isEmpty()) item {
            NativeCard() {
                Text("Δεν υπάρχουν υπενθυμίσεις ακόμη.", color = muted, modifier = Modifier.padding(18.dp))
            }
        }
        if (records.isNotEmpty() && visibleRecords.isEmpty()) item {
            NativeCard() {
                Text(if (filter == "today") "Τίποτα για σήμερα." else if (filter == "upcoming") "Δεν υπάρχουν επόμενες υπενθυμίσεις." else if (filter == "completed") "Δεν υπάρχει ιστορικό." else "Η λίστα είναι άδεια.", color = muted, modifier = Modifier.padding(18.dp))
            }
        }
        items(visibleRecords, key = { it.id }) { record ->
            NativeCard() {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(record.title, color = Color.White, style = MaterialTheme.typography.titleLarge)
                    Text(categories.firstOrNull { it.first == record.category }?.second ?: "Γενικά", color = muted, fontSize = 11.sp)
                    if (record.notes.isNotBlank()) Text(record.notes, color = muted)
                    Text(
                        SimpleDateFormat("EEE d MMM yyyy · HH:mm", Locale.forLanguageTag("el-GR")).format(Date(record.at)) +
                            " · " + (repeats.firstOrNull { it.first == record.repeat }?.second ?: "Μία φορά"),
                        color = accent
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { openEditor(record) }) { Text("Επεξεργασία") }
                        TextButton(onClick = {
                            val changed = if (record.completed) record.copy(enabled = true, completed = false) else record.copy(enabled = !record.enabled)
                            ReminderStore.write(context, records.map { if (it.id == record.id) changed else it })
                            if (changed.enabled && !changed.completed) ReminderScheduler.schedule(context, changed) else ReminderScheduler.cancel(context, changed.id)
                            reload()
                        }) { Text(if (record.completed) "Επαναφορά" else if (record.enabled) "Παύση" else "Ενεργοποίηση") }
                        if (!record.completed) TextButton(onClick = {
                            val done = record.copy(enabled = false, completed = true)
                            ReminderScheduler.cancel(context, record.id)
                            ReminderStore.write(context, records.map { if (it.id == record.id) done else it })
                            reload()
                        }) { Text("Έγινε") }
                        TextButton(onClick = {
                            ReminderScheduler.cancel(context, record.id)
                            ReminderStore.write(context, records.filterNot { it.id == record.id })
                            reload()
                        }) { Text("Διαγραφή") }
                    }
                    if (record.completed) Text("Ολοκληρώθηκε", color = muted) else if (!record.enabled) Text("Σε παύση", color = muted) else if (record.repeat == "once" && record.at <= now) Text("Πέρασε η ώρα", color = muted)
                }
            }
        }
        }
    }

    pendingImport?.let { imported ->
        AlertDialog(
            onDismissRequest = { pendingImport = null },
            title = { Text("Εισαγωγή αντιγράφου") },
            text = { Text("Θα αντικατασταθούν οι τοπικές υπενθυμίσεις με " + imported.size + " εγγραφές. Συνέχεια;") },
            confirmButton = {
                Button(onClick = {
                    records.toList().forEach { ReminderScheduler.cancel(context, it.id) }
                    ReminderStore.write(context, imported)
                    imported.filter { it.enabled && !it.completed }.forEach { ReminderScheduler.schedule(context, it) }
                    pendingImport = null
                    reload()
                    backupMessage = "Εισήχθησαν " + imported.size + " υπενθυμίσεις."
                }) { Text("Αντικατάσταση") }
            },
            dismissButton = { TextButton(onClick = { pendingImport = null }) { Text("Άκυρο") } }
        ,
            modifier = Modifier.border(1.dp, Color(0xFF3B6190), RoundedCornerShape(22.dp)),
            shape = RoundedCornerShape(22.dp),
            containerColor = Color(0xFF112B50),
            titleContentColor = Color(0xFFF0F7FF),
            textContentColor = Color(0xFF98B4D7),
            tonalElevation = 0.dp)
    }

    if (editorOpen) {
        AlertDialog(
            onDismissRequest = { editorOpen = false },
            title = { Text(if (editingId == null) "Νέα υπενθύμιση" else "Επεξεργασία υπενθύμισης") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it.take(110) }, label = { Text("Τι να θυμηθώ;") }, singleLine = true,
                shape = RoundedCornerShape(11.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color(0xFFEFF7FF), unfocusedTextColor = Color(0xFFEFF7FF),
                    focusedContainerColor = Color(0xFF081B37), unfocusedContainerColor = Color(0xFF081B37),
                    focusedBorderColor = Color(0xFF91D9FF), unfocusedBorderColor = Color(0x5973A7E8),
                    focusedLabelColor = Color(0xFF91D9FF), unfocusedLabelColor = Color(0xFF91D9FF),
                    cursorColor = Color(0xFF91D9FF)
                ))
                    OutlinedTextField(value = notes, onValueChange = { notes = it.take(500) }, label = { Text("Σημειώσεις") },
                shape = RoundedCornerShape(11.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color(0xFFEFF7FF), unfocusedTextColor = Color(0xFFEFF7FF),
                    focusedContainerColor = Color(0xFF081B37), unfocusedContainerColor = Color(0xFF081B37),
                    focusedBorderColor = Color(0xFF91D9FF), unfocusedBorderColor = Color(0x5973A7E8),
                    focusedLabelColor = Color(0xFF91D9FF), unfocusedLabelColor = Color(0xFF91D9FF),
                    cursorColor = Color(0xFF91D9FF)
                ))
                    val dateText = SimpleDateFormat("dd/MM/yyyy", Locale.forLanguageTag("el-GR")).format(Date(selectedAt))
                    val timeText = SimpleDateFormat("HH:mm", Locale.ROOT).format(Date(selectedAt))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = {
                            val cal = Calendar.getInstance().apply { timeInMillis = selectedAt }
                            DatePickerDialog(context, { _, y, m, d ->
                                cal.set(y, m, d)
                                selectedAt = cal.timeInMillis
                            }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
                        }) { Text("Ημερομηνία: $dateText") }
                    }
                    TextButton(onClick = {
                        val cal = Calendar.getInstance().apply { timeInMillis = selectedAt }
                        TimePickerDialog(context, { _, h, m ->
                            cal.set(Calendar.HOUR_OF_DAY, h); cal.set(Calendar.MINUTE, m); cal.set(Calendar.SECOND, 0)
                            selectedAt = cal.timeInMillis
                        }, cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE), true).show()
                    }) { Text("Ώρα: $timeText") }
                    Text("Επανάληψη", color = muted)
                    repeats.forEach { (key, label) ->
                        FilterChip(selected = repeat == key, onClick = { repeat = key }, label = { Text(label) }, colors = FilterChipDefaults.filterChipColors(containerColor = Color(0xFF112B50), labelColor = Color(0xFF98B4D7), selectedContainerColor = Color(0xFF245B9C), selectedLabelColor = Color(0xFFCCEFFF)))
                    }
                    Text("Κατηγορία", color = muted)
                    categories.forEach { (key, label) ->
                        FilterChip(selected = category == key, onClick = { category = key }, label = { Text(label) }, colors = FilterChipDefaults.filterChipColors(containerColor = Color(0xFF112B50), labelColor = Color(0xFF98B4D7), selectedContainerColor = Color(0xFF245B9C), selectedLabelColor = Color(0xFFCCEFFF)))
                    }
                    if (error.isNotBlank()) Text(error, color = Color(0xFFFFB36B))
                }
            },
            confirmButton = { Button(onClick = { save() }) { Text("Αποθήκευση") } },
            dismissButton = { TextButton(onClick = { editorOpen = false }) { Text("Άκυρο") } }
        ,
            modifier = Modifier.border(1.dp, Color(0xFF3B6190), RoundedCornerShape(22.dp)),
            shape = RoundedCornerShape(22.dp),
            containerColor = Color(0xFF112B50),
            titleContentColor = Color(0xFFF0F7FF),
            textContentColor = Color(0xFF98B4D7),
            tonalElevation = 0.dp)
    }
}
