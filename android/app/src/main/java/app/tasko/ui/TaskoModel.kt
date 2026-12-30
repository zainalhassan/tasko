package app.tasko.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.tasko.data.ActivityEvent
import app.tasko.data.Api
import app.tasko.data.Category
import app.tasko.data.HabitItem
import app.tasko.data.LocalStore
import app.tasko.data.Partner
import app.tasko.data.Prefs
import app.tasko.data.Milestone
import app.tasko.data.Project
import app.tasko.data.SearchHit
import app.tasko.data.StatsPayload
import app.tasko.data.TaskItem
import java.io.IOException
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject
import app.tasko.remind.ReminderScheduler
import app.tasko.widget.TaskoWidgetProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

data class UiState(
    val needsServer: Boolean = false,
    val loading: Boolean = true,
    val error: String? = null,
    val tab: String = "tasks",
    val status: String = "open",
    val whenFilter: String = "any",
    val projectId: String? = null,
    val categoryId: String? = null,
    val menu: String? = null,
    val projects: List<Project> = emptyList(),
    val categories: List<Category> = emptyList(),
    val tasks: List<TaskItem> = emptyList(),
    val habits: List<HabitItem> = emptyList(),
    val sheet: String? = null,
    val editingTaskId: String? = null,
    val editingHabitId: String? = null,
    val screen: String = "tasks",
    val lens: String = "open",
    val rosterOpen: List<TaskItem> = emptyList(),
    val rosterDoneToday: List<TaskItem> = emptyList(),
    val rosterDone: List<TaskItem> = emptyList(),
    val rosterWontDo: List<TaskItem> = emptyList(),
    val rosterDeferred: List<TaskItem> = emptyList(),
    val rosterHabits: List<HabitItem> = emptyList(),
    val rosterArchived: List<HabitItem> = emptyList(),
    val milestones: List<Milestone> = emptyList(),
    val offline: Boolean = false,
    val swipeStart: String = "done",
    val swipeEnd: String = "actions",
    val draft: String? = null,
)

class TaskoModel(app: Application) : AndroidViewModel(app) {
    var state by mutableStateOf(UiState())
        private set

    init {
        val app = getApplication<Application>()
        state = state.copy(swipeStart = Prefs.swipeStart(app), swipeEnd = Prefs.swipeEnd(app))
        LocalStore.schedulePendingSync(app)
    }

    fun setSwipe(start: String? = null, end: String? = null) {
        val app = getApplication<Application>()
        start?.let { Prefs.setSwipeStart(app, it) }
        end?.let { Prefs.setSwipeEnd(app, it) }
        state = state.copy(
            swipeStart = start ?: state.swipeStart,
            swipeEnd = end ?: state.swipeEnd,
        )
    }

    private var loadJob: Job? = null
    private var loadToken = 0
    private var hasBoard = false
    private val taskOrderMutex = Mutex()
    private var taskOrderRevision = 0
    private var editorSaveJob: Job? = null
    private var pendingEditorSave: (() -> Unit)? = null

    fun load() = refresh()

    fun retrySync() {
        if ((state.offline || state.error != null) && !state.needsServer && loadJob?.isActive != true) refresh()
    }

    suspend fun watchBoardUpdates() {
        Prefs.boardConnection(getApplication()).collectLatest { (base, token) ->
            if (base.isBlank() || token.isBlank()) return@collectLatest
            coroutineScope {
                val updates = Channel<Unit>(Channel.CONFLATED)
                launch {
                    for (update in updates) {
                        delay(100)
                        loadJob?.join()
                        refresh()
                        loadJob?.join()
                    }
                }
                try {
                    var retryMs = 1000L
                    while (isActive) {
                        try {
                            Api.boardUpdates(base, token).collect {
                                retryMs = 1000L
                                updates.trySend(Unit)
                            }
                        } catch (error: IOException) {
                            if (error is Api.ApiException && (error.code == 401 || error.code == 403)) break
                        }
                        updates.trySend(Unit)
                        delay(retryMs)
                        retryMs = (retryMs * 2).coerceAtMost(30_000)
                    }
                } finally {
                    updates.cancel()
                }
            }
        }
    }

