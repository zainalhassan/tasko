package app.tasko.ui

import app.tasko.data.TaskItem
import org.junit.Assert.assertEquals
import org.junit.Test

class BrowseRulesTest {
    private val day = "2026-12-28"
    private fun task(id: String, due: String? = day) =
        TaskItem(id, id, due, done = false, project = null, category = null)

    @Test fun scheduleCountsOnlyVisibleDatesAcrossNewYear() {
        val today = task("today")
        val last = task("last", "2027-01-26")
        val excluded = listOf(task("later", "2027-01-27"), task("late", "2026-12-27"),
            task("anytime", null), task("done").copy(done = true), task("skip").copy(wontDo = true))
        val deferred = task("start", null).copy(startOn = "2027-01-01")
        val result = scheduledTasks(excluded + last + today,
            listOf(deferred, task("outside").copy(startOn = "2027-02-12")), day)
        assertEquals(listOf(today, deferred, last), result.values.flatten())
    }

    @Test fun subtaskSearchOpensItsOwnerById() {
        val child = task("child")
        val parent = task("parent").copy(subtasks = listOf(child))
        val roster = listOf(task("other"), parent)
        assertEquals(parent, editorTarget(child.id, roster))
        assertEquals(parent, editorTarget(parent.id, roster))
        assertEquals(null, editorTarget("missing", roster))
    }
}
