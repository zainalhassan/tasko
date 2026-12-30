package app.tasko.ui

import app.tasko.data.HabitItem
import app.tasko.data.TaskItem
import org.junit.Assert.*
import org.junit.Test

class DayAgendaTest {
    private val day = "2026-12-30"
    private val walk = HabitItem("walk", "Walk", false, project = null, category = null, remindAt = "09:00",
        dayTimes = mapOf(day to "12:15"))
    private val task = TaskItem("plan", "Plan", day, done = false, project = null, category = null, remindAt = "11:00")

    @Test fun timesApplyOnceAndUntimedComeLast() {
        val rows = agendaEntries(day, day, "day", listOf(task.copy(id = "free", remindAt = null), task), listOf(walk))
        assertEquals(listOf("plan", "walk", "free"), rows.map { it.id })
        assertEquals("12:15", rows[1].clock)
        assertEquals("09:00", agendaEntries("2026-12-31", day, "habits", listOf(task), listOf(walk)).single().clock)
        assertEquals("plan", agendaEntries(day, day, "tasks", listOf(task), listOf(walk)).single().id)
    }

    @Test fun snappingStaysOnSelectedDay() {
        assertEquals("00:00", agendaClock(snapAgendaTime(-90f)))
        assertEquals("23:45", agendaClock(snapAgendaTime(1440f)))
        assertEquals("13:15", agendaClock(snapAgendaTime(790f)))
    }

    @Test fun summarySeparatesRemainingActivitiesAtTheCurrentMinute() {
        val rows = agendaEntries(day, day, "day", listOf(task, task.copy(id = "free", remindAt = null),
            task.copy(id = "finished", done = true, remindAt = "08:00")), listOf(walk))
        assertEquals(AgendaSummary(735, 1, 1, 1, 1, rows[2]), agendaSummary(rows, 735))
        assertEquals(2, agendaSummary(rows, 0).upcoming)
        assertEquals(2, agendaSummary(rows, 1440).late)
        assertNull(agendaSummary(rows, 736).next)
        assertNull(agendaSummary(emptyList(), 600).next)
    }
}
