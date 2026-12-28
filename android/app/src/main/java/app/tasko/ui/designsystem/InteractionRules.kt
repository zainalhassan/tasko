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
