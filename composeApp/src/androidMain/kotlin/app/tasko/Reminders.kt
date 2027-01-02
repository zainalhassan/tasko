package app.tasko

import android.app.*
import android.net.Uri
import android.widget.NumberPicker
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.serialization.Serializable
import java.util.UUID
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.tasko.ui.*
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import app.tasko.core.*
import kotlinx.serialization.json.Json
import java.io.File
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

private const val CHANNEL = "reminders"
private const val FIRE = "app.tasko.REMIND"
private const val DONE = "app.tasko.REMINDER_DONE"
private const val POSTPONE = "app.tasko.REMINDER_POSTPONE"
private const val DELAY = "postponeMinutes"
private const val TOKEN = "reminderToken"
private const val PAYLOAD = "reminderPayload"
private val json = Json { ignoreUnknownKeys = true }

internal fun Context.exactAllowed() = Build.VERSION.SDK_INT < 31 ||
    getSystemService(AlarmManager::class.java).canScheduleExactAlarms()

@Serializable
private data class Reminder(
    val tag: String,
    val title: String,
    val kind: String,
    val at: Long,
    val date: String,
    val time: String,
    val minutes: Int = 0,
    val postponed: Boolean = false,
)

private fun Context.reminderPrefs() = getSharedPreferences("reminders", Context.MODE_PRIVATE)
private fun Context.delayMinutes() = reminderPrefs().getInt(DELAY, 10).coerceIn(1, 1440)

private fun Reminder.current(data: AppData): Reminder? {
    val id = tag.substringAfter(':')
    if (kind == "Task") {
        val task = data.tasks.firstOrNull { it.id == id } ?: return null
        if (task.done || task.wont || task.date != date || task.time != time || minutes !in task.reminderMinutes) return null
        return copy(title = task.title)
    }
    val habit = data.habits.firstOrNull { it.id == id } ?: return null
    val key = periodKey(habit, day(date), data.weekStart)
    if (date < habit.since || key in data.skips || (data.counts[key] ?: 0) >= habit.target) return null
    if (!(habit.timeOn(date) == time && minutes in habit.reminderMinutes) && !(minutes == 0 && time in habit.reminders)) return null
    return copy(title = habit.title)
}

private fun decodeReminder(raw: String?): Reminder? =
    raw?.let { runCatching { json.decodeFromString<Reminder>(it) }.getOrNull() }


private fun AppData.reminders(from: Long, now: Long): List<Reminder> = buildList {
    val zone = ZoneId.systemDefault()
    val today = java.time.Instant.ofEpochMilli(from).atZone(zone).toLocalDate()
    fun timestamp(date: java.time.LocalDate, time: String): Long? = runCatching {
        LocalDateTime.of(date, LocalTime.parse(time)).atZone(zone).toInstant().toEpochMilli()
    }.getOrNull()
    for (task in tasks) {
        if (task.done || task.wont || task.time == null) continue
        val date = runCatching { java.time.LocalDate.parse(task.date) }.getOrNull() ?: continue
        val at = timestamp(date, task.time) ?: continue
        for (minutes in task.reminderMinutes.distinct()) {
            val fire = at - minutes * 60_000L
            if (fire >= from) add(Reminder("task:${task.id}", task.title, "Task", fire, task.date, task.time, minutes))
        }
    }
    for (habit in habits) {
        // Older habits can also have independent clock times, unrelated to the goal time.
        // A one-day time change (dayTimes) replaces the usual time on that day only.
        fun timesOn(d: java.time.LocalDate) = (habit.reminders.map { it to 0 } + habit.reminderMinutes.mapNotNull { minutes ->
            habit.timeOn(d.toString())?.let { it to minutes }
        }).distinct()
        val times = timesOn(today) + habit.dayTimes.keys.flatMap { k -> runCatching { timesOn(java.time.LocalDate.parse(k)) }.getOrDefault(emptyList()) }
        if (times.isEmpty()) continue
        val start = runCatching { java.time.LocalDate.parse(habit.since) }.getOrNull() ?: continue
        var date = maxOf(start, today)
        // A reminder for tomorrow can precede today's final check-in time.
        val lookAhead = times.maxOf { it.second }.coerceIn(0, 1439) * 60_000L
        var nextFuture: Long? = null
        for (offset in 0..32) {
            val midnight = date.atStartOfDay(zone).toInstant().toEpochMilli()
            if (nextFuture != null && midnight - lookAhead > nextFuture) break
            val key = periodKey(habit, day(date.toString()), weekStart)
            if (key !in skips && (counts[key] ?: 0) < habit.target) {
                for ((time, minutes) in timesOn(date)) {
                    val at = timestamp(date, time) ?: continue
                    val fire = at - minutes * 60_000L
                    if (fire < from) continue
                    if (fire > now) nextFuture = minOf(nextFuture ?: fire, fire)
                    add(Reminder("habit:${habit.id}", habit.title, "Habit", fire, date.toString(), time, minutes))
                }
            }
            date = date.plusDays(1)
        }
    }
}

