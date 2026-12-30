package app.tasko.remind

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import app.tasko.MainActivity
import app.tasko.data.Api
import app.tasko.data.HabitItem
import app.tasko.data.LocalStore
import app.tasko.data.Prefs
import app.tasko.data.REMIND_EARLY
import app.tasko.data.TaskItem
import app.tasko.data.clockLabel
import app.tasko.data.dayName
import app.tasko.data.fireAt
import app.tasko.data.nextAfter
import app.tasko.data.normalizeClock
import app.tasko.data.occursOn
import app.tasko.data.remindLabel
import app.tasko.widget.TaskoWidgetProvider
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.json.JSONArray
import org.json.JSONObject

private const val CHANNEL = "reminders"
private const val AGENDA_CHANNEL = "agenda"
private const val ACTION_FIRE = "app.tasko.REMIND"
private const val KEY_CACHE = "cache"
private const val KEY_SNOOZE = "snooze"
private const val KEY_SEEN = "seen"
private const val KEY_POSTED = "posted"
private const val KEY_MUTED_HABITS = "muted_habits"
private const val GRACE = 5_000L
private const val SNOOZE_KEEP = 18L * 60 * 60 * 1000
private const val FLAGS = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
private val gate = Any()

private data class CachedTask(val id: String, val title: String, val due: String, val time: String, val early: Int)
private data class CachedHabit(val id: String, val title: String, val repeat: String, val time: String, val early: Int, val done: Boolean, val created: Long, val times: Map<String, String>)
private data class Cache(val asOf: String, val tasks: List<CachedTask>, val habits: List<CachedHabit>)
private data class Snooze(val kind: String, val id: String, val title: String, val anchor: String, val at: Long, val time: String, val early: Int)
private data class Shot(val kind: String, val id: String, val title: String, val anchor: String, val at: Long, val snooze: Boolean, val time: String, val early: Int) {
    fun key(): String = if (snooze) "snooze:$kind:$id:$at" else "$kind:$id:$time@$anchor"
}

object ReminderScheduler {
    const val RELOAD = "app.tasko.RELOAD"
    const val EXTRA_KEY = "remind_key"

    fun prepare(context: Context) {
        ensureChannel(context.applicationContext)
        arm(context)
        armAgenda(context)
    }

    fun armAgenda(context: Context) {
        val app = context.applicationContext
        try {
            val alarm = app.getSystemService(AlarmManager::class.java) ?: return
            val pending = agendaPending(app)
            if (!Prefs.agendaEnabled(app)) {
                alarm.cancel(pending)
                return
            }
            val at = nextAgendaAt(System.currentTimeMillis(), ZoneId.systemDefault(), Prefs.agendaTime(app))
            if (exactAlarmsAllowed(app)) {
                try {
                    alarm.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
                    return
                } catch (_: Exception) {
                }
            }
            alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
        } catch (_: Exception) {
        }
    }

    fun showAgenda(context: Context) {
        if (!notificationsAllowed(context)) return
        val board = LocalStore.load(context.applicationContext) ?: return
        val today = LocalDate.now().toString()
        val due = board.rosterOpen.count { it.dueOn == today }
        val overdue = board.rosterOpen.count { it.dueOn != null && it.dueOn < today }
        val muted = readSet(context, KEY_MUTED_HABITS)
        val habits = board.rosterHabits.count { occursOn(it.repeat, today) && !it.checked && habitReminderKey(it.id, today) !in muted }
        if (due + overdue + habits == 0) return
        val parts = buildList {
            if (due > 0) add("$due due today")
            if (overdue > 0) add("$overdue overdue")
            if (habits > 0) add("$habits habits left")
        }
        val body = parts.joinToString(" · ")
        ensureAgendaChannel(context)
        val open = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val notification = NotificationCompat.Builder(context, AGENDA_CHANNEL)
            .setSmallIcon(android.R.drawable.ic_menu_my_calendar)
            .setContentTitle("Today in Tasko")
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setContentIntent(PendingIntent.getActivity(context, 7302, open, FLAGS))
            .build()
        try {
            NotificationManagerCompat.from(context).notify(7301, notification)
        } catch (_: SecurityException) {
        }
    }

