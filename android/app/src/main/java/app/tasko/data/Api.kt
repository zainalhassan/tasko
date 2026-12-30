package app.tasko.data

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

object Api {
    @Volatile
    var session: String? = null

    fun attach(context: android.content.Context) {
        session = Prefs.accountToken(context).ifBlank { null }
    }

    fun deviceToday(): String = LocalDate.now().toString()

    data class BoardRoster(
        val open: List<TaskItem>,
        val done: List<TaskItem>,
        val wont: List<TaskItem>,
        val deferred: List<TaskItem>,
        val habits: List<HabitItem>,
        val archived: List<HabitItem>,
        val milestones: List<Milestone> = emptyList(),
    )

    fun setDayTime(base: String, body: JSONObject) {
        request(base, "PUT", "/api/day-time", body)
    }

    fun board(base: String, today: String): BoardRoster? {
        val json = try {
            JSONObject(request(base, "GET", "/api/board${query("today" to today)}"))
        } catch (error: ApiException) {
            if (error.code == 404) return null
            throw error
        }
        fun rows(key: String) = json.getJSONArray(key).let { items ->
            List(items.length()) { items.getJSONObject(it) }
        }
        return BoardRoster(
            rows("open").map(::task),
            rows("done").map(::task),
            rows("wont").map(::task),
            rows("deferred").map(::task),
            rows("habits").map(::habit),
            rows("archived").map(::habit),
            json.optJSONArray("milestones")?.let { items -> List(items.length()) { milestone(items.getJSONObject(it)) } } ?: emptyList(),
        )
    }

    fun boardUpdates(base: String, token: String) = callbackFlow {
        val connection = URL(base.trimEnd('/') + "/api/board/updates").openConnection() as HttpURLConnection
        connection.connectTimeout = 4000
        connection.readTimeout = 35_000
        connection.instanceFollowRedirects = false
        connection.setRequestProperty("accept", "text/event-stream")
        connection.setRequestProperty("authorization", "Bearer $token")
        val reader = launch {
            try {
                val code = connection.responseCode
                if (code != 200) throw ApiException(code, "Board updates are unavailable.")
                if (connection.contentType?.startsWith("text/event-stream") != true) throw IOException("Board updates are unavailable.")
                connection.inputStream.bufferedReader(Charsets.UTF_8).use { stream ->
                    while (isActive) {
                        val line = stream.readLine() ?: break
                        if (line.trimEnd() == "data: refresh") trySend(Unit)
                    }
                }
                close()
            } catch (error: IOException) {
                close(error)
            } finally {
                connection.disconnect()
            }
        }
        awaitClose {
            reader.cancel()
            connection.disconnect()
        }
    }.conflate().flowOn(Dispatchers.IO)

    fun register(base: String, username: String, email: String, password: String, displayName: String?, avatarJpeg: String?): AccountSession {
        val json = JSONObject(request(base, "POST", "/api/account", accountBody(username, email, password, displayName, avatarJpeg)))
        return session(json, json.getString("token"))
    }

    fun login(base: String, username: String, password: String): AccountSession {
        val json = JSONObject(request(base, "POST", "/api/account/login", JSONObject().put("username", username).put("password", password)))
        return session(json, json.getString("token"))
    }

    fun current(base: String, token: String): AccountSession =
        session(JSONObject(request(base, "GET", "/api/account", token = token)), token)

    fun updateAccount(base: String, token: String, displayName: String?, avatarJpeg: String?, changeAvatar: Boolean): AccountSession {
        val body = JSONObject().put("displayName", displayName?.ifBlank { null } ?: JSONObject.NULL)
        if (changeAvatar) body.put("avatar", avatarField(avatarJpeg))
        return session(JSONObject(request(base, "PATCH", "/api/account", body, token)), token)
    }

    fun signOut(base: String, token: String) {
        request(base, "DELETE", "/api/account/session", token = token)
    }

