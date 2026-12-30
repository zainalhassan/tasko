package app.tasko.data

data class Partner(
    val id: String,
    val username: String,
    val name: String,
    val doneToday: Boolean = false,
    val streak: Int = 0,
    val removable: Boolean = false,
    val viaGroup: Boolean = false,
    val hasAvatar: Boolean = false,
)

data class Project(
    val id: String,
    val name: String,
    val kind: String = "task",
    val color: String = "#6B6560",
    val position: Int = 0,
    val mine: Boolean = true,
    val icon: String? = null,
)

data class MilestoneRef(
    val id: String,
    val name: String,
    val dueOn: String? = null,
    val position: Int = 0,
)

data class Milestone(
    val id: String,
    val name: String,
    val dueOn: String? = null,
    val position: Int = 0,
    val projectId: String,
    val complete: Boolean = false,
    val current: Boolean = false,
    val behind: Boolean = false,
    val open: Int = 0,
    val done: Int = 0,
    val total: Int = 0,
) {
    fun ref() = MilestoneRef(id, name, dueOn, position)
}

data class Category(val id: String, val name: String, val color: String)

data class AccountSession(
    val token: String,
    val username: String,
    val email: String,
    val displayName: String?,
    val avatar: String?,
    val name: String,
)

data class TaskItem(
    val id: String,
    val title: String,
    val dueOn: String?,
    val startOn: String? = null,
    val done: Boolean,
    val wontDo: Boolean = false,
    val doneWhen: String = "anyone",
    val project: Project?,
    val milestone: MilestoneRef? = null,
    val category: Category?,
    val priority: Int = 0,
    val notes: String? = null,
    val repeat: String? = null,
    val remindAt: String? = null,
    val dayTimes: Map<String, String> = emptyMap(),
    val remindEarly: Int? = null,
    val assignee: Partner? = null,
    val partners: List<Partner> = emptyList(),
    val subtasks: List<TaskItem> = emptyList(),
    val position: Int = 0,
    val checkedByMe: Boolean? = null,
) {
    val checked get() = if (doneWhen == "anyone") done else checkedByMe ?: done

    fun withCheck(value: Boolean) = copy(
        done = value && (doneWhen != "everyone" || partners.all { it.doneToday }),
        checkedByMe = value,
        partners = if (doneWhen == "anyone" && !value) partners.map { it.copy(doneToday = false) } else partners,
    )
}

data class HabitItem(
    val id: String,
    val title: String,
    val doneToday: Boolean,
    val doneWhen: String = "anyone",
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
    val dayTimes: Map<String, String> = emptyMap(),
    val remindEarly: Int? = null,
    val position: Int = 0,
    val mine: Boolean = true,
    val partners: List<Partner> = emptyList(),
    val checkedByMe: Boolean? = null,
    val icon: String? = null,
    val countToday: Int = 0,
    val calendarCounts: Map<String, Int>? = null,
) {
    val dailyTarget get() = if (repeat == "daily:2") 2 else 1
    val progressCount get() = if (checked) dailyTarget else countToday.coerceIn(0, dailyTarget)
    val checked get() = if (doneWhen == "anyone") doneToday else checkedByMe ?: doneToday

    fun withCount(count: Int) = withCheck(count >= dailyTarget).copy(countToday = count)

    fun withCheck(value: Boolean): HabitItem {
        val before = checkedByMe ?: checked
        val change = (if (value) 1 else 0) - (if (before) 1 else 0)
        return copy(
            countToday = if (value) dailyTarget else 0,
            doneToday = value && (doneWhen != "everyone" || partners.all { it.doneToday }),
            checkedByMe = value,
            partners = if (doneWhen == "anyone" && !value) partners.map { it.copy(doneToday = false) } else partners,
            total = (total + change).coerceAtLeast(0),
            streak = (streak + change).coerceAtLeast(0),
        )
    }
}

data class WidgetTask(
    val id: String,
    val title: String,
    val dueOn: String?,
    val overdue: Boolean,
    val project: String,
    val category: String,
    val color: String,
    val done: Boolean = false,
    val subtaskChecks: List<Boolean>? = null,
)

data class WidgetHabit(
    val id: String,
    val countToday: Int = 0,
    val dailyTarget: Int = 1,
    val title: String,
    val done: Boolean,
    val project: String,
    val category: String,
    val color: String,
)

data class WidgetPayload(val date: String, val tasks: List<WidgetTask>, val habits: List<WidgetHabit>)

data class SearchHit(val tasks: List<TaskItem> = emptyList(), val habits: List<HabitItem> = emptyList())

data class StatsDay(val day: String, val count: Int)

data class HabitStats(
    val id: String,
    val title: String,
    val streak: Int,
    val best: Int,
    val total: Int,
    val days: List<String>,
    val archived: Boolean = false,
)

data class StatsPayload(
    val today: String,
    val days: List<StatsDay>,
    val open: Int,
    val overdue: Int,
    val habits: List<HabitStats>,
    val period: String = "",
)

data class ActivityEvent(
    val id: String,
    val kind: String,
    val body: String? = null,
    val createdAt: Long = 0,
    val taskId: String? = null,
    val habitId: String? = null,
    val projectId: String? = null,
    val title: String? = null,
    val actor: Partner = Partner("", "", "Someone"),
)

val categoryColors = listOf("#C05638", "#31436F", "#2F6A4E", "#8A4B3C", "#5C4A78", "#8A6A2A", "#3E5C68", "#6E655C")
