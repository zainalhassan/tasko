package app.tasko.core

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import kotlin.time.Duration.Companion.seconds
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

// ---------- what changed? ----------

/** A habit's record for one period, as synced. */
private data class Mark(val count: Int, val skipped: Boolean, val steps: List<Int>)

private fun stepKeys(d: AppData): Map<String, List<Int>> =
    d.steps.mapNotNull { k ->
        val cut = k.lastIndexOf('#')
        val i = k.substring(cut + 1).toIntOrNull()
        if (cut < 0 || i == null) null else k.substring(0, cut) to i
    }.groupBy({ it.first }, { it.second }).mapValues { it.value.sorted() }

private fun marks(d: AppData): Map<String, Mark> {
    val steps = stepKeys(d)
    val keys = d.counts.keys + d.skips + steps.keys
    return keys.associateWith { Mark(d.counts[it] ?: 0, it in d.skips, steps[it] ?: emptyList()) }
}

@kotlinx.serialization.Serializable
private data class Settings(
    val tab: String = "all",
    val sort: String = "time",
    val order: List<String> = emptyList(),
    val showAny: Boolean = true,
    val swipe: SwipeCfg = SwipeCfg(),
    val showStrip: Boolean = true,
    val weekStart: Int = 1,
    val theme: String = "system",
    val group: String = "none",
)

private fun settingsOf(d: AppData) = Settings(d.tab, d.sort, d.order, d.showAny, d.swipe, d.showStrip, d.weekStart, d.theme, d.group)

private fun <T> diffById(a: List<T>, b: List<T>, id: (T) -> String, prefix: String, out: MutableSet<String>, ordered: Boolean = false) {
    val am = a.withIndex().associate { id(it.value) to it }
    val bm = b.withIndex().associate { id(it.value) to it }
    (am.keys + bm.keys).forEach { k ->
        val x = am[k]; val y = bm[k]
        if (x?.value != y?.value || (ordered && x?.index != y?.index)) out += "$prefix:$k"
    }
}

/** Keys of everything that differs between two versions of the data. */
fun changedKeys(a: AppData, b: AppData): Set<String> {
    val out = mutableSetOf<String>()
    if (a.cats !== b.cats) diffById(a.cats, b.cats, { it.id }, "c", out, ordered = true)
    if (a.tasks !== b.tasks) diffById(a.tasks, b.tasks, { it.id }, "t", out)
    if (a.habits !== b.habits) diffById(a.habits, b.habits, { it.id }, "h", out)
    if (a.counts !== b.counts || a.skips !== b.skips || a.steps !== b.steps) {
        val ma = marks(a); val mb = marks(b)
        (ma.keys + mb.keys).forEach { if (ma[it] != mb[it]) out += "m:$it" }
    }
    if (a.name != b.name || a.uname != b.uname || settingsOf(a) != settingsOf(b)) out += "p"
    if (a.avatarVersion != b.avatarVersion) out += "a"
    return out
}

/** Every item, for the first sync of this phone's data with an account. */
fun allKeys(d: AppData): Set<String> =
    d.cats.map { "c:${it.id}" }.toSet() + d.tasks.map { "t:${it.id}" } + d.habits.map { "h:${it.id}" } +
        marks(d).keys.map { "m:$it" } + "p" +
        // Only a photo is uploaded on first sync; a phone without one leaves the account's alone.
        (if (d.avatarVersion != null) setOf("a") else emptySet())

// ---------- the engine ----------

/**
 * Keeps this phone and the account in step. The phone's data is the main copy: local changes
 * are uploaded first, then newer changes from other devices are downloaded. If the same item
 * changed in both places before syncing, this phone's version wins.
 */
@OptIn(ExperimentalTime::class)
class Sync(private val cloud: Cloud, private val store: Store, private val scope: CoroutineScope) {
    private val lock = Mutex()
    private var job: Job? = null
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    /** Sync soon (changes are batched for a moment). */
    fun kick(delayMs: Long = 1200, pullOnly: Boolean = false) {
        if (store.account == null) return
        job?.cancel()
        job = scope.launch {
            delay(delayMs)
            runOnce(pullOnly)
        }
    }