private fun Context.postReminder(item: Reminder) {
    val manager = getSystemService(NotificationManager::class.java)
    if (!manager.areNotificationsEnabled()) return
    val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
    val token = UUID.randomUUID().toString()
    val extras = android.os.Bundle().apply {
        putString(TOKEN, token)
        putString(PAYLOAD, json.encodeToString(Reminder.serializer(), item))
    }
    fun action(name: String, label: String): Notification.Action {
        val intent = Intent(this, ReminderReceiver::class.java).setAction(name)
            .setData(Uri.fromParts("tasko-reminder", item.tag, null)).putExtras(extras)
        val pending = PendingIntent.getBroadcast(this, 0, intent,
            PendingIntent.FLAG_CANCEL_CURRENT or PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_ONE_SHOT)
        return Notification.Action.Builder(null as android.graphics.drawable.Icon?, label, pending).build()
    }
    val notification = Notification.Builder(this, CHANNEL)
        .addExtras(extras)
        .addAction(action(DONE, "Done"))
        .addAction(action(POSTPONE, "Postpone ${delayMinutes()} min"))
        .setSmallIcon(R.drawable.ic_reminder)
        .setContentTitle(item.title)
        .setContentText(item.kind + " · " + if (item.postponed) "Postponed" else reminderLabel(item.minutes))
        .setCategory(Notification.CATEGORY_REMINDER)
        .setVisibility(Notification.VISIBILITY_PRIVATE)
        .setContentIntent(open)
        .setAutoCancel(true)
        .build()
    manager.notify(item.tag, 1, notification)
}

// Keep one wake-up for the next batch, and recheck the saved state before delivery.
@Synchronized
internal fun Context.scheduleReminders(due: Long? = null) {
    val file = File(filesDir, "tasko.json")
    if (!file.exists()) return
    val data = runCatching { json.decodeFromString<AppData>(file.readText()) }.getOrNull() ?: return
    val now = System.currentTimeMillis()
    val items = data.reminders(due ?: (now + 1), now).toMutableList()
    // Postponements are device-local and survive process death, reboot and rescheduling.
    val prefs = reminderPrefs()
    for ((key, value) in prefs.all) {
        if (!key.startsWith("snooze:")) continue
        val alert = decodeReminder(value as? String)?.current(data)
        if (alert == null || alert.at <= now) prefs.edit().remove(key).apply()
        if (alert != null) {
            items.removeAll { it.tag == alert.tag && it.date == alert.date && it.at <= alert.at }
            items.add(alert)
        }
    }
    val manager = getSystemService(NotificationManager::class.java)
    manager.createNotificationChannel(NotificationChannel(CHANNEL, "Task and habit reminders", NotificationManager.IMPORTANCE_HIGH))
    for (active in manager.activeNotifications) {
        val item = decodeReminder(active.notification.extras.getString(PAYLOAD)) ?: continue
        if (item.current(data) == null) manager.cancel(item.tag, 1)
    }
    val alarms = getSystemService(AlarmManager::class.java)
    val next = items.filter { it.at > now }.minOfOrNull { it.at }
    val intent = Intent(this, ReminderReceiver::class.java).setAction(FIRE).putExtra("due", next ?: 0L)
    val alarm = PendingIntent.getBroadcast(this, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    if (next == null) {
        alarms.cancel(alarm)
    } else {
        try {
            // Alarm-clock alarms are the one kind that Doze and phone makers' battery savers don't
            // hold back, so reminders arrive on the minute. Android may show an alarm icon for them.
            if (exactAllowed()) {
                val show = PendingIntent.getActivity(this, 1, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
                alarms.setAlarmClock(AlarmManager.AlarmClockInfo(next, show), alarm)
            } else alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, alarm)
        } catch (_: SecurityException) {
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, alarm)
        }
    }
    if (due != null) items.filter { it.at <= now }.distinctBy { it.tag }.forEach { postReminder(it) }
}