    fun arm(context: Context) {
        val app = context.applicationContext
        try {
            synchronized(gate) { armLocked(app) }
        } catch (_: Exception) {
        }
    }

    // UI snapshots may arrive while a widget or receiver is publishing synchronously.
    // Assign order at submission, so queued work cannot replace a newer cache.
    private val publication = java.util.concurrent.atomic.AtomicLong()
    private var applied = 0L // guarded by gate
    private val publisher = java.util.concurrent.Executors.newSingleThreadExecutor()

    internal fun publishFromUi(context: Context, tasks: List<TaskItem>, habits: List<HabitItem>) {
        val app = context.applicationContext
        val revision = publication.incrementAndGet()
        publisher.execute { publishSnapshot(app, tasks, habits, revision) }
    }

    fun publish(context: Context, tasks: List<TaskItem>, habits: List<HabitItem>) {
        publishSnapshot(context.applicationContext, tasks, habits, publication.incrementAndGet())
    }

    private fun publishSnapshot(app: Context, tasks: List<TaskItem>, habits: List<HabitItem>, revision: Long) {
        try {
            synchronized(gate) {
                if (revision <= applied) return
                applied = revision
                writeCache(app, tasks, habits)
                pruneSnoozes(app, tasks, habits)
                silence(app, tasks, habits)
                armLocked(app)
            }
        } catch (_: Exception) {
        }
    }

    fun opened(context: Context, intent: Intent?) {
        val key = intent?.getStringExtra(EXTRA_KEY) ?: return
        synchronized(gate) { mark(context.applicationContext, key) }
    }

    fun muteHabitReminder(context: Context, id: String, day: String, muted: Boolean = true): Boolean {
        val app = context.applicationContext
        return synchronized(gate) {
            val key = habitReminderKey(id, day)
            val mutedDays = readSet(app, KEY_MUTED_HABITS)
            val changed = if (muted) mutedDays.add(key) else mutedDays.remove(key)
            if (changed) {
                writeSet(app, KEY_MUTED_HABITS, mutedDays)
                if (muted) {
                    NotificationManagerCompat.from(app).cancel(noteId(key))
                    val posted = readSet(app, KEY_POSTED)
                    if (posted.remove(key)) writeSet(app, KEY_POSTED, posted)
                }
                armLocked(app)
            }
            changed
        }
    }

    fun handle(context: Context, intent: Intent) {
        val app = context.applicationContext
        val shot = shotFrom(intent) ?: return
        when (intent.getStringExtra("action")) {
            "dismiss" -> synchronized(gate) { mark(app, shot.key()) }
            "postpone" -> postpone(app, shot, intent.getIntExtra("minutes", Prefs.postponeFirst(app)))
            "done" -> finish(app, shot)
            "wontdo" -> aside(app, shot)
        }
    }

    fun notificationsAllowed(context: Context): Boolean {
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return false
        val manager = context.getSystemService(NotificationManager::class.java) ?: return true
        val channel = manager.getNotificationChannel(CHANNEL) ?: return true
        return channel.importance != NotificationManager.IMPORTANCE_NONE
    }

    fun exactAlarmsAllowed(context: Context): Boolean {
        val alarm = context.getSystemService(AlarmManager::class.java) ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) alarm.canScheduleExactAlarms() else true
    }

    fun batteryUnrestricted(context: Context): Boolean {
        val power = context.getSystemService(PowerManager::class.java) ?: return true
        return power.isIgnoringBatteryOptimizations(context.packageName)
    }

    fun openNotificationSettings(context: Context) {
        launch(context, Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
    }

    fun openExactAlarmSettings(context: Context) {
        val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).setData(Uri.parse("package:${context.packageName}"))
        launch(context, intent)
    }

    fun openBatterySettings(context: Context) {
        val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).setData(Uri.parse("package:${context.packageName}"))
        launch(context, intent)
    }

    fun openAppSettings(context: Context) {
        launch(context, Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).setData(Uri.parse("package:${context.packageName}")))
    }
}

class AgendaReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        try {
            ReminderScheduler.showAgenda(app)
        } catch (_: Exception) {
        }
        ReminderScheduler.armAgenda(app)
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        ReminderScheduler.arm(context)
    }
}

class ReminderActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        val app = context.applicationContext
        Thread {
            try {
                ReminderScheduler.handle(app, intent)
            } catch (_: Exception) {
            } finally {
                pending.finish()
            }
        }.start()
    }
}

class ReminderBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        ReminderScheduler.prepare(context)
    }
}

private fun postpone(context: Context, shot: Shot, minutes: Int) {
    if (minutes <= 0) return
    synchronized(gate) {
        if (shot.kind == "habit" && token(shot) in readSet(context, KEY_MUTED_HABITS)) return
        mark(context, shot.key())
        removeSnoozes(context, shot.kind, shot.id)
        addSnooze(context, shot, System.currentTimeMillis() + minutes * 60_000L)
        NotificationManagerCompat.from(context).cancel(noteId(token(shot)))
        unpost(context, shot)
        armLocked(context)
    }
}

private fun finish(context: Context, shot: Shot) {
    Api.attach(context)
    val base = Prefs.baseUrl(context)
    if (base.isBlank()) {
        synchronized(gate) { show(context, shot, "Add a server in Tasko, then try again.") }
        return
    }
    try {
        LocalStore.requireSynced(context)
        if (shot.kind == "habit") Api.markHabitDone(base, shot.id, shot.anchor)
        else if (Api.tasks(base, null, null, "open", "any").any { it.id == shot.id && !it.checked }) Api.toggleTask(base, shot.id, true)
    } catch (error: Exception) {
        if (!Api.isUnavailable(error)) {
            synchronized(gate) { show(context, shot, "Couldn't reach Tasko.") }
            return
        }
        if (shot.kind == "habit") {
            LocalStore.enqueue(context, "toggleHabit", JSONObject().put("id", shot.id).put("day", shot.anchor).put("done", true))
            if (shot.anchor == Api.deviceToday()) LocalStore.markHabit(context, shot.id, true)
        } else {
            LocalStore.enqueue(context, "toggleTask", JSONObject().put("id", shot.id).put("done", true))
            LocalStore.markTask(context, shot.id, true)
        }
    }
    clearShot(context, shot, doneHabit = shot.kind == "habit")
    refreshAfterAction(context, base)
}

private fun aside(context: Context, shot: Shot) {
    if (shot.kind == "habit") {
        ReminderScheduler.muteHabitReminder(context, shot.id, shot.anchor)
        return
    }
    Api.attach(context)
    val base = Prefs.baseUrl(context)
    if (base.isBlank()) {
        synchronized(gate) { show(context, shot, "Add a server in Tasko, then try again.") }
        return
    }
    try {
        LocalStore.requireSynced(context)
        Api.wontDoTask(base, shot.id, true)
    } catch (error: Exception) {
        if (!Api.isUnavailable(error)) {
            synchronized(gate) { show(context, shot, "Couldn't reach Tasko.") }
            return
        }
        LocalStore.enqueue(context, "wontTask", JSONObject().put("id", shot.id).put("wontDo", true))
        LocalStore.markTaskWontDo(context, shot.id)
    }
    clearShot(context, shot, doneHabit = false)
    refreshAfterAction(context, base)
}

private fun clearShot(context: Context, shot: Shot, doneHabit: Boolean) {
    synchronized(gate) {
        mark(context, shot.key())
        removeSnoozes(context, shot.kind, shot.id)
        NotificationManagerCompat.from(context).cancel(noteId(token(shot)))
        unpost(context, shot)
        if (shot.kind == "task") forgetTask(context, shot.id)
        if (doneHabit) noteHabitDone(context, shot.id)
    }
}

