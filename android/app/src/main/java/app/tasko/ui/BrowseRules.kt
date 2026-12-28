package app.tasko.ui

import app.tasko.data.TaskItem
import java.time.LocalDate

internal fun scheduledTasks(open: List<TaskItem>, deferred: List<TaskItem>, day: String): Map<String, List<TaskItem>> {
    val end = LocalDate.parse(day).plusDays(30).toString()
    val groups = sortedMapOf<String, MutableList<TaskItem>>()
    fun add(item: TaskItem, date: String?) {
        if (!item.done && !item.wontDo && date != null && date >= day && date < end) {
            groups.getOrPut(date) { mutableListOf() }.add(item)
        }
    }
    open.forEach { add(it, it.dueOn) }
    deferred.forEach { add(it, it.startOn) }
    val order = compareBy<TaskItem> { it.priority }.thenBy { it.title.lowercase() }
    groups.values.forEach { it.sortWith(order) }
    return groups
}

internal fun editorTarget(id: String, roster: List<TaskItem>): TaskItem? =
    roster.firstOrNull { task -> task.id == id || task.subtasks.any { it.id == id } }
