package app.tasko.core

import kotlinx.serialization.Serializable

@Serializable
data class Cat(val id: String, val name: String, val color: String, val icon: String, val parent: String? = null)

@Serializable
data class Sub(val title: String, val done: Boolean = false)

@Serializable
data class Task(
    val id: String,
    val title: String,
    val cat: String,
    val date: String,
    val time: String? = null,
    val prio: String? = null,
    val loc: String? = null,
    val notes: String? = null,
    val done: Boolean = false,
    val wont: Boolean = false,
    val doneOn: String? = null,
    val doneAt: Long = 0,
    val subs: List<Sub> = emptyList(),
    val reminderMinutes: List<Int> = listOf(0),
)

@Serializable
data class Habit(
    val id: String,
    val title: String,
    val cat: String,
    val target: Int = 1,
    val period: String = "day",
    val time: String? = null,
    val reminders: List<String> = emptyList(),
    val steps: List<String> = emptyList(),
    val since: String,
    val reminderMinutes: List<Int> = listOf(0),
    /** One-day time changes, date key -> "HH:MM"; other days keep [time]. */
    val dayTimes: Map<String, String> = emptyMap(),
) {
    /** The time this habit is due on [date]: that day's change, or its usual time. */
    fun timeOn(date: String): String? = dayTimes[date] ?: time
}

@Serializable
data class SwipeCfg(val right: List<String> = listOf("done", "postpone"), val left: List<String> = listOf("wont", "delete"))

/** Everything Tasko keeps on the device. */
@Serializable
data class AppData(
    val version: Int = 2,
    val onboarded: Boolean = false,
    val name: String = "",
    val uname: String = "",
    val auth: String? = null,
    val email: String = "",
    val cats: List<Cat> = emptyList(),
    val tasks: List<Task> = emptyList(),
    val habits: List<Habit> = emptyList(),
    /** Check-ins per habit period, keyed by [periodKey]. */
    val counts: Map<String, Int> = emptyMap(),
    /** Periods a habit was skipped (rest days keep the streak). */
    val skips: Set<String> = emptySet(),
    /** Ticked habit steps, "periodKey#index". */
    val steps: Set<String> = emptySet(),
    /** When a habit was finished on a day, "habitId" + day key. */
    val doneAt: Map<String, Long> = emptyMap(),
    val tab: String = "all",
    val sort: String = "time",
    /** "none" keeps the sort's own sections; "cat" groups open cards under their category. */
    val group: String = "none",
    val order: List<String> = emptyList(),
    val showAny: Boolean = true,
    val swipe: SwipeCfg = SwipeCfg(),
    val showStrip: Boolean = true,
    val weekStart: Int = 1,
    /** "system", "light" or "dark". */
    val theme: String = "system",
    /** When the profile photo last changed (the sync version); null when there is none. */
    val avatarVersion: Long? = null,
    /** Sync: items changed on this phone and not yet uploaded ("t:id", "h:id", "c:id", "m:key", "p"). */
    val pending: Set<String> = emptySet(),
    /** Sync: per table, the server time of the newest change already downloaded. */
    val cursor: Map<String, String> = emptyMap(),
    /** Sync: the account this phone's data was last synced with. */
    val syncUser: String? = null,
)

/** Shown for items that have no category. */
val NO_CAT = Cat("", "No category", "#2E7CF6", "star")

/** The categories Tasko 3.0.0 created on first run. Kept only to tidy them away on update. */
val OLD_PRESET_CATS = listOf(
    Cat("health", "Health", "#2F9E67", "heart"),
    Cat("gym", "Gym", "#2F9E67", "dumbbell", "health"),
    Cat("nutrition", "Nutrition", "#2F9E67", "droplet", "health"),
    Cat("work", "Work", "#2E7CF6", "briefcase"),
    Cat("admin", "Admin", "#2E7CF6", "send", "work"),
    Cat("home", "Home", "#E5670F", "home"),
    Cat("errands", "Errands", "#E5670F", "cart", "home"),
    Cat("learning", "Learning", "#7C5CDB", "bulb"),
    Cat("reading", "Reading", "#7C5CDB", "book", "learning"),
    Cat("mind", "Mind", "#0E948B", "leaf"),
    Cat("money", "Money", "#B27B0A", "wallet"),
)

val PALETTE = listOf(
    "#E5484D" to "Red", "#E5670F" to "Orange", "#B27B0A" to "Gold", "#2F9E67" to "Green",
    "#0E948B" to "Teal", "#0894B3" to "Cyan", "#2E7CF6" to "Blue", "#5B5BD6" to "Indigo",
    "#7C5CDB" to "Violet", "#C2409A" to "Pink", "#9A6B4A" to "Brown", "#667085" to "Slate",
)

class Prio(val label: String, val color: Long, val bg: Long)

val PRIO = mapOf(
    "high" to Prio("High", 0xFFC9372C, 0xFFFCEBEA),
    "med" to Prio("Medium", 0xFFB86A00, 0xFFFDF1DE),
    "low" to Prio("Low", 0xFF2E6FD9, 0xFFE8F0FD),
)
val PRIO_KEYS = listOf(null, "low", "med", "high")

class Act(val task: String, val habit: String, val taskIcon: String, val habitIcon: String, val bg: Long)

val ACT_IDS = listOf("done", "postpone", "wont", "delete", "open")

val TAKEN_NAMES = setOf("admin", "tasko", "support", "help")

fun reminderLabel(minutes: Int): String = when {
    minutes == 0 -> "On time"
    minutes == 60 -> "1 hour before"
    minutes % 60 == 0 -> "${minutes / 60} hours before"
    minutes == 1 -> "1 min before"
    else -> "$minutes min before"
}

/** The exact clock times reminders go off (e.g. 13:45, 14:00), earliest first. */
fun reminderTimes(time: String?, offsets: List<Int>, extraTimes: List<String> = emptyList()): List<String> {
    fun hm(m: Int): String { val x = ((m % 1440) + 1440) % 1440; return (x / 60).toString().padStart(2, '0') + ":" + (x % 60).toString().padStart(2, '0') }
    fun min(t: String) = t.take(2).toInt() * 60 + t.takeLast(2).toInt()
    val fromTime = if (time == null) emptyList() else offsets.map { min(time) - it }
    // Sort by when they fire relative to the task's time, so a reminder before midnight comes first.
    val all = (fromTime.sorted().map { hm(it) } + extraTimes.sortedBy { min(it) }).distinct()
    return all
}

fun reminderSummary(time: String?, offsets: List<Int>, extraTimes: List<String> = emptyList()): String {
    val labels = if (time == null) emptyList() else offsets.sortedDescending().map {
        if (it == 0) "At $time" else reminderLabel(it)
    }
    return (labels + extraTimes.map { "At $it" }).distinct().joinToString("\n").ifEmpty { "None" }
}