private fun refreshAfterAction(context: Context, base: String) {
    try {
        LocalStore.requireSynced(context)
        val board = Api.board(base, Api.deviceToday())
        val tasks = board?.let { it.open + it.deferred.filter { item -> item.dayTimes.isNotEmpty() } }
            ?: Api.tasks(base, null, null, "open", "any")
        val habits = board?.habits ?: (Api.habits(base, null, null, "open") + Api.habits(base, null, null, "done"))
        ReminderScheduler.publish(context, tasks, habits)
    } catch (_: Exception) {
        ReminderScheduler.arm(context)
    }
    try {
        TaskoWidgetProvider.refresh(context)
    } catch (_: Exception) {
    }
    context.sendBroadcast(Intent(ReminderScheduler.RELOAD).setPackage(context.packageName))
}

private fun armLocked(context: Context) {
    ensureChannel(context)
    val zone = ZoneId.systemDefault()
    val now = System.currentTimeMillis()
    val today = LocalDate.now(zone).toString()
    val seen = readSet(context, KEY_SEEN)
    pruneSeen(seen, today)
    val muted = readSet(context, KEY_MUTED_HABITS)
    val mutedCount = muted.size
    pruneSeen(muted, today)
    if (muted.size != mutedCount) writeSet(context, KEY_MUTED_HABITS, muted)
    val shots = plan(readCache(context), readSnoozes(context), zone, today)
        .filterNot { it.kind == "habit" && token(it) in muted }
    if (ReminderScheduler.notificationsAllowed(context)) {
        for (shot in shots) {
            if (shot.at > now + GRACE || shot.key() in seen || !relevant(shot, now, zone, today)) continue
            if (show(context, shot, null)) seen += shot.key()
        }
    }
    writeSet(context, KEY_SEEN, seen)
    val next = shots.filter { it.at > now + GRACE && it.key() !in seen }.minByOrNull { it.at }
    if (next == null) cancelAlarm(context) else schedule(context, next.at)
    val kept = readSnoozes(context).filter { snooze ->
        val key = "snooze:${snooze.kind}:${snooze.id}:${snooze.at}"
        key !in seen && now - snooze.at < SNOOZE_KEEP
    }
    writeSnoozes(context, kept)
}

private fun plan(cache: Cache, snoozes: List<Snooze>, zone: ZoneId, today: String): List<Shot> {
    val shots = mutableListOf<Shot>()
    for (task in cache.tasks) {
        val clock = normalizeClock(task.time) ?: continue
        val early = if (task.early in REMIND_EARLY) task.early else 0
        val (day, time) = fireAt(task.due, clock, early)
        val at = atMillis(day, time, zone) ?: continue
        shots += Shot("task", task.id, task.title, task.due, at, false, clock, early)
    }
    val todayDate = LocalDate.parse(today)
    for (habit in cache.habits) {
        val regular = normalizeClock(habit.time)
        val created = if (habit.created > 0) Instant.ofEpochMilli(habit.created).atZone(zone).toLocalDate() else null
        val doneToday = habit.done && cache.asOf == today
        for ((date, clock) in habit.times) {
            if (date < today || (date == today && doneToday) || !occursOn(habit.repeat, date)) continue
            val at = atMillis(date, clock, zone) ?: continue
            shots += Shot("habit", habit.id, habit.title, date, at, false, clock, 0)
        }
        val clock = regular ?: continue
        val early = if (habit.early in REMIND_EARLY) habit.early else 0
        var cursor = todayDate.minusDays(1).toString()
        var left = 6
        while (left > 0) {
            left -= 1
            val iso = if (occursOn(habit.repeat, cursor)) cursor else nextAfter(habit.repeat ?: "daily", cursor)
            val date = runCatching { LocalDate.parse(iso) }.getOrNull() ?: break
            val afterCreate = created == null || !date.isBefore(created)
            if (iso !in habit.times && afterCreate && !(iso == today && doneToday) && occursOn(habit.repeat, iso)) {
                val (day, time) = fireAt(iso, clock, early)
                val at = atMillis(day, time, zone)
                if (at != null) shots += Shot("habit", habit.id, habit.title, iso, at, false, clock, early)
            }
            val following = nextAfter(habit.repeat ?: "daily", iso)
            if (following <= iso) break
            cursor = following
        }
    }
    for (snooze in snoozes) {
        val clock = normalizeClock(snooze.time) ?: continue
        shots += Shot(snooze.kind, snooze.id, snooze.title, snooze.anchor, snooze.at, true, clock, snooze.early)
    }
    return shots
}