private fun Context.handleReminderAction(intent: Intent) {
    val manager = getSystemService(NotificationManager::class.java)
    val token = intent.getStringExtra(TOKEN) ?: return
    val item = decodeReminder(intent.getStringExtra(PAYLOAD)) ?: return
    // Ignore a second tap or an action from a notification that was already replaced.
    if (manager.activeNotifications.none { it.tag == item.tag && it.notification.extras.getString(TOKEN) == token }) return
    manager.cancel(item.tag, 1)
    val scope = CoroutineScope(Dispatchers.Main.immediate)
    try {
        val store = MainActivity.currentStore ?: Store(FileStorage(File(filesDir, "tasko.json")) {}, scope)
        val current = item.current(store.data) ?: return
        if (intent.action == DONE) {
            store.completeReminder(current.tag, day(current.date))
        } else {
            val delayed = current.copy(at = System.currentTimeMillis() + delayMinutes() * 60_000L, postponed = true)
            reminderPrefs().edit().putString("snooze:" + item.tag, json.encodeToString(Reminder.serializer(), delayed)).apply()
        }
        store.flushSave()
        if (store !== MainActivity.currentStore) scheduleReminders()
    } finally {
        scope.cancel()
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == DONE || intent.action == POSTPONE) {
            context.handleReminderAction(intent)
            return
        }
        val due = if (intent.action == FIRE) intent.getLongExtra("due", 0L).takeIf { it > 0 } else null
        context.scheduleReminders(due)
    }
}

@Composable
actual fun ReminderSetting() {
    val context = LocalContext.current
    // Re-read system permissions when returning from Android Settings.
    key(LocalWindowInfo.current.isWindowFocused) { ReminderOptions(context) }
}

@Composable
private fun ReminderOptions(context: Context) {
    val manager = context.getSystemService(NotificationManager::class.java)
    val enabled = manager.areNotificationsEnabled() &&
        manager.getNotificationChannel(CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE
    val exact = context.exactAllowed()
    val status = when {
        !enabled -> "Notifications off · Tap to enable"
        !exact -> "Reminders may be delayed · Allow precise alarms"
        else -> "Task and habit notifications on"
    }
    Column(Modifier.fillMaxWidth().tap {
        val intent = if (!manager.areNotificationsEnabled()) {
            Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, context.packageName)
        } else if (enabled && !exact) {
            Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, android.net.Uri.parse("package:${context.packageName}"))
        } else {
            Intent(android.provider.Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, context.packageName)
                .putExtra(android.provider.Settings.EXTRA_CHANNEL_ID, CHANNEL)
        }
        context.startActivity(intent)
    }.padding(16.dp)) {
        T("Reminders", ts(15f, 750))
        T(status, ts(13f, 600, C.Muted, lineHeight = 18f))
    }
    var delay by remember { mutableIntStateOf(context.delayMinutes()) }
    Row(Modifier.fillMaxWidth().tap {
        val picker = NumberPicker(context).apply {
            minValue = 1
            maxValue = 1440
            value = delay
            wrapSelectorWheel = false
        }
        AlertDialog.Builder(context)
            .setTitle("Postpone for (minutes)")
            .setView(picker)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Save") { _, _ ->
                picker.clearFocus()
                delay = picker.value
                context.reminderPrefs().edit().putInt(DELAY, delay).apply()
                val manager = context.getSystemService(NotificationManager::class.java)
                manager.activeNotifications.forEach { active ->
                    decodeReminder(active.notification.extras.getString(PAYLOAD))?.let { context.postReminder(it) }
                }
            }.show()
    }.padding(16.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        T("Postpone for", ts(15f, 750), Modifier.weight(1f))
        T("$delay min", ts(15f, 700, C.AccentText))
    }
}
