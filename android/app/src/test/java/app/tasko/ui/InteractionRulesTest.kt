package app.tasko.ui

import app.tasko.data.TaskItem
import org.junit.Assert.*
import org.junit.Test

class InteractionRulesTest {
    private val travel = SwipeTravel(900f, 2f)
    private val day = "2026-12-28"
    private fun task(id: String, due: String? = day) =
        TaskItem(id, id, due, done = false, project = null, category = null)

    @Test fun groupedCompletionOnlyMovesWhenItsPositionChanges() {
        val a = task("a")
        val b = task("b").copy(position = 1)
        val c = task("c").copy(position = 2, done = true)
        assertTrue(changesGroupPosition(a, listOf(a, b, c)))
        assertFalse(changesGroupPosition(b, listOf(a, b, c)))
        assertTrue(changesGroupPosition(b, listOf(b, a.copy(done = true), c)))
        assertFalse(changesGroupPosition(a, listOf(a, b.copy(wontDo = true))))
        assertFalse(changesGroupPosition(a, listOf(a, b.copy(project = app.tasko.data.Project("p", "Other")))))
    }

    @Test fun thresholdRespectsDensityAndNarrowRows() {
        assertEquals(124f, travel.threshold, .001f)
        assertEquals(44f, SwipeTravel(200f, 2f).threshold, .001f)
    }

    @Test fun swipeOnlyRevealsAfterThreshold() {
        assertEquals(0, travel.reveal(0, 700f, cancelled = true))
        assertEquals(0, travel.reveal(0, -123f, cancelled = false))
        assertEquals(1, travel.reveal(0, 124f, cancelled = false))
        assertEquals(-1, travel.reveal(0, -124f, cancelled = false))
    }

    @Test fun reverseSwipeClosesWithoutOpeningTheOtherSide() {
        assertEquals(1, travel.reveal(1, -500f, cancelled = true))
        assertEquals(-1, travel.reveal(-1, 12f, cancelled = false))
        assertEquals(0, travel.reveal(1, -500f, cancelled = false))
        assertEquals(0, travel.reveal(-1, 500f, cancelled = false))
    }

    @Test fun remainingOverdueOrOtherProjectBlocksCelebration() {
        val last = task("last")
        assertFalse(lastDueTask(day, last.id, listOf(last, task("overdue", "2026-12-25"))))
        assertFalse(lastDueTask(day, last.id, listOf(last, task("another"))))
        assertFalse(lastDueTask(day, last.id, emptyList()))
    }

    @Test fun onlyLocalFinalCheckQualifies() {
        val last = task("last")
        assertTrue(lastDueTask(day, last.id, listOf(last, task("later", "2027-01-02"), task("inbox", null))))
        assertFalse(lastDueTask(day, "different", listOf(last)))
        assertFalse(lastDueTask(day, last.id, listOf(last.copy(doneWhen = "everyone", checkedByMe = true))))
        assertFalse(lastDueTask(day, last.id, listOf(task("last", "2026-12-25"))))
    }
}
