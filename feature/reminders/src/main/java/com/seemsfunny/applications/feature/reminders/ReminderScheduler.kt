package com.seemsfunny.applications.feature.reminders

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar

internal data class ReminderRecord(
    val id: Long, val title: String, val notes: String, val at: Long,
    val repeat: String, val enabled: Boolean, val completed: Boolean,
    val category: String = "general", val lastFiredAt: Long? = null
)

internal object ReminderStore {
    private const val PREFS = "native_reminders"
    private const val KEY = "records"
    fun read(context: Context): List<ReminderRecord> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "[]") ?: "[]"
        return try {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { i ->
                val o = array.optJSONObject(i) ?: return@mapNotNull null
                ReminderRecord(o.optLong("id"), o.optString("title"), o.optString("notes"), o.optLong("at"),
                    o.optString("repeat", "once"), o.optBoolean("enabled", true), o.optBoolean("completed", false),
                    o.optString("category", "general"), if (o.isNull("lastFiredAt")) null else o.optLong("lastFiredAt"))
            }
        } catch (_: Exception) { emptyList() }
    }
    fun write(context: Context, records: List<ReminderRecord>) {
        val array = JSONArray()
        records.forEach { r ->
            array.put(JSONObject().put("id", r.id).put("title", r.title).put("notes", r.notes)
                .put("at", r.at).put("repeat", r.repeat).put("enabled", r.enabled).put("completed", r.completed)
                .put("category", r.category).put("lastFiredAt", r.lastFiredAt ?: JSONObject.NULL))
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, array.toString()).apply()
    }
}

internal object ReminderScheduler {
    fun cancel(context: Context, id: Long) {
        val pi = PendingIntent.getBroadcast(context, id.toInt(), Intent(context, ReminderAlarmReceiver::class.java),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)
        if (pi != null) (context.getSystemService(Context.ALARM_SERVICE) as AlarmManager).cancel(pi)
    }
    fun schedule(context: Context, record: ReminderRecord) {
        cancel(context, record.id)
        if (!record.enabled || record.completed) return
        val next = nextAt(record, System.currentTimeMillis()) ?: return
        val intent = Intent(context, ReminderAlarmReceiver::class.java).putExtra("id", record.id)
        val pi = PendingIntent.getBroadcast(context, record.id.toInt(), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        if (Build.VERSION.SDK_INT >= 31 && alarm.canScheduleExactAlarms()) {
            alarm.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, pi)
        } else {
            alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, pi)
        }
    }
    fun nextAt(record: ReminderRecord, now: Long): Long? {
        val c = Calendar.getInstance().apply { timeInMillis = record.at }
        if (record.repeat == "once") return record.at.takeIf { it > now }
        val anchorDay = c.get(Calendar.DAY_OF_MONTH)
        repeat(370) {
            when (record.repeat) {
                "daily" -> c.add(Calendar.DAY_OF_MONTH, 1)
                "weekdays" -> { do { c.add(Calendar.DAY_OF_MONTH, 1) } while (c.get(Calendar.DAY_OF_WEEK) == Calendar.SATURDAY || c.get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY) }
                "weekly" -> c.add(Calendar.DAY_OF_MONTH, 7)
                "monthly" -> {
                    c.add(Calendar.MONTH, 1)
                    val max = c.getActualMaximum(Calendar.DAY_OF_MONTH)
                    c.set(Calendar.DAY_OF_MONTH, minOf(anchorDay, max))
                }
                else -> return null
            }
            if (c.timeInMillis > now) return c.timeInMillis
        }
        return null
    }
}

class ReminderAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getLongExtra("id", -1L)
        val record = ReminderStore.read(context).firstOrNull { it.id == id } ?: return
        if (!record.enabled || record.completed) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(android.app.NotificationChannel("native_reminders", "Υπενθυμίσεις", android.app.NotificationManager.IMPORTANCE_HIGH))
        }
        val open = context.packageManager.getLaunchIntentForPackage(context.packageName)?.apply { putExtra("open_app", "reminders") }
        val content = open?.let { PendingIntent.getActivity(context, id.toInt(), it, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE) }
        val notification = NotificationCompat.Builder(context, "native_reminders")
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(record.title)
            .setContentText(record.notes.ifBlank { "Ώρα για την υπενθύμισή σου." })
            .setAutoCancel(true).setPriority(NotificationCompat.PRIORITY_HIGH)
            .apply { if (content != null) setContentIntent(content) }.build()
        try { NotificationManagerCompat.from(context).notify(id.toInt(), notification) } catch (_: SecurityException) { }
        if (record.repeat != "once") ReminderScheduler.schedule(context, record)
    }
}

class ReminderBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        ReminderStore.read(context).filter { it.enabled && !it.completed }.forEach { ReminderScheduler.schedule(context, it) }
    }
}
