package app.tasko.ui

import kotlin.math.abs
import kotlin.math.sign

/** Input and output distances are in pixels. Travel past the threshold has diminishing returns. */
internal class SwipeTravel(width: Float, density: Float) {
    val threshold = minOf(width * .4f, 112f * density)

    fun armed(distance: Float) = threshold > 0f && abs(distance) >= threshold

    fun offset(distance: Float): Float {
        if (!armed(distance)) return distance
        val extra = abs(distance) - threshold
        return sign(distance) * (threshold + threshold * .4f * extra / (threshold + extra))
    }

    fun release(distance: Float, cancelled: Boolean): Int =
        if (cancelled || !armed(distance)) 0 else sign(distance).toInt()
}

/** Work on the complete roster, independent of the active project filter. */
internal fun lastDueTask(day: String, taskId: String, open: List<app.tasko.data.TaskItem>): Boolean {
    val last = open.singleOrNull { it.dueOn != null && it.dueOn <= day }
    return last?.id == taskId && last.dueOn == day && !last.checked
}

internal enum class BoardBack { PROJECT, COMPLETED, ARCHIVED, SYSTEM }

internal fun boardBack(projectDetail: Boolean, completed: Boolean, archived: Boolean): BoardBack = when {
    completed -> BoardBack.COMPLETED
    archived -> BoardBack.ARCHIVED
    projectDetail -> BoardBack.PROJECT
    else -> BoardBack.SYSTEM
}

internal fun systemEdge(x: Float, width: Int, left: Int, right: Int) =
    x < left || x >= width - right

internal fun dayStep(distance: Float, speed: Float, threshold: Float, slop: Float): Int = when {
    abs(distance) < slop -> 0
    abs(distance) >= threshold || speed * sign(distance) >= 900f -> -sign(distance).toInt()
    else -> 0
}

// Grouped boards sort open rows first, then checked rows, retaining position in each set.
internal fun changesGroupPosition(task: app.tasko.data.TaskItem, due: List<app.tasko.data.TaskItem>): Boolean {
    val group = due.filter { it.project?.id == task.project?.id && !it.wontDo }
    val before = group.indexOfFirst { it.id == task.id }
    if (before < 0) return false
    val after = group.count { other ->
        other.id != task.id && (!other.done || other.position < task.position ||
            (other.position == task.position && other.title.lowercase() < task.title.lowercase()))
    }
    return before != after
}
