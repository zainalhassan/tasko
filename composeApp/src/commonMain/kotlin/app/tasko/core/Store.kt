package app.tasko.core

import androidx.compose.ui.graphics.toArgb
import app.tasko.ui.hex
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.Json
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sign

/** Reads and writes the saved app data (a JSON document). */
interface Storage {
    fun load(): String?
    fun save(json: String)
}

data class Draft(
    val editId: String? = null,
    // Original positions keep checkmarks attached to renamed rows, including duplicate titles.
    val originalRows: List<Int> = emptyList(),
    val type: String = "task",
    val title: String = "",
    val cat: String = "",
    /** 0 today, 1 tomorrow, 2 next week, 3 a picked [date]. */
    val whenIdx: Int = 0,
    val date: String? = null,
    val time: String? = null,
    val target: Int = 1,
    val period: String = "day",
    val prio: String? = null,
    val loc: String? = null,
    val subs: List<String> = emptyList(),
    val subNew: String = "",
    val keep: List<String> = emptyList(),
    val reminderMinutes: List<Int> = listOf(0),
)

data class CatDraft(val name: String = "", val color: String = "#2E7CF6", val icon: String = "star", val parent: String? = null, val pop: Int = 0)

data class Picker(
    val cal: Boolean,
    val date: String,
    val month: LocalDate,
    val h: Int,
    val m: Int,
    val hasTime: Boolean,
    val flip: Int = 0,
    val dir: Int = 0,
)

/** A short message at the bottom; [undo] runs from its button, labelled [action]. */
class Snack(val text: String, val undo: (() -> Unit)?, val id: Long, val action: String = "Undo")

class Detail(val kind: String, val id: String, val rect: Rect)

data class SwipeState(val id: String, val x: Float, val drag: Boolean)

data class DragState(val id: String, val from: Int, val to: Int, val dy: Float)

/**
 * A hold-and-slide time change in progress. Times are minutes past midnight; [x]/[y] is where the
 * hold began (root px); [dx]/[dy] is how far the finger has moved since (dp). [cancel] while the
 * finger is slid sideways off the wheel.
 */
data class Retime(
    val id: String, val title: String, val orig: Int, val cur: Int,
    val x: Float, val y: Float, val dx: Float = 0f, val dy: Float = 0f,
    val cancel: Boolean = false, val movesToToday: Boolean = false,
    /** The card had no time: letting go gives it [cur], even unmoved. */
    val fresh: Boolean = false,
    /** The day a task moves to (overdue -> today, undated -> the shown day); null keeps its date. */
    val setDate: String? = null,
    /** A habit, moved for [day] only. */
    val habit: Boolean = false,
    val day: String = "",
)

sealed class Row(val key: String) {
    class Header(key: String, val label: String, val count: Int, val color: Long?) : Row(key)
    class Now(key: String, val time: String) : Row(key)
    class TaskRow(key: String, val task: Task, val overdue: Boolean, val dim: Float, val grip: Int? = null, val doneIdx: Int = -1, val anyIdx: Int = -1) : Row(key)
    class HabitRow(key: String, val habit: Habit, val dim: Float, val grip: Int? = null, val doneIdx: Int = -1, val anyIdx: Int = -1) : Row(key)
    class Hidden(key: String, val n: Int) : Row(key)
    class Empty(key: String, val title: String, val text: String) : Row(key)
    class DoneHeader(key: String, val n: Int) : Row(key)
}

class Built(val rows: List<Row>, val counts: Map<String, Int>, val custom: List<String>)

const val SW_W = 152f
const val SW_FULL = 0.55f * 358f
const val ROW_STEP = 68f

val ACTS = mapOf(
    "done" to Act("Done", "Done", "M5 12.5l4.5 4.5L19 7.5", "M5 12.5l4.5 4.5L19 7.5", 0xFF1E7A4C),
    "postpone" to Act("Tomorrow", "Skip", "M4 6h16v14H4zM4 10h16M8.5 3.5v4M15.5 3.5v4M10 15h5M13 13l2 2-2 2", "M5 6l6 6-6 6M12 6l6 6-6 6", 0xFF2E6FD9),
    "wont" to Act("Won\u2019t do", "Skip", "M3.5 12a8.5 8.5 0 1 0 17 0a8.5 8.5 0 1 0 -17 0zM9 9l6 6M15 9l-6 6", "M5 6l6 6-6 6M12 6l6 6-6 6", 0xFF5C6070),
    "delete" to Act("Delete", "Archive", "M4.5 7h15M9.5 7V4.5h5V7M6.5 7l1 13h9l1-13M10 11v5.5M14 11v5.5", "M3.5 4.5h17v4h-17zM5 8.5V20h14V8.5M10 12.5h4", 0xFFC9372C),
    "open" to Act("Details", "Details", "M14 4h6v6M20 4l-8.5 8.5M18 14v6H4V6h6", "M14 4h6v6M20 4l-8.5 8.5M18 14v6H4V6h6", 0xFF2E7CF6),
)

/** Platform Google sign-in: shows the account picker and returns a Google ID token. */
interface GoogleAuth {
    /** False when no Google client ID is configured in this build. */
    val available: Boolean
    /** [rawNonce] is hashed by the platform before it goes to Google. Returns null if the user cancels. */
    suspend fun idToken(rawNonce: String): String?
}

/** The categories to keep after dropping untouched, unused 3.0.0 presets. */
fun withoutUnusedPresets(d: AppData): List<Cat> {
    val used = (d.tasks.map { it.cat } + d.habits.map { it.cat }).toSet()
    val keep = d.cats.filter { c -> c !in OLD_PRESET_CATS || c.id in used || d.cats.any { it.parent == c.id && it.id in used } }
        .map { it.id }.toMutableSet()
    // A kept subcategory keeps its parent; a kept custom category keeps a preset parent too.
    d.cats.filter { it.id in keep && it.parent != null }.forEach { keep += it.parent!! }
    return d.cats.filter { it.id in keep }
}

/** The kinds of haptic feedback Tasko uses, from lightest to strongest. */
enum class Buzz { Tick, Fine, On, Off, Confirm, Reject }

/** Keeps the profile photo (a small square JPEG) on the device. */
interface PhotoStore {
    fun load(): ByteArray?
    fun save(bytes: ByteArray?)
}

