package com.seemsfunny.applications.feature.reminders

import android.Manifest
import android.app.AlarmManager
import android.app.DatePickerDialog
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.TimePickerDialog
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.compose.foundation.background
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.ActivityCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.util.UUID

private const val PREFS = "native-reminders-v1"
private const val ITEMS = "items"
private const val CHANNEL = "seemsfunny-reminders-v1"

private data class NativeReminderItem(
    val id: String,
    val title: String,
    val notes: String,
    val atMillis: Long,
    val enabled: Boolean,
    val repeat: String = "once",
    val category: String = "general",
    val lastFiredAt: Long? = null,
    val completed: Boolean = false
)

private object ReminderStore {
    fun read(context: Context): List<NativeReminderItem> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(ITEMS, "[]") ?: "[]"
        val json = runCatching { JSONArray(raw) }.getOrElse { JSONArray() }
        return (0 until json.length()).mapNotNull { i ->
            val o = json.optJSONObject(i) ?: return@mapNotNull null
            val at = o.optLong("at", 0L)
            if (o.optString("id").isBlank() || o.optString("title").isBlank() || at <= 0L) null
            else NativeReminderItem(
                o.getString("id"), o.getString("title"), o.optString("notes"), at,
                o.optBoolean("enabled", true), o.optString("repeat", "once"),
                o.optString("category", "general"),
                if (o.has("lastFiredAt") && !o.isNull("lastFiredAt")) o.optLong("lastFiredAt") else null,
                o.optBoolean("completed", false)
            )
        }.sortedBy { it.atMillis }
    }

    fun write(context: Context, items: List<NativeReminderItem>) {
        val array = JSONArray()
        items.forEach { item ->
            array.put(JSONObject().put("id", item.id).put("title", item.title)
                .put("notes", item.notes).put("at", item.atMillis).put("enabled", item.enabled)
                .put("repeat", item.repeat).put("category", item.category)
                .put("lastFiredAt", item.lastFiredAt ?: JSONObject.NULL).put("completed", item.completed))
        }
        check(context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(ITEMS, array.toString()).commit())
    }

    fun export(context: Context): String =
        JSONObject().put("version", 1).put("items", JSONArray().apply {
            read(context).forEach { item ->
                put(JSONObject().put("id", item.id).put("title", item.title).put("notes", item.notes)
                    .put("at", item.atMillis).put("enabled", item.enabled).put("repeat", item.repeat)
                    .put("category", item.category).put("lastFiredAt", item.lastFiredAt ?: JSONObject.NULL)
                    .put("completed", item.completed))
            }
        }).toString(2)

    fun import(context: Context, raw: String): List<NativeReminderItem> {
        require(raw.length <= 5_000_000) { "Το αρχείο είναι πολύ μεγάλο." }
        val root = JSONObject(raw)
        require(root.optInt("version") == 1) { "Μη υποστηριζόμενη έκδοση αντιγράφου." }
        val rows = root.optJSONArray("items") ?: error("Δεν βρέθηκε λίστα υπενθυμίσεων.")
        require(rows.length() <= 10000) { "Υπερβολικά πολλές υπενθυμίσεις." }
        val allowedRepeats = setOf("once", "daily", "weekdays", "weekly", "monthly")
        val allowedCategories = setOf("general", "bike", "work", "home", "health")
        val imported = buildList {
            for (i in 0 until rows.length()) {
                val row = rows.optJSONObject(i) ?: continue
                val id = row.optString("id")
                val title = row.optString("title").trim()
                val at = row.optLong("at", 0L)
                val repeat = row.optString("repeat", "once")
                val category = row.optString("category", "general")
                if (id.isBlank() || title.isBlank() || at <= 0L ||
                    repeat !in allowedRepeats || category !in allowedCategories) continue
                add(NativeReminderItem(id.take(110), title.take(100), row.optString("notes").take(400),
                    at, row.optBoolean("enabled", true), repeat, category,
                    if (row.isNull("lastFiredAt")) null else row.optLong("lastFiredAt"), row.optBoolean("completed", false)))
            }
        }
        write(context, imported)
        return imported
    }
}

private fun sendReminderTestNotification(context: Context) {
    if (Build.VERSION.SDK_INT >= 33 &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
    if (Build.VERSION.SDK_INT >= 26) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (manager.getNotificationChannel(CHANNEL) == null) {
            manager.createNotificationChannel(NotificationChannel(CHANNEL, "Υπενθυμίσεις", NotificationManager.IMPORTANCE_HIGH))
        }
    }
    val notification = NotificationCompat.Builder(context, CHANNEL)
        .setSmallIcon(android.R.drawable.ic_dialog_info)
        .setContentTitle("Δοκιμή υπενθύμισης")
        .setContentText("Οι ειδοποιήσεις λειτουργούν σωστά.")
        .setAutoCancel(true)
        .setPriority(NotificationCompat.PRIORITY_HIGH)
        .build()
    NotificationManagerCompat.from(context).notify(Int.MAX_VALUE - 1, notification)
}