private fun relevant(shot: Shot, now: Long, zone: ZoneId, today: String): Boolean {
    if (shot.snooze) return now - shot.at <= SNOOZE_KEEP
    return Instant.ofEpochMilli(shot.at).atZone(zone).toLocalDate().toString() == today
}

private fun atMillis(day: String, time: String, zone: ZoneId): Long? {
    val clock = normalizeClock(time) ?: return null
    return try {
        LocalDate.parse(day).atTime(clock.substringBefore(":").toInt(), clock.substringAfter(":").toInt()).atZone(zone).toInstant().toEpochMilli()
    } catch (_: Exception) {
        null
    }
}

private fun describe(shot: Shot): String {
    val whenLabel = dayName(shot.anchor, LocalDate.now().toString())
    val clock = remindLabel(shot.time, shot.early) ?: clockLabel(shot.time)
    return if (shot.kind == "habit") "$whenLabel · $clock" else "Due $whenLabel · $clock"
}

private fun show(context: Context, shot: Shot, bodyOverride: String?): Boolean {
    if (!ReminderScheduler.notificationsAllowed(context)) return false
    ensureChannel(context)
    val first = Prefs.postponeFirst(context)
    val open = Intent(context, MainActivity::class.java)
        .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        .putExtra(ReminderScheduler.EXTRA_KEY, shot.key())
    val notification = NotificationCompat.Builder(context, CHANNEL)
        .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
        .setContentTitle(shot.title.ifBlank { "Tasko" })
        .setContentText(bodyOverride ?: describe(shot))
        .setStyle(NotificationCompat.BigTextStyle().bigText(bodyOverride ?: describe(shot)))
        .setPriority(NotificationCompat.PRIORITY_HIGH)
        .setCategory(NotificationCompat.CATEGORY_REMINDER)
        .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
        .setAutoCancel(true)
        .setContentIntent(PendingIntent.getActivity(context, noteId(token(shot)) xor 0x1000, open, FLAGS))
        .setDeleteIntent(actionIntent(context, shot, "dismiss", 0))
        .addAction(0, "Done", actionIntent(context, shot, "done", 0))
        .addAction(0, Prefs.postponeAction(first), actionIntent(context, shot, "postpone", first))
        .addAction(0, "Won't do", actionIntent(context, shot, "wontdo", 0))
        .build()
    return try {
        NotificationManagerCompat.from(context).notify(noteId(token(shot)), notification)
        val posted = readSet(context, KEY_POSTED)
        posted += token(shot)
        writeSet(context, KEY_POSTED, posted)
        true
    } catch (_: SecurityException) {
        false
    }
}

private fun actionIntent(context: Context, shot: Shot, action: String, minutes: Int): PendingIntent {
    val intent = Intent(context, ReminderActionReceiver::class.java)
        .putExtra("action", action)
        .putExtra("kind", shot.kind)
        .putExtra("id", shot.id)
        .putExtra("title", shot.title)
        .putExtra("anchor", shot.anchor)
        .putExtra("at", shot.at)
        .putExtra("snooze", shot.snooze)
        .putExtra("time", shot.time)
        .putExtra("early", shot.early)
        .putExtra("minutes", minutes)
    val code = (shot.kind + shot.id + shot.anchor + action + shot.at + minutes).hashCode()
    return PendingIntent.getBroadcast(context, code, intent, FLAGS)
}

