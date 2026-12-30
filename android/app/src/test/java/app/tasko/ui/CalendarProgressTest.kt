package app.tasko.ui

import app.tasko.data.HabitItem
import app.tasko.data.TaskItem
import org.junit.Assert.*
import org.junit.Test

class CalendarProgressTest {
    private val today = "2026-12-30"
    private val past = "2026-12-29"
    private val task = TaskItem("a", "Read", past, done = false, project = null, category = null)
    private val habit = HabitItem("b", "Walk", false, project = null, category = null,
        repeat = "daily:2", countToday = 1, calendarCounts = mapOf(past to 2))

    @Test fun countsUniqueScheduledItems() {
        val tasks = listOf(task, task, task.copy(id = "w", wontDo = true), task.copy(id = "u", dueOn = null))
        assertEquals(DateProgress(1, 0f, true), dateProgress(past, today, tasks, listOf(habit.copy(archived = true))))
        assertEquals(DateProgress(0, 0f, false), dateProgress(today, today, tasks, emptyList()))
    }

    @Test fun personalAndGroupCompletionDiffer() {
        val waiting = task.copy(doneWhen = "everyone", checkedByMe = true)
        assertTrue(dateProgress(past, today, listOf(waiting), emptyList()).overdue)
        assertEquals(1f, dateProgress(past, today, listOf(waiting.copy(doneWhen = "each")), emptyList()).fraction)
    }

    @Test fun combinesTasksWithPartialHabitsAndUsesActualHistory() {
        val tasks = listOf(task.copy(dueOn = today, done = true))
        assertEquals(.75f, dateProgress(today, today, tasks, listOf(habit)).fraction)
        assertEquals(1f, dateProgress(past, today, tasks, listOf(habit)).fraction)
        assertEquals(0f, dateProgress("2026-12-31", today, tasks, listOf(habit)).fraction)
        assertFalse(dateProgress(past, today, tasks, listOf(habit.copy(calendarCounts = null))).known)
        assertEquals(0, dateProgress("2026-12-27", today, tasks, listOf(habit.copy(repeat = "weekdays"))).total)
    }
}