private object ReminderAlarms {
    fun schedule(context: Context, item: NativeReminderItem) {
        cancel(context, item.id)
        if (!item.enabled || item.completed) return
        val nextAt = nextOccurrence(item, System.currentTimeMillis()) ?: return
        val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pending = pendingIntent(context, item)
        runCatching {
            if (Build.VERSION.SDK_INT >= 31 && alarm.canScheduleExactAlarms()) {
                alarm.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, nextAt, pending)
            } else if (Build.VERSION.SDK_INT >= 23) {
                alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, nextAt, pending)
            } else {
                alarm.set(AlarmManager.RTC_WAKEUP, nextAt, pending)
            }
        }
    }

    fun cancel(context: Context, id: String) {
        val intent = Intent(context, ReminderAlarmReceiver::class.java).putExtra("reminderId", id)
        val pending = PendingIntent.getBroadcast(context, id.hashCode(), intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        (context.getSystemService(Context.ALARM_SERVICE) as AlarmManager).cancel(pending)
    }

    private fun pendingIntent(context: Context, item: NativeReminderItem): PendingIntent {
        val intent = Intent(context, ReminderAlarmReceiver::class.java)
            .putExtra("reminderId", item.id).putExtra("title", item.title).putExtra("notes", item.notes)
        return PendingIntent.getBroadcast(context, item.id.hashCode(), intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }
}

class ReminderAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getStringExtra("reminderId") ?: return
        val saved = ReminderStore.read(context).firstOrNull { it.id == id } ?: return
        if (!saved.enabled) return
        if (Build.VERSION.SDK_INT >= 26) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (manager.getNotificationChannel(CHANNEL) == null) {
                manager.createNotificationChannel(NotificationChannel(CHANNEL, "Υπενθυμίσεις", NotificationManager.IMPORTANCE_HIGH))
            }
        }
        val allowed = Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        if (allowed && NotificationManagerCompat.from(context).areNotificationsEnabled()) {
            val notification = NotificationCompat.Builder(context, CHANNEL)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle(saved.title)
                .setContentText(saved.notes.ifBlank { "Ήρθε η ώρα της υπενθύμισης" })
                .setStyle(NotificationCompat.BigTextStyle().bigText(saved.notes.ifBlank { "Ήρθε η ώρα της υπενθύμισης" }))
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .build()
            runCatching { NotificationManagerCompat.from(context).notify(id.hashCode(), notification) }
        }
        val updated = ReminderStore.read(context).map {
            if (it.id != id) it
            else if (it.repeat == "once") it.copy(enabled = false, completed = true)
            else it.copy(lastFiredAt = System.currentTimeMillis())
        }
        ReminderStore.write(context, updated)
        updated.firstOrNull { it.id == id && it.enabled }?.let { ReminderAlarms.schedule(context, it) }
    }
}

private fun nextOccurrence(item: NativeReminderItem, nowMillis: Long): Long? {
    if (!item.enabled || item.completed) return null
    val zone = ZoneId.systemDefault()
    val start = java.time.Instant.ofEpochMilli(item.atMillis).atZone(zone)
    val now = java.time.Instant.ofEpochMilli(nowMillis).atZone(zone)
    var day = maxOf(start.toLocalDate(), now.toLocalDate())
    repeat(370) {
        val matches = when (item.repeat) {
            "daily" -> day >= start.toLocalDate()
            "weekdays" -> day >= start.toLocalDate() && day.dayOfWeek.value in 1..5
            "weekly" -> day >= start.toLocalDate() && day.dayOfWeek == start.dayOfWeek
            "monthly" -> day >= start.toLocalDate() && day.dayOfMonth == minOf(start.dayOfMonth, day.lengthOfMonth())
            else -> day == start.toLocalDate()
        }
        if (matches) {
            val candidate = java.time.LocalDateTime.of(day, start.toLocalTime())
                .atZone(zone).toInstant().toEpochMilli()
            if (candidate > nowMillis && candidate > (item.lastFiredAt ?: Long.MIN_VALUE)) return candidate
        }
        day = day.plusDays(1)
    }
    return null
}

