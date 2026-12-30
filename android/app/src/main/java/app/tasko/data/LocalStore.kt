package app.tasko.data

import android.content.Context
import android.util.AtomicFile
import java.io.File
import java.io.IOException
import java.time.LocalDate
import org.json.JSONArray
import org.json.JSONObject

object LocalStore {
    private const val BOARD = "tasko-board.json"
    private const val OUTBOX = "tasko-outbox.json"
    private const val TASK_ORDER = "tasko-task-order.json"
    private val outboxLock = Any()
    private val flushLock = Any()
    private val fileLock = Any()

    data class Board(
        val projects: List<Project>,
        val categories: List<Category>,
        val tasks: List<TaskItem>,
        val habits: List<HabitItem>,
        val rosterOpen: List<TaskItem>,
        val rosterDoneToday: List<TaskItem>,
        val rosterDone: List<TaskItem>,
        val rosterWontDo: List<TaskItem>,
        val rosterDeferred: List<TaskItem> = emptyList(),
        val rosterHabits: List<HabitItem>,
        val rosterArchived: List<HabitItem>,
        val milestones: List<Milestone> = emptyList(),
    )

    fun load(context: Context): Board? {
        val raw = read(context, BOARD) ?: return null
        return try {
            val json = JSONObject(raw)
            Board(
                projects = objects(json.optJSONArray("projects")).map(Api::readProject),
                categories = objects(json.optJSONArray("categories")).map(Api::readCategory),
                tasks = objects(json.optJSONArray("tasks")).map(Api::readTask),
                habits = objects(json.optJSONArray("habits")).map(Api::readHabit),
                rosterOpen = objects(json.optJSONArray("rosterOpen")).map(Api::readTask),
                rosterDoneToday = objects(json.optJSONArray("rosterDoneToday")).map(Api::readTask),
                rosterDone = objects(json.optJSONArray("rosterDone")).map(Api::readTask),
                rosterWontDo = objects(json.optJSONArray("rosterWontDo")).map(Api::readTask),
                rosterDeferred = objects(json.optJSONArray("rosterDeferred")).map(Api::readTask),
                rosterHabits = objects(json.optJSONArray("rosterHabits")).map(Api::readHabit),
                rosterArchived = objects(json.optJSONArray("rosterArchived")).map(Api::readHabit),
                milestones = objects(json.optJSONArray("milestones")).map(Api::readMilestone),
            )
        } catch (_: Exception) {
            null
        }
    }

    fun save(context: Context, board: Board) {
        val json = JSONObject()
            .put("projects", JSONArray(board.projects.map(Api::writeProject)))
            .put("categories", JSONArray(board.categories.map(Api::writeCategory)))
            .put("tasks", JSONArray(board.tasks.map(Api::writeTask)))
            .put("habits", JSONArray(board.habits.map(Api::writeHabit)))
            .put("rosterOpen", JSONArray(board.rosterOpen.map(Api::writeTask)))
            .put("rosterDoneToday", JSONArray(board.rosterDoneToday.map(Api::writeTask)))
            .put("rosterDone", JSONArray(board.rosterDone.map(Api::writeTask)))
            .put("rosterWontDo", JSONArray(board.rosterWontDo.map(Api::writeTask)))
            .put("rosterDeferred", JSONArray(board.rosterDeferred.map(Api::writeTask)))
            .put("rosterHabits", JSONArray(board.rosterHabits.map(Api::writeHabit)))
            .put("rosterArchived", JSONArray(board.rosterArchived.map(Api::writeHabit)))
            .put("milestones", JSONArray(board.milestones.map(Api::writeMilestone)))
        write(context, BOARD, json.toString())
    }

