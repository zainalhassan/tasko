package app.tasko.data

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.LocalDate
import org.json.JSONArray
import org.json.JSONObject

object Api {
    fun deviceToday(): String = LocalDate.now().toString()

    fun projects(base: String): List<Project> = array(request(base, "GET", "/api/projects")).map(::project)

    fun categories(base: String): List<Category> = array(request(base, "GET", "/api/categories")).map(::category)

    fun tasks(base: String, projectId: String?, categoryId: String?, status: String, whenFilter: String): List<TaskItem> {
        val query = query("today" to deviceToday(), "status" to status, "when" to whenFilter, "projectId" to projectId, "categoryId" to categoryId)
        return array(request(base, "GET", "/api/tasks$query")).map(::task)
    }

    fun habits(base: String, projectId: String?, categoryId: String?, status: String): List<HabitItem> {
        val query = query("today" to deviceToday(), "status" to status, "projectId" to projectId, "categoryId" to categoryId)
        return array(request(base, "GET", "/api/habits$query")).map(::habit)
    }

    fun archivedHabits(base: String): List<HabitItem> =
        array(request(base, "GET", "/api/habits${query("today" to deviceToday(), "archived" to "1")}")).map(::habit)

    fun habitMarks(base: String, id: String): List<String> {
        val days = JSONObject(request(base, "GET", "/api/habits/${encode(id)}/marks")).getJSONArray("days")
        return List(days.length()) { days.getString(it) }
    }

    fun createProject(base: String, name: String, kind: String): Project =
        project(JSONObject(request(base, "POST", "/api/projects", JSONObject().put("name", name).put("kind", kind))))

    fun updateProject(base: String, id: String, name: String?, color: String?) {
        val body = JSONObject()
        if (name != null) body.put("name", name)
        if (color != null) body.put("color", color)
        request(base, "PATCH", "/api/projects/${encode(id)}", body)
    }

    fun orderProjects(base: String, kind: String, ids: List<String>) {
        val body = JSONObject().put("kind", kind).put("ids", JSONArray(ids))
        request(base, "PUT", "/api/projects/order", body)
    }

    fun orderHabits(base: String, ids: List<String>) {
        request(base, "PUT", "/api/habits/order", JSONObject().put("ids", JSONArray(ids)))
    }

    fun deleteProject(base: String, id: String) {
        request(base, "DELETE", "/api/projects/${encode(id)}")
    }

    fun createCategory(base: String, name: String, color: String): Category =
        category(JSONObject(request(base, "POST", "/api/categories", JSONObject().put("name", name).put("color", color))))

    fun deleteCategory(base: String, id: String) {
        request(base, "DELETE", "/api/categories/${encode(id)}")
    }

    fun createTask(base: String, title: String, projectId: String?, categoryId: String?, dueOn: String?, priority: Int = 0, notes: String? = null, repeat: String? = null, remindAt: String? = null, remindEarly: Int? = null): TaskItem =
        task(JSONObject(request(base, "POST", "/api/tasks", taskBody(title, projectId, categoryId, dueOn, priority, notes, repeat, remindAt, remindEarly))))

    fun updateTask(base: String, id: String, title: String, projectId: String?, categoryId: String?, dueOn: String?, priority: Int = 0, notes: String? = null, repeat: String? = null, remindAt: String? = null, remindEarly: Int? = null): TaskItem =
        task(JSONObject(request(base, "PATCH", "/api/tasks/${encode(id)}", taskBody(title, projectId, categoryId, dueOn, priority, notes, repeat, remindAt, remindEarly))))

    fun toggleTask(base: String, id: String) {
        request(base, "POST", "/api/tasks/${encode(id)}/toggle")
    }

    fun deleteTask(base: String, id: String) {
        request(base, "DELETE", "/api/tasks/${encode(id)}")
    }

    fun createHabit(base: String, title: String, projectId: String?, categoryId: String?, priority: Int = 0, notes: String? = null, repeat: String? = null, remindAt: String? = null, remindEarly: Int? = null): HabitItem =
        habit(JSONObject(request(base, "POST", "/api/habits", habitBody(title, projectId, categoryId, priority, notes, repeat, remindAt, remindEarly))))

    fun updateHabit(base: String, id: String, title: String, projectId: String?, categoryId: String?, priority: Int = 0, notes: String? = null, repeat: String? = null, remindAt: String? = null, remindEarly: Int? = null): HabitItem =
        habit(JSONObject(request(base, "PATCH", "/api/habits/${encode(id)}${query("today" to deviceToday())}", habitBody(title, projectId, categoryId, priority, notes, repeat, remindAt, remindEarly))))

    fun archiveHabit(base: String, id: String, archived: Boolean): HabitItem =
        habit(JSONObject(request(base, "PATCH", "/api/habits/${encode(id)}${query("today" to deviceToday())}", JSONObject().put("archived", archived))))

    fun toggleHabit(base: String, id: String, day: String = deviceToday()) {
        request(base, "POST", "/api/habits/${encode(id)}/toggle", JSONObject().put("day", day))
    }

    fun markHabitDone(base: String, id: String, day: String) {
        request(base, "POST", "/api/habits/${encode(id)}/done", JSONObject().put("day", day))
    }

    fun deleteHabit(base: String, id: String) {
        request(base, "DELETE", "/api/habits/${encode(id)}")
    }