    suspend fun runOnce(pullOnly: Boolean = false) {
        val acc = store.account ?: return
        lock.withLock {
            store.syncState = "syncing"
            try {
                if (!pullOnly) push(acc.id)
                pull(acc.id)
                store.syncState = "ok"
                store.lastSync = nowMs()
            } catch (e: Throwable) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                store.syncState = "offline"
                store.syncError = e.message ?: ""
            }
        }
    }

    private suspend fun push(uid: String) {
        val snap = store.data
        val pend = snap.pending
        if (pend.isEmpty()) return
        val ids = { p: String -> pend.filter { it.startsWith("$p:") }.map { it.substring(2) } }

        val catIds = ids("c")
        val cats = snap.cats.withIndex().filter { it.value.id in catIds }.map { (i, c) -> CatRow(uid, c.id, c.name, c.color, c.icon, c.parent, i) }
        cloud.upsertCats(cats)
        cloud.markDeleted("categories", uid, catIds - cats.map { it.id }.toSet())

        val taskIds = ids("t")
        val tasks = snap.tasks.filter { it.id in taskIds }.map { t ->
            TaskRow(uid, t.id, t.title, t.cat, t.date.ifEmpty { null }, t.time, t.prio, t.loc, t.notes, t.done, t.wont, t.doneOn, t.doneAt, t.subs, reminderMinutes = t.reminderMinutes)
        }
        cloud.upsertTasks(tasks)
        cloud.markDeleted("tasks", uid, taskIds - tasks.map { it.id }.toSet())

        val habitIds = ids("h")
        val habits = snap.habits.filter { it.id in habitIds }.map { h ->
            HabitRow(uid, h.id, h.title, h.cat, h.target, h.period, h.time, h.reminders, h.steps, h.since, reminderMinutes = h.reminderMinutes, dayTimes = h.dayTimes)
        }
        cloud.upsertHabits(habits)
        cloud.markDeleted("habits", uid, habitIds - habits.map { it.id }.toSet())

        val m = marks(snap)
        cloud.upsertMarks(ids("m").map { k -> (m[k] ?: Mark(0, false, emptyList())).let { MarkRow(uid, k, it.count, it.skipped, it.steps) } })

        var profileError: Throwable? = null
        if ("p" in pend) {
            try {
                cloud.upsertProfile(ProfileRow(uid, snap.name, snap.uname.ifEmpty { null }, json.encodeToJsonElement(Settings.serializer(), settingsOf(snap)).jsonObject))
            } catch (e: Throwable) {
                profileError = e
            }
        }

        // The photo goes after the profile, so its row exists.
        var avatarError: Throwable? = null
        if ("a" in pend) {
            try {
                val v = snap.avatarVersion
                val bytes = if (v != null) store.photoBytes() else null
                if (v != null && bytes != null) cloud.uploadAvatar(uid, bytes, v) else cloud.deleteAvatar(uid)
            } catch (e: Throwable) {
                avatarError = e
            }
        }

        // Only clear what was uploaded and hasn't changed again since.
        val sent = pend - (if (profileError != null) setOf("p") else emptySet()) - (if (avatarError != null) setOf("a") else emptySet())
        store.applyRemote { cur -> cur.copy(pending = cur.pending - (sent - changedKeys(snap, cur))) }
        profileError?.let { throw it }
        avatarError?.let { throw it }
    }

    /** Fetches a photo changed on another device (or removes one deleted there). */
    private suspend fun pullAvatar(uid: String) {
        if ("a" in store.data.pending) return
        val remote = cloud.avatarVersion(uid)
        if (remote == store.data.avatarVersion) return
        val bytes = if (remote != null) cloud.downloadAvatar(uid) else null
        if ("a" in store.data.pending) return // changed here while downloading: this phone wins
        store.applyRemotePhoto(bytes, remote)
    }

    private fun since(cursor: String?): String? = cursor?.let {
        // Look back a few seconds so a change saved at almost the same moment isn't missed.
        runCatching { (Instant.parse(it) - 5.seconds).toString() }.getOrNull()
    }

    private suspend fun pull(uid: String) {
        val cur0 = store.data.cursor
        val cats = cloud.cats(since(cur0["categories"]))
        val tasks = cloud.tasks(since(cur0["tasks"]))
        val habits = cloud.habits(since(cur0["habits"]))
        val marksIn = cloud.marks(since(cur0["habit_marks"]))
        val profile = cloud.profile(uid)
        pullAvatar(uid)

        store.applyRemote { d0 ->
            var d = d0
            val pend = d.pending

            if (cats.isNotEmpty()) {
                val list = d.cats.toMutableList()
                cats.filter { "c:${it.id}" !in pend }.forEach { r ->
                    val i = list.indexOfFirst { it.id == r.id }
                    if (r.deleted) { if (i >= 0) list.removeAt(i) }
                    else {
                        val c = Cat(r.id, r.name, r.color, r.icon, r.parent)
                        if (i >= 0) list[i] = c else list.add(r.position.coerceIn(0, list.size), c)
                    }
                }
                d = d.copy(cats = list)
            }
            if (tasks.isNotEmpty()) {
                val list = d.tasks.toMutableList()
                tasks.filter { "t:${it.id}" !in pend }.forEach { r ->
                    val i = list.indexOfFirst { it.id == r.id }
                    if (r.deleted) { if (i >= 0) list.removeAt(i) }
                    else {
                        val t = Task(r.id, r.title, r.cat, r.date.orEmpty(), r.time, r.prio, r.loc, r.notes, r.done, r.wont, r.doneOn, r.doneAt ?: 0, r.subs, reminderMinutes = r.reminderMinutes)
                        if (i >= 0) list[i] = t else list.add(t)
                    }
                }
                d = d.copy(tasks = list)
            }
            if (habits.isNotEmpty()) {
                val list = d.habits.toMutableList()
                habits.filter { "h:${it.id}" !in pend }.forEach { r ->
                    val i = list.indexOfFirst { it.id == r.id }
                    if (r.deleted) { if (i >= 0) list.removeAt(i) }
                    else {
                        val h = Habit(r.id, r.title, r.cat, r.target, r.period, r.time, r.reminders, r.steps, r.since, reminderMinutes = r.reminderMinutes, dayTimes = r.dayTimes)
                        if (i >= 0) list[i] = h else list.add(h)
                    }
                }
                d = d.copy(habits = list)
            }
            if (marksIn.isNotEmpty()) {
                val counts = d.counts.toMutableMap(); val skips = d.skips.toMutableSet(); val steps = d.steps.toMutableSet()
                marksIn.filter { "m:${it.key}" !in pend }.forEach { r ->
                    if (r.count > 0) counts[r.key] = r.count else counts.remove(r.key)
                    if (r.skipped) skips += r.key else skips -= r.key
                    steps.removeAll { it.startsWith(r.key + "#") }
                    r.steps.forEach { steps += r.key + "#" + it }
                }
                d = d.copy(counts = counts, skips = skips, steps = steps)
            }
            if (profile != null && "p" !in pend) {
                val s = runCatching { json.decodeFromJsonElement<Settings>(profile.settings) }.getOrNull()
                d = d.copy(
                    name = profile.name.ifEmpty { d.name },
                    uname = profile.username ?: d.uname,
                )
                if (s != null && profile.settings.isNotEmpty()) {
                    d = d.copy(tab = s.tab, sort = s.sort, order = s.order, showAny = s.showAny, swipe = s.swipe, showStrip = s.showStrip, weekStart = s.weekStart, theme = s.theme, group = s.group)
                }
            }
            val cursor = d.cursor.toMutableMap()
            fun adv(table: String, at: String?) { if (at != null && (cursor[table] ?: "") < at) cursor[table] = at }
            cats.lastOrNull()?.let { adv("categories", it.updatedAt) }
            tasks.lastOrNull()?.let { adv("tasks", it.updatedAt) }
            habits.lastOrNull()?.let { adv("habits", it.updatedAt) }
            marksIn.lastOrNull()?.let { adv("habit_marks", it.updatedAt) }
            d.copy(cursor = cursor)
        }
    }
}
