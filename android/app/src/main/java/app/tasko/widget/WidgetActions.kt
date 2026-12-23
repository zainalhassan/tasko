package app.tasko.widget

import android.content.Context
import app.tasko.data.Api
import app.tasko.data.HabitItem
import app.tasko.data.LocalStore
import app.tasko.data.Prefs
import app.tasko.data.parseSentence
import app.tasko.remind.ReminderScheduler
import app.tasko.data.TaskItem
import java.util.UUID
import org.json.JSONObject

object WidgetActions {
    fun setTaskDone(context: Context, id: String, done: Boolean) {
        run(context, {
            Api.toggleTask(Prefs.baseUrl(context), id, done)
        }, {
            LocalStore.enqueue(context, "toggleTask", JSONObject().put("id", id).put("done", done))
            LocalStore.markTask(context, id, done)
        })
    }

    fun toggleHabit(context: Context, id: String, done: Boolean, count: Int = if (done) 1 else 0, target: Int = 1) {
        val day = Api.deviceToday()
        val next = if (done) 0 else (count + 1).coerceAtMost(target)
        run(context, {
            Api.toggleHabit(Prefs.baseUrl(context), id, day, count = next)
        }, {
            LocalStore.enqueue(context, "toggleHabit", JSONObject().put("id", id).put("day", day).put("count", next))
            LocalStore.markHabitCount(context, id, next)
        })
    }

    fun add(context: Context, kind: String, title: String): String? {
        val clean = title.trim().replace(Regex("\\s+"), " ")
        if (clean.isBlank()) return "Enter a name."
        Api.attach(context)
        val base = Prefs.baseUrl(context)
        if (base.isBlank()) return "Set the server in Tasko."
        val id = UUID.randomUUID().toString()
        val today = Api.deviceToday()
        val draft = parseSentence(clean, today, emptyList(), kind)
        if (draft.title.isBlank()) return "Enter a name."
        val dueOn = draft.dueOn ?: today
        val notes = draft.notes.ifBlank { null }
        val repeat = draft.repeat ?: if (kind == "habit") "daily" else null
        try {
            LocalStore.requireSynced(context)
            if (kind == "habit") Api.createHabit(base, draft.title, null, null, priority = draft.priority, notes = notes, repeat = repeat ?: "daily", remindAt = draft.remindAt, remindEarly = draft.remindEarly, id = id)
            else Api.createTask(base, draft.title, null, null, dueOn, priority = draft.priority, notes = notes, repeat = repeat, remindAt = draft.remindAt, remindEarly = draft.remindEarly, id = id)
        } catch (error: Exception) {
            if (Api.isUnavailable(error)) {
                if (kind == "habit") {
                    LocalStore.enqueue(context, "createHabit", habitBody(id, draft.title).put("priority", draft.priority).put("notes", notes ?: JSONObject.NULL).put("repeat", repeat ?: "daily").put("remindAt", draft.remindAt ?: JSONObject.NULL).put("remindEarly", draft.remindEarly ?: JSONObject.NULL))
                    val board = LocalStore.load(context)
                    LocalStore.rememberHabit(
                        context,
                        HabitItem(
                            id = id,
                            title = draft.title,
                            priority = draft.priority, notes = notes, remindAt = draft.remindAt, remindEarly = draft.remindEarly,
                            doneToday = false,
                            project = null,
                            category = null,
                            repeat = repeat ?: "daily",
                            position = (board?.rosterHabits?.maxOfOrNull { it.position } ?: -1) + 1,
                        ),
                    )
                } else {
                    LocalStore.enqueue(context, "createTask", taskBody(id, draft.title, dueOn).put("priority", draft.priority).put("notes", notes ?: JSONObject.NULL).put("repeat", repeat ?: JSONObject.NULL).put("remindAt", draft.remindAt ?: JSONObject.NULL).put("remindEarly", draft.remindEarly ?: JSONObject.NULL))
                    val board = LocalStore.load(context)
                    LocalStore.rememberTask(
                        context,
                        TaskItem(
                            id = id,
                            title = draft.title,
                            priority = draft.priority, notes = notes, remindAt = draft.remindAt, remindEarly = draft.remindEarly,
                            dueOn = dueOn,
                            repeat = repeat,
                            done = false,
                            project = null,
                            category = null,
                            position = (board?.rosterOpen?.maxOfOrNull { it.position } ?: -1) + 1,
                        ),
                    )
                }
            } else {
                return error.message ?: "Can't reach Tasko."
            }
        }
        if (draft.remindAt != null) {
            try {
                LocalStore.requireSynced(context)
                ReminderScheduler.publish(context, Api.tasks(base, null, null, "open", "any"),
                    Api.habits(base, null, null, "open") + Api.habits(base, null, null, "done"))
            } catch (_: Exception) {
                val board = LocalStore.load(context)
                if (board != null) ReminderScheduler.publish(context, board.rosterOpen, board.rosterHabits)
                else ReminderScheduler.arm(context)
            }
        }
        TaskoWidgetProvider.refresh(context)
        return null
    }

    private fun run(context: Context, online: () -> Unit, offline: () -> Unit) {
        Api.attach(context)
        val base = Prefs.baseUrl(context)
        if (base.isBlank()) return
        try {
            LocalStore.requireSynced(context)
            online()
        } catch (error: Exception) {
            if (Api.isUnavailable(error)) offline()
        } finally {
            TaskoWidgetProvider.refresh(context)
        }
    }

    private fun taskBody(id: String, title: String, dueOn: String) = JSONObject()
        .put("id", id)
        .put("title", title)
        .put("projectId", JSONObject.NULL)
        .put("categoryId", JSONObject.NULL)
        .put("dueOn", dueOn)
        .put("priority", 0)
        .put("notes", JSONObject.NULL)
        .put("repeat", JSONObject.NULL)
        .put("remindAt", JSONObject.NULL)
        .put("remindEarly", JSONObject.NULL)
        .put("assigneeId", JSONObject.NULL)
        .put("parentId", JSONObject.NULL)
        .put("setAssignee", false)

    private fun habitBody(id: String, title: String) = JSONObject()
        .put("id", id)
        .put("title", title)
        .put("projectId", JSONObject.NULL)
        .put("categoryId", JSONObject.NULL)
        .put("priority", 0)
        .put("notes", JSONObject.NULL)
        .put("repeat", "daily")
        .put("remindAt", JSONObject.NULL)
        .put("remindEarly", JSONObject.NULL)
}