    fun projectShares(base: String, id: String): List<Partner> =
        array(request(base, "GET", "/api/projects/${encode(id)}/share")).map(::partner)

    fun shareProject(base: String, id: String, username: String): List<Partner> =
        array(request(base, "POST", "/api/projects/${encode(id)}/share", JSONObject().put("username", username))).map(::partner)

    fun unshareProject(base: String, id: String, userId: String) {
        request(base, "DELETE", "/api/projects/${encode(id)}/share/${encode(userId)}")
    }

    fun shareHabit(base: String, id: String, username: String): HabitItem =
        habit(JSONObject(request(base, "POST", "/api/habits/${encode(id)}/share", JSONObject().put("username", username))))

    fun unshareHabit(base: String, id: String, userId: String) {
        request(base, "DELETE", "/api/habits/${encode(id)}/share/${encode(userId)}")
    }

    fun projects(base: String): List<Project> = array(request(base, "GET", "/api/projects")).map(::project)

    fun milestones(base: String): List<Milestone> =
        array(request(base, "GET", "/api/milestones${query("today" to deviceToday())}")).map(::milestone)

    fun createMilestone(base: String, projectId: String, name: String, dueOn: String?): Milestone =
        milestone(JSONObject(request(base, "POST", "/api/projects/${encode(projectId)}/milestones", JSONObject().put("name", name).put("dueOn", dueOn ?: JSONObject.NULL))))

    fun updateMilestone(base: String, id: String, name: String?, dueOn: String?, setDue: Boolean) {
        val body = JSONObject()
        if (name != null) body.put("name", name)
        if (setDue) body.put("dueOn", dueOn ?: JSONObject.NULL)
        request(base, "PATCH", "/api/milestones/${encode(id)}", body)
    }

    fun orderMilestones(base: String, projectId: String, ids: List<String>) {
        request(base, "PUT", "/api/projects/${encode(projectId)}/milestones/order", JSONObject().put("ids", JSONArray(ids)))
    }

    fun deleteMilestone(base: String, id: String) {
        request(base, "DELETE", "/api/milestones/${encode(id)}")
    }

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

    fun habitPartnerAvatar(base: String, token: String, habitId: String, partnerId: String): String? =
        JSONObject(request(base, "GET", "/api/habits/${encode(habitId)}/partners/${encode(partnerId)}/avatar", token = token))
            .optStringOrNull("avatar")

    fun habitCounts(base: String, id: String): Map<String, Int> {
        val counts = JSONObject(request(base, "GET", "/api/habits/${encode(id)}/marks")).getJSONObject("counts")
        return counts.keys().asSequence().associateWith { counts.getInt(it) }
    }

    fun habitMarks(base: String, id: String): List<String> {
        val days = JSONObject(request(base, "GET", "/api/habits/${encode(id)}/marks")).getJSONArray("days")
        return List(days.length()) { days.getString(it) }
    }

    fun createProject(base: String, name: String, kind: String, color: String? = null, icon: String? = null): Project =
        project(JSONObject(request(base, "POST", "/api/projects", JSONObject().put("name", name).put("kind", kind).put("color", color).put("icon", icon))))

    fun updateProject(base: String, id: String, name: String?, color: String?, icon: String? = null, updateIcon: Boolean = false) {
        val body = JSONObject()
        if (name != null) body.put("name", name)
        if (color != null) body.put("color", color)
        if (updateIcon) body.put("icon", icon ?: JSONObject.NULL)
        request(base, "PATCH", "/api/projects/${encode(id)}", body)
    }

    fun orderProjects(base: String, kind: String, ids: List<String>) {
        val body = JSONObject().put("kind", kind).put("ids", JSONArray(ids))
        request(base, "PUT", "/api/projects/order", body)
    }

    fun orderHabits(base: String, ids: List<String>) {
        request(base, "PUT", "/api/habits/order", JSONObject().put("ids", JSONArray(ids)))
    }

