package app.tasko.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.tasko.data.Api
import app.tasko.data.Category
import app.tasko.data.HabitItem
import app.tasko.data.Prefs
import app.tasko.data.Project
import app.tasko.data.TaskItem
import app.tasko.remind.ReminderScheduler
import app.tasko.widget.TaskoWidgetProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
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
    val rosterHabits: List<HabitItem> = emptyList(),
    val rosterArchived: List<HabitItem> = emptyList(),
)

class TaskoModel(app: Application) : AndroidViewModel(app) {
    var state by mutableStateOf(UiState())
        private set

    private var loadJob: Job? = null
    private var loadToken = 0

    fun load() = refresh()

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

    fun openNew() {
        state = state.copy(sheet = "compose", editingTaskId = null, editingHabitId = null, menu = null)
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
        state = state.copy(screen = screen, tab = if (screen == "habits") "habits" else "tasks", menu = null)
    }

    fun openAccount() {
        state = state.copy(sheet = "account", menu = null)
    }

    suspend fun ensureSpaces(names: List<String>): String? {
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
        state = state.copy(sheet = null, editingTaskId = null, editingHabitId = null)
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
        dropInFlight()
        flipTask(id)
        return try {
            withContext(Dispatchers.IO) { Api.toggleTask(base(), id) }
            refresh()
            null
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            state = previous
            syncReminders()
            error.message ?: "Can't reach Tasko."
        }
    }

    suspend fun toggleHabit(id: String) = toggleHabitOn(id, Api.deviceToday())

    suspend fun deleteTask(id: String): String? {
        return try {
            withContext(Dispatchers.IO) { Api.deleteTask(base(), id) }
            dropInFlight()
            dropTask(id)
            refresh()
            null
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            error.message ?: "Can't reach Tasko."
        }
    }

    suspend fun deleteHabit(id: String): String? {
        return try {
            withContext(Dispatchers.IO) { Api.deleteHabit(base(), id) }
            dropInFlight()
            dropHabit(id)
            refresh()
            null
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            error.message ?: "Can't reach Tasko."
        }
    }

    suspend fun archiveHabit(id: String, archived: Boolean): String? {
        return try {
            val saved = withContext(Dispatchers.IO) { Api.archiveHabit(base(), id, archived) }
            dropInFlight()
            upsertHabit(saved)
            refresh()
            null
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            error.message ?: "Can't reach Tasko."
        }
    }

    suspend fun habitMarks(id: String): List<String> = withContext(Dispatchers.IO) { Api.habitMarks(base(), id) }