private fun shotFrom(intent: Intent): Shot? {
    val kind = intent.getStringExtra("kind") ?: return null
    val id = intent.getStringExtra("id") ?: return null
    val anchor = intent.getStringExtra("anchor") ?: return null
    val time = intent.getStringExtra("time") ?: return null
    if (kind != "task" && kind != "habit") return null
    return Shot(
        kind,
        id,
        intent.getStringExtra("title").orEmpty(),
        anchor,
        intent.getLongExtra("at", 0L),
        intent.getBooleanExtra("snooze", false),
        time,
        intent.getIntExtra("early", 0),
    )
}

private fun schedule(context: Context, at: Long) {
    val alarm = context.getSystemService(AlarmManager::class.java) ?: return
    val pending = firePending(context)
    val show = PendingIntent.getActivity(
        context,
        7102,
        Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        FLAGS,
    )
    if (ReminderScheduler.exactAlarmsAllowed(context)) {
        try {
            alarm.setAlarmClock(AlarmManager.AlarmClockInfo(at, show), pending)
            return
        } catch (_: Exception) {
        }
    }
    try {
        alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
    } catch (_: Exception) {
    }
}

private fun cancelAlarm(context: Context) {
    context.getSystemService(AlarmManager::class.java)?.cancel(firePending(context))
}

private fun firePending(context: Context): PendingIntent {
    val intent = Intent(context, ReminderReceiver::class.java).setAction(ACTION_FIRE)
    return PendingIntent.getBroadcast(context, 7101, intent, FLAGS)
}

private fun agendaPending(context: Context): PendingIntent =
    PendingIntent.getBroadcast(context, 7303, Intent(context, AgendaReceiver::class.java).setAction("app.tasko.AGENDA"), FLAGS)

private fun nextAgendaAt(now: Long, zone: ZoneId, time: String): Long {
    val clock = normalizeClock(time) ?: "07:30"
    val hour = clock.substringBefore(":").toIntOrNull() ?: 7
    val minute = clock.substringAfter(":").toIntOrNull() ?: 30
    val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    var at = today.atTime(hour, minute).atZone(zone).toInstant().toEpochMilli()
    if (at <= now) at = today.plusDays(1).atTime(hour, minute).atZone(zone).toInstant().toEpochMilli()
    return at
}

private fun ensureAgendaChannel(context: Context) {
    val manager = context.getSystemService(NotificationManager::class.java) ?: return
    if (manager.getNotificationChannel(AGENDA_CHANNEL) != null) return
    val channel = NotificationChannel(AGENDA_CHANNEL, "Morning agenda", NotificationManager.IMPORTANCE_DEFAULT)
    channel.description = "A daily summary of today's tasks and habits"
    manager.createNotificationChannel(channel)
}

private fun ensureChannel(context: Context) {
    val manager = context.getSystemService(NotificationManager::class.java) ?: return
    if (manager.getNotificationChannel(CHANNEL) != null) return
    val channel = NotificationChannel(CHANNEL, "Reminders", NotificationManager.IMPORTANCE_HIGH)
    channel.description = "Task and habit reminders"
    channel.lockscreenVisibility = Notification.VISIBILITY_PUBLIC
    channel.enableVibration(true)
    manager.createNotificationChannel(channel)
}

private fun token(shot: Shot): String = "${shot.kind}:${shot.id}@${shot.anchor}"

private fun habitReminderKey(id: String, day: String) = "habit:$id@$day"

private fun noteId(token: String): Int = token.hashCode()

private fun silence(context: Context, tasks: List<TaskItem>, habits: List<HabitItem>) {
    val today = LocalDate.now().toString()
    val open = tasks.filter { !it.checked }.map { it.id }.toSet()
    val active = habits.filter { !it.archived }.associateBy { it.id }
    val posted = readSet(context, KEY_POSTED)
    val keep = mutableSetOf<String>()
    for (token in posted) {
        val kind = token.substringBefore(":")
        val rest = token.substringAfter(":")
        val id = rest.substringBefore("@")
        val anchor = rest.substringAfter("@", "")
        val quiet = when (kind) {
            "task" -> id !in open
            "habit" -> {
                val habit = active[id]
                habit == null || (habit.checked && anchor == today)
            }
            else -> true
        }
        if (quiet) NotificationManagerCompat.from(context).cancel(noteId(token)) else keep += token
    }
    writeSet(context, KEY_POSTED, keep)
}