    fun orderTasks(base: String, ids: List<String>) {
        request(base, "PUT", "/api/tasks/order", JSONObject().put("ids", JSONArray(ids)))
    }

    fun orderSubtasks(base: String, parentId: String, ids: List<String>) {
        request(base, "PUT", "/api/tasks/${encode(parentId)}/subtasks/order", JSONObject().put("ids", JSONArray(ids)))
    }

    fun reachable(base: String): Boolean = try {
        JSONObject(request(base, "GET", "/api/health", token = null)).optBoolean("ok", true)
    } catch (error: ApiException) {
        error.code in 200..499
    } catch (_: Exception) {
        false
    }

    fun deleteProject(base: String, id: String) {
        request(base, "DELETE", "/api/projects/${encode(id)}")
    }

    fun createCategory(base: String, name: String, color: String): Category =
        category(JSONObject(request(base, "POST", "/api/categories", JSONObject().put("name", name).put("color", color))))

    fun deleteCategory(base: String, id: String) {
        request(base, "DELETE", "/api/categories/${encode(id)}")
    }

    fun createTask(base: String, title: String, projectId: String?, categoryId: String?, dueOn: String?, priority: Int = 0, notes: String? = null, repeat: String? = null, remindAt: String? = null, remindEarly: Int? = null, id: String? = null, parentId: String? = null, assigneeId: String? = null, startOn: String? = null, doneWhen: String = "anyone", milestoneId: String? = null): TaskItem =
        task(JSONObject(request(base, "POST", "/api/tasks", taskBody(title, projectId, categoryId, dueOn, priority, notes, repeat, remindAt, remindEarly, id, parentId, assigneeId, startOn, doneWhen, milestoneId))))

    fun updateTask(base: String, id: String, title: String, projectId: String?, categoryId: String?, dueOn: String?, priority: Int = 0, notes: String? = null, repeat: String? = null, remindAt: String? = null, remindEarly: Int? = null, assigneeId: String? = null, setAssignee: Boolean = false, startOn: String? = null, doneWhen: String? = null, milestoneId: String? = null, setMilestone: Boolean = false): TaskItem {
        val body = taskBody(title, projectId, categoryId, dueOn, priority, notes, repeat, remindAt, remindEarly, assigneeId = if (setAssignee) assigneeId else null, startOn = startOn, doneWhen = doneWhen, milestoneId = if (setMilestone) milestoneId else null)
        if (setAssignee) body.put("assigneeId", assigneeId ?: JSONObject.NULL)
        if (setMilestone) body.put("milestoneId", milestoneId ?: JSONObject.NULL)
        body.put("startOn", startOn ?: JSONObject.NULL)
        return task(JSONObject(request(base, "PATCH", "/api/tasks/${encode(id)}", body)))
    }

    fun patchEditorFields(base: String, id: String, habit: Boolean, fields: JSONObject) {
        val path = if (habit) "/api/habits/${encode(id)}${query("today" to deviceToday())}" else "/api/tasks/${encode(id)}"
        request(base, "PATCH", path, fields)
    }

    fun renameSubtask(base: String, id: String, title: String) {
        request(base, "PATCH", "/api/tasks/${encode(id)}", JSONObject().put("title", title))
    }

    fun updateTaskNote(base: String, id: String, notes: String?) {
        request(base, "PATCH", "/api/tasks/${encode(id)}", JSONObject().put("notes", notes ?: JSONObject.NULL))
    }

