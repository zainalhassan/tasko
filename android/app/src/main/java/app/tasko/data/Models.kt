package app.tasko.data

data class Project(
    val id: String,
    val name: String,
    val kind: String = "task",
    val color: String = "#6B6560",
    val position: Int = 0,
)

data class Category(val id: String, val name: String, val color: String)

data class TaskItem(
    val id: String,
    val title: String,
    val dueOn: String?,
    val done: Boolean,
    val project: Project?,
    val category: Category?,
    val priority: Int = 0,
    val notes: String? = null,
    val repeat: String? = null,
    val remindAt: String? = null,
    val remindEarly: Int? = null,
)

data class HabitItem(
    val id: String,
    val title: String,
    val doneToday: Boolean,
    val project: Project?,
    val category: Category?,
    val streak: Int = 0,
    val total: Int = 0,
    val best: Int = 0,
    val archived: Boolean = false,
    val createdAt: Long = 0,
    val priority: Int = 0,
    val notes: String? = null,
    val repeat: String? = null,
    val remindAt: String? = null,
    val remindEarly: Int? = null,
    val position: Int = 0,
)

data class WidgetTask(
    val id: String,
    val title: String,
    val dueOn: String?,
    val overdue: Boolean,
    val project: String,
    val category: String,
    val color: String,
)

data class WidgetHabit(
    val id: String,
    val title: String,
    val done: Boolean,
    val project: String,
    val category: String,
    val color: String,
)

data class WidgetPayload(val date: String, val tasks: List<WidgetTask>, val habits: List<WidgetHabit>)

val categoryColors = listOf("#C4552A", "#2F5D9F", "#6B4C9A", "#A33B62", "#8A6A1F", "#3D6B45", "#2F6F78", "#6B6560")
