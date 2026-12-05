package com.seemsfunny.applications.feature.reminders

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val panel = Color(0xFF102844)
private val accent = Color(0xFF75B7FF)
private val muted = Color(0xFFB8C7D9)
private val repeats = listOf("once" to "Μία φορά", "daily" to "Καθημερινά", "weekdays" to "Δευ.–Παρ.", "weekly" to "Εβδομαδιαία", "monthly" to "Μηνιαία")
private val categories = listOf("general" to "Γενικά", "bike" to "Ποδήλατο", "work" to "Εργασία", "home" to "Σπίτι", "health" to "Προσωπικά")

@Composable
fun RemindersFeatureScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val records = remember { mutableStateListOf<ReminderRecord>() }
    var editorOpen by remember { mutableStateOf(false) }
    var editingId by remember { mutableStateOf<Long?>(null) }
    var title by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var repeat by remember { mutableStateOf("once") }
    var category by remember { mutableStateOf("general") }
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

    LaunchedEffect(Unit) { reload() }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("‹  Όλες οι εφαρμογές", color = accent)
            Button(onClick = onBack) { Text("Επιστροφή") }
            Text("Υπενθυμίσεις", color = Color.White, style = MaterialTheme.typography.headlineMedium)
            Text("Οι ειδοποιήσεις προγραμματίζονται στη συσκευή και λειτουργούν και όταν η εφαρμογή είναι κλειστή.", color = muted)
            Button(onClick = { openEditor(null) }, modifier = Modifier.fillMaxWidth()) { Text("＋ Νέα υπενθύμιση") }
            if (android.os.Build.VERSION.SDK_INT >= 31) {
                TextButton(onClick = {
                    try {
                        context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}")))
                    } catch (_: Exception) { }
                }) { Text("Ρυθμίσεις ακριβών ειδοποιήσεων") }
            }
        }
        if (records.isEmpty()) item {
            Card(colors = CardDefaults.cardColors(containerColor = panel)) {
                Text("Δεν υπάρχουν υπενθυμίσεις ακόμη.", color = muted, modifier = Modifier.padding(18.dp))
            }
        }
        items(records, key = { it.id }) { record ->
            Card(colors = CardDefaults.cardColors(containerColor = panel)) {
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
                            val changed = record.copy(enabled = !record.enabled)
                            ReminderStore.write(context, records.map { if (it.id == record.id) changed else it })
                            if (changed.enabled) ReminderScheduler.schedule(context, changed) else ReminderScheduler.cancel(context, changed.id)
                            reload()
                        }) { Text(if (record.enabled) "Παύση" else "Ενεργοποίηση") }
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
                    if (record.completed) Text("Ολοκληρώθηκε", color = muted) else if (!record.enabled) Text("Σε παύση", color = muted)
                }
            }
        }
    }

    if (editorOpen) {
        AlertDialog(
            onDismissRequest = { editorOpen = false },
            title = { Text(if (editingId == null) "Νέα υπενθύμιση" else "Επεξεργασία υπενθύμισης") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it.take(110) }, label = { Text("Τι να θυμηθώ;") }, singleLine = true)
                    OutlinedTextField(value = notes, onValueChange = { notes = it.take(500) }, label = { Text("Σημειώσεις") })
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
                        FilterChip(selected = repeat == key, onClick = { repeat = key }, label = { Text(label) })
                    }
                    Text("Κατηγορία", color = muted)
                    categories.forEach { (key, label) ->
                        FilterChip(selected = category == key, onClick = { category = key }, label = { Text(label) })
                    }
                    if (error.isNotBlank()) Text(error, color = Color(0xFFFFB36B))
                }
            },
            confirmButton = { Button(onClick = { save() }) { Text("Αποθήκευση") } },
            dismissButton = { TextButton(onClick = { editorOpen = false }) { Text("Άκυρο") } }
        )
    }
}