    fun stats(base: String, period: String = "week"): StatsPayload {
        val json = JSONObject(request(base, "GET", "/api/stats${query("today" to deviceToday(), "period" to period)}"))
        val days = json.optJSONArray("days")?.let { rows ->
            List(rows.length()) { index ->
                val row = rows.getJSONObject(index)
                StatsDay(row.getString("day"), row.optInt("count"))
            }
        } ?: emptyList()
        val habits = json.optJSONArray("habits")?.let { rows ->
            List(rows.length()) { index ->
                val row = rows.getJSONObject(index)
                val marks = row.optJSONArray("days")
                HabitStats(
                    id = row.getString("id"),
                    title = row.getString("title"),
                    streak = row.optInt("streak"),
                    best = row.optInt("best"),
                    archived = row.optBoolean("archived"),
                    total = row.optInt("total"),
                    days = if (marks == null) emptyList() else List(marks.length()) { marks.getString(it) },
                )
            }
        } ?: emptyList()
        return StatsPayload(json.optString("today"), days, json.optInt("open"), json.optInt("overdue"), habits, json.optString("period"))
    }

    fun search(base: String, text: String): SearchHit {
        val json = JSONObject(request(base, "GET", "/api/search${query("q" to text)}"))
        val tasks = json.optJSONArray("tasks")?.let { rows ->
            List(rows.length()) { task(rows.getJSONObject(it)) }
        } ?: emptyList()
        val habits = json.optJSONArray("habits")?.let { rows ->
            List(rows.length()) { habit(rows.getJSONObject(it)) }
        } ?: emptyList()
        return SearchHit(tasks, habits)
    }

    fun activity(base: String, before: Long? = null, limit: Int = 40): List<ActivityEvent> =
        array(request(base, "GET", "/api/activity${query("before" to before?.toString(), "limit" to limit.toString())}")).map(::activityEvent)

    fun itemActivity(base: String, taskId: String? = null, habitId: String? = null): List<ActivityEvent> =
        array(request(base, "GET", "/api/activity/item${query("taskId" to taskId, "habitId" to habitId)}")).map(::activityEvent)

    fun postActivity(base: String, body: String, taskId: String? = null, habitId: String? = null): ActivityEvent {
        val payload = JSONObject().put("body", body)
        if (taskId != null) payload.put("taskId", taskId)
        if (habitId != null) payload.put("habitId", habitId)
        return activityEvent(JSONObject(request(base, "POST", "/api/activity", payload)))
    }

    fun wontDoTask(base: String, id: String, wontDo: Boolean? = null) {
        val body = JSONObject()
        if (wontDo != null) body.put("wontDo", wontDo)
        request(base, "POST", "/api/tasks/${encode(id)}/wont", body)
    }

    fun toggleTask(base: String, id: String, done: Boolean? = null) {
        val body = JSONObject()
        if (done != null) body.put("done", done)
        request(base, "POST", "/api/tasks/${encode(id)}/toggle", body)
    }

    fun people(base: String, projectId: String): List<Partner> =
        array(request(base, "GET", "/api/projects/${encode(projectId)}/people")).map(::partner)

    fun deleteTask(base: String, id: String) {
        request(base, "DELETE", "/api/tasks/${encode(id)}")
    }

    fun createHabit(base: String, title: String, projectId: String?, categoryId: String?, priority: Int = 0, notes: String? = null, repeat: String? = null, remindAt: String? = null, remindEarly: Int? = null, id: String? = null, doneWhen: String = "anyone", icon: String? = null): HabitItem {
        val body = habitBody(title, projectId, categoryId, priority, notes, repeat, remindAt, remindEarly, doneWhen)
        if (id != null) body.put("id", id)
        if (icon != null) body.put("icon", icon)
        return habit(JSONObject(request(base, "POST", "/api/habits", body)))
    }

    fun updateHabit(base: String, id: String, title: String, projectId: String?, categoryId: String?, priority: Int = 0, notes: String? = null, repeat: String? = null, remindAt: String? = null, remindEarly: Int? = null, doneWhen: String? = null, icon: String? = null, setIcon: Boolean = false): HabitItem {
        val body = habitBody(title, projectId, categoryId, priority, notes, repeat, remindAt, remindEarly, doneWhen)
        if (setIcon) body.put("icon", icon ?: JSONObject.NULL)
        return habit(JSONObject(request(base, "PATCH", "/api/habits/${encode(id)}${query("today" to deviceToday())}", body)))
    }