class Store(
    private val storage: Storage,
    private val scope: CoroutineScope,
    cloudConfig: CloudConfig? = null,
    private val google: GoogleAuth? = null,
    private val photos: PhotoStore? = null,
) {
    /** The profile photo, or null to show the initial instead. */
    var avatar by mutableStateOf(photos?.load()?.let { app.tasko.decodeImage(it) })
        private set

    fun setPhoto(bytes: ByteArray) {
        val img = app.tasko.decodeImage(bytes) ?: run { snack("Couldn\u2019t use that picture"); return }
        photos?.save(bytes)
        avatar = img
        buzz(Buzz.Confirm)
        update { it.copy(avatarVersion = nowMs()) } // syncs when signed in
    }

    /** The photo's bytes, for uploading. */
    fun photoBytes(): ByteArray? = photos?.load()

    /** A photo change that arrived from another device. */
    fun applyRemotePhoto(bytes: ByteArray?, version: Long?) {
        val img = bytes?.let { app.tasko.decodeImage(it) }
        if (bytes != null && img == null) return
        photos?.save(bytes)
        avatar = img
        applyRemote { it.copy(avatarVersion = version) }
    }

    fun removePhoto() {
        val before = photos?.load() ?: return
        photos.save(null)
        avatar = null
        buzz(Buzz.Reject)
        update { it.copy(avatarVersion = null) }
        snack("Photo removed") { setPhoto(before); snack = null }
    }

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    var data by mutableStateOf(load())
        private set

    var today by mutableStateOf(today())
    var minuteTick by mutableStateOf(nowMin())

    // onboarding
    var step by mutableStateOf(if (data.onboarded) 4 else 0)
    var emMode by mutableStateOf("create")
    var email by mutableStateOf("")
    var pass by mutableStateOf("")
    var showPass by mutableStateOf(false)
    var emBusy by mutableStateOf(false)
    var emNote by mutableStateOf("")
    var emError by mutableStateOf("")
    var emReturn by mutableStateOf(false)
    var nameInput by mutableStateOf(data.name)
    var unameInput by mutableStateOf(data.uname)
    var unameState by mutableStateOf(if (data.uname.isNotEmpty()) "ok" else "")
    var pendingAuth by mutableStateOf<String?>(null)

    // navigation
    var nav by mutableStateOf("today")
    var navDir by mutableStateOf("push")

    // calendar strip
    var sel by mutableStateOf(today)
    var anchor by mutableStateOf(today)
    var expanded by mutableStateOf(false)
    // ---------- quick add (hold the add button) ----------
    var fabPressed by mutableStateOf(false)
    var quickOpen by mutableStateOf(false)
    var quickHover by mutableStateOf<String?>(null)
    /** Where each category pill sits on screen, for finding the one under the finger. */
    val quickRects = mutableMapOf<String, androidx.compose.ui.geometry.Rect>()
    /** The add button's layout, to turn finger positions (which rotate with it) into screen positions. */
    var fabCoords: androidx.compose.ui.layout.LayoutCoordinates? = null

    /** Opens the add sheet with [catId] already picked. */
    fun quickAdd(catId: String) {
        openSheet("add")
        setManual(listOf("cat")) { it.copy(cat = catId) }
        buzz(Buzz.Confirm)
    }

    /** True while the week strip is being dragged or is animating between week and month. */
    var stripMoving by mutableStateOf(false)
    var listMove by mutableStateOf(0)
    var listFlip by mutableStateOf(0)

    // list
    val leaving = mutableStateMapOf<String, String>()
    var active by mutableStateOf<String?>(null)
    var justAdded by mutableStateOf<String?>(null)
    var doneOpen by mutableStateOf(false)
    /** The hidden Anytime cards, folded like Completed. */
    var anyOpen by mutableStateOf(false)
    var snack by mutableStateOf<Snack?>(null)
    var sortMenu by mutableStateOf(false)
    var drag by mutableStateOf<DragState?>(null)
    var retime by mutableStateOf<Retime?>(null)

    /** Where the wheel starts for a card with no time: the next quarter hour today, else 09:00. */
    private fun freshStart(): Int = if (sel == today) ((minuteTick + 15) / 15 * 15).coerceAtMost(23 * 60 + 45) else 9 * 60

    fun startRetime(t: Task, x: Float, y: Float) {
        val start = t.time?.let(::mins) ?: freshStart()
        swipe = null; sortMenu = false
        buzz(Buzz.Fine)
        val overdue = t.date.isNotEmpty() && day(t.date) < today
        val setDate = if (overdue) today.key else if (t.date.isEmpty()) maxOf(sel, today).key else null
        retime = Retime(t.id, t.title, start, start, x, y, movesToToday = overdue, fresh = t.time == null, setDate = setDate)
    }

    /** For a habit, the new time is for the shown day only. Past days can't be moved. */
    fun startRetime(h: Habit, x: Float, y: Float) {
        if (sel < today) return
        val time = h.timeOn(sel.key)
        val start = time?.let(::mins) ?: freshStart()
        swipe = null; sortMenu = false
        buzz(Buzz.Fine)
        retime = Retime(h.id, h.title, start, start, x, y, habit = true, day = sel.key, fresh = time == null)
    }

    /** Down is later. Steps are 15 minutes and speed up the further the finger travels. */
    fun moveRetime(ddx: Float, ddy: Float) {
        val r = retime ?: return
        val dx = r.dx + ddx
        val dy = r.dy + ddy
        val far = kotlin.math.abs(dy)
        val steps = (kotlin.math.sign(dy) * kotlin.math.floor(far / 11f * (1f + far / 240f))).toInt()
        val cur = when {
            steps > 0 -> ((r.orig + 14) / 15 * 15).let { g -> if (g == r.orig) g + steps * 15 else g + (steps - 1) * 15 }
            steps < 0 -> (r.orig / 15 * 15).let { g -> if (g == r.orig) g + steps * 15 else g + (steps + 1) * 15 }
            else -> r.orig
        }.coerceIn(minOf(0, r.orig), maxOf(23 * 60 + 45, r.orig))
        val cancel = kotlin.math.abs(dx) > 84f
        if (cancel != r.cancel) buzz(if (cancel) Buzz.Reject else Buzz.Tick)
        else if (!cancel && cur != r.cur) buzz(Buzz.Tick)
        retime = r.copy(dx = dx, dy = dy, cur = cur, cancel = cancel)
    }

    fun endRetime() {
        val r = retime ?: return
        retime = null
        lastSwipe = nowMs() // the release mustn't also open the task
        if (r.cancel || (r.cur == r.orig && !r.fresh)) { if (r.cancel) buzz(Buzz.Off); return }
        val hm = pad(r.cur / 60) + ":" + pad(r.cur % 60)
        if (r.habit) {
            val h = habit(r.id) ?: return
            val keepFrom = today.addDays(-7).key
            // Back to its usual time clears the change; old days are dropped as they pass.
            val times = (h.dayTimes.filterKeys { it >= keepFrom } - r.day) + (if (hm == h.time) emptyMap() else mapOf(r.day to hm))
            update { d -> d.copy(habits = d.habits.map { if (it.id == r.id) it.copy(dayTimes = times) else it }) }
            buzz(Buzz.Confirm)
            flash(r.id)
            val whenText = if (r.day == today.key) "today" else "on " + relTail(r.day, today)
            snack("${h.title} at $hm $whenText only") {
                update { d -> d.copy(habits = d.habits.map { if (it.id == r.id) it.copy(dayTimes = h.dayTimes) else it }) }; flash(r.id); snack = null
            }
            return
        }
        val t = data.tasks.firstOrNull { it.id == r.id } ?: return
        setTask(r.id) { it.copy(time = hm, date = r.setDate ?: it.date) }
        buzz(Buzz.Confirm)
        flash(r.id)
        val dayText = when (r.setDate) { null -> ""; today.key -> " today"; else -> " on " + relTail(r.setDate, today) }
        snack((if (r.fresh) "Set for $hm" else "Moved to $hm") + dayText) {
            setTask(r.id) { it.copy(time = t.time, date = t.date) }; flash(r.id); snack = null
        }
    }

    fun cancelRetime() { if (retime != null) { retime = null; lastSwipe = nowMs() } }
    var settle by mutableStateOf<Pair<String, Float>?>(null)
    var swipe by mutableStateOf<SwipeState?>(null)
    var lastSwipe = 0L
    var rollFlip by mutableStateOf(0)
    var subPop by mutableStateOf<String?>(null)
    val noPlace = mutableStateMapOf<String, Boolean>()
    var customIds: List<String> = emptyList()

    // categories
    val openCats = mutableStateMapOf<String, Boolean>()
    var newCat by mutableStateOf<String?>(null)

    // detail
    var detail by mutableStateOf<Detail?>(null)
    var detailOpen by mutableStateOf(false)
    var newSub by mutableStateOf("")
    val cardRects = HashMap<String, Rect>()
    private var detailJob: Job? = null

    // sheet
    var sheetOpen by mutableStateOf(false)
    var sheetMode by mutableStateOf("add")
    var draft by mutableStateOf(Draft())
    var catDraft by mutableStateOf(CatDraft())
    var picker by mutableStateOf<Picker?>(null)
    var sheetFlip by mutableStateOf(0)
    var sheetDir by mutableStateOf("push")
    var prioDrag by mutableStateOf<Float?>(null)
    var prioFlip by mutableStateOf(0)

    private var saveJob: Job? = null
    private var snackJob: Job? = null

    private fun load(): AppData {
        val raw = runCatching { storage.load() }.getOrNull() ?: return AppData()
        return runCatching { json.decodeFromString(AppData.serializer(), raw) }.getOrElse { AppData() }
    }

    fun update(fn: (AppData) -> AppData) {
        val old = data
        var new = fn(old)
        // Remember what changed so it can be uploaded (only once this phone has an account).
        if (new.syncUser != null) {
            val keys = changedKeys(old, new)
            if (keys.isNotEmpty()) new = new.copy(pending = new.pending + keys)
        }
        data = new
        sync?.kick()
        persist()
    }

    /** Applies changes that came from the server: saved, but not queued for upload again. */
    fun applyRemote(fn: (AppData) -> AppData) {
        data = fn(data)
        persist()
    }

    private fun persist() {
        saveJob?.cancel()
        saveJob = scope.launch {
            delay(300)
            storage.save(json.encodeToString(AppData.serializer(), data))
        }
    }

    fun flushSave() {
        saveJob?.cancel()
        storage.save(json.encodeToString(AppData.serializer(), data))
    }

    fun later(ms: Long, fn: () -> Unit): Job = scope.launch { delay(ms); fn() }

    /** Set by the platform: what the back gesture does on the Today screen. */
    var onExit: () -> Unit = {}
    fun finishApp() = onExit()

    /** Called every minute and on resume so "today" and the NOW line stay current. */
    fun tick() {
        minuteTick = nowMin()
        val t = today()
        if (t != today) {
            val wasToday = sel == today
            today = t
            if (wasToday) { sel = t; anchor = t }
        }
    }

    // ---------- lookups ----------

    /** Plays a haptic. The app screen wires this to the phone's vibration motor. */
    var buzz: (Buzz) -> Unit = {}

    fun cat(id: String): Cat = data.cats.firstOrNull { it.id == id } ?: NO_CAT
    fun task(id: String) = data.tasks.firstOrNull { it.id == id }
    fun habit(id: String) = data.habits.firstOrNull { it.id == id }

    fun pk(h: Habit, d: LocalDate): String = periodKey(h, d, data.weekStart)

    fun countOf(h: Habit, d: LocalDate): Int = data.counts[pk(h, d)] ?: 0
    fun skipped(h: Habit, d: LocalDate): Boolean = data.skips.contains(pk(h, d))

    fun habitTime(h: Habit, isToday: Boolean, date: String = sel.key): String? {
        h.timeOn(date)?.let { return it }
        if (h.reminders.isNotEmpty()) {
            if (!isToday) return h.reminders.first()
            val nm = minuteTick
            return h.reminders.firstOrNull { mins(it) > nm } ?: h.reminders.last()
        }
        return null
    }

    fun progress(d: LocalDate): Float? {
        val k = d.key
        if (k > today.key) return null
        var n = 0
        var s = 0f
        for (t in data.tasks) if (t.date == k) { n++; if (t.done || t.wont) s++ }
        for (h in data.habits) {
            if (h.since > k || skipped(h, d)) continue
            // A weekly or monthly goal doesn't make every day a workout day.
            val logged = loggedOn(h, d)
            if (h.period != "day" && logged == 0) continue
            n++
            s += if (h.period == "day") min(logged.toFloat() / h.target, 1f) else 1f
        }
        return if (n > 0) s / n else null
    }

    private fun periodStart(h: Habit, d: LocalDate): LocalDate = when (h.period) {
        "week" -> weekStartOf(d, data.weekStart)
        "month" -> firstOfMonth(d)
        else -> d
    }

    private fun prevPeriod(h: Habit, d: LocalDate): LocalDate = when (h.period) {
        "week" -> d.addDays(-7)
        "month" -> d.addMonths(-1)
        else -> d.addDays(-1)
    }

    /** Finished periods in a row, ending now; skipped periods neither count nor break it. */
    fun streakOf(h: Habit): Int {
        val since = periodStart(h, day(h.since))
        var p = periodStart(h, today)
        if (countOf(h, p) < h.target) p = prevPeriod(h, p)
        var n = 0
        var guard = 0
        while (p >= since && guard++ < 2000) {
            if (countOf(h, p) >= h.target) n++ else if (!skipped(h, p)) break
            p = prevPeriod(h, p)
        }
        return n
    }

    fun bestOf(h: Habit): Int {
        var p = periodStart(h, day(h.since))
        val end = periodStart(h, today)
        var run = 0
        var best = 0
        var guard = 0
        while (p <= end && guard++ < 2000) {
            if (countOf(h, p) >= h.target) { run++; best = maxOf(best, run) } else if (!skipped(h, p) && p != end) run = 0
            p = when (h.period) { "week" -> p.addDays(7); "month" -> p.addMonths(1); else -> p.addDays(1) }
        }
        return best
    }

    // ---------- feedback ----------

    fun snack(text: String, action: String = "Undo", ms: Long = 4200, undo: (() -> Unit)? = null) {
        val id = nowMs()
        snack = Snack(text, undo, id, action)
        snackJob?.cancel()
        snackJob = later(ms) { if (snack?.id == id) snack = null }
    }

    fun flash(id: String) {
        justAdded = id
        later(900) { if (justAdded == id) justAdded = null }
    }

    private fun leave(id: String) {
        leaving[id] = "hold"
        later(560) {
            if (leaving[id] == "hold") { leaving.remove(id); active = null }
        }
    }

    fun setTask(id: String, fn: (Task) -> Task) = update { d -> d.copy(tasks = d.tasks.map { if (it.id == id) fn(it) else it }) }
    fun setHabit(id: String, fn: (Habit) -> Habit) = update { d -> d.copy(habits = d.habits.map { if (it.id == id) fn(it) else it }) }

    fun toggleTask(id: String, quiet: Boolean = false) {
        val t = task(id) ?: return
        active = id
        if (t.wont) { buzz(Buzz.Off); setTask(id) { it.copy(wont = false) }; flash(id); return }
        if (!t.done) {
            buzz(Buzz.Confirm)
            setTask(id) { it.copy(done = true, doneOn = minOf(sel, today).key, doneAt = nowMs()) }
            leave(id)
            if (!quiet) snack("Completed \u201c${t.title}\u201d") {
                leaving.remove(id)
                setTask(id) { it.copy(done = false) }
                snack = null
                flash(id)
            }
        } else { buzz(Buzz.Off); setTask(id) { it.copy(done = false) }; flash(id) }
    }

    fun loggedOn(h: Habit, d: LocalDate): Int =
        if (h.period == "day") countOf(h, d) else data.counts[pk(h, d) + "@" + d.key] ?: 0

    fun periodLabel(h: Habit): String {
        val current = pk(h, sel) == pk(h, today)
        return when (h.period) {
            "week" -> if (current) "this week" else "that week"
            "month" -> if (current) "this month" else "that month"
            else -> if (sel == today) "today" else "on this day"
        }
    }

    // Keep the original period total for streaks, reminders and older synced records.
    private fun AppData.record(h: Habit, d: LocalDate, delta: Int): AppData {
        val key = pk(h, d)
        val total = (counts[key] ?: 0) + delta
        val dailyKey = key + "@" + d.key
        val dated = (counts[dailyKey] ?: 0) + delta
        val updated = counts.toMutableMap()
        if (total > 0) updated[key] = total else updated.remove(key)
        if (h.period != "day") {
            if (dated > 0) updated[dailyKey] = dated else updated.remove(dailyKey)
        }
        val earlier = delta > 0 && d.key < h.since
        return copy(
            counts = updated,
            habits = if (earlier) habits.map { if (it.id == h.id) it.copy(since = d.key) else it } else habits,
            doneAt = if (total >= h.target) doneAt + (h.id + d.key to nowMs()) else doneAt - (h.id + d.key),
        )
    }

    fun canRemove(h: Habit): Boolean {
        if (loggedOn(h, sel) > 0) return true
        // Older versions saved totals without a day. Keep those editable.
        val prefix = pk(h, sel) + "@"
        val total = countOf(h, sel)
        if (total == 0) return false
        val dated = data.counts.entries.sumOf { if (it.key.startsWith(prefix)) it.value else 0 }
        return total > dated
    }

    /** A notification can refer to another date, independent of the open calendar. */
    fun completeReminder(tag: String, date: LocalDate) {
        val id = tag.substringAfter(':')
        when (tag.substringBefore(':')) {
            "task" -> {
                val task = task(id) ?: return
                if (task.done || task.wont || task.date != date.key) return
                setTask(id) { it.copy(done = true, doneOn = today().key, doneAt = nowMs()) }
            }
            "habit" -> {
                val habit = habit(id) ?: return
                if (date.key < habit.since || skipped(habit, date) || countOf(habit, date) >= habit.target) return
                update { it.record(habit, date, 1) }
            }
        }
    }

    fun checkIn(id: String, quiet: Boolean = false) {
        val h = habit(id) ?: return
        val d = sel
        val c = countOf(h, d)
        active = id
        rollFlip++
        if (c >= h.target) {
            if (!canRemove(h)) {
                snack("Select a day you checked in to undo it")
                return
            }
            buzz(Buzz.Off)
            update { it.record(h, d, -1) }
            flash(id)
            return
        }
        update { it.record(h, d, 1) }
        buzz(if (c + 1 >= h.target) Buzz.Confirm else Buzz.On)
        if (c + 1 >= h.target) {
            leave(id)
            val st = streakOf(habit(id) ?: h)
            val unit = when (h.period) { "week" -> " week"; "month" -> " month"; else -> " day" }
            if (!quiet) later(300) { snack("${h.title} done · $st$unit streak") }
        }
    }

    fun removeCheckIn(id: String) {
        val h = habit(id) ?: return
        val c = countOf(h, sel)
        if (c <= 0 || !canRemove(h)) return
        if (c >= h.target) { checkIn(id, true); return }
        buzz(Buzz.Off)
        update { it.record(h, sel, -1) }
        active = id
        rollFlip++
    }

    fun unskip(id: String) {
        val h = habit(id) ?: return
        update { it.copy(skips = it.skips - pk(h, sel)) }
        active = id
        flash(id)
    }

    // ---------- swipe actions ----------

    fun runAct(kind: String, id: String, act: String, dir: Int) {
        if (act == "open") { swipe = null; openDetail(kind, id); return }
        swipe = SwipeState(id, dir * 430f, false)
        fun finish(apply: () -> Unit, msg: String?, undo: (() -> Unit)?, toCompleted: Boolean) {
            later(300) {
                noPlace[id] = true
                swipe = null
                apply()
                if (toCompleted) justAdded = id
                if (msg != null) snack(msg, undo = undo?.let { u -> { u(); snack = null; flash(id) } })
                later(700) { noPlace.remove(id); if (justAdded == id) justAdded = null }
            }
        }
        if (kind == "task") {
            val t = task(id) ?: return
            val tk = minOf(sel, today).key
            when (act) {
                "done" -> finish({ setTask(id) { it.copy(done = true, doneOn = tk, doneAt = nowMs()) } }, "Completed \u201c${t.title}\u201d", { setTask(id) { it.copy(done = false) } }, true)
                "wont" -> finish({ setTask(id) { it.copy(wont = true, doneOn = tk, doneAt = nowMs()) } }, "Marked \u201c${t.title}\u201d as won\u2019t do", { setTask(id) { it.copy(wont = false) } }, true)
                "postpone" -> {
                    val from = if (t.date.isEmpty() || day(t.date) < today) today else day(t.date)
                    val nd = from.addDays(1).key
                    val before = t.date
                    finish({ setTask(id) { it.copy(date = nd) } }, "Moved to " + relHead(nd, today).lowercase(), { setTask(id) { it.copy(date = before) } }, false)
                }
                "delete" -> {
                    val idx = data.tasks.indexOfFirst { it.id == id }
                    finish({ update { d -> d.copy(tasks = d.tasks.filter { it.id != id }) } }, "Deleted \u201c${t.title}\u201d", {
                        update { d -> d.copy(tasks = d.tasks.toMutableList().also { it.add(idx.coerceIn(0, it.size), t) }) }
                    }, false)
                }
            }
            return
        }
        val h = habit(id) ?: return
        val key = pk(h, sel)
        val dayKey = h.id + sel.key
        when (act) {
            "done" -> {
                val date = sel
                val remaining = h.target - countOf(h, date)
                finish({ update { it.record(h, date, remaining) } }, "${h.title} done",
                    { update { it.record(h, date, -remaining) } }, true)
            }
            "postpone", "wont" -> finish({ update { it.copy(skips = it.skips + key, doneAt = it.doneAt + (dayKey to nowMs())) } }, "Skipped ${h.title} · streak kept",
                { update { it.copy(skips = it.skips - key) } }, true)
            "delete" -> archiveHabit(h, viaFinish = true)
        }
    }

    private fun archiveHabit(h: Habit, viaFinish: Boolean) {
        val idx = data.habits.indexOfFirst { it.id == h.id }
        val go = {
            noPlace[h.id] = true
            swipe = null
            update { d -> d.copy(habits = d.habits.filter { it.id != h.id }) }
            snack("Archived \u201c${h.title}\u201d") {
                update { d -> d.copy(habits = d.habits.toMutableList().also { it.add(idx.coerceIn(0, it.size), h) }) }
                snack = null
                flash(h.id)
            }
            later(700) { noPlace.remove(h.id) }
        }
        if (viaFinish) later(300) { go() } else go()
    }

    fun setSwipe(side: String, slot: Int, act: String) {
        val cfg = data.swipe
        val list = (if (side == "right") cfg.right else cfg.left).toMutableList()
        val other = 1 - slot
        if (list[other] == act) list[other] = list[slot]
        list[slot] = act
        update { it.copy(swipe = if (side == "right") cfg.copy(right = list) else cfg.copy(left = list)) }
    }

    /** Taps on a card do nothing just after a swipe, and close an open card instead. */
    fun guard(fn: () -> Unit) {
        if (nowMs() - lastSwipe < 350) return
        val w = swipe
        if (w != null && w.x != 0f) { swipe = w.copy(x = 0f, drag = false); return }
        fn()
    }

    // ---------- day, tabs, sort ----------

    fun pick(d: LocalDate) {
        if (d == sel) return
        buzz(Buzz.Tick)
        listMove = if (d > sel) 1 else -1
        listFlip++
        sel = d
        anchor = d
        swipe = null
    }

    fun goToday() {
        listMove = if (sel > today) -1 else 1
        listFlip++
        sel = today
        anchor = today
    }

    fun setTab(t: String, direction: Int = 0) {
        if (t == data.tab) return
        buzz(Buzz.Tick)
        listMove = direction
        listFlip++
        update { it.copy(tab = t) }
    }
    fun setSort(v: String) { buzz(Buzz.Tick); listMove = 0; listFlip++; sortMenu = false; update { it.copy(sort = v) } }
    fun setGroup(v: String) { buzz(Buzz.Tick); listMove = 0; listFlip++; sortMenu = false; update { it.copy(group = v) } }
    fun toggleAny() { buzz(if (data.showAny) Buzz.Off else Buzz.On); listMove = 0; listFlip++; sortMenu = false; update { it.copy(showAny = !it.showAny) } }

    fun saveOrder(ids: List<String>, movedId: String, from: Float) {
        val order = ids + data.order.filter { it !in ids }
        update { it.copy(order = order) }
        drag = null
        settle = movedId to from
        later(520) { if (settle?.first == movedId) settle = null }
    }

    fun dropDrag() {
        val d = drag ?: return
        val ids = customIds.toMutableList()
        if (d.from !in ids.indices) { drag = null; return }
        ids.removeAt(d.from)
        ids.add(d.to.coerceIn(0, ids.size), d.id)
        saveOrder(ids, d.id, d.dy - (d.to - d.from) * ROW_STEP)
    }

    fun setNav(n: String, dir: String = "push") {
        if (n == nav) return
        navDir = dir
        nav = n
        sortMenu = false
    }

    // ---------- detail ----------

    fun openDetail(kind: String, id: String) {
        val rect = cardRects[(if (kind == "task") "t-" else "h-") + id] ?: Rect(40f, 380f, 350f, 440f)
        detailJob?.cancel()
        newSub = ""
        sortMenu = false
        detail = Detail(kind, id, rect)
        detailOpen = true
    }

    fun closeDetail(after: (() -> Unit)? = null) {
        val d = detail ?: return
        val r = cardRects[(if (d.kind == "task") "t-" else "h-") + d.id] ?: d.rect
        detail = Detail(d.kind, d.id, r)
        detailOpen = false
        detailJob?.cancel()
        detailJob = later(620) { detail = null; after?.invoke() }
    }

    fun postponeFromDetail(t: Task) {
        val from = if (t.date.isEmpty() || day(t.date) < today) today else day(t.date)
        val nd = from.addDays(1).key
        val before = t.date
        closeDetail {
            setTask(t.id) { it.copy(date = nd) }
            snack("Moved to " + relHead(nd, today).lowercase()) { setTask(t.id) { it.copy(date = before) }; flash(t.id); snack = null }
        }
    }

    fun deleteFromDetail(t: Task) {
        closeDetail {
            val idx = data.tasks.indexOfFirst { it.id == t.id }
            update { d -> d.copy(tasks = d.tasks.filter { it.id != t.id }) }
            snack("Deleted \u201c${t.title}\u201d") {
                update { d -> d.copy(tasks = d.tasks.toMutableList().also { it.add(idx.coerceIn(0, it.size), t) }) }
                snack = null
                flash(t.id)
            }
        }
    }

    fun archiveFromDetail(h: Habit) = closeDetail { archiveHabit(h, viaFinish = false) }

    fun toggleSub(t: Task, i: Int) {
        buzz(if (task(t.id)?.subs?.getOrNull(i)?.done == true) Buzz.Off else Buzz.On)
        setTask(t.id) { x -> x.copy(subs = x.subs.mapIndexed { j, s -> if (j == i) s.copy(done = !s.done) else s }) }
        subPop = t.id + i
    }

    fun renameSub(t: Task, i: Int, title: String) =
        setTask(t.id) { x -> x.copy(subs = x.subs.mapIndexed { j, s -> if (j == i) s.copy(title = title) else s }) }

    /** Renames a habit step. Check-ins are kept by position, so they stay on it. */
    fun renameStep(h: Habit, i: Int, title: String) =
        setHabit(h.id) { x -> x.copy(steps = x.steps.mapIndexed { j, s -> if (j == i) title else s }) }

    fun addSubToTask(t: Task) {
        val v = newSub.trim()
        if (v.isEmpty()) return
        setTask(t.id) { it.copy(subs = it.subs + Sub(v)) }
        newSub = ""
    }

    fun deleteSub(t: Task, i: Int) {
        val cur = task(t.id) ?: return
        val sub = cur.subs.getOrNull(i) ?: return
        buzz(Buzz.Reject)
        setTask(t.id) { x -> x.copy(subs = x.subs.filterIndexed { j, _ -> j != i }) }
        snack("Deleted \u201c${sub.title}\u201d") {
            setTask(t.id) { x -> x.copy(subs = x.subs.toMutableList().also { it.add(i.coerceAtMost(it.size), sub) }) }
            snack = null
        }
    }

    /** Removes a habit step. Check-ins for later steps move down one place so they stay on the right step. */
    fun deleteStep(h: Habit, i: Int) {
        val cur = habit(h.id) ?: return
        val step = cur.steps.getOrNull(i) ?: return
        val beforeSteps = data.steps
        val prefix = h.id + "|"
        val moved = beforeSteps.mapNotNull { k ->
            if (!k.startsWith(prefix)) return@mapNotNull k
            val cut = k.lastIndexOf('#')
            val idx = k.substring(cut + 1).toIntOrNull() ?: return@mapNotNull k
            when {
                idx == i -> null
                idx > i -> k.substring(0, cut + 1) + (idx - 1)
                else -> k
            }
        }.toSet()
        buzz(Buzz.Reject)
        update { d -> d.copy(steps = moved, habits = d.habits.map { if (it.id == h.id) it.copy(steps = it.steps.filterIndexed { j, _ -> j != i }) else it }) }
        snack("Deleted \u201c$step\u201d") {
            update { d -> d.copy(steps = beforeSteps, habits = d.habits.map { if (it.id == h.id) it.copy(steps = it.steps.toMutableList().also { l -> l.add(i.coerceAtMost(l.size), step) }) else it }) }
            snack = null
        }
    }

    fun toggleStep(h: Habit, i: Int) {
        val k = pk(h, sel) + "#" + i
        buzz(if (k in data.steps) Buzz.Off else Buzz.On)
        update { it.copy(steps = if (k in it.steps) it.steps - k else it.steps + k) }
        subPop = h.id + i
    }

    fun addStepToHabit(h: Habit) {
        val v = newSub.trim()
        if (v.isEmpty()) return
        setHabit(h.id) { it.copy(steps = it.steps + v) }
        newSub = ""
    }

    // ---------- sheets ----------

    fun openSheet(mode: String) {
        // Every open starts fresh. Resetting here rather than on close keeps the old values
        // from flashing away while the sheet slides down. The type follows the current tab.
        if (mode == "add") draft = Draft(type = if (data.tab == "habits") "habit" else "task")
        if (mode == "cat") catDraft = CatDraft()
        catReturn = false
        sheetMode = mode
        sheetOpen = true
        snack = null
        picker = null
    }

    fun editTask(t: Task) {
        openSheet("add")
        draft = Draft(
            editId = t.id, reminderMinutes = t.reminderMinutes, title = t.title, cat = t.cat, whenIdx = if (t.date.isEmpty()) -1 else 3, date = t.date.ifEmpty { null },
            time = t.time, prio = t.prio, loc = t.loc, subs = t.subs.map { it.title },
            originalRows = t.subs.indices.toList(), keep = keepAsTyped(t.title, "task"),
        )
    }

    /** Words already in a saved title stay plain text; only what's typed while editing is read. */
    private fun keepAsTyped(title: String, type: String): List<String> =
        smartParse(title, emptyList(), data.cats, today, type).toks.map { it.kind + ":" + it.raw.lowercase() }

    fun editHabit(h: Habit) {
        openSheet("add")
        draft = Draft(
            editId = h.id, reminderMinutes = h.reminderMinutes, type = "habit", title = h.title, cat = h.cat,
            time = h.time, target = h.target, period = h.period, subs = h.steps,
            originalRows = h.steps.indices.toList(), keep = keepAsTyped(h.title, "habit"),
        )
    }

    fun closeSheet() { sheetOpen = false; picker = null; catReturn = false }

    /** True while the category sheet was opened from the add sheet, to go back there after. */
    var catReturn by mutableStateOf(false)

    fun newCatFromAdd() {
        catReturn = true
        catDraft = CatDraft()
        sheetMode = "cat"
    }

    fun backFromCat() {
        catReturn = false
        sheetMode = "add"
    }

    fun parsed(): Parsed {
        val p = smartParse(draft.title, draft.keep, data.cats, today, draft.type)
        // Editing can't turn a task into a habit (or change a habit's goal by typing).
        return if (draft.editId != null) p.copy(toks = p.toks.filter { it.kind != "repeat" }) else p
    }

    /** The draft as it will be saved: manual choices plus whatever smart add found. */
    fun effDraft(): Pair<Draft, Parsed> {
        val d = draft
        val p = parsed()
        // When adding, a place only comes from @place; when editing, the Location field keeps its value.
        var e = d.copy(title = p.clean.ifEmpty { d.title.trim() }, loc = if (d.editId != null) d.loc else null)
        val presets = listOf(0, 1, 7).map { today.addDays(it).key }
        for (t in p.toks) {
            e = when (t.kind) {
                "repeat" -> e.copy(type = "habit", target = t.target, period = t.period ?: "day")
                "date" -> {
                    val i = presets.indexOf(t.date)
                    val x = if (i >= 0) e.copy(whenIdx = i, date = null) else e.copy(whenIdx = 3, date = t.date)
                    if (t.time != null) x.copy(time = t.time) else x
                }
                "time" -> e.copy(time = t.time)
                "prio" -> e.copy(prio = t.prio)
                "cat" -> e.copy(cat = t.cat ?: e.cat)
                "loc" -> e.copy(loc = t.loc)
                else -> e
            }
        }
        return e to p
    }

    /** The draft's date key, or "" for a task with no date (whenIdx -1). */
    fun draftDate(e: Draft): String = when {
        e.whenIdx < 0 -> ""
        e.whenIdx == 3 && e.date != null -> e.date
        else -> today.addDays(listOf(0, 1, 7)[e.whenIdx.coerceIn(0, 2)]).key
    }

    /** A manual pick wins: the matching typed words are removed from the title. */
    fun setManual(kinds: List<String>, fn: (Draft) -> Draft) {
        val p = parsed()
        var title = draft.title
        p.toks.filter { it.kind in kinds }.forEach { title = title.replaceFirst(it.raw, " ") }
        title = title.replace(Regex("""\s{2,}"""), " ").trimStart()
        draft = fn(draft).copy(title = title)
    }

    fun setPrio(idx: Int) {
        buzz(Buzz.Fine)
        setManual(listOf("prio")) { it.copy(prio = PRIO_KEYS[idx.coerceIn(0, 3)]) }
        prioFlip++
    }

    fun addDraftSub() {
        val v = draft.subNew.trim()
        if (v.isEmpty()) return
        draft = draft.copy(subs = draft.subs + v, subNew = "")
    }

    fun openPicker(withCal: Boolean) {
        val e = effDraft().first
        val date = draftDate(e).ifEmpty { today.key }
        val base = e.time ?: run {
            val m = ((nowMin() + 30 + 14) / 15) * 15
            pad((m / 60) % 24) + ":" + pad(m % 60 - (m % 60) % 5)
        }
        val dt = day(date)
        picker = Picker(withCal, date, firstOfMonth(dt), base.take(2).toInt(), (base.takeLast(2).toInt() / 5f).roundToInt() % 12, if (withCal) e.time != null else true)
        sheetFlip++
        sheetDir = "push"
    }

    fun pickBack() { picker = null; sheetFlip++; sheetDir = "pop" }

    fun pickDone() {
        val p = picker ?: return
        val time = if (p.hasTime) pad(p.h) + ":" + pad(p.m * 5) else null
        if (p.cal) {
            val presets = listOf(0, 1, 7).map { today.addDays(it).key }
            val idx = presets.indexOf(p.date)
            setManual(listOf("date", "time")) { if (idx >= 0) it.copy(time = time, whenIdx = idx, date = null) else it.copy(time = time, whenIdx = 3, date = p.date) }
        } else setManual(listOf("time")) { it.copy(time = time) }
        picker = null
        sheetFlip++
        sheetDir = "pop"
    }

    /** Regroup dated check-ins when the goal changes between daily, weekly and monthly. */
    private fun AppData.changePeriod(before: Habit, after: Habit): AppData {
        if (before.period == after.period) return this
        val prefix = before.id + "|"
        fun start(key: String): LocalDate {
            val stamp = key.removePrefix(prefix).substringBefore('#')
            return when (stamp.first()) {
                'w' -> day(stamp.drop(1))
                'm' -> LocalDate(stamp.substring(1, 5).toInt(), stamp.substringAfter('-').toInt(), 1)
                else -> day(stamp)
            }.coerceAtLeast(day(before.since))
        }
        val totals = counts.filterKeys { !it.startsWith(prefix) }.toMutableMap()
        fun add(date: LocalDate, count: Int, dated: Boolean) {
            val key = periodKey(after, date, weekStart)
            totals[key] = (totals[key] ?: 0) + count
            if (dated && after.period != "day") {
                val daily = key + "@" + date.key
                totals[daily] = (totals[daily] ?: 0) + count
            }
        }
        val remaining = counts.filterKeys { it.startsWith(prefix) && '@' !in it }.toMutableMap()
        for ((key, count) in counts) {
            if (!key.startsWith(prefix) || '@' !in key) continue
            val period = key.substringBefore('@')
            add(day(key.substringAfter('@')), count, true)
            remaining[period] = (remaining[period] ?: 0) - count
        }
        // Legacy totals without dates belong to the first eligible day of their old period.
        for ((key, count) in remaining) {
            if (count > 0) add(start(key), count, before.period == "day")
        }
        fun remap(key: String): String =
            if (key.startsWith(prefix)) periodKey(after, start(key), weekStart) else key
        return copy(
            counts = totals,
            skips = skips.mapNotNullTo(mutableSetOf()) { key ->
                remap(key).takeUnless { key.startsWith(prefix) && it in totals }
            },
            steps = steps.mapTo(mutableSetOf()) { remap(it.substringBeforeLast('#')) + "#" + it.substringAfterLast('#') },
        )
    }

    private fun saveEdit(id: String, e: Draft) {
        val rows = e.subs.map { it.trim() } + listOfNotNull(e.subNew.trim().ifEmpty { null })
        val origins = e.originalRows
        if (e.type == "task") {
            setTask(id) { task ->
                val subs = rows.mapIndexed { i, title ->
                    val old = origins.getOrNull(i)?.let { task.subs.getOrNull(it) }
                    Sub(title, done = old?.done == true)
                }
                task.copy(
                    title = e.title.trim(), cat = e.cat, date = draftDate(e), time = e.time, reminderMinutes = e.reminderMinutes,
                    prio = e.prio, loc = e.loc?.trim()?.ifEmpty { null }, subs = subs,
                )
            }
        } else {
            val habit = habit(id) ?: return
            update { data ->
                val edited = habit.copy(
                    title = e.title.trim(), cat = e.cat, target = e.target, period = e.period,
                    time = e.time, reminderMinutes = e.reminderMinutes, steps = rows,
                )
                val steps = if (origins.size == habit.steps.size) data.steps else {
                    data.steps.mapNotNullTo(mutableSetOf()) { key ->
                        if (!key.startsWith("$id|")) return@mapNotNullTo key
                        val oldIndex = key.substringAfterLast('#').toIntOrNull() ?: return@mapNotNullTo key
                        val newIndex = origins.indexOf(oldIndex)
                        if (newIndex < 0) null else key.substringBeforeLast('#') + "#" + newIndex
                    }
                }
                data.copy(habits = data.habits.map { if (it.id == id) edited else it }, steps = steps)
                    .changePeriod(habit, edited)
            }
        }
        buzz(Buzz.Confirm)
        closeSheet()
    }

    fun submit() {
        val raw = draft
        val e = effDraft().first
        val title = e.title.trim()
        if (title.isEmpty() || raw.title.isBlank()) return
        if (e.editId != null) {
            if (e.subs.any { it.isBlank() }) return
            saveEdit(e.editId, e)
            return
        }
        val blank = raw.copy(reminderMinutes = listOf(0), title = "", subs = emptyList(), subNew = "", keep = emptyList(), prio = null, type = e.type, whenIdx = 0, date = null, time = null)
        val id = "n" + nowMs()
        buzz(Buzz.Confirm)
        if (e.type == "task") {
            val date = draftDate(e)
            update { it.copy(tasks = it.tasks + Task(id, title, e.cat, date, e.time, e.prio, e.loc, reminderMinutes = e.reminderMinutes, subs = e.subs.map { s -> Sub(s) })) }
            sheetOpen = false
            draft = blank
            if (date != sel.key) later(350) {
                if (date.isEmpty()) snack("Added with no date") else {
                    val where = if (e.whenIdx == 3) relTail(date, today) else listOf("today", "tomorrow", "next week")[e.whenIdx]
                    snack("Added to $where" + (e.time?.let { " at $it" } ?: ""))
                }
            }
        } else {
            update { it.copy(habits = it.habits + Habit(id, title, e.cat, e.target, e.period, e.time, reminderMinutes = e.reminderMinutes, steps = e.subs, since = minOf(sel, today).key)) }
            sheetOpen = false
            draft = blank
        }
        if ((e.type == "task" && data.tab == "habits") || (e.type == "habit" && data.tab == "tasks")) setTab("all")
        later(200) { flash(id) }
    }

    fun saveCat() {
        val c = catDraft
        val name = c.name.trim()
        if (name.isEmpty()) return
        val id = "c" + nowMs()
        buzz(Buzz.Confirm)
        if (c.parent != null) openCats[c.parent] = true
        update { it.copy(cats = it.cats + Cat(id, name, c.color, c.icon, c.parent)) }
        catDraft = c.copy(name = "")
        if (catReturn) {
            // Back to the task or habit being added, with the new category picked.
            backFromCat()
            setManual(listOf("cat")) { it.copy(cat = id) }
            return
        }
        sheetOpen = false
        newCat = c.parent ?: id
        later(350) { snack("Created \u201c$name\u201d") }
    }

    // ---------- account and sync ----------

    val cloud: Cloud? = cloudConfig?.takeIf { it.ok }?.let { runCatching { Cloud(it) }.getOrNull() }
    private val sync: Sync? = cloud?.let { Sync(it, this, scope) }
    var account by mutableStateOf<Account?>(null)
        private set
    /** "", "syncing", "ok" or "offline". */
    var syncState by mutableStateOf("")
    var syncError by mutableStateOf("")
    var lastSync by mutableStateOf(0L)
    private var channel: io.github.jan.supabase.realtime.RealtimeChannel? = null
    val googleAvailable get() = cloud != null && google?.available == true

    init {
        cloud?.let { c ->
            scope.launch {
                c.status.collect { st ->
                    when (st) {
                        is io.github.jan.supabase.auth.status.SessionStatus.Authenticated -> c.account()?.let { if (account?.id != it.id) onSignedIn(it) }
                        is io.github.jan.supabase.auth.status.SessionStatus.NotAuthenticated -> if (account != null) onSignedOut()
                        else -> {}
                    }
                }
            }
        }
    }

    init {
        // Tasko 3.0.0 created preset categories on first run. Remove the ones that were never
        // changed and hold nothing, so they don't clutter the app. Anything in use stays.
        if (data.version < 2) update { d -> d.copy(version = 2, cats = withoutUnusedPresets(d)) }
        // A photo chosen before photo sync existed has no version yet: give it one so it uploads.
        if (data.avatarVersion == null && photos?.load() != null) update { it.copy(avatarVersion = nowMs()) }
    }

    private fun onSignedIn(acc: Account) {
        account = acc
        val fresh = data.syncUser != acc.id
        applyRemote { d ->
            if (fresh) {
                // First sync of this phone with this account. A phone that has been used uploads
                // everything it has; a brand-new install only downloads.
                d.copy(syncUser = acc.id, cursor = emptyMap(), auth = acc.provider, email = acc.email,
                    pending = if (d.onboarded) allKeys(d) - (if (d.name.isBlank()) setOf("p") else emptySet()) else emptySet())
            } else d.copy(auth = acc.provider, email = acc.email)
        }
        val c = cloud ?: return
        scope.launch {
            runCatching { channel?.let { c.stopListening(it) } }
            channel = runCatching { c.listen(acc.id, scope) { sync?.kick(600, pullOnly = true) } }.getOrNull()
        }
        sync?.kick(0)
    }

    private fun onSignedOut() {
        account = null
        syncState = ""
        val c = cloud
        val ch = channel
        channel = null
        if (c != null && ch != null) scope.launch { runCatching { c.stopListening(ch) } }
        applyRemote { it.copy(auth = null) }
    }

    /** Called on resume and every little while, so missed changes still arrive. */
    fun syncNow() { sync?.kick(0) }

    fun signOut() {
        val c = cloud ?: return
        scope.launch {
            runCatching { sync?.runOnce() }
            runCatching { c.signOut() }
            onSignedOut()
            snack("Signed out. Your data stays on this phone.")
        }
    }

    /** After signing in during onboarding: reuse the account's name and username if it has them. */
    private suspend fun continueAfterSignIn(msg: String) {
        emBusy = false
        pass = ""
        showPass = false
        if (data.onboarded || emReturn) {
            emReturn = false
            step = 4
            nav = "me"
            later(700) { snack(msg) }
            return
        }
        val acc = account ?: cloud?.account()
        val p = acc?.let { a -> runCatching { cloud?.profile(a.id) }.getOrNull() }
        if (p != null && p.name.isNotBlank() && !p.username.isNullOrBlank()) {
            nameInput = p.name
            unameInput = p.username
            unameState = "ok"
            finishOnboarding()
        } else {
            if (p != null && p.name.isNotBlank()) nameInput = p.name
            step = 2
        }
    }

    fun emailSubmit() {
        val c = cloud ?: run { emError = "Accounts aren\u2019t set up in this build."; return }
        if (emBusy) return
        val em = email.trim()
        emBusy = true
        emError = ""
        emNote = ""
        scope.launch {
            try {
                if (emMode == "signin") {
                    c.signIn(em, pass)
                    continueAfterSignIn("Signed in as $em")
                } else {
                    val ready = c.signUp(em, pass)
                    if (ready) continueAfterSignIn("Account created. Your data is backed up.")
                    else {
                        emBusy = false
                        pass = ""
                        val back = data.onboarded || emReturn
                        emReturn = false
                        step = if (back) 4 else 2
                        later(700) { snack("Check $em for a link to confirm your account") }
                    }
                }
            } catch (e: Throwable) {
                emBusy = false
                emError = authMessage(e, em)
            }
        }
    }

    fun forgotPassword() {
        val c = cloud ?: return
        val em = email.trim()
        if (!Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]{2,}$").matches(em)) { emError = "Enter your email address first."; return }
        scope.launch {
            try {
                c.resetPassword(em)
                emError = ""
                emNote = "We\u2019ve sent a reset link to $em"
            } catch (e: Throwable) {
                emError = authMessage(e, em)
            }
        }
    }

    /** Google sign-in from onboarding or Settings. Returns a message to show if it can't go ahead. */
    fun googleSignIn(onDone: (String?) -> Unit = {}) {
        val c = cloud
        val g = google
        if (c == null || g == null || !g.available) { onDone("Google sign-in isn\u2019t set up yet. Start without an account for now."); return }
        scope.launch {
            try {
                val raw = (1..32).map { "0123456789abcdef"[kotlin.random.Random.nextInt(16)] }.joinToString("")
                val token = g.idToken(raw) ?: run { onDone(null); return@launch }
                c.signInWithGoogle(token, raw)
                onDone(null)
                continueAfterSignIn("Signed in with Google")
            } catch (e: Throwable) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                onDone(authMessage(e))
            }
        }
    }

    // ---------- onboarding ----------

    fun finishOnboarding() {
        val name = nameInput.trim()
        update { it.copy(onboarded = true, name = name, uname = unameInput) }
        step = 4
        nav = "today"
        later(700) { snack("Welcome to Tasko, $name") }
    }

    fun checkUsername(v: String) {
        unameInput = v
        unameState = if (v.isEmpty()) "" else "checking"
        scope.launch {
            delay(450)
            if (unameInput != v) return@launch
            val result = when {
                !Regex("^[a-z0-9_.]{3,20}$").matches(v) -> "invalid"
                cloud == null -> "ok"
                else -> when (runCatching { cloud.usernameAvailable(v) }.getOrNull()) {
                    true -> "free"
                    false -> "taken"
                    null -> "ok" // offline: the format is fine; the server checks again on upload
                }
            }
            if (unameInput == v) {
                unameState = result
                if (result == "free") buzz(Buzz.On) else if (result == "taken") buzz(Buzz.Reject)
            }
        }
    }

    // ---------- the Today list ----------

    fun build(): Built {
        val d = data
        val tk = today.key
        val sk = sel.key
        val isT = sk == tk
        val showT = d.tab != "habits"
        val showH = d.tab != "tasks"
        val openT = mutableListOf<Task>()
        val doneT = mutableListOf<Task>()
        val overdue = mutableListOf<Task>()
        val openH = mutableListOf<Habit>()
        val doneH = mutableListOf<Habit>()
        for (t in d.tasks) {
            val l = leaving.containsKey(t.id)
            val res = t.done || t.wont
            if (t.date.isEmpty()) {
                // No date: shown on today and every future day until done; once done, it sits
                // under Completed on the day it was finished. Past days don't show it.
                if (!res || l) { if (sk >= tk) openT.add(t) } else if (t.doneOn == sk) doneT.add(t)
            } else if (t.date == sk) (if (res && !l) doneT else openT).add(t)
            else if (isT && t.date < tk) { if (!res || l) overdue.add(t) else if (t.doneOn == tk) doneT.add(t) }
        }
        for (h in d.habits) {
            if (h.since > sk && sel >= today) continue
            val l = leaving.containsKey(h.id)
            ((if ((countOf(h, sel) >= h.target || skipped(h, sel)) && !l) doneH else openH)).add(h)
        }
        class Timed(val at: String, val id: String, val task: Task?, val habit: Habit?)
        val timed = mutableListOf<Timed>()
        val anyT = mutableListOf<Task>()
        val anyH = mutableListOf<Habit>()
        if (showT) for (t in openT) if (t.time != null) timed.add(Timed(t.time, t.id, t, null)) else anyT.add(t)
        if (showH) for (h in openH) { val ht = habitTime(h, isT); if (ht != null) timed.add(Timed(ht, h.id, null, h)) else anyH.add(h) }
        timed.sortBy { mins(it.at) }
        // Anytime cards fold into their own accordion (closed by default), like Completed.
        // Custom order keeps them in the one hand-made list so they can still be reordered.
        val fold = d.sort != "custom"
        val hiddenAny = if (fold) anyT.size + anyH.size else 0
        val hiddenT = if (fold) anyT.toList() else emptyList()
        val hiddenH = if (fold) anyH.toList() else emptyList()
        if (fold) { anyT.clear(); anyH.clear() }

        val rows = mutableListOf<Row>()
        fun tRow(t: Task, od: Boolean = false, grip: Int? = null) = Row.TaskRow("t-" + t.id, t, od, 1f, grip)
        fun hRow(h: Habit, grip: Int? = null) = Row.HabitRow("h-" + h.id, h, 1f, grip)
        fun timedRow(x: Timed, grip: Int? = null): Row = if (x.task != null) tRow(x.task, false, grip) else hRow(x.habit!!, grip)
        var custom = emptyList<String>()

        when (d.sort) {
            "custom" -> {
                class N(val id: String, val make: (Int) -> Row)
                val natural = mutableListOf<N>()
                if (showT) overdue.forEach { t -> natural.add(N(t.id) { g -> tRow(t, true, g) }) }
                timed.forEach { x -> natural.add(N(x.id) { g -> timedRow(x, g) }) }
                anyT.forEach { t -> natural.add(N(t.id) { g -> tRow(t, false, g) }) }
                anyH.forEach { h -> natural.add(N(h.id) { g -> hRow(h, g) }) }
                val list = natural.withIndex().sortedBy { (i, x) -> d.order.indexOf(x.id).let { r -> if (r < 0) 1_000_000 + i else r } }.map { it.value }
                custom = list.map { it.id }
                if (list.isNotEmpty()) rows.add(Row.Header("s-My order", "My order", list.size, null))
                list.forEachIndexed { i, x -> rows.add(x.make(i)) }
            }
            "prio" -> {
                class P(val t: Task, val od: Boolean, val k: Int, val m: Int)
                val list = mutableListOf<P>()
                if (showT) {
                    overdue.forEach { list.add(P(it, true, 0, it.time?.let(::mins) ?: 0)) }
                    timed.filter { it.task != null }.forEach { list.add(P(it.task!!, false, 1, mins(it.at))) }
                    anyT.forEach { list.add(P(it, false, 2, 0)) }
                }
                list.sortWith(compareBy({ it.k }, { it.m }))
                listOf("high" to "High priority", "med" to "Medium priority", "low" to "Low priority", null to "No priority").forEach { (p, label) ->
                    val grp = list.filter { it.t.prio == p }
                    if (grp.isEmpty()) return@forEach
                    rows.add(Row.Header("s-$label", label, grp.size, p?.let { PRIO.getValue(it).color }))
                    grp.forEach { rows.add(tRow(it.t, it.od)) }
                }
                val hs = timed.filter { it.habit != null }
                if (hs.isNotEmpty() || anyH.isNotEmpty()) {
                    rows.add(Row.Header("s-Habits", "Habits", hs.size + anyH.size, null))
                    hs.forEach { rows.add(hRow(it.habit!!)) }
                    anyH.forEach { rows.add(hRow(it)) }
                }
            }
            else -> {
                if (showT && overdue.isNotEmpty()) {
                    rows.add(Row.Header("s-Overdue", "Overdue", overdue.size, 0xFFC9372C))
                    overdue.forEach { rows.add(tRow(it, true)) }
                }
                if (timed.isNotEmpty()) {
                    rows.add(Row.Header("s-Scheduled", "Scheduled", timed.size, null))
                    var placed = !isT
                    val nm = minuteTick
                    val now = Row.Now("now", pad(nm / 60) + ":" + pad(nm % 60))
                    for (x in timed) {
                        if (!placed && mins(x.at) > nm) { rows.add(now); placed = true }
                        rows.add(timedRow(x))
                    }
                    if (!placed) rows.add(now)
                }
                if (anyT.isNotEmpty() || anyH.isNotEmpty()) {
                    rows.add(Row.Header("s-Anytime", "Anytime", anyT.size + anyH.size, null))
                    anyT.forEach { rows.add(tRow(it)) }
                    anyH.forEach { rows.add(hRow(it)) }
                }
            }
        }
        // Group by category: keep the sort's order, but put each card under its category's header
        // (categories in their list order, "No category" last). Custom order stays one list.
        if (d.group == "cat" && d.sort != "custom") {
            val cards = rows.filter { it is Row.TaskRow || it is Row.HabitRow }
            rows.clear()
            fun catOf(r: Row) = if (r is Row.TaskRow) r.task.cat else (r as Row.HabitRow).habit.cat
            val known = d.cats.map { it.id }.toSet()
            val byCat = cards.groupBy { catOf(it).takeIf { id -> id in known } ?: "" }
            (d.cats.map { it.id } + "").forEach { id ->
                val grp = byCat[id] ?: return@forEach
                val c = cat(id)
                val parent = c.parent?.let { p -> d.cats.firstOrNull { it.id == p } }
                val label = if (id.isEmpty()) "No category" else if (parent != null) parent.name + " › " + c.name else c.name
                val color = if (id.isEmpty()) null else hex(c.color).toArgb().toLong() and 0xFFFFFFFFL
                rows.add(Row.Header("s-cat-" + id.ifEmpty { "none" }, label, grp.size, color))
                rows.addAll(grp)
            }
        }
        if (hiddenAny > 0) {
            rows.add(Row.Hidden("hidden-any", hiddenAny))
            if (anyOpen) {
                var i = 0
                hiddenT.forEach { rows.add(Row.TaskRow("t-" + it.id, it, false, 1f, null, anyIdx = i++)) }
                hiddenH.forEach { rows.add(Row.HabitRow("h-" + it.id, it, 1f, null, anyIdx = i++)) }
            }
        }
        val openCount = (if (showT) overdue.size + openT.size else 0) + (if (showH) openH.size else 0)
        class Dn(val at: Long, val row: (Int) -> Row)
        val done = mutableListOf<Dn>()
        if (showT) doneT.forEach { t -> done.add(Dn(t.doneAt) { i -> Row.TaskRow("t-" + t.id, t, false, 0.75f, null, i) }) }
        if (showH) doneH.forEach { h -> done.add(Dn(d.doneAt[h.id + sk] ?: 0L) { i -> Row.HabitRow("h-" + h.id, h, 0.75f, null, i) }) }
        done.sortBy { it.at }
        if (openCount == 0 && hiddenAny == 0) {
            val kind = when (d.tab) { "tasks" -> "tasks"; "habits" -> "habits"; else -> "tasks or habits" }
            rows.add(
                if (done.isNotEmpty()) Row.Empty("empty", "All clear", "Everything for this day is done.")
                else Row.Empty("empty", "Nothing planned", "No $kind on this day. Tap + to add one.")
            )
        }
        if (done.isNotEmpty()) {
            rows.add(Row.DoneHeader("done", done.size))
            if (doneOpen) done.forEachIndexed { i, x -> rows.add(x.row(i)) }
        }
        val counts = mapOf("all" to overdue.size + openT.size + openH.size, "tasks" to overdue.size + openT.size, "habits" to openH.size)
        customIds = custom
        return Built(rows, counts, custom)
    }

    fun swipeStart(): Float = 0f
    fun clampSwipe(x: Float): Float { val lim = 300f; return if (abs(x) > lim) sign(x) * (lim + (abs(x) - lim) * 0.25f) else x }
}
