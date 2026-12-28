package app.tasko.ui

import app.tasko.data.HabitItem
import app.tasko.data.occursOn

internal data class HabitDay(val count: Int?, val missed: Boolean, val upcoming: Boolean) {
    val editable get() = !upcoming && count != null
}

internal fun habitDay(
    habit: HabitItem, date: String, today: String, created: String, history: Map<String, Int>?,
): HabitDay {
    if (date > today) return HabitDay(null, missed = false, upcoming = true)
    if (date == today) return HabitDay(habit.progressCount, missed = false, upcoming = false)
    if (history == null) return HabitDay(null, missed = false, upcoming = false)
    val count = history[date] ?: 0
    return HabitDay(count, count == 0 && date >= created && occursOn(habit.repeat, date), upcoming = false)
}