private fun unpost(context: Context, shot: Shot) {
    val posted = readSet(context, KEY_POSTED)
    posted.remove(token(shot))
    writeSet(context, KEY_POSTED, posted)
}

private fun launch(context: Context, intent: Intent) {
    if (context !is android.app.Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        context.startActivity(intent)
    } catch (_: Exception) {
        if (intent.action != Settings.ACTION_APPLICATION_DETAILS_SETTINGS) {
            try {
                context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).setData(Uri.parse("package:${context.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (_: Exception) {
            }
        }
    }
}

private fun prefs(context: Context) = context.getSharedPreferences("tasko.reminders", Context.MODE_PRIVATE)

private fun mark(context: Context, key: String) {
    val seen = readSet(context, KEY_SEEN)
    if (seen.add(key)) writeSet(context, KEY_SEEN, seen)
}

private fun pruneSeen(seen: MutableSet<String>, today: String) {
    val oldest = app.tasko.data.addDays(today, -3)
    val cutoff = System.currentTimeMillis() - 3L * 24 * 60 * 60 * 1000
    seen.removeIf { key ->
        if (key.startsWith("snooze:")) {
            val at = key.substringAfterLast(":").toLongOrNull() ?: return@removeIf true
            at < cutoff
        } else {
            val day = key.substringAfterLast("@", "")
            day.length == 10 && day < oldest
        }
    }
}

private fun readSet(context: Context, key: String): MutableSet<String> =
    prefs(context).getStringSet(key, emptySet()).orEmpty().toMutableSet()

private fun writeSet(context: Context, key: String, values: Set<String>) {
    val editor = prefs(context).edit()
    if (values.isEmpty()) editor.remove(key) else editor.putStringSet(key, HashSet(values))
    editor.commit()
}

private fun writeCache(context: Context, tasks: List<TaskItem>, habits: List<HabitItem>) {
    val cachedTasks = tasks.filterNot { it.checked || it.wontDo }.flatMap { task ->
        val dates = task.dueOn?.let { setOf(it) } ?: task.dayTimes.keys
        dates.mapNotNull { due ->
            val override = task.dayTimes[due]
            val time = normalizeClock(override ?: task.remindAt) ?: return@mapNotNull null
            CachedTask(task.id, task.title, due, time, if (override != null) 0 else task.remindEarly ?: 0)
        }
    }
    val cachedHabits = habits.mapNotNull { habit ->
        val time = normalizeClock(habit.remindAt).orEmpty()
        if (habit.archived || (time.isBlank() && habit.dayTimes.isEmpty())) return@mapNotNull null
        CachedHabit(habit.id, habit.title, habit.repeat ?: "daily", time, habit.remindEarly ?: 0, habit.checked, habit.createdAt, habit.dayTimes)
    }
    writeRaw(context, Cache(LocalDate.now().toString(), cachedTasks, cachedHabits))
}

private fun writeRaw(context: Context, cache: Cache) {
    val tasks = JSONArray()
    for (task in cache.tasks) {
        tasks.put(JSONObject().put("id", task.id).put("title", task.title).put("due", task.due).put("time", task.time).put("early", task.early))
    }
    val habits = JSONArray()
    for (habit in cache.habits) {
        habits.put(JSONObject().put("id", habit.id).put("title", habit.title).put("repeat", habit.repeat).put("time", habit.time).put("early", habit.early).put("done", habit.done).put("created", habit.created).put("times", JSONObject(habit.times)))
    }
    val json = JSONObject().put("asOf", cache.asOf).put("tasks", tasks).put("habits", habits)
    prefs(context).edit().putString(KEY_CACHE, json.toString()).commit()
}

private fun readCache(context: Context): Cache {
    val raw = prefs(context).getString(KEY_CACHE, null) ?: return Cache("", emptyList(), emptyList())
    return try {
        val json = JSONObject(raw)
        val tasks = buildList {
            val array = json.optJSONArray("tasks") ?: JSONArray()
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                val id = item.optString("id")
                val due = item.optString("due")
                val time = item.optString("time")
                if (id.isBlank() || due.isBlank() || time.isBlank()) continue
                add(CachedTask(id, item.optString("title"), due, time, item.optInt("early")))
            }
        }
        val habits = buildList {
            val array = json.optJSONArray("habits") ?: JSONArray()
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                val id = item.optString("id")
                val time = item.optString("time")
                val times = item.optJSONObject("times")?.let { obj ->
                    obj.keys().asSequence().associateWith { obj.getString(it) }
                }.orEmpty()
                if (id.isBlank() || (time.isBlank() && times.isEmpty())) continue
                add(CachedHabit(id, item.optString("title"), item.optString("repeat", "daily"), time, item.optInt("early"), item.optBoolean("done"), item.optLong("created"), times))
            }
        }
        Cache(json.optString("asOf"), tasks, habits)
    } catch (_: Exception) {
        Cache("", emptyList(), emptyList())
    }
}