    fun archiveHabit(base: String, id: String, archived: Boolean): HabitItem =
        habit(JSONObject(request(base, "PATCH", "/api/habits/${encode(id)}${query("today" to deviceToday())}", JSONObject().put("archived", archived))))

    fun toggleHabit(base: String, id: String, day: String = deviceToday(), done: Boolean? = null, count: Int? = null) {
        val body = JSONObject().put("day", day)
        if (count != null) body.put("count", count)
        if (done != null) body.put("done", done)
        request(base, "POST", "/api/habits/${encode(id)}/toggle", body)
    }

    fun markHabitDone(base: String, id: String, day: String) {
        request(base, "POST", "/api/habits/${encode(id)}/done", JSONObject().put("day", day))
    }

    fun deleteHabit(base: String, id: String) {
        request(base, "DELETE", "/api/habits/${encode(id)}")
    }

    fun widget(base: String, date: String, groupBy: Boolean = false): WidgetPayload {
        val json = JSONObject(request(base, "GET", "/api/widget${query("date" to date, "groupBy" to groupBy.toString())}"))
        val tasks = array(json.getJSONArray("tasks").toString()).map {
            WidgetTask(
                id = it.getString("id"),
                title = it.getString("title"),
                dueOn = it.optStringOrNull("dueOn"),
                overdue = it.optBoolean("overdue"),
                project = it.optString("project"),
                category = it.optString("category"),
                color = it.optString("color"),
                done = it.optBoolean("done"),
                subtaskChecks = it.optJSONArray("subtaskChecks")?.let { checks ->
                    List(checks.length()) { index -> checks.optBoolean(index) }
                },
            )
        }
        val habits = array(json.getJSONArray("habits").toString()).map {
            WidgetHabit(
                countToday = it.optInt("countToday"),
                dailyTarget = it.optInt("dailyTarget", 1),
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

    class ApiException(val code: Int, message: String) : IOException(message)

    fun isUnavailable(error: Exception): Boolean = when (error) {
        is ApiException -> error.code == 408 || error.code == 429 || error.code in 500..599
        is IOException -> true
        else -> false
    }

    private fun taskBody(title: String, projectId: String?, categoryId: String?, dueOn: String?, priority: Int, notes: String?, repeat: String?, remindAt: String?, remindEarly: Int?, id: String? = null, parentId: String? = null, assigneeId: String? = null, startOn: String? = null, doneWhen: String? = "anyone", milestoneId: String? = null): JSONObject {
        val body = JSONObject()
            .put("title", title)
            .put("projectId", projectId ?: JSONObject.NULL)
            .put("milestoneId", milestoneId ?: JSONObject.NULL)
            .put("categoryId", categoryId ?: JSONObject.NULL)
            .put("dueOn", dueOn ?: JSONObject.NULL)
            .put("priority", priority)
            .put("notes", notes ?: JSONObject.NULL)
            .put("repeat", repeat ?: JSONObject.NULL)
            .put("remindAt", remindAt ?: JSONObject.NULL)
            .put("remindEarly", remindEarly ?: JSONObject.NULL)
        if (doneWhen != null) body.put("doneWhen", doneWhen)
        if (id != null) body.put("id", id)
        if (parentId != null) body.put("parentId", parentId)
        if (assigneeId != null) body.put("assigneeId", assigneeId)
        if (startOn != null) body.put("startOn", startOn)
        return body
    }

    private fun habitBody(title: String, projectId: String?, categoryId: String?, priority: Int, notes: String?, repeat: String?, remindAt: String?, remindEarly: Int?, doneWhen: String? = "anyone"): JSONObject {
        val body = JSONObject()
            .put("title", title)
            .put("projectId", projectId ?: JSONObject.NULL)
            .put("categoryId", categoryId ?: JSONObject.NULL)
            .put("priority", priority)
            .put("notes", notes ?: JSONObject.NULL)
            .put("repeat", repeat ?: "daily")
            .put("remindAt", remindAt ?: JSONObject.NULL)
            .put("remindEarly", remindEarly ?: JSONObject.NULL)
        if (doneWhen != null) body.put("doneWhen", doneWhen)
        return body
    }

    private fun request(base: String, method: String, path: String, body: JSONObject? = null, token: String? = session): String {
        val connection = URL(base.trimEnd('/') + path).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = method
            connection.connectTimeout = 4000
            connection.readTimeout = 10000
            connection.setRequestProperty("accept", "application/json")
            if (!token.isNullOrBlank()) connection.setRequestProperty("authorization", "Bearer $token")
            if (body != null) {
                connection.doOutput = true
                connection.setRequestProperty("content-type", "application/json")
                connection.outputStream.use { it.write(body.toString().toByteArray()) }
            }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                val message = runCatching { JSONObject(text).optString("error") }.getOrNull()?.ifBlank { null }
                throw ApiException(
                    code,
                    message ?: when (code) {
                        404 -> "This Tasko server needs an update for accounts."
                        413 -> "That photo is too large."
                        else -> "Can't reach Tasko."
                    },
                )
            }
            return text
        } catch (error: ApiException) {
            throw error
        } catch (error: IOException) {
            throw IOException("Can't reach Tasko.", error)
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
        json.optBoolean("mine", true),
        json.optString("icon").takeIf { it.isNotBlank() && it != "null" },
    )

    private fun category(json: JSONObject) = Category(json.getString("id"), json.getString("name"), json.getString("color"))

    private fun milestoneRef(json: JSONObject) = MilestoneRef(
        json.getString("id"),
        json.getString("name"),
        json.optStringOrNull("dueOn"),
        json.optInt("position", 0),
    )

    private fun milestone(json: JSONObject) = Milestone(
        id = json.getString("id"),
        name = json.getString("name"),
        dueOn = json.optStringOrNull("dueOn"),
        position = json.optInt("position", 0),
        projectId = json.getString("projectId"),
        complete = json.optBoolean("complete"),
        current = json.optBoolean("current"),
        behind = json.optBoolean("behind"),
        open = json.optInt("open"),
        done = json.optInt("done"),
        total = json.optInt("total"),
    )

    private fun accountBody(username: String?, email: String?, password: String?, displayName: String?, avatarJpeg: String?): JSONObject {
        val body = JSONObject()
        if (username != null) body.put("username", username)
        if (email != null) body.put("email", email)
        if (password != null) body.put("password", password)
        body.put("displayName", displayName?.ifBlank { null } ?: JSONObject.NULL)
        body.put("avatar", avatarField(avatarJpeg))
        return body
    }

    private fun avatarField(value: String?): Any {
        if (value.isNullOrBlank()) return JSONObject.NULL
        val payload = value.substringAfter("base64,", value)
        return if (value.startsWith("data:")) value else "data:image/jpeg;base64,$payload"
    }

    private fun session(json: JSONObject, token: String) = AccountSession(
        token = token,
        username = json.getString("username"),
        email = json.getString("email"),
        displayName = json.optStringOrNull("displayName"),
        avatar = json.optStringOrNull("avatar"),
        name = json.getString("name"),
    )

    private fun task(json: JSONObject): TaskItem = TaskItem(
        id = json.getString("id"),
        title = json.getString("title"),
        dueOn = json.optStringOrNull("dueOn"),
        startOn = json.optStringOrNull("startOn"),
        done = json.optBoolean("done"),
        wontDo = json.optBoolean("wontDo"),
        doneWhen = json.optString("doneWhen", "anyone"),
        project = json.optJSONObject("project")?.let(::project),
        milestone = json.optJSONObject("milestone")?.let(::milestoneRef),
        category = json.optJSONObject("category")?.let(::category),
        priority = json.optInt("priority", 0),
        notes = json.optStringOrNull("notes"),
        repeat = json.optStringOrNull("repeat"),
        remindAt = json.optStringOrNull("remindAt"),
        dayTimes = json.optJSONObject("dayTimes")?.let { times ->
            times.keys().asSequence().associateWith { times.getString(it) }
        }.orEmpty(),
        remindEarly = if (json.isNull("remindEarly")) null else json.optInt("remindEarly"),
        assignee = json.optJSONObject("assignee")?.let(::partner),
        partners = json.optJSONArray("partners")?.let { list -> List(list.length()) { partner(list.getJSONObject(it)) } } ?: emptyList(),
        subtasks = json.optJSONArray("subtasks")?.let { list -> List(list.length()) { task(list.getJSONObject(it)) } } ?: emptyList(),
        checkedByMe = if (json.isNull("checkedByMe")) null else json.optBoolean("checkedByMe"),
        position = json.optInt("position", 0),
    )

    private fun habit(json: JSONObject) = HabitItem(
        id = json.getString("id"),
        title = json.getString("title"),
        doneToday = json.optBoolean("doneToday"),
        countToday = json.optInt("countToday"),
        calendarCounts = json.optJSONObject("calendarCounts")?.let { counts ->
            counts.keys().asSequence().associateWith { counts.getInt(it) }
        },
        doneWhen = json.optString("doneWhen", "anyone"),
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
        dayTimes = json.optJSONObject("dayTimes")?.let { times ->
            times.keys().asSequence().associateWith { times.getString(it) }
        }.orEmpty(),
        remindEarly = if (json.isNull("remindEarly")) null else json.optInt("remindEarly"),
        position = json.optInt("position", 0),
        mine = json.optBoolean("mine", true),
        partners = json.optJSONArray("partners")?.let { list -> List(list.length()) { partner(list.getJSONObject(it)) } } ?: emptyList(),
        checkedByMe = if (json.isNull("checkedByMe")) null else json.optBoolean("checkedByMe"),
        icon = json.optStringOrNull("icon"),
    )

    private fun partner(json: JSONObject) = Partner(
        id = json.getString("id"),
        username = json.getString("username"),
        name = json.optString("name", json.getString("username")),
        doneToday = json.optBoolean("doneToday"),
        streak = json.optInt("streak", 0),
        removable = json.optBoolean("removable"),
        viaGroup = json.optBoolean("viaGroup"),
        hasAvatar = json.optBoolean("hasAvatar"),
    )

    private fun activityEvent(json: JSONObject) = ActivityEvent(
        id = json.getString("id"),
        kind = json.getString("kind"),
        body = json.optStringOrNull("body"),
        createdAt = json.optLong("createdAt", 0),
        taskId = json.optStringOrNull("taskId"),
        habitId = json.optStringOrNull("habitId"),
        projectId = json.optStringOrNull("projectId"),
        title = json.optStringOrNull("title"),
        actor = json.optJSONObject("actor")?.let(::partner) ?: Partner("", "", "Someone"),
    )

    private fun JSONObject.optStringOrNull(key: String): String? = if (isNull(key)) null else optString(key)

    fun readTask(json: JSONObject) = task(json)
    fun readHabit(json: JSONObject) = habit(json)
    fun readProject(json: JSONObject) = project(json)
    fun readMilestone(json: JSONObject) = milestone(json)
    fun readCategory(json: JSONObject) = category(json)

    fun writeTask(task: TaskItem): JSONObject = JSONObject()
        .put("id", task.id)
        .put("title", task.title)
        .put("dueOn", task.dueOn ?: JSONObject.NULL)
        .put("startOn", task.startOn ?: JSONObject.NULL)
        .put("done", task.done)
        .put("checkedByMe", task.checkedByMe ?: JSONObject.NULL)
        .put("wontDo", task.wontDo)
        .put("doneWhen", task.doneWhen)
        .put("project", task.project?.let(::writeProject) ?: JSONObject.NULL)
        .put("milestone", task.milestone?.let(::writeMilestoneRef) ?: JSONObject.NULL)
        .put("category", task.category?.let(::writeCategory) ?: JSONObject.NULL)
        .put("priority", task.priority)
        .put("notes", task.notes ?: JSONObject.NULL)
        .put("repeat", task.repeat ?: JSONObject.NULL)
        .put("dayTimes", JSONObject(task.dayTimes))
        .put("remindAt", task.remindAt ?: JSONObject.NULL)
        .put("remindEarly", task.remindEarly ?: JSONObject.NULL)
        .put("assignee", task.assignee?.let(::writePartner) ?: JSONObject.NULL)
        .put("partners", org.json.JSONArray(task.partners.map { writePartner(it) }))
        .put("subtasks", org.json.JSONArray(task.subtasks.map { writeTask(it) }))
        .put("position", task.position)

    fun writeHabit(habit: HabitItem): JSONObject = JSONObject()
        .put("id", habit.id)
        .put("title", habit.title)
        .put("doneToday", habit.doneToday)
        .put("countToday", habit.countToday)
        .put("calendarCounts", habit.calendarCounts?.let { JSONObject(it) })
        .put("checkedByMe", habit.checkedByMe ?: JSONObject.NULL)
        .put("icon", habit.icon ?: JSONObject.NULL)
        .put("doneWhen", habit.doneWhen)
        .put("project", habit.project?.let(::writeProject) ?: JSONObject.NULL)
        .put("category", habit.category?.let(::writeCategory) ?: JSONObject.NULL)
        .put("streak", habit.streak)
        .put("total", habit.total)
        .put("best", habit.best)
        .put("archived", habit.archived)
        .put("createdAt", habit.createdAt)
        .put("priority", habit.priority)
        .put("notes", habit.notes ?: JSONObject.NULL)
        .put("repeat", habit.repeat ?: JSONObject.NULL)
        .put("dayTimes", JSONObject(habit.dayTimes))
        .put("remindAt", habit.remindAt ?: JSONObject.NULL)
        .put("remindEarly", habit.remindEarly ?: JSONObject.NULL)
        .put("position", habit.position)
        .put("mine", habit.mine)
        .put("partners", org.json.JSONArray(habit.partners.map { writePartner(it) }))

    fun writeProject(project: Project) = JSONObject()
        .put("id", project.id)
        .put("name", project.name)
        .put("kind", project.kind)
        .put("color", project.color)
        .put("position", project.position)
        .put("mine", project.mine)
        .put("icon", project.icon ?: JSONObject.NULL)

    fun writeMilestone(item: Milestone) = JSONObject()
        .put("id", item.id)
        .put("name", item.name)
        .put("dueOn", item.dueOn ?: JSONObject.NULL)
        .put("position", item.position)
        .put("projectId", item.projectId)
        .put("complete", item.complete)
        .put("current", item.current)
        .put("behind", item.behind)
        .put("open", item.open)
        .put("done", item.done)
        .put("total", item.total)

    private fun writeMilestoneRef(item: MilestoneRef) = JSONObject()
        .put("id", item.id)
        .put("name", item.name)
        .put("dueOn", item.dueOn ?: JSONObject.NULL)
        .put("position", item.position)

    fun writeCategory(category: Category) = JSONObject()
        .put("id", category.id)
        .put("name", category.name)
        .put("color", category.color)

    private fun writePartner(partner: Partner) = JSONObject()
        .put("id", partner.id)
        .put("username", partner.username)
        .put("name", partner.name)
        .put("doneToday", partner.doneToday)
        .put("streak", partner.streak)
        .put("removable", partner.removable)
        .put("viaGroup", partner.viaGroup)
        .put("hasAvatar", partner.hasAvatar)
}