@Composable
fun RemindersFeatureScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var reminders by remember { mutableStateOf(ReminderStore.read(context)) }
    var showEditor by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(LocalDate.now().plusDays(1)) }
    var time by remember { mutableStateOf(LocalTime.of(9, 0)) }
    var error by remember { mutableStateOf("") }
    var transferMessage by remember { mutableStateOf("") }
    var editingId by remember { mutableStateOf<String?>(null) }
    var repeat by remember { mutableStateOf("once") }
    var category by remember { mutableStateOf("general") }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { it.write(ReminderStore.export(context).toByteArray(Charsets.UTF_8)) }
                        ?: error("Δεν άνοιξε το αρχείο εξαγωγής.")
                }
            }.onSuccess { transferMessage = "Το αντίγραφο ασφαλείας αποθηκεύτηκε." }
                .onFailure { transferMessage = it.message ?: "Αποτυχία εξαγωγής." }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) scope.launch {
            try {
                val raw = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                        ?: error("Δεν ήταν δυνατή η ανάγνωση του αρχείου.")
                }
                val oldIds = reminders.map { it.id }.toSet()
                val imported = withContext(Dispatchers.IO) { ReminderStore.import(context, raw) }
                val newIds = imported.map { it.id }.toSet()
                (oldIds - newIds).forEach { ReminderAlarms.cancel(context, it) }
                imported.forEach { ReminderAlarms.schedule(context, it) }
                reminders = ReminderStore.read(context)
                transferMessage = "Εισήχθησαν ${imported.size} υπενθυμίσεις."
            } catch (e: Exception) {
                transferMessage = e.message ?: "Το αρχείο δεν είναι έγκυρο αντίγραφο."
            }
        }
    }

    fun refresh() { reminders = ReminderStore.read(context) }
    fun openNew() {
        editingId = null; title = ""; notes = ""; date = LocalDate.now().plusDays(1)
        time = LocalTime.of(9, 0); repeat = "once"; category = "general"; error = ""; showEditor = true
    }
    fun openEdit(item: NativeReminderItem) {
        editingId = item.id; title = item.title; notes = item.notes
        val local = java.time.Instant.ofEpochMilli(item.atMillis).atZone(ZoneId.systemDefault())
        date = local.toLocalDate(); time = local.toLocalTime()
        repeat = item.repeat; category = item.category
        error = ""; showEditor = true
    }
    fun save() {
        val clean = title.trim()
        if (clean.isBlank()) { error = "Συμπλήρωσε τίτλο."; return }
        val instant = LocalDateTime.of(date, time).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        if (instant <= System.currentTimeMillis()) { error = "Επίλεξε μελλοντική ημερομηνία και ώρα."; return }
        val id = editingId ?: UUID.randomUUID().toString()
        val item = NativeReminderItem(id, clean, notes.trim(), instant, true, repeat, category, null, false)
        val updated = reminders.filterNot { it.id == id } + item
        ReminderStore.write(context, updated)
        ReminderAlarms.schedule(context, item)
        reminders = updated.sortedBy { it.atMillis }
        showEditor = false
    }

    LaunchedEffect(Unit) {
        reminders.filter { it.enabled }.forEach { ReminderAlarms.schedule(context, it) }
    }

    Column(
        Modifier.fillMaxSize().background(Color(0xFF070E1D)).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            gr.seemsfunny.activitybridge.ApplicationsBackButton(onClick = onBack)
            Text("Υπενθυμίσεις", color = Color.White, fontSize = 21.sp)
        }
        Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF102844))) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Προσωπικές υπενθυμίσεις", color = Color.White, style = MaterialTheme.typography.titleMedium)
                Text("Αποθηκεύονται τοπικά στη συσκευή και εμφανίζουν ειδοποίηση την επιλεγμένη ώρα.", color = Color(0xFFB8C7D9), fontSize = 12.sp)
                Button(onClick = ::openNew, modifier = Modifier.fillMaxWidth()) { Text("＋ Νέα υπενθύμιση") }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { exportLauncher.launch("seemsfunny-reminders.json") }) { Text("Εξαγωγή") }
                    TextButton(onClick = { importLauncher.launch("application/json") }) { Text("Εισαγωγή") }
                }
                if (transferMessage.isNotBlank()) Text(transferMessage, color = Color(0xFF79D6B0), fontSize = 12.sp)
                if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                    TextButton(onClick = { notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }) { Text("Ενεργοποίηση ειδοποιήσεων") }
                }
                if (Build.VERSION.SDK_INT >= 31 && !(context.getSystemService(Context.ALARM_SERVICE) as AlarmManager).canScheduleExactAlarms()) {
                    TextButton(onClick = {
                        runCatching {
                            context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}")))
                        }
                    }) { Text("Ενεργοποίηση ακριβούς ώρας") }
                }
                TextButton(
                    onClick = { sendReminderTestNotification(context) },
                    enabled = NotificationManagerCompat.from(context).areNotificationsEnabled() &&
                        (Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED)
                ) { Text("Δοκιμή ειδοποίησης") }
            }
        }
        if (reminders.isEmpty()) {
            Text("Δεν υπάρχουν ακόμη υπενθυμίσεις.", color = Color(0xFFB8C7D9))
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                items(reminders, key = { it.id }) { item ->
                    val local = java.time.Instant.ofEpochMilli(item.atMillis).atZone(ZoneId.systemDefault())
                    Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF102844))) {
                        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            val categoryLabel = when (item.category) {
                                "bike" -> "🚴 Ποδήλατο"
                                "work" -> "💼 Εργασία"
                                "home" -> "🏠 Σπίτι"
                                "health" -> "✨ Προσωπικά"
                                else -> "🔔 Γενικά"
                            }
                            Text(categoryLabel, color = Color(0xFF75B7FF), fontSize = 11.sp)
                            Text(item.title, color = Color.White, style = MaterialTheme.typography.titleMedium)
                            Text(local.format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy · HH:mm")), color = Color(0xFF75B7FF))
                            if (item.notes.isNotBlank()) Text(item.notes, color = Color(0xFFB8C7D9), fontSize = 12.sp)
                            Text(when { item.completed -> "Ολοκληρώθηκε"; item.enabled -> "Ενεργή"; else -> "Απενεργοποιημένη" }, color = if (item.enabled) Color(0xFF79D6B0) else Color(0xFFB8C7D9), fontSize = 11.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (item.repeat == "once" && item.enabled && !item.completed) {
                                    TextButton(onClick = {
                                        ReminderAlarms.cancel(context, item.id)
                                        val updated = reminders.map { if (it.id == item.id) it.copy(enabled = false, completed = true) else it }
                                        ReminderStore.write(context, updated); reminders = updated
                                    }) { Text("Έγινε") }
                                }
                                TextButton(onClick = { openEdit(item) }) { Text("Αλλαγή") }
                                TextButton(onClick = {
                                    ReminderAlarms.cancel(context, item.id)
                                    val updated = reminders.filterNot { it.id == item.id }
                                    ReminderStore.write(context, updated); reminders = updated
                                }) { Text("Διαγραφή", color = Color(0xFFFF9EAA)) }
                                if (!item.enabled && item.atMillis > System.currentTimeMillis()) {
                                    TextButton(onClick = {
                                        val updated = item.copy(enabled = true)
                                        val list = reminders.map { if (it.id == item.id) updated else it }
                                        ReminderStore.write(context, list); ReminderAlarms.schedule(context, updated); refresh()
                                    }) { Text("Ενεργοποίηση") }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditor) {
        AlertDialog(
            onDismissRequest = { showEditor = false },
            title = { Text(if (editingId == null) "Νέα υπενθύμιση" else "Αλλαγή υπενθύμισης") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it.take(100) }, label = { Text("Τίτλος") }, singleLine = true)
                    OutlinedTextField(value = notes, onValueChange = { notes = it.take(400) }, label = { Text("Σημειώσεις") }, minLines = 2)
                    TextButton(onClick = {
                        DatePickerDialog(context, { _, y, m, d -> date = LocalDate.of(y, m + 1, d) },
                            date.year, date.monthValue - 1, date.dayOfMonth).show()
                    }) { Text("Ημερομηνία: $date") }
                    TextButton(onClick = {
                        TimePickerDialog(context, { _, h, m -> time = LocalTime.of(h, m) },
                            time.hour, time.minute, true).show()
                    }) { Text("Ώρα: $time") }
                    Text("Επανάληψη")
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("once" to "Μία φορά", "daily" to "Καθημερινά", "weekdays" to "Δευ.–Παρ.", "weekly" to "Εβδομαδιαία", "monthly" to "Μηνιαία").forEach { (key, label) ->
                            TextButton(onClick = { repeat = key }) { Text(if (repeat == key) "✓ $label" else label) }
                        }
                    }
                    Text("Κατηγορία")
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("general" to "Γενικά", "bike" to "Ποδήλατο", "work" to "Εργασία", "home" to "Σπίτι", "health" to "Προσωπικά").forEach { (key, label) ->
                            TextButton(onClick = { category = key }) { Text(if (category == key) "✓ $label" else label) }
                        }
                    }
                    if (error.isNotBlank()) Text(error, color = Color(0xFFFF9EAA), fontSize = 12.sp)
                }
            },
            confirmButton = { TextButton(onClick = ::save) { Text("Αποθήκευση") } },
            dismissButton = { TextButton(onClick = { showEditor = false }) { Text("Άκυρο") } }
        )
    }
}


/** Restores scheduled reminders after Android restarts the device. */
class ReminderBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED &&
            intent.action != "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED") return
        ReminderStore.read(context).asSequence()
            .filter { it.enabled }
            .forEach { ReminderAlarms.schedule(context, it) }
    }
}