private fun forgetTask(context: Context, id: String) {
    val cache = readCache(context)
    writeRaw(context, cache.copy(tasks = cache.tasks.filter { it.id != id }))
}

private fun noteHabitDone(context: Context, id: String) {
    val cache = readCache(context)
    if (cache.asOf != LocalDate.now().toString()) return
    writeRaw(context, cache.copy(habits = cache.habits.map { if (it.id == id) it.copy(done = true) else it }))
}

private fun readSnoozes(context: Context): List<Snooze> {
    val raw = prefs(context).getString(KEY_SNOOZE, null) ?: return emptyList()
    return try {
        val array = JSONArray(raw)
        buildList {
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                val kind = item.optString("kind")
                val id = item.optString("id")
                val anchor = item.optString("anchor")
                val time = item.optString("time")
                val at = item.optLong("at")
                if ((kind != "task" && kind != "habit") || id.isBlank() || anchor.isBlank() || time.isBlank() || at <= 0L) continue
                add(Snooze(kind, id, item.optString("title"), anchor, at, time, item.optInt("early")))
            }
        }
    } catch (_: Exception) {
        emptyList()
    }
}

private fun writeSnoozes(context: Context, snoozes: List<Snooze>) {
    val array = JSONArray()
    for (snooze in snoozes) {
        array.put(JSONObject().put("kind", snooze.kind).put("id", snooze.id).put("title", snooze.title).put("anchor", snooze.anchor).put("at", snooze.at).put("time", snooze.time).put("early", snooze.early))
    }
    prefs(context).edit().putString(KEY_SNOOZE, array.toString()).commit()
}

private fun addSnooze(context: Context, shot: Shot, at: Long) {
    val snoozes = readSnoozes(context).filter { it.kind != shot.kind || it.id != shot.id }
    writeSnoozes(context, snoozes + Snooze(shot.kind, shot.id, shot.title, shot.anchor, at, shot.time, shot.early))
}

private fun removeSnoozes(context: Context, kind: String, id: String) {
    writeSnoozes(context, readSnoozes(context).filter { it.kind != kind || it.id != id })
}

private fun pruneSnoozes(context: Context, tasks: List<TaskItem>, habits: List<HabitItem>) {
    val open = tasks.filter { !it.checked }.map { it.id }.toSet()
    val active = habits.filter { !it.archived }.associateBy { it.id }
    val today = LocalDate.now().toString()
    val kept = readSnoozes(context).filter { snooze ->
        if (snooze.kind == "task") snooze.id in open &&
            tasks.find { it.id == snooze.id }?.dayTimes?.get(snooze.anchor)?.let { it == snooze.time } != false
        else {
            val habit = active[snooze.id]
            habit != null && !(habit.checked && snooze.anchor == today) && habit.dayTimes[snooze.anchor]?.let { it == snooze.time } != false
        }
    }
    writeSnoozes(context, kept)
}