    fun taskOrder(context: Context): List<String> {
        val raw = read(context, TASK_ORDER) ?: return emptyList()
        return try {
            val ids = JSONArray(raw)
            List(ids.length()) { ids.getString(it) }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveTaskOrder(context: Context, ids: List<String>) {
        write(context, TASK_ORDER, JSONArray(ids).toString())
    }

    fun clearTaskOrder(context: Context) = synchronized(fileLock) {
        AtomicFile(File(context.filesDir, TASK_ORDER)).delete()
    }

    fun enqueue(context: Context, kind: String, body: JSONObject) = synchronized(outboxLock) {
        val box = readBox(context)
        box.put(JSONObject().put("kind", kind).put("body", body))
        write(context, OUTBOX, box.toString())
        OutboxSync.schedule(context)
    }

    fun hasPendingChanges(context: Context): Boolean = synchronized(outboxLock) {
        readBox(context).length() > 0
    }

    fun schedulePendingSync(context: Context) = synchronized(outboxLock) {
        if (hasPendingChanges(context)) OutboxSync.schedule(context)
        else OutboxSync.cancel(context)
    }

    fun requireSynced(context: Context) {
        if (hasPendingChanges(context)) throw IOException("Changes are waiting to sync.")
    }

    fun flush(context: Context, base: String) = synchronized(flushLock) {
        while (true) {
            val op = synchronized(outboxLock) { readBox(context).optJSONObject(0) } ?: break
            try {
                play(base, op.getString("kind"), op.getJSONObject("body"))
            } catch (error: Api.ApiException) {
                if (Api.isUnavailable(error) || error.code == 401) return@synchronized false
            } catch (_: IOException) {
                return@synchronized false
            }
            synchronized(outboxLock) {
                val box = readBox(context)
                box.remove(0)
                write(context, OUTBOX, box.toString())
            }
        }
        true
    }

    fun markTask(context: Context, id: String, done: Boolean) {
        val board = load(context) ?: return
        fun List<TaskItem>.mark(): List<TaskItem> = map { task ->
            val self = if (task.id == id) task.withCheck(done) else task
            self.copy(subtasks = task.subtasks.map { if (it.id == id) it.withCheck(done) else it })
        }
        val (finished, open) = (board.rosterOpen + board.rosterDone).distinctBy { it.id }.mark().partition { it.done }
        save(context, board.copy(
            tasks = board.tasks.mark(),
            rosterOpen = open,
            rosterDone = finished,
            rosterDoneToday = finished.filter { it.dueOn == Api.deviceToday() },
        ))
    }

    fun markTaskWontDo(context: Context, id: String) {
        val board = load(context) ?: return
        val found = (board.rosterOpen + board.tasks + board.rosterDeferred).find { it.id == id }?.copy(wontDo = true, done = false) ?: return
        fun List<TaskItem>.without() = filter { it.id != id }
        save(
            context,
            board.copy(
                tasks = board.tasks.map { if (it.id == id) found else it },
                rosterOpen = board.rosterOpen.without(),
                rosterDeferred = board.rosterDeferred.without(),
                rosterWontDo = listOf(found) + board.rosterWontDo.without(),
            ),
        )
    }

    fun rememberTask(context: Context, item: TaskItem) {
        val board = load(context) ?: return
        fun List<TaskItem>.put() = listOf(item) + filter { it.id != item.id }
        save(context, board.copy(tasks = board.tasks.put(), rosterOpen = board.rosterOpen.put()))
    }

    fun rememberHabit(context: Context, item: HabitItem) {
        val board = load(context) ?: return
        fun List<HabitItem>.put() = listOf(item) + filter { it.id != item.id }
        save(context, board.copy(habits = board.habits.put(), rosterHabits = board.rosterHabits.put()))
    }

    fun markHabitCount(context: Context, id: String, count: Int) {
        val board = load(context) ?: return
        fun List<HabitItem>.mark() = map { if (it.id == id) it.withCount(count) else it }
        save(context, board.copy(habits = board.habits.mark(), rosterHabits = board.rosterHabits.mark()))
    }

    fun markHabit(context: Context, id: String, done: Boolean) {
        val board = load(context) ?: return
        fun List<HabitItem>.mark() = map { if (it.id == id) it.withCheck(done) else it }
        save(context, board.copy(habits = board.habits.mark(), rosterHabits = board.rosterHabits.mark()))
    }

    fun widget(board: Board, date: String, groupBy: Boolean): WidgetPayload {
        val open = board.rosterOpen.filter { task -> task.dueOn != null && task.dueOn <= date }
        val finished = board.rosterDone.filter { task -> task.dueOn == date }
        val sections = compareBy<TaskItem> { it.checked }.thenBy { it.dueOn }
        val order = if (groupBy) sections.thenBy { it.project != null }
            .thenBy { it.project?.position }.thenBy { it.project?.name?.lowercase() }.thenBy { it.project?.id }
        else sections
        val tasks = (open + finished).distinctBy { it.id }
            .sortedWith(order.thenBy { it.position }.thenBy { it.title.lowercase() }.thenBy { it.id }).take(24).map { task ->
            WidgetTask(
                id = task.id,
                title = task.title,
                dueOn = task.dueOn,
                overdue = !task.done && task.dueOn != null && task.dueOn < date,
                project = task.project?.name ?: "",
                category = task.category?.name ?: "",
                color = task.project?.color ?: "#6B6560",
                done = task.checked,
                subtaskChecks = task.subtasks.map { it.done },
            )
        }
        val habits = board.rosterHabits.filter { occursOn(it.repeat, date) }.map { habit ->
            WidgetHabit(
                countToday = if (date == LocalDate.now().toString()) habit.progressCount else 0,
                dailyTarget = habit.dailyTarget,
                id = habit.id,
                title = habit.title,
                done = habit.checked && date == LocalDate.now().toString(),
                project = habit.project?.name ?: "",
                category = habit.category?.name ?: "",
                color = habit.project?.color ?: "#6B6560",
            )
        }
        return WidgetPayload(date, tasks, habits)
    }

    private fun play(base: String, kind: String, body: JSONObject) {
        when (kind) {
            "createTask" -> {
                val saved = Api.createTask(
                    base, body.getString("title"), text(body, "projectId"), text(body, "categoryId"), text(body, "dueOn"),
                    body.optInt("priority"), text(body, "notes"), text(body, "repeat"), text(body, "remindAt"), early(body),
                    id = text(body, "id"), parentId = text(body, "parentId"), assigneeId = text(body, "assigneeId"),
                    startOn = text(body, "startOn"), doneWhen = text(body, "doneWhen") ?: "anyone",
                    milestoneId = text(body, "milestoneId"),
                )
                if (text(body, "id") != null && saved.id != text(body, "id")) throw java.io.IOException("The server ignored the task id.")
                if (text(body, "assigneeId") != null && saved.assignee?.id != text(body, "assigneeId")) throw java.io.IOException("The server ignored the assignee.")
            }
            "updateTask" -> {
                val saved = Api.updateTask(
                    base, body.getString("id"), body.getString("title"), text(body, "projectId"), text(body, "categoryId"), text(body, "dueOn"),
                    body.optInt("priority"), text(body, "notes"), text(body, "repeat"), text(body, "remindAt"), early(body),
                    assigneeId = text(body, "assigneeId"), setAssignee = body.optBoolean("setAssignee"),
                    startOn = text(body, "startOn"), doneWhen = text(body, "doneWhen"),
                    milestoneId = text(body, "milestoneId"), setMilestone = body.has("milestoneId"),
                )
                if (body.optBoolean("setAssignee") && text(body, "assigneeId") != saved.assignee?.id) throw java.io.IOException("The server ignored the assignee.")
            }
            "toggleTask" -> Api.toggleTask(base, body.getString("id"), body.getBoolean("done"))
            "renameSubtask" -> Api.renameSubtask(base, body.getString("id"), body.getString("title"))
            "patchTaskFields", "patchHabitFields" -> Api.patchEditorFields(
                base, body.getString("id"), kind == "patchHabitFields", body.getJSONObject("fields"),
            )
            "updateTaskNote" -> Api.updateTaskNote(base, body.getString("id"), text(body, "notes"))
            "wontTask" -> Api.wontDoTask(base, body.getString("id"), body.getBoolean("wontDo"))
            "deleteTask" -> Api.deleteTask(base, body.getString("id"))
            "createHabit" -> {
                val saved = Api.createHabit(
                    base, body.getString("title"), text(body, "projectId"), text(body, "categoryId"),
                    body.optInt("priority"), text(body, "notes"), text(body, "repeat"), text(body, "remindAt"), early(body),
                    id = text(body, "id"), doneWhen = text(body, "doneWhen") ?: "anyone",
                    icon = text(body, "icon"),
                )
                if (text(body, "id") != null && saved.id != text(body, "id")) throw java.io.IOException("The server ignored the habit id.")
            }
            "updateHabit" -> Api.updateHabit(
                base, body.getString("id"), body.getString("title"), text(body, "projectId"), text(body, "categoryId"),
                body.optInt("priority"), text(body, "notes"), text(body, "repeat"), text(body, "remindAt"), early(body),
                doneWhen = text(body, "doneWhen"),
                icon = text(body, "icon"), setIcon = body.has("icon"),
            )
            "setDayTime" -> Api.setDayTime(base, body)
            "toggleHabit" -> Api.toggleHabit(base, body.getString("id"), body.getString("day"), if (body.has("done")) body.getBoolean("done") else null, if (body.has("count")) body.getInt("count") else null)
            "deleteHabit" -> Api.deleteHabit(base, body.getString("id"))
            "archiveHabit" -> Api.archiveHabit(base, body.getString("id"), body.getBoolean("archived"))
            "orderHabits" -> {
                val ids = body.getJSONArray("ids")
                Api.orderHabits(base, List(ids.length()) { ids.getString(it) })
            }
            "orderTasks" -> {
                val ids = body.getJSONArray("ids")
                Api.orderTasks(base, List(ids.length()) { ids.getString(it) })
            }
            "orderSubtasks" -> {
                val ids = body.getJSONArray("ids")
                Api.orderSubtasks(base, body.getString("id"), List(ids.length()) { ids.getString(it) })
            }
            "createMilestone" -> Api.createMilestone(base, body.getString("projectId"), body.getString("name"), text(body, "dueOn"))
            "updateMilestone" -> Api.updateMilestone(base, body.getString("id"), text(body, "name"), text(body, "dueOn"), body.has("dueOn"))
            "orderMilestones" -> {
                val ids = body.getJSONArray("ids")
                Api.orderMilestones(base, body.getString("projectId"), List(ids.length()) { ids.getString(it) })
            }
            "deleteMilestone" -> Api.deleteMilestone(base, body.getString("id"))
            "postActivity" -> Api.postActivity(base, body.getString("body"), text(body, "taskId"), text(body, "habitId"))
        }
    }

    private fun text(json: JSONObject, key: String): String? = if (!json.has(key) || json.isNull(key)) null else json.getString(key)

    private fun early(json: JSONObject): Int? = if (!json.has("remindEarly") || json.isNull("remindEarly")) null else json.getInt("remindEarly")

    private fun objects(array: JSONArray?): List<JSONObject> =
        if (array == null) emptyList() else List(array.length()) { array.getJSONObject(it) }

    private fun readBox(context: Context): JSONArray {
        val raw = read(context, OUTBOX) ?: return JSONArray()
        return try {
            JSONArray(raw)
        } catch (_: Exception) {
            JSONArray()
        }
    }

    private fun read(context: Context, name: String): String? = synchronized(fileLock) {
        try {
            AtomicFile(File(context.filesDir, name)).openRead().bufferedReader().use { it.readText() }
        } catch (_: Exception) {
            null
        }
    }

    private fun write(context: Context, name: String, value: String) = synchronized(fileLock) {
        val file = AtomicFile(File(context.filesDir, name))
        val stream = file.startWrite()
        try {
            stream.write(value.toByteArray(Charsets.UTF_8))
            file.finishWrite(stream)
        } catch (error: IOException) {
            file.failWrite(stream)
            throw error
        }
    }
}
