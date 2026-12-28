package app.tasko.ui

import app.tasko.data.HabitItem
import org.junit.Assert.*
import org.junit.Test

class HabitDayTest {
    private val habit = HabitItem("walk", "Walk", false, project = null, category = null,
        repeat = "daily:2", countToday = 1)
    private val today = "2026-12-28"
    private val created = "2026-12-01"

    @Test fun offlineHistoryIsUnknownAndTodayIsStillEditable() {
        val unknown = habitDay(habit, "2026-12-27", today, created, null)
        assertFalse(unknown.missed)
        assertFalse(unknown.editable)
        assertNull(unknown.count)
        val current = habitDay(habit, today, today, created, null)
        assertTrue(current.editable)
        assertEquals(1, current.count)
    }

    @Test fun partialAndUnscheduledDaysAreNotMisses() {
        val sunday = "2026-12-27"
        assertTrue(habitDay(habit, sunday, today, created, emptyMap()).missed)
        assertFalse(habitDay(habit, sunday, today, created, mapOf(sunday to 1)).missed)
        assertFalse(habitDay(habit.copy(repeat = "weekdays"), sunday, today, created, emptyMap()).missed)
        assertFalse(habitDay(habit, "2026-11-30", today, created, emptyMap()).missed)
        assertFalse(habitDay(habit, "2026-12-29", today, created, emptyMap()).editable)
    }
}
