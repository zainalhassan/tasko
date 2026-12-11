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
)

class TaskoModel(app: Application) : AndroidViewModel(app) {
    var state by mutableStateOf(UiState())
        private set

    private var loadJob: Job? = null

    fun load() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch { loadInternal() }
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
        state = state.copy(
            sheet = if (state.tab == "habits") "habit" else "task",
            editingTaskId = null,
            editingHabitId = null,
            menu = null,
        )
    }

    fun openTask(id: String) {
        state = state.copy(sheet = "task", editingTaskId = id, editingHabitId = null)
    }

    fun openHabit(id: String) {
        state = state.copy(sheet = "habit", editingHabitId = id, editingTaskId = null)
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

    suspend fun toggleTask(id: String) = mutate { Api.toggleTask(base(), id) }

    suspend fun toggleHabit(id: String) = mutate { Api.toggleHabit(base(), id) }

    suspend fun deleteTask(id: String) = mutate { Api.deleteTask(base(), id) }

    suspend fun deleteHabit(id: String) = mutate { Api.deleteHabit(base(), id) }

    suspend fun deleteProject(id: String) = mutate { Api.deleteProject(base(), id) }

    suspend fun deleteCategory(id: String) = mutate { Api.deleteCategory(base(), id) }

    suspend fun addProject(name: String): String? = mutate { Api.createProject(base(), name) }

    suspend fun addCategory(name: String, color: String): String? = mutate { Api.createCategory(base(), name, color) }

    suspend fun saveTask(title: String, projectId: String?, newProject: String?, categoryId: String?, newCategory: String?, color: String, dueOn: String?): String? {
        val editing = state.editingTaskId
        return try {
            withContext(Dispatchers.IO) {
                val base = base()
                val project = projectId ?: Api.createProject(base, newProject.orEmpty()).id
                val category = when {
                    !newCategory.isNullOrBlank() -> Api.createCategory(base, newCategory, color).id
                    else -> categoryId
                }
                if (editing == null) Api.createTask(base, title, project, category, dueOn)
                else Api.updateTask(base, editing, title, project, category, dueOn)
            }
            closeSheet()
            loadInternal()
            refreshWidget()
            null
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            error.message ?: "Can't reach Tasko."
        }
    }

    suspend fun saveHabit(title: String, projectId: String?, newProject: String?, categoryId: String?, newCategory: String?, color: String): String? {
        val editing = state.editingHabitId
        return try {
            withContext(Dispatchers.IO) {
                val base = base()
                val project = when {
                    !newProject.isNullOrBlank() -> Api.createProject(base, newProject).id
                    else -> projectId
                }
                val category = when {
                    !newCategory.isNullOrBlank() -> Api.createCategory(base, newCategory, color).id
                    else -> categoryId
                }
                if (editing == null) Api.createHabit(base, title, project, category)
                else Api.updateHabit(base, editing, title, project, category)
            }
            closeSheet()
            loadInternal()
            refreshWidget()
            null
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            error.message ?: "Can't reach Tasko."
        }
    }

    private suspend fun mutate(block: () -> Unit): String? {
        return try {
            withContext(Dispatchers.IO) { block() }
            loadInternal()
            refreshWidget()
            null
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            error.message ?: "Can't reach Tasko."
        }
    }

    private suspend fun loadInternal() {
        val base = Prefs.baseUrl(getApplication())
        if (base.isBlank()) {
            state = state.copy(needsServer = true, loading = false, error = null)
            return
        }
        val showLoading = state.tasks.isEmpty() && state.habits.isEmpty()
        state = state.copy(loading = showLoading, error = null, needsServer = false)
        try {
            val snapshot = state
            val loaded = withContext(Dispatchers.IO) {
                val projects = Api.projects(base)
                val categories = Api.categories(base)
                val tasks = Api.tasks(base, snapshot.projectId, snapshot.categoryId, snapshot.status, snapshot.whenFilter)
                val habits = Api.habits(base, snapshot.projectId, snapshot.categoryId, snapshot.status)
                Loaded(projects, categories, tasks, habits)
            }
            state = state.copy(
                loading = false,
                error = null,
                needsServer = false,
                projects = loaded.projects,
                categories = loaded.categories,
                tasks = loaded.tasks,
                habits = loaded.habits,
            )
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            state = state.copy(loading = false, error = "Can't reach Tasko.")
        }
    }

    private fun base(): String = Prefs.baseUrl(getApplication())

    private fun refreshWidget() {
        TaskoWidgetProvider.refresh(getApplication())
    }

    private data class Loaded(
        val projects: List<Project>,
        val categories: List<Category>,
        val tasks: List<TaskItem>,
        val habits: List<HabitItem>,
    )
}