    fun widget(base: String, date: String): WidgetPayload {
        val json = JSONObject(request(base, "GET", "/api/widget${query("date" to date)}"))
        val tasks = array(json.getJSONArray("tasks").toString()).map {
            WidgetTask(
                id = it.getString("id"),
                title = it.getString("title"),
                dueOn = it.optStringOrNull("dueOn"),
                overdue = it.optBoolean("overdue"),
                project = it.optString("project"),
                category = it.optString("category"),
                color = it.optString("color"),
            )
        }
        val habits = array(json.getJSONArray("habits").toString()).map {
            WidgetHabit(
                id = it.getString("id"),
                title = it.getString("title"),
                done = it.optBoolean("done"),
                project = it.optString("project"),
                category = it.optString("category"),
                color = it.optString("color"),
            )
        }
        return WidgetPayload(json.optString("date", date), tasks, habits)
    }

    private fun taskBody(title: String, projectId: String?, categoryId: String?, dueOn: String?, priority: Int, notes: String?, repeat: String?, remindAt: String?, remindEarly: Int?): JSONObject =
        JSONObject()
            .put("title", title)
            .put("projectId", projectId ?: JSONObject.NULL)
            .put("categoryId", categoryId ?: JSONObject.NULL)
            .put("dueOn", dueOn ?: JSONObject.NULL)
            .put("priority", priority)
            .put("notes", notes ?: JSONObject.NULL)
            .put("repeat", repeat ?: JSONObject.NULL)
            .put("remindAt", remindAt ?: JSONObject.NULL)
            .put("remindEarly", remindEarly ?: JSONObject.NULL)

    private fun habitBody(title: String, projectId: String?, categoryId: String?, priority: Int, notes: String?, repeat: String?, remindAt: String?, remindEarly: Int?): JSONObject =
        JSONObject()
            .put("title", title)
            .put("projectId", projectId ?: JSONObject.NULL)
            .put("categoryId", categoryId ?: JSONObject.NULL)
            .put("priority", priority)
            .put("notes", notes ?: JSONObject.NULL)
            .put("repeat", repeat ?: "daily")
            .put("remindAt", remindAt ?: JSONObject.NULL)
            .put("remindEarly", remindEarly ?: JSONObject.NULL)

    private fun request(base: String, method: String, path: String, body: JSONObject? = null): String {
        val connection = URL(base.trimEnd('/') + path).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = method
            connection.connectTimeout = 8000
            connection.readTimeout = 8000
            connection.setRequestProperty("accept", "application/json")
            if (body != null) {
                connection.doOutput = true
                connection.setRequestProperty("content-type", "application/json")
                connection.outputStream.use { it.write(body.toString().toByteArray()) }
            }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                val message = runCatching { JSONObject(text).optString("error") }.getOrNull()
                throw IOException(message?.ifBlank { null } ?: "Can't reach Tasko.")
            }
            return text
        } finally {
            connection.disconnect()
        }
    }

    private fun query(vararg pairs: Pair<String, String?>): String {
        val parts = pairs.filter { !it.second.isNullOrBlank() }.map { "${it.first}=${encode(it.second!!)}" }
        return if (parts.isEmpty()) "" else "?" + parts.joinToString("&")
    }

    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")

    private fun array(text: String): List<JSONObject> {
        val json = JSONArray(text)
        return List(json.length()) { json.getJSONObject(it) }
    }

    private fun project(json: JSONObject) = Project(
        json.getString("id"),
        json.getString("name"),
        json.optString("kind", "task"),
        json.optString("color", "#6B6560"),
        json.optInt("position", 0),
    )

    private fun category(json: JSONObject) = Category(json.getString("id"), json.getString("name"), json.getString("color"))

    private fun task(json: JSONObject) = TaskItem(
        id = json.getString("id"),
        title = json.getString("title"),
        dueOn = json.optStringOrNull("dueOn"),
        done = json.optBoolean("done"),
        project = json.optJSONObject("project")?.let(::project),
        category = json.optJSONObject("category")?.let(::category),
        priority = json.optInt("priority", 0),
        notes = json.optStringOrNull("notes"),
        repeat = json.optStringOrNull("repeat"),
        remindAt = json.optStringOrNull("remindAt"),
        remindEarly = if (json.isNull("remindEarly")) null else json.optInt("remindEarly"),
    )

    private fun habit(json: JSONObject) = HabitItem(
        id = json.getString("id"),
        title = json.getString("title"),
        doneToday = json.optBoolean("doneToday"),
        project = json.optJSONObject("project")?.let(::project),
        category = json.optJSONObject("category")?.let(::category),
        streak = json.optInt("streak", 0),
        total = json.optInt("total", 0),
        best = json.optInt("best", 0),
        archived = json.optBoolean("archived"),
        createdAt = json.optLong("createdAt", 0),
        priority = json.optInt("priority", 0),
        notes = json.optStringOrNull("notes"),
        repeat = json.optStringOrNull("repeat"),
        remindAt = json.optStringOrNull("remindAt"),
        remindEarly = if (json.isNull("remindEarly")) null else json.optInt("remindEarly"),
        position = json.optInt("position", 0),
    )

    private fun JSONObject.optStringOrNull(key: String): String? = if (isNull(key)) null else optString(key)
}