    private fun refresh() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch { loadInternal() }
    }

    private fun dropInFlight() {
        loadToken += 1
        loadJob?.cancel()
    }

    fun setTab(tab: String) {
        state = state.copy(tab = tab, menu = null)
        load()
    }

    fun toggleStatus() {
        state = state.copy(status = if (state.status == "open") "done" else "open", menu = null)
        load()
    }

    fun cycleWhen() {
        if (state.tab == "habits") return
        val next = when (state.whenFilter) {
            "any" -> "today"
            "today" -> "overdue"
            else -> "any"
        }
        state = state.copy(whenFilter = next, menu = null)
        load()
    }

    fun setProject(id: String?) {
        state = state.copy(projectId = id, menu = null)
        load()
    }

    fun setCategory(id: String?) {
        state = state.copy(categoryId = id, menu = null)
        load()
    }

    fun toggleMenu(name: String) {
        state = state.copy(menu = if (state.menu == name) null else name)
    }

    fun clearFilters() {
        state = state.copy(projectId = null, categoryId = null, status = "open", whenFilter = "any", menu = null)
        load()
    }

    fun openNew(seed: String? = null) {
        state = state.copy(sheet = "compose", editingTaskId = null, editingHabitId = null, menu = null, draft = seed)
    }

    fun showHabit(id: String) {
        state = state.copy(sheet = "detail", editingHabitId = id, editingTaskId = null, menu = null)
    }

    fun editShown() {
        state = state.copy(sheet = "compose")
    }

    fun selectSpace(id: String?) {
        state = state.copy(projectId = id, menu = null)
    }

    fun setLens(lens: String) {
        state = state.copy(
            lens = lens,
            screen = "tasks",
            tab = "tasks",
            menu = null,
            projectId = if (state.projectId == "none") null else state.projectId,
        )
    }

    fun setScreen(screen: String) {
        state = state.copy(screen = screen, tab = when (screen) {
            "habits" -> "habits"
            "projects" -> "projects"
            else -> "tasks"
        }, menu = null)
    }

    fun openAccount() {
        state = state.copy(sheet = "account", menu = null)
    }

    suspend fun ensureSpaces(names: List<String>): String? {
        if (names.isEmpty()) return null
        return try {
            withContext(Dispatchers.IO) {
                val base = base()
                val have = Api.projects(base).filter { it.kind != "habit" }.map { it.name.lowercase() }.toSet()
                names.filter { it.lowercase() !in have }.forEach { Api.createProject(base, it, "task") }
            }
            loadInternal()
            null
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            error.message ?: "Can't reach Tasko."
        }
    }

    fun openTask(id: String) {
        state = state.copy(sheet = "compose", editingTaskId = id, editingHabitId = null)
    }

    fun openHabit(id: String) {
        showHabit(id)
    }

    fun openManage() {
        state = state.copy(sheet = "manage", menu = null)
    }

    fun closeSheet() {
        flushEditorChanges()
        state = state.copy(sheet = null, editingTaskId = null, editingHabitId = null, draft = null)
    }

    suspend fun stats(period: String = "week"): StatsPayload? = try {
        withContext(Dispatchers.IO) { Api.stats(base(), period) }
    } catch (error: Exception) {
        if (error is CancellationException) throw error
        null
    }

    suspend fun search(text: String): Pair<SearchHit, Boolean> {
        val q = text.trim()
        if (q.length < 2) return SearchHit() to false
        return try {
            withContext(Dispatchers.IO) { Api.search(base(), q) } to false
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            val needle = q.lowercase()
            fun hit(title: String, notes: String?) = title.lowercase().contains(needle) || notes?.lowercase()?.contains(needle) == true
            SearchHit(
                tasks = (state.rosterOpen + state.rosterDone + state.rosterWontDo + state.rosterDeferred)
                    .flatMap { listOf(it) + it.subtasks }
                    .distinctBy { it.id }
                    .filter { hit(it.title, it.notes) },
                habits = (state.rosterHabits + state.rosterArchived)
                    .distinctBy { it.id }
                    .filter { hit(it.title, it.notes) },
            ) to true
        }
    }

    suspend fun activity(before: Long? = null): List<ActivityEvent>? = try {
        withContext(Dispatchers.IO) { Api.activity(base(), before) }
    } catch (error: Exception) {
        if (error is CancellationException) throw error
        null
    }

    suspend fun itemActivity(taskId: String? = null, habitId: String? = null): List<ActivityEvent>? = try {
        withContext(Dispatchers.IO) { Api.itemActivity(base(), taskId, habitId) }
    } catch (error: Exception) {
        if (error is CancellationException) throw error
        null
    }

    suspend fun postActivityNote(body: String, taskId: String? = null, habitId: String? = null): Pair<ActivityEvent?, String?> {
        val text = body.trim()
        if (text.isBlank()) return null to "Write a short note."
        return try {
            syncable { Api.postActivity(base(), text, taskId, habitId) } to null
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            if (offline(error)) {
                LocalStore.enqueue(
                    getApplication(),
                    "postActivity",
                    JSONObject()
                        .put("body", text)
                        .put("taskId", taskId ?: JSONObject.NULL)
                        .put("habitId", habitId ?: JSONObject.NULL),
                )
                keepOffline()
                ActivityEvent(
                    id = UUID.randomUUID().toString(),
                    kind = "note",
                    body = text,
                    createdAt = System.currentTimeMillis(),
                    taskId = taskId,
                    habitId = habitId,
                    actor = Partner("", "", "You"),
                ) to null
            } else {
                null to (error.message ?: "Can't reach Tasko.")
            }
        }
    }

    suspend fun saveServer(raw: String): String? {
        val url = Prefs.normalize(raw) ?: return "Enter a server address."
        Prefs.setBaseUrl(getApplication(), url)
        refreshWidget()
        loadInternal()
        if (state.error != null) {
            state = state.copy(needsServer = true)
            return "Can't reach Tasko."
        }
        return null
    }

    suspend fun toggleTask(id: String): String? {
        val previous = state
        val next = !(taskForEdit(id)?.checked
            ?: (state.rosterOpen + state.rosterDone + state.tasks).flatMap { it.subtasks }.find { it.id == id }?.checked
            ?: return null)
        dropInFlight()
        flipTask(id, next)
        return try {
            syncable { Api.toggleTask(base(), id, next) }
            refresh()
            null
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            if (offline(error)) {
                LocalStore.enqueue(getApplication(), "toggleTask", JSONObject().put("id", id).put("done", next))
                keepOffline()
            } else {
                state = previous
                syncReminders()
                error.message ?: "Can't reach Tasko."
            }
        }
    }

    suspend fun setTaskWontDo(id: String, wontDo: Boolean): String? {
        val previous = state
        val current = (state.rosterOpen + state.rosterWontDo + state.rosterDone + state.tasks)
            .find { it.id == id }
            ?: (state.rosterOpen + state.tasks).flatMap { it.subtasks }.find { it.id == id }
        dropInFlight()
        val marked = current?.copy(wontDo = wontDo, done = if (wontDo) false else current.done)
        state = state.copy(
            tasks = state.tasks.map { if (it.id == id) marked ?: it else it },
            rosterOpen = if (wontDo) state.rosterOpen.filter { it.id != id } else (listOfNotNull(marked) + state.rosterOpen.filter { it.id != id }),
            rosterWontDo = if (wontDo) (listOfNotNull(marked) + state.rosterWontDo.filter { it.id != id }) else state.rosterWontDo.filter { it.id != id },
        )
        return try {
            syncable { Api.wontDoTask(base(), id, wontDo) }
            refresh()
            null
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            if (offline(error)) {
                LocalStore.enqueue(getApplication(), "wontTask", JSONObject().put("id", id).put("wontDo", wontDo))
                keepOffline()
            } else {
                state = previous
                syncReminders()
                error.message ?: "Can't reach Tasko."
            }
        }
    }

    suspend fun toggleHabit(id: String) = toggleHabitOn(id, Api.deviceToday())

    suspend fun setDayTime(kind: String, id: String, date: String, time: String?): String? {
        val body = JSONObject().put("kind", kind).put("id", id).put("day", date).put("time", time ?: JSONObject.NULL)
        fun updated(times: Map<String, String>) = if (time == null) times - date else times + (date to time)
        val previous = state
        dropInFlight()
        if (kind == "habit") {
            val habit = state.rosterHabits.find { it.id == id } ?: return "Habit unavailable"
            upsertHabit(habit.copy(dayTimes = updated(habit.dayTimes)))
        } else {
            fun change(items: List<TaskItem>) = items.map { if (it.id == id) it.copy(dayTimes = updated(it.dayTimes)) else it }
            state = state.copy(tasks = change(state.tasks), rosterOpen = change(state.rosterOpen), rosterDeferred = change(state.rosterDeferred))
            syncReminders()
        }
        return try {
            syncable { Api.setDayTime(base(), body) }
            refresh()
            null
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            if (offline(error)) {
                LocalStore.enqueue(getApplication(), "setDayTime", body)
                keepOffline()
            } else {
                state = previous
                syncReminders()
                error.message ?: "Couldn’t change the time."
            }
        }
    }

    suspend fun rescheduleTask(id: String, dueOn: String?): String? {
        val existing = (state.rosterOpen + state.rosterDone + state.rosterDeferred + state.tasks).find { it.id == id } ?: return "Task unavailable"
        val previous = state
        val next = existing.copy(dueOn = dueOn)
        dropInFlight()
        upsertTask(next)
        return try {
            syncable {
                Api.updateTask(base(), id, existing.title, existing.project?.id, existing.category?.id, dueOn, existing.priority, existing.notes, existing.repeat, existing.remindAt, existing.remindEarly, startOn = existing.startOn, doneWhen = existing.doneWhen)
            }
            refresh()
            null
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            if (offline(error)) {
                LocalStore.enqueue(getApplication(), "updateTask", taskOp(id, existing.title, existing.project?.id, existing.category?.id, dueOn, existing.priority, existing.notes, existing.repeat, existing.remindAt, existing.remindEarly, existing.assignee?.id, null, false, existing.startOn, existing.doneWhen))
                keepOffline()
            } else {
                state = previous
                syncReminders()
                error.message ?: "Can't reach Tasko."
            }
        }
    }

    suspend fun deleteTask(id: String): String? {
        return try {
            syncable { Api.deleteTask(base(), id) }
            dropInFlight()
            dropTask(id)
            refresh()
            null
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            if (offline(error)) {
                dropInFlight()
                dropTask(id)
                LocalStore.enqueue(getApplication(), "deleteTask", JSONObject().put("id", id))
                keepOffline()
            } else error.message ?: "Can't reach Tasko."
        }
    }

    suspend fun deleteHabit(id: String): String? {
        return try {
            syncable { Api.deleteHabit(base(), id) }
            dropInFlight()
            dropHabit(id)
            refresh()
            null
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            if (offline(error)) {
                dropInFlight()
                dropHabit(id)
                LocalStore.enqueue(getApplication(), "deleteHabit", JSONObject().put("id", id))
                keepOffline()
            } else error.message ?: "Can't reach Tasko."
        }
    }

    suspend fun archiveHabit(id: String, archived: Boolean): String? {
        return try {
            val saved = syncable { Api.archiveHabit(base(), id, archived) }
            dropInFlight()
            upsertHabit(saved)
            refresh()
            null
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            if (offline(error)) {
                val current = (state.rosterHabits + state.rosterArchived + state.habits).find { it.id == id } ?: return error.message
                dropInFlight()
                upsertHabit(current.copy(archived = archived))
                LocalStore.enqueue(getApplication(), "archiveHabit", JSONObject().put("id", id).put("archived", archived))
                keepOffline()
            } else error.message ?: "Can't reach Tasko."
        }
    }

    suspend fun habitMarks(id: String): List<String> = withContext(Dispatchers.IO) { Api.habitMarks(base(), id) }

    suspend fun habitCounts(id: String): Map<String, Int> = withContext(Dispatchers.IO) { Api.habitCounts(base(), id) }

    suspend fun toggleHabitOn(id: String, day: String, count: Int? = null): String? {
        val previous = state
        dropInFlight()
        val today = Api.deviceToday()
        val habit = (state.rosterHabits + state.habits).find { it.id == id }
        val next = if (day == today) {
            if (habit == null) return null
            count ?: if (habit.checked) 0 else (habit.progressCount + 1).coerceAtMost(habit.dailyTarget)
        } else count
        if (habit != null && next != null) {
            val changed = if (day == today) habit.withCount(next) else habit
            // Group history needs the other members’ check-ins from the server.
            val personal = habit.partners.isEmpty() || habit.doneWhen == "each"
            val history = habit.calendarCounts
            if (history != null && personal) {
                upsertHabit(changed.copy(calendarCounts = if (next == 0) history - day else history + (day to next)))
            } else if (day == today) upsertHabit(changed)
        }
        return try {
            if (next == null) withContext(Dispatchers.IO) { Api.toggleHabit(base(), id, day, null) }
            else syncable { Api.toggleHabit(base(), id, day, count = next) }
            refresh()
            null
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            if (offline(error) && next != null) {
                LocalStore.enqueue(getApplication(), "toggleHabit", JSONObject().put("id", id).put("day", day).put("count", next))
                keepOffline()
            } else {
                state = previous
                syncReminders()
                error.message ?: "Can't reach Tasko."
            }
        }
    }

    suspend fun shareProject(id: String, username: String): String? = mutate { Api.shareProject(base(), id, username); Unit }

    suspend fun unshareProject(id: String, userId: String): String? = mutate { Api.unshareProject(base(), id, userId) }

    suspend fun shareHabit(id: String, username: String): String? = mutate { Api.shareHabit(base(), id, username); Unit }

    suspend fun unshareHabit(id: String, userId: String): String? = mutate { Api.unshareHabit(base(), id, userId) }

    suspend fun deleteProject(id: String) = mutate { Api.deleteProject(base(), id) }

    suspend fun deleteGroup(id: String, drop: String): String? {
        return try {
            withContext(Dispatchers.IO) {
                val base = base()
                if (drop == "tasks") Api.tasks(base, id, null, "open", "any").forEach { Api.deleteTask(base, it.id) }
                if (drop == "habits") {
                    Api.habits(base, id, null, "open").forEach { Api.deleteHabit(base, it.id) }
                    Api.habits(base, id, null, "done").forEach { Api.deleteHabit(base, it.id) }
                }
                Api.deleteProject(base, id)
            }
            dropInFlight()
            val clearing = state.projectId == id
            state = when (drop) {
                "tasks" -> state.copy(
                    projectId = if (clearing) "all" else state.projectId,
                    projects = state.projects.filter { it.id != id },
                    tasks = state.tasks.filter { it.project?.id != id },
                    rosterOpen = state.rosterOpen.filter { it.project?.id != id },
                    rosterDoneToday = state.rosterDoneToday.filter { it.project?.id != id },
                    rosterDone = state.rosterDone.filter { it.project?.id != id },
                )
                "habits" -> state.copy(
                    projectId = if (clearing) "all" else state.projectId,
                    projects = state.projects.filter { it.id != id },
                    habits = state.habits.filter { it.project?.id != id },
                    rosterHabits = state.rosterHabits.filter { it.project?.id != id },
                    rosterArchived = state.rosterArchived.filter { it.project?.id != id },
                )
                else -> state.copy(
                    projectId = if (clearing) "all" else state.projectId,
                    projects = state.projects.filter { it.id != id },
                    tasks = state.tasks.map { if (it.project?.id == id) it.copy(project = null) else it },
                    habits = state.habits.map { if (it.project?.id == id) it.copy(project = null) else it },
                    rosterOpen = state.rosterOpen.map { if (it.project?.id == id) it.copy(project = null) else it },
                    rosterDoneToday = state.rosterDoneToday.map { if (it.project?.id == id) it.copy(project = null) else it },
                    rosterDone = state.rosterDone.map { if (it.project?.id == id) it.copy(project = null) else it },
                    rosterHabits = state.rosterHabits.map { if (it.project?.id == id) it.copy(project = null) else it },
                    rosterArchived = state.rosterArchived.map { if (it.project?.id == id) it.copy(project = null) else it },
                )
            }
            syncReminders()
            refresh()
            null
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            error.message ?: "Can't reach Tasko."
        }
    }

    suspend fun deleteCategory(id: String) = mutate { Api.deleteCategory(base(), id) }

    suspend fun addMilestone(projectId: String, name: String, dueOn: String?): String? {
        return try {
            val created = withContext(Dispatchers.IO) { Api.createMilestone(base(), projectId, name, dueOn) }
            dropInFlight()
            state = state.copy(milestones = state.milestones.filter { it.id != created.id } + created)
            refresh()
            null
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            if (!offline(error)) return error.message ?: "Can't reach Tasko."
            val created = Milestone(UUID.randomUUID().toString(), name.trim(), dueOn, (state.milestones.filter { it.projectId == projectId }.maxOfOrNull { it.position } ?: -1) + 1, projectId)
            state = state.copy(milestones = state.milestones + created)
            LocalStore.enqueue(getApplication(), "createMilestone", JSONObject().put("projectId", projectId).put("name", name.trim()).put("dueOn", dueOn ?: JSONObject.NULL))
            remember()
            keepOffline()
        }
    }

    suspend fun updateMilestone(id: String, name: String, dueOn: String?): String? {
        val previous = state
        val next = state.milestones.map { if (it.id == id) it.copy(name = name.trim(), dueOn = dueOn) else it }
        state = state.copy(milestones = next)
        return try {
            withContext(Dispatchers.IO) { Api.updateMilestone(base(), id, name.trim(), dueOn, true) }
            refresh()
            null
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            if (!offline(error)) {
                state = previous
                return error.message ?: "Can't reach Tasko."
            }
            LocalStore.enqueue(getApplication(), "updateMilestone", JSONObject().put("id", id).put("name", name.trim()).put("dueOn", dueOn ?: JSONObject.NULL))
            remember()
            keepOffline()
        }
    }

    suspend fun orderMilestones(projectId: String, ids: List<String>): String? {
        val previous = state
        val place = ids.withIndex().associate { it.value to it.index }
        state = state.copy(milestones = state.milestones.map { if (it.projectId == projectId && it.id in place) it.copy(position = place.getValue(it.id), current = false) else it })
        return try {
            withContext(Dispatchers.IO) { Api.orderMilestones(base(), projectId, ids) }
            refresh()
            null
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            if (!offline(error)) {
                state = previous
                return error.message ?: "Can't reach Tasko."
            }
            LocalStore.enqueue(getApplication(), "orderMilestones", JSONObject().put("projectId", projectId).put("ids", JSONArray(ids)))
            remember()
            keepOffline()
        }
    }

    suspend fun deleteMilestone(id: String): String? {
        val previous = state
        state = state.copy(
            milestones = state.milestones.filter { it.id != id },
            rosterOpen = state.rosterOpen.map { if (it.milestone?.id == id) it.copy(milestone = null) else it },
            rosterDone = state.rosterDone.map { if (it.milestone?.id == id) it.copy(milestone = null) else it },
            rosterDoneToday = state.rosterDoneToday.map { if (it.milestone?.id == id) it.copy(milestone = null) else it },
            rosterWontDo = state.rosterWontDo.map { if (it.milestone?.id == id) it.copy(milestone = null) else it },
            rosterDeferred = state.rosterDeferred.map { if (it.milestone?.id == id) it.copy(milestone = null) else it },
        )
        return try {
            withContext(Dispatchers.IO) { Api.deleteMilestone(base(), id) }
            refresh()
            null
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            if (!offline(error)) {
                state = previous
                return error.message ?: "Can't reach Tasko."
            }
            LocalStore.enqueue(getApplication(), "deleteMilestone", JSONObject().put("id", id))
            remember()
            keepOffline()
        }
    }

    suspend fun addProject(name: String, kind: String, color: String? = null, icon: String? = null): String? {
        return try {
            val created = withContext(Dispatchers.IO) { Api.createProject(base(), name, kind, color, icon) }
            dropInFlight()
            state = state.copy(projects = state.projects.filter { it.id != created.id } + created)
            refresh()
            null
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            error.message ?: "Can't reach Tasko."
        }
    }

    suspend fun renameProject(id: String, name: String): String? {
        val previous = state
        dropInFlight()
        editProjects { if (it.id == id) it.copy(name = name) else it }
        return try {
            withContext(Dispatchers.IO) { Api.updateProject(base(), id, name, null) }
            refresh()
            null
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            state = previous
            error.message ?: "Can't reach Tasko."
        }
    }

    suspend fun restyleProject(id: String, name: String, color: String, icon: String?): String? = mutate {
        Api.updateProject(base(), id, name, color, icon, updateIcon = true)
    }

    suspend fun recolorProject(id: String, color: String): String? {
        val previous = state
        dropInFlight()
        editProjects { if (it.id == id) it.copy(color = color) else it }
        return try {
            withContext(Dispatchers.IO) { Api.updateProject(base(), id, null, color) }
            refresh()
            null
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            state = previous
            error.message ?: "Can't reach Tasko."
        }
    }

    suspend fun orderProjects(kind: String, ids: List<String>): String? {
        val previous = state
        val place = ids.withIndex().associate { it.value to it.index }
        dropInFlight()
        editProjects { if (it.kind == kind && it.id in place) it.copy(position = place.getValue(it.id)) else it }
        return try {
            withContext(Dispatchers.IO) { Api.orderProjects(base(), kind, ids) }
            refresh()
            null
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            state = previous
            error.message ?: "Can't reach Tasko."
        }
    }

    fun reorderTasks(visibleIds: List<String>) {
        // The endpoint orders all unfinished top-level tasks, including tasks hidden from the board.
        // "Each of us" tasks remain unfinished on the server even after the current user checks them off.
        val hidden = (state.rosterDeferred + state.rosterWontDo + state.rosterDone)
            .filter { !it.done || it.doneWhen == "each" }
        val ordered = (state.rosterOpen + hidden).distinctBy { it.id }
            .sortedWith(compareBy<TaskItem> { it.position }.thenBy { it.title.lowercase() }.thenBy { it.id })
        val visible = visibleIds.toSet()
        if (visibleIds.size != visible.size || visibleIds.any { id -> state.rosterOpen.none { it.id == id } }) return
        val queue = ArrayDeque(visibleIds)
        val merged = ordered.map { task -> if (task.id in visible) queue.removeFirst() else task.id }
        val place = merged.withIndex().associate { it.value to it.index }
        fun List<TaskItem>.withOrder() = map { task ->
            place[task.id]?.let { task.copy(position = it) } ?: task
        }
        dropInFlight()
        state = state.copy(
            tasks = state.tasks.withOrder(),
            rosterOpen = state.rosterOpen.withOrder(),
            rosterDeferred = state.rosterDeferred.withOrder(),
            rosterWontDo = state.rosterWontDo.withOrder(),
            rosterDone = state.rosterDone.withOrder(),
            rosterDoneToday = state.rosterDoneToday.withOrder(),
        )
        val app = getApplication<Application>()
        val revision = ++taskOrderRevision
        LocalStore.saveTaskOrder(app, merged)
        remember()
        viewModelScope.launch {
            taskOrderMutex.withLock {
                if (revision != taskOrderRevision) return@withLock
                try {
                    syncable { Api.orderTasks(base(), merged) }
                    if (revision == taskOrderRevision) {
                        LocalStore.clearTaskOrder(app)
                        refresh()
                    }
                } catch (error: Exception) {
                    if (error is CancellationException) throw error
                    if (revision != taskOrderRevision) return@withLock
                    if (offline(error)) {
                        LocalStore.enqueue(app, "orderTasks", JSONObject().put("ids", JSONArray(merged)))
                        keepOffline()
                    } else if (error !is Api.ApiException || error.code != 404) {
                        LocalStore.clearTaskOrder(app)
                        refresh()
                    }
                }
            }
        }
    }

    fun reorderHabits(visibleIds: List<String>) {
        val active = state.rosterHabits
        val ordered = active.sortedWith(compareBy<HabitItem> { it.position }.thenBy { it.title.lowercase() }.thenBy { it.id })
        val visible = visibleIds.toSet()
        if (visibleIds.size != visible.size || visibleIds.any { id -> ordered.none { it.id == id } }) return
        val queue = ArrayDeque(visibleIds)
        val merged = ordered.map { habit -> if (habit.id in visible) queue.removeFirst() else habit.id }
        val place = merged.withIndex().associate { it.value to it.index }
        dropInFlight()
        state = state.copy(rosterHabits = active.map { it.copy(position = place[it.id] ?: it.position) })
        viewModelScope.launch {
            try {
                syncable { Api.orderHabits(base(), merged) }
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                if (offline(error)) {
                    LocalStore.enqueue(getApplication(), "orderHabits", JSONObject().put("ids", JSONArray(merged)))
                    keepOffline()
                } else loadInternal()
            }
        }
    }

    suspend fun addCategory(name: String, color: String): String? = mutate { Api.createCategory(base(), name, color) }

    suspend fun people(projectId: String): List<Partner> = withContext(Dispatchers.IO) {
        try {
            Api.people(base(), projectId)
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun debounceEditorChanges(commit: () -> Unit) {
        editorSaveJob?.cancel()
        pendingEditorSave = commit
        editorSaveJob = viewModelScope.launch {
            delay(500)
            flushEditorChanges()
        }
    }

    fun flushEditorChanges() {
        editorSaveJob?.cancel()
        editorSaveJob = null
        val commit = pendingEditorSave
        pendingEditorSave = null
        commit?.invoke()
    }

    internal fun patchEditorFields(id: String, habit: Boolean, fields: Map<String, Any?>) {
        if (fields.isEmpty()) return
        val patch = JSONObject()
        fields.forEach { (name, value) ->
            val wire = when (value) {
                is Project -> value.id
                is Milestone -> value.id
                is Partner -> value.id
                else -> value
            }
            patch.put(name, wire ?: JSONObject.NULL)
        }
        val body = JSONObject().put("id", id).put("fields", patch)
        if (habit) {
            val current = (state.rosterHabits + state.rosterArchived + state.habits).find { it.id == id } ?: return
            dropInFlight()
            LocalStore.enqueue(getApplication(), "patchHabitFields", body)
            upsertHabit(current.copy(
                project = fields.getOrDefault("projectId", current.project) as Project?,
                priority = fields.getOrDefault("priority", current.priority) as Int,
                notes = fields.getOrDefault("notes", current.notes) as String?,
                repeat = fields.getOrDefault("repeat", current.repeat) as String?,
                remindAt = fields.getOrDefault("remindAt", current.remindAt) as String?,
                remindEarly = fields.getOrDefault("remindEarly", current.remindEarly) as Int?,
                doneWhen = fields.getOrDefault("doneWhen", current.doneWhen) as String,
                icon = fields.getOrDefault("icon", current.icon) as String?,
            ))
            remember()
            refresh()
        } else queueTaskEdit(id, "patchTaskFields", body) { current ->
            current.copy(
                project = fields.getOrDefault("projectId", current.project) as Project?,
                milestone = if ("milestoneId" in fields) (fields["milestoneId"] as Milestone?)?.ref() else current.milestone,
                priority = fields.getOrDefault("priority", current.priority) as Int,
                notes = fields.getOrDefault("notes", current.notes) as String?,
                repeat = fields.getOrDefault("repeat", current.repeat) as String?,
                remindAt = fields.getOrDefault("remindAt", current.remindAt) as String?,
                remindEarly = fields.getOrDefault("remindEarly", current.remindEarly) as Int?,
                doneWhen = fields.getOrDefault("doneWhen", current.doneWhen) as String,
                startOn = fields.getOrDefault("startOn", current.startOn) as String?,
                dueOn = fields.getOrDefault("dueOn", current.dueOn) as String?,
                assignee = fields.getOrDefault("assigneeId", current.assignee) as Partner?,
            )
        }
    }

    fun addSubtask(parentId: String, id: String, title: String): Boolean {
        val parent = taskForEdit(parentId) ?: return false
        val position = (parent.subtasks.maxOfOrNull { it.position } ?: -1) + 1
        val child = TaskItem(id = id, title = title, dueOn = parent.dueOn, done = false, project = parent.project, category = null, position = position)
        val body = taskOp(id, title, parent.project?.id, null, child.dueOn, 0, null, null, null, null, null, parentId, false)
        queueTaskEdit(parentId, "createTask", body) { it.copy(subtasks = it.subtasks + child) }
        return true
    }

    fun renameSubtask(parentId: String, id: String, title: String) {
        queueTaskEdit(parentId, "renameSubtask", JSONObject().put("id", id).put("title", title)) { parent ->
            parent.copy(subtasks = parent.subtasks.map { if (it.id == id) it.copy(title = title) else it })
        }
    }

    fun removeSubtask(parentId: String, id: String) {
        queueTaskEdit(parentId, "deleteTask", JSONObject().put("id", id)) { parent ->
            parent.copy(subtasks = parent.subtasks.filterNot { it.id == id })
        }
    }

    fun reorderSubtasks(parentId: String, ids: List<String>) {
        val parent = taskForEdit(parentId) ?: return
        val moved = ids.toSet()
        val current = parent.subtasks.filter { it.id in moved }
        if (ids.size != moved.size || ids.size != current.size || ids == current.map { it.id }) return
        val byId = current.associateBy { it.id }
        val order = ids.iterator()
        val children = parent.subtasks.mapIndexed { index, child ->
            val next = if (child.id in moved) byId.getValue(order.next()) else child
            next.copy(position = index)
        }
        queueTaskEdit(parentId, "orderSubtasks", JSONObject().put("id", parentId).put("ids", JSONArray(ids))) {
            it.copy(subtasks = children)
        }
    }

    private fun taskForEdit(id: String): TaskItem? =
        (state.rosterOpen + state.rosterDone + state.rosterWontDo + state.rosterDeferred + state.tasks).find { it.id == id }

    private fun queueTaskEdit(id: String, kind: String, body: JSONObject, update: (TaskItem) -> TaskItem) {
        fun List<TaskItem>.updateParent() = map { if (it.id == id) update(it) else it }
        dropInFlight()
        LocalStore.enqueue(getApplication(), kind, body)
        state = state.copy(
            tasks = state.tasks.updateParent(),
            rosterOpen = state.rosterOpen.updateParent(),
            rosterDone = state.rosterDone.updateParent(),
            rosterDoneToday = state.rosterDoneToday.updateParent(),
            rosterWontDo = state.rosterWontDo.updateParent(),
            rosterDeferred = state.rosterDeferred.updateParent(),
        )
        remember()
        refresh()
    }

    suspend fun saveTask(title: String, projectId: String?, newProject: String?, categoryId: String?, newCategory: String?, color: String, dueOn: String?, priority: Int = 0, notes: String? = null, repeat: String? = null, remindAt: String? = null, remindEarly: Int? = null, assignee: Partner? = null, steps: List<Pair<String?, String>> = emptyList(), removed: List<String> = emptyList(), startOn: String? = null, doneWhen: String = "anyone", milestoneId: String? = null): String? {
        val editing = state.editingTaskId
        val freshId = editing ?: UUID.randomUUID().toString()
        val stepIds = steps.map { (id, _) -> id ?: UUID.randomUUID().toString() }
        return try {
            val needsServerUpdate = syncable {
                val base = base()
                val project = if (!newProject.isNullOrBlank()) Api.createProject(base, newProject, "task").id else projectId
                val category = when {
                    !newCategory.isNullOrBlank() -> Api.createCategory(base, newCategory, color).id
                    else -> categoryId
                }
                val saved = if (editing == null) {
                    Api.createTask(base, title, project, category, dueOn, priority, notes, repeat, remindAt, remindEarly, id = freshId, assigneeId = assignee?.id, startOn = startOn, doneWhen = doneWhen, milestoneId = milestoneId)
                } else {
                    Api.updateTask(base, editing, title, project, category, dueOn, priority, notes, repeat, remindAt, remindEarly, assigneeId = assignee?.id, setAssignee = true, startOn = startOn, doneWhen = doneWhen, milestoneId = milestoneId, setMilestone = true)
                }
                if ((editing == null && saved.id != freshId) || (assignee != null && saved.assignee?.id != assignee.id)) return@syncable true
                removed.forEach { Api.deleteTask(base, it) }
                val known = (saved.subtasks + (state.rosterOpen + state.rosterDone).flatMap { it.subtasks }).associateBy { it.id }
                for ((index, step) in steps.withIndex()) {
                    val (stepId, stepTitle) = step
                    if (stepId == null) {
                        val childId = stepIds[index]
                        val child = Api.createTask(base, stepTitle, saved.project?.id ?: project, null, saved.dueOn ?: dueOn, 0, null, null, null, null, id = childId, parentId = saved.id)
                        if (child.id != childId) {
                            Api.deleteTask(base, child.id)
                            return@syncable true
                        }
                    } else if (known[stepId]?.title != stepTitle) {
                        val current = known[stepId] ?: continue
                        Api.updateTask(base, stepId, stepTitle, current.project?.id, current.category?.id, current.dueOn, current.priority, current.notes, current.repeat, current.remindAt, current.remindEarly, startOn = current.startOn)
                    }
                }
                val keptIds = stepIds.toSet()
                val appended = saved.subtasks.map { it.id }.filter { it in keptIds } +
                    steps.indices.filter { steps[it].first == null }.map { stepIds[it] }
                if (stepIds.size > 1 && appended != stepIds) Api.orderSubtasks(base, saved.id, stepIds)
                false
            }
            dropInFlight()
            closeSheet()
            refresh()
            if (needsServerUpdate) "Update the server before assign and subtasks are kept." else null
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            if (!offline(error) || !newProject.isNullOrBlank() || !newCategory.isNullOrBlank()) return error.message ?: "Can't reach Tasko."
            val existing = editing?.let(::taskForEdit)
            val project = state.projects.find { it.id == projectId }
            val category = state.categories.find { it.id == categoryId }
            val kids = if (editing != null && steps.isEmpty() && removed.isEmpty()) existing?.subtasks.orEmpty() else steps.mapIndexed { index, (stepId, stepTitle) ->
                val current = existing?.subtasks?.find { it.id == stepId }
                current?.copy(title = stepTitle, position = index) ?: TaskItem(
                    id = stepIds[index],
                    title = stepTitle,
                    dueOn = dueOn,
                    done = false,
                    project = project,
                    category = null,
                    position = index,
                )
            }
            val item = TaskItem(
                id = freshId,
                title = title,
                dueOn = dueOn,
                startOn = startOn,
                done = existing?.done ?: false,
                wontDo = existing?.wontDo ?: false,
                doneWhen = doneWhen,
                project = project,
                milestone = state.milestones.find { it.id == milestoneId }?.ref(),
                category = category,
                priority = priority,
                notes = notes,
                repeat = repeat,
                remindAt = remindAt,
                remindEarly = remindEarly,
                assignee = assignee,
                dayTimes = existing?.dayTimes.orEmpty(),
                partners = existing?.partners ?: emptyList(),
                checkedByMe = existing?.checkedByMe,
                subtasks = kids,
                position = existing?.position ?: ((state.rosterOpen.maxOfOrNull { it.position } ?: -1) + 1),
            )
            if (editing == null) {
                val saved = LocalStore.taskOrder(getApplication())
                if (saved.isNotEmpty() && freshId !in saved) LocalStore.saveTaskOrder(getApplication(), saved + freshId)
            }
            val op = taskOp(freshId, title, projectId, categoryId, dueOn, priority, notes, repeat, remindAt, remindEarly, assignee?.id, null, editing != null, startOn, doneWhen, milestoneId)
            LocalStore.enqueue(getApplication(), if (editing == null) "createTask" else "updateTask", op)
            removed.forEach { LocalStore.enqueue(getApplication(), "deleteTask", JSONObject().put("id", it)) }
            kids.filter { step -> existing?.subtasks?.none { it.id == step.id } != false }.forEach { step ->
                LocalStore.enqueue(getApplication(), "createTask", taskOp(step.id, step.title, projectId, null, step.dueOn, 0, null, null, null, null, null, freshId, false))
            }
            kids.filter { step -> existing?.subtasks?.find { it.id == step.id }?.title?.let { it != step.title } == true }.forEach { step ->
                LocalStore.enqueue(getApplication(), "updateTask", taskOp(step.id, step.title, projectId, null, step.dueOn, 0, null, null, null, null, null, null, false))
            }
            val keptIds = stepIds.toSet()
            val appended = existing?.subtasks.orEmpty().map { it.id }.filter { it in keptIds } +
                steps.indices.filter { steps[it].first == null }.map { stepIds[it] }
            if (stepIds.size > 1 && appended != stepIds) {
                LocalStore.enqueue(getApplication(), "orderSubtasks", JSONObject().put("id", freshId).put("ids", JSONArray(stepIds)))
            }
            dropInFlight()
            upsertTask(item)
            closeSheet()
            keepOffline()
        }
    }

    suspend fun saveHabit(title: String, projectId: String?, newProject: String?, categoryId: String?, newCategory: String?, color: String, priority: Int = 0, notes: String? = null, repeat: String? = null, remindAt: String? = null, remindEarly: Int? = null, doneWhen: String = "anyone", icon: String? = null, setIcon: Boolean = false): String? {
        val editing = state.editingHabitId
        val habitId = editing ?: UUID.randomUUID().toString()
        return try {
            val saved = syncable {
                val base = base()
                val project = when {
                    !newProject.isNullOrBlank() -> Api.createProject(base, newProject, "habit").id
                    else -> projectId
                }
                val category = when {
                    !newCategory.isNullOrBlank() -> Api.createCategory(base, newCategory, color).id
                    else -> categoryId
                }
                if (editing == null) Api.createHabit(base, title, project, category, priority, notes, repeat, remindAt, remindEarly, id = habitId, doneWhen = doneWhen, icon = icon)
                else Api.updateHabit(base, editing, title, project, category, priority, notes, repeat, remindAt, remindEarly, doneWhen = doneWhen, icon = icon, setIcon = setIcon)
            }
            dropInFlight()
            upsertHabit(saved)
            closeSheet()
            refresh()
            null
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            if (!offline(error) || !newProject.isNullOrBlank() || !newCategory.isNullOrBlank()) return error.message ?: "Can't reach Tasko."
            val existing = (state.rosterHabits + state.rosterArchived + state.habits).find { it.id == editing }
            val item = HabitItem(
                id = habitId,
                title = title,
                doneToday = existing?.doneToday ?: false,
                countToday = existing?.countToday ?: 0,
                calendarCounts = existing?.calendarCounts,
                createdAt = existing?.createdAt ?: System.currentTimeMillis(),
                doneWhen = doneWhen,
                project = state.projects.find { it.id == projectId },
                category = state.categories.find { it.id == categoryId },
                streak = existing?.streak ?: 0,
                total = existing?.total ?: 0,
                best = existing?.best ?: 0,
                archived = existing?.archived ?: false,
                priority = priority,
                notes = notes,
                repeat = repeat ?: "daily",
                remindAt = remindAt,
                remindEarly = remindEarly,
                position = existing?.position ?: state.rosterHabits.size,
                mine = existing?.mine ?: true,
                dayTimes = existing?.dayTimes.orEmpty(),
                partners = existing?.partners ?: emptyList(),
                checkedByMe = existing?.checkedByMe,
                icon = if (setIcon) icon else existing?.icon,
            )
            val op = habitOp(habitId, title, projectId, categoryId, priority, notes, repeat, remindAt, remindEarly, doneWhen)
            if (setIcon) op.put("icon", icon ?: JSONObject.NULL)
            LocalStore.enqueue(getApplication(), if (editing == null) "createHabit" else "updateHabit", op)
            dropInFlight()
            upsertHabit(item)
            closeSheet()
            keepOffline()
        }
    }

    private suspend fun mutate(block: () -> Unit): String? {
        return try {
            withContext(Dispatchers.IO) { block() }
            dropInFlight()
            refresh()
            null
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            error.message ?: "Can't reach Tasko."
        }
    }

    private fun upsertTask(item: TaskItem) {
        val today = Api.deviceToday()
        fun List<TaskItem>.without() = filter { it.id != item.id }
        state = state.copy(
            tasks = listOf(item) + state.tasks.without(),
            rosterOpen = if (item.done || item.wontDo) state.rosterOpen.without() else listOf(item) + state.rosterOpen.without(),
            rosterDone = if (item.done) listOf(item) + state.rosterDone.without() else state.rosterDone.without(),
            rosterWontDo = if (item.wontDo) listOf(item) + state.rosterWontDo.without() else state.rosterWontDo.without(),
            rosterDoneToday = if (item.done && item.dueOn == today) listOf(item) + state.rosterDoneToday.without() else state.rosterDoneToday.without(),
        )
        syncReminders()
    }

    private fun dropTask(id: String) {
        fun List<TaskItem>.without() = filter { it.id != id }.map { it.copy(subtasks = it.subtasks.filter { sub -> sub.id != id }) }
        state = state.copy(
            tasks = state.tasks.without(),
            rosterOpen = state.rosterOpen.without(),
            rosterDone = state.rosterDone.without(),
            rosterWontDo = state.rosterWontDo.filter { it.id != id },
            rosterDoneToday = state.rosterDoneToday.without(),
        )
        syncReminders()
    }

    private fun flipTask(id: String, checked: Boolean) {
        val current = (state.rosterOpen + state.rosterDone + state.tasks).find { it.id == id }
        if (current != null) {
            upsertTask(current.withCheck(checked))
            return
        }
        fun List<TaskItem>.flipKids() = map { task ->
            task.copy(subtasks = task.subtasks.map { if (it.id == id) it.withCheck(checked) else it })
        }
        state = state.copy(
            tasks = state.tasks.flipKids(),
            rosterOpen = state.rosterOpen.flipKids(),
            rosterDone = state.rosterDone.flipKids(),
            rosterDoneToday = state.rosterDoneToday.flipKids(),
        )
    }

    private fun upsertHabit(item: HabitItem) {
        fun List<HabitItem>.without() = filter { it.id != item.id }
        state = if (item.archived) {
            state.copy(
                habits = state.habits.without(),
                rosterHabits = state.rosterHabits.without(),
                rosterArchived = listOf(item) + state.rosterArchived.without(),
            )
        } else {
            state.copy(
                habits = listOf(item) + state.habits.without(),
                rosterArchived = state.rosterArchived.without(),
                rosterHabits = listOf(item) + state.rosterHabits.without(),
            )
        }
        syncReminders()
    }

    private fun dropHabit(id: String) {
        fun List<HabitItem>.without() = filter { it.id != id }
        state = state.copy(
            habits = state.habits.without(),
            rosterHabits = state.rosterHabits.without(),
            rosterArchived = state.rosterArchived.without(),
        )
        syncReminders()
    }

    private fun editProjects(transform: (Project) -> Project) {
        fun TaskItem.touch() = copy(project = project?.let(transform))
        fun HabitItem.touch() = copy(project = project?.let(transform))
        state = state.copy(
            projects = state.projects.map(transform),
            tasks = state.tasks.map { it.touch() },
            habits = state.habits.map { it.touch() },
            rosterOpen = state.rosterOpen.map { it.touch() },
            rosterDoneToday = state.rosterDoneToday.map { it.touch() },
            rosterDone = state.rosterDone.map { it.touch() },
            rosterWontDo = state.rosterWontDo.map { it.touch() },
            rosterDeferred = state.rosterDeferred.map { it.touch() },
            rosterHabits = state.rosterHabits.map { it.touch() },
            rosterArchived = state.rosterArchived.map { it.touch() },
        )
    }

    private suspend fun loadLegacyBoard(base: String): Api.BoardRoster = coroutineScope {
        fun optionalTasks(status: String): List<TaskItem> = try {
            Api.tasks(base, null, null, status, "any")
        } catch (error: Api.ApiException) {
            if (error.code != 400 && error.code != 404) throw error
            emptyList()
        }
        val open = async { Api.tasks(base, null, null, "open", "any") }
        val done = async { Api.tasks(base, null, null, "done", "any") }
        val wont = async { optionalTasks("wontdo") }
        val deferred = async { optionalTasks("deferred") }
        val habitOpen = async { Api.habits(base, null, null, "open") }
        val habitDone = async { Api.habits(base, null, null, "done") }
        val archived = async { Api.archivedHabits(base) }
        Api.BoardRoster(
            open.await(), done.await(), wont.await(), deferred.await(),
            habitOpen.await() + habitDone.await(), archived.await(),
        )
    }

    private suspend fun loadInternal() {
        val token = ++loadToken
        Api.attach(getApplication())
        val base = Prefs.baseUrl(getApplication())
        if (base.isBlank()) {
            if (token == loadToken) state = state.copy(needsServer = true, loading = false, error = null)
            return
        }
        if (!hasBoard) {
            LocalStore.load(getApplication())?.let { cached ->
                hasBoard = true
                if (token == loadToken) state = state.copy(
                    loading = false,
                    error = null,
                    needsServer = false,
                    offline = true,
                    projects = cached.projects,
                    categories = cached.categories,
                    tasks = cached.tasks,
                    habits = cached.habits,
                    rosterOpen = orderedOpen(cached.rosterOpen),
                    rosterDoneToday = cached.rosterDoneToday,
                    rosterDone = cached.rosterDone,
                    rosterWontDo = cached.rosterWontDo,
                    rosterDeferred = cached.rosterDeferred,
                    rosterHabits = cached.rosterHabits,
                    rosterArchived = cached.rosterArchived,
                    milestones = cached.milestones,
                )
            }
        }
        if (token == loadToken) state = state.copy(loading = !hasBoard, needsServer = false)
        try {
            val snapshot = state
            val loaded = withContext(Dispatchers.IO) {
                if (!LocalStore.flush(getApplication(), base)) throw IOException("Changes are waiting to sync.")
                val today = Api.deviceToday()
                val projects = async { Api.projects(base) }
                val categories = async { Api.categories(base) }
                val boardRequest = async { Api.board(base, today) ?: loadLegacyBoard(base) }
                val showAllOpen = snapshot.projectId == null && snapshot.categoryId == null && snapshot.status == "open"
                val tasks = async {
                    if (showAllOpen && snapshot.whenFilter == "any") boardRequest.await().open
                    else Api.tasks(base, snapshot.projectId, snapshot.categoryId, snapshot.status, snapshot.whenFilter)
                }
                val habits = async {
                    if (showAllOpen) boardRequest.await().habits.filterNot { it.doneToday }
                    else Api.habits(base, snapshot.projectId, snapshot.categoryId, snapshot.status)
                }
                val board = boardRequest.await()
                Loaded(
                    projects.await(), categories.await(), tasks.await(), habits.await(),
                    board.open, board.done.filter { it.dueOn == today }, board.done, board.wont, board.deferred,
                    board.habits, board.archived, board.milestones,
                )
            }
            if (token != loadToken) return
            if (LocalStore.hasPendingChanges(getApplication())) {
                state = state.copy(loading = false, offline = true)
                return
            }
            state = state.copy(
                loading = false,
                error = null,
                needsServer = false,
                projects = loaded.projects,
                categories = loaded.categories,
                tasks = loaded.tasks,
                habits = loaded.habits,
                rosterOpen = orderedOpen(loaded.rosterOpen),
                rosterDoneToday = loaded.rosterDoneToday,
                rosterDone = loaded.rosterDone,
                rosterWontDo = loaded.rosterWontDo,
                rosterDeferred = loaded.rosterDeferred,
                rosterHabits = loaded.rosterHabits,
                rosterArchived = loaded.rosterArchived,
                milestones = loaded.milestones,
                offline = false,
            )
            remember()
            refreshWidget()
            syncReminders()
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            if (token != loadToken) return
            state = state.copy(loading = false, error = if (hasBoard) null else "Can't reach Tasko.", offline = true)
        }
    }

    private fun orderedOpen(tasks: List<TaskItem>): List<TaskItem> {
        val saved = LocalStore.taskOrder(getApplication())
        if (saved.isEmpty() || tasks.any { it.position != 0 }) return tasks
        val index = saved.withIndex().associate { it.value to it.index }
        val extra = tasks.filter { it.id !in index }.sortedWith(compareBy({ it.title.lowercase() }, { it.id }))
        val extraIndex = extra.withIndex().associate { it.value.id to saved.size + it.index }
        return tasks.map { task -> task.copy(position = index[task.id] ?: extraIndex[task.id] ?: task.position) }
    }

    private fun offline(error: Exception) = Api.isUnavailable(error)

    private suspend fun <T> syncable(block: () -> T): T {
        if (state.offline) throw IOException("Can't reach Tasko.")
        return withContext(Dispatchers.IO) {
            LocalStore.requireSynced(getApplication())
            block()
        }
    }

    private fun keepOffline(): String? {
        dropInFlight()
        remember()
        state = state.copy(offline = true, error = null, loading = false)
        refreshWidget()
        return null
    }

    private fun remember() {
        LocalStore.save(
            getApplication(),
            LocalStore.Board(
                state.projects,
                state.categories,
                state.tasks,
                state.habits,
                state.rosterOpen,
                state.rosterDoneToday,
                state.rosterDone,
                state.rosterWontDo,
                state.rosterDeferred,
                state.rosterHabits,
                state.rosterArchived,
                milestones = state.milestones,
            ),
        )
        hasBoard = true
    }

    private fun taskOp(id: String, title: String, projectId: String?, categoryId: String?, dueOn: String?, priority: Int, notes: String?, repeat: String?, remindAt: String?, remindEarly: Int?, assigneeId: String?, parentId: String?, setAssignee: Boolean, startOn: String? = null, doneWhen: String? = null, milestoneId: String? = null) =
        JSONObject()
            .put("id", id)
            .put("title", title)
            .put("projectId", projectId ?: JSONObject.NULL)
            .put("milestoneId", milestoneId ?: JSONObject.NULL)
            .put("categoryId", categoryId ?: JSONObject.NULL)
            .put("dueOn", dueOn ?: JSONObject.NULL)
            .put("startOn", startOn ?: JSONObject.NULL)
            .put("priority", priority)
            .put("notes", notes ?: JSONObject.NULL)
            .put("repeat", repeat ?: JSONObject.NULL)
            .put("remindAt", remindAt ?: JSONObject.NULL)
            .put("remindEarly", remindEarly ?: JSONObject.NULL)
            .put("assigneeId", assigneeId ?: JSONObject.NULL)
            .put("parentId", parentId ?: JSONObject.NULL)
            .put("setAssignee", setAssignee)
            .also { if (doneWhen != null) it.put("doneWhen", doneWhen) }

    private fun habitOp(id: String, title: String, projectId: String?, categoryId: String?, priority: Int, notes: String?, repeat: String?, remindAt: String?, remindEarly: Int?, doneWhen: String? = null) =
        JSONObject()
            .put("id", id)
            .put("title", title)
            .put("projectId", projectId ?: JSONObject.NULL)
            .put("categoryId", categoryId ?: JSONObject.NULL)
            .put("priority", priority)
            .put("notes", notes ?: JSONObject.NULL)
            .put("repeat", repeat ?: "daily")
            .put("remindAt", remindAt ?: JSONObject.NULL)
            .put("remindEarly", remindEarly ?: JSONObject.NULL)
            .also { if (doneWhen != null) it.put("doneWhen", doneWhen) }

    private fun base(): String {
        Api.attach(getApplication())
        return Prefs.baseUrl(getApplication())
    }

    private fun refreshWidget() {
        TaskoWidgetProvider.refresh(getApplication())
    }

    private fun syncReminders() {
        try {
            ReminderScheduler.publishFromUi(getApplication(), state.rosterOpen + state.rosterDeferred.filter { it.dayTimes.isNotEmpty() }, state.rosterHabits)
        } catch (_: Exception) {
        }
    }

    private data class Loaded(
        val projects: List<Project>,
        val categories: List<Category>,
        val tasks: List<TaskItem>,
        val habits: List<HabitItem>,
        val rosterOpen: List<TaskItem>,
        val rosterDoneToday: List<TaskItem>,
        val rosterDone: List<TaskItem>,
        val rosterWontDo: List<TaskItem>,
        val rosterDeferred: List<TaskItem>,
        val rosterHabits: List<HabitItem>,
        val rosterArchived: List<HabitItem>,
        val milestones: List<Milestone> = emptyList(),
    )
}
