package app.tasko.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.tasko.data.HabitItem
import app.tasko.data.TaskItem
import app.tasko.data.occursOn
import java.time.Instant
import java.time.ZoneId

internal data class DateProgress(val total: Int, val earned: Float, val overdue: Boolean, val known: Boolean = true) {
    val fraction get() = if (total == 0) 0f else earned / total
    val label get() = when {
        total == 0 -> "Nothing scheduled"
        !known -> "$total scheduled, progress unavailable"
        else -> "${if (earned % 1f == 0f) earned.toInt().toString() else earned.toString()} of $total complete" +
            if (overdue) ", overdue" else ""
    }
}

// Each scheduled item contributes one unit, even when a habit takes multiple check-ins.
internal fun dateProgress(date: String, today: String, tasks: List<TaskItem>, habits: List<HabitItem>): DateProgress {
    val due = tasks.filter { !it.wontDo && (it.dueOn == date || (it.dueOn == null && date in it.dayTimes)) }.distinctBy { it.id }
    val finished = due.count { if (it.doneWhen == "each") it.checked else it.done }
    var total = due.size
    var earned = finished.toFloat()
    var known = true
    for (habit in habits) {
        if (habit.archived || !occursOn(habit.repeat, date)) continue
        val past = habit.calendarCounts?.get(date)
        if (date < today && past == null && habit.createdAt > 0 &&
            date < Instant.ofEpochMilli(habit.createdAt).atZone(ZoneId.systemDefault()).toLocalDate().toString()) continue
        total++
        if (date < today && habit.calendarCounts == null) known = false
        val count = when {
            date > today -> 0
            date < today -> past ?: 0
            habit.doneWhen == "everyone" && !habit.doneToday && habit.checked -> 0
            else -> habit.progressCount
        }
        earned += count.coerceIn(0, habit.dailyTarget).toFloat() / habit.dailyTarget
    }
    return DateProgress(total, earned, date < today && finished < due.size, known)
}

@Composable
internal fun CalendarNumber(
    number: Int, progress: DateProgress, selected: Boolean, ink: Color, colors: TaskoColors, reduce: Boolean,
    selectedBackground: Color = Color.Transparent,
) {
    val fraction by animateFloatAsState(progress.fraction,
        if (reduce) snap() else tween(TaskoMotion.Change, easing = TaskoMotion.Ease), label = "Day progress")
    val tone = when {
        selected -> Color.White
        progress.overdue -> colors.danger
        progress.fraction == 1f -> colors.complete
        else -> colors.accent
    }
    val track = when {
        selected -> Color.White.copy(alpha = .35f)
        progress.overdue -> colors.danger.copy(alpha = .55f)
        else -> colors.muted.copy(alpha = .32f)
    }
    val scale = LocalDensity.current.fontScale
    Box(Modifier.size(if (scale > 1.2f) 36.dp else 34.dp).background(selectedBackground, CircleShape).clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
        if (progress.total > 0 && progress.known) Canvas(Modifier.matchParentSize()) {
            val stroke = 3.dp.toPx()
            val diameter = size.minDimension - stroke
            drawCircle(track, diameter / 2, style = Stroke(stroke))
            if (fraction > 0f) drawArc(tone, -90f, fraction * 360f, false,
                topLeft = center - Offset(diameter / 2, diameter / 2), size = Size(diameter, diameter),
                style = Stroke(stroke, cap = StrokeCap.Round))
        }
        val textSize = (15f * scale.coerceAtMost(1.2f) / scale).sp
        Text(number.toString(), color = ink, style = TaskoTypography.labelLarge,
            fontSize = textSize, lineHeight = textSize * 1.2f, maxLines = 1)
    }
}