    suspend fun toggleHabitOn(id: String, day: String): String? {
        val previous = state
        dropInFlight()
        if (day == Api.deviceToday()) flipHabit(id)
        return try {
            withContext(Dispatchers.IO) { Api.toggleHabit(base(), id, day) }
            refresh()
            null
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            state = previous
            syncReminders()
            error.message ?: "Can't reach Tasko."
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

    suspend fun addProject(name: String, kind: String): String? {
        return try {
            val created = withContext(Dispatchers.IO) { Api.createProject(base(), name, kind) }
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
                withContext(Dispatchers.IO) { Api.orderHabits(base(), merged) }
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                loadInternal()
            }
        }
    }

    suspend fun addCategory(name: String, color: String): String? = mutate { Api.createCategory(base(), name, color) }

    suspend fun saveTask(title: String, projectId: String?, newProject: String?, categoryId: String?, newCategory: String?, color: String, dueOn: String?, priority: Int = 0, notes: String? = null, repeat: String? = null, remindAt: String? = null, remindEarly: Int? = null): String? {
        val editing = state.editingTaskId
        return try {
            val saved = withContext(Dispatchers.IO) {
                val base = base()
                val project = if (!newProject.isNullOrBlank()) Api.createProject(base, newProject, "task").id else projectId
                val category = when {
                    !newCategory.isNullOrBlank() -> Api.createCategory(base, newCategory, color).id
                    else -> categoryId
                }
                if (editing == null) Api.createTask(base, title, project, category, dueOn, priority, notes, repeat, remindAt, remindEarly)
                else Api.updateTask(base, editing, title, project, category, dueOn, priority, notes, repeat, remindAt, remindEarly)
            }
            dropInFlight()
            upsertTask(saved)
            closeSheet()
            refresh()
            null
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            error.message ?: "Can't reach Tasko."
        }
    }

    suspend fun saveHabit(title: String, projectId: String?, newProject: String?, categoryId: String?, newCategory: String?, color: String, priority: Int = 0, notes: String? = null, repeat: String? = null, remindAt: String? = null, remindEarly: Int? = null): String? {
        val editing = state.editingHabitId
        return try {
            val saved = withContext(Dispatchers.IO) {
                val base = base()
                val project = when {
                    !newProject.isNullOrBlank() -> Api.createProject(base, newProject, "habit").id
                    else -> projectId
                }
                val category = when {
                    !newCategory.isNullOrBlank() -> Api.createCategory(base, newCategory, color).id
                    else -> categoryId
                }
                if (editing == null) Api.createHabit(base, title, project, category, priority, notes, repeat, remindAt, remindEarly)
                else Api.updateHabit(base, editing, title, project, category, priority, notes, repeat, remindAt, remindEarly)
            }
            dropInFlight()
            upsertHabit(saved)
            closeSheet()
            refresh()
            null
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            error.message ?: "Can't reach Tasko."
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
            rosterOpen = if (item.done) state.rosterOpen.without() else listOf(item) + state.rosterOpen.without(),
            rosterDone = if (item.done) listOf(item) + state.rosterDone.without() else state.rosterDone.without(),
            rosterDoneToday = if (item.done && item.dueOn == today) listOf(item) + state.rosterDoneToday.without() else state.rosterDoneToday.without(),
        )
        syncReminders()
    }

    private fun dropTask(id: String) {
        fun List<TaskItem>.without() = filter { it.id != id }
        state = state.copy(
            tasks = state.tasks.without(),
            rosterOpen = state.rosterOpen.without(),
            rosterDone = state.rosterDone.without(),
            rosterDoneToday = state.rosterDoneToday.without(),
        )
        syncReminders()
    }

    private fun flipTask(id: String) {
        val current = (state.rosterOpen + state.rosterDone + state.tasks).find { it.id == id } ?: return
        upsertTask(current.copy(done = !current.done))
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

    private fun flipHabit(id: String) {
        val current = (state.rosterHabits + state.rosterArchived + state.habits).find { it.id == id } ?: return
        val nextDone = !current.doneToday
        upsertHabit(
            current.copy(
                doneToday = nextDone,
                total = (current.total + if (nextDone) 1 else -1).coerceAtLeast(0),
                streak = (current.streak + if (nextDone) 1 else -1).coerceAtLeast(0),
            ),
        )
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
            rosterHabits = state.rosterHabits.map { it.touch() },
            rosterArchived = state.rosterArchived.map { it.touch() },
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
        val showLoading = state.rosterOpen.isEmpty() && state.rosterHabits.isEmpty() && state.tasks.isEmpty() && state.habits.isEmpty()
        if (token == loadToken) state = state.copy(loading = showLoading, error = null, needsServer = false)
        try {
            val snapshot = state
            val loaded = withContext(Dispatchers.IO) {
                val projects = Api.projects(base)
                val categories = Api.categories(base)
                val tasks = Api.tasks(base, snapshot.projectId, snapshot.categoryId, snapshot.status, snapshot.whenFilter)
                val habits = Api.habits(base, snapshot.projectId, snapshot.categoryId, snapshot.status)
                val rosterOpen = Api.tasks(base, null, null, "open", "any")
                val rosterDoneToday = Api.tasks(base, null, null, "done", "today")
                val rosterDone = Api.tasks(base, null, null, "done", "any")
                val habitOpen = Api.habits(base, null, null, "open")
                val habitDone = Api.habits(base, null, null, "done")
                val archived = Api.archivedHabits(base)
                Loaded(projects, categories, tasks, habits, rosterOpen, rosterDoneToday, rosterDone, habitOpen + habitDone, archived)
            }
            if (token != loadToken) return
            state = state.copy(
                loading = false,
                error = null,
                needsServer = false,
                projects = loaded.projects,
                categories = loaded.categories,
                tasks = loaded.tasks,
                habits = loaded.habits,
                rosterOpen = loaded.rosterOpen,
                rosterDoneToday = loaded.rosterDoneToday,
                rosterDone = loaded.rosterDone,
                rosterHabits = loaded.rosterHabits,
                rosterArchived = loaded.rosterArchived,
            )
            refreshWidget()
            syncReminders()
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            if (token != loadToken) return
            state = state.copy(loading = false, error = "Can't reach Tasko.")
        }
    }

    private fun base(): String {
        Api.attach(getApplication())
        return Prefs.baseUrl(getApplication())
    }

    private fun refreshWidget() {
        TaskoWidgetProvider.refresh(getApplication())
    }

    private fun syncReminders() {
        try {
            ReminderScheduler.publish(getApplication(), state.rosterOpen, state.rosterHabits)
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
        val rosterHabits: List<HabitItem>,
        val rosterArchived: List<HabitItem>,
    )
}
