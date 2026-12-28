package app.tasko.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.tasko.data.HabitItem
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
internal fun HabitHistory(model: TaskoModel, habit: HabitItem, day: String, colors: TaskoColors) {
    var month by remember(habit.id) { mutableStateOf(day.take(7)) }
    var counts by remember(habit.id) { mutableStateOf<Map<String, Int>?>(null) }
    var failed by remember(habit.id) { mutableStateOf(false) }
    var retry by remember(habit.id) { mutableIntStateOf(0) }
    var saving by remember(habit.id) { mutableStateOf(false) }
    var error by remember(habit.id) { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val created = remember(habit.createdAt, day) {
        if (habit.createdAt > 0) Instant.ofEpochMilli(habit.createdAt).atZone(ZoneId.systemDefault()).toLocalDate().toString() else day
    }
    LaunchedEffect(habit.id, day, retry) {
        failed = false
        try {
            counts = model.habitCounts(habit.id)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            failed = true
        }
    }
    fun move(delta: Int) { month = minOf(shiftMonth(month, delta), day.take(7)) }
    val reduce = prefersReducedMotion()
    Column(Modifier.padding(top = 16.dp).fillMaxWidth().paper(colors).flick { move(it) }.padding(10.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            val label = remember(month) { LocalDate.parse("$month-01").format(DateTimeFormatter.ofPattern("MMMM yyyy")) }
            Text(label, color = colors.ink, style = TaskoTypography.titleMedium,
                modifier = Modifier.weight(1f).padding(start = 6.dp).semantics { heading() })
            for (delta in listOf(-1, 1)) {
                val enabled = delta < 0 || month < day.take(7)
                IconButton(onClick = { move(delta) }, enabled = enabled,
                    modifier = Modifier.size(48.dp).semantics { contentDescription = if (delta < 0) "Previous month" else "Next month" }) {
                    Text(if (delta < 0) "‹" else "›", fontSize = 24.sp, color = if (enabled) colors.ink else colors.faint)
                }
            }
        }
        if (month == day.take(7)) {
            Text("Today  ·  ${habit.progressCount} of ${habit.dailyTarget}",
                style = TaskoTypography.bodyMedium, color = colors.habit,
                modifier = Modifier.padding(start = 6.dp, bottom = 6.dp).semantics { liveRegion = LiveRegionMode.Polite })
        }
        when {
            failed -> BoardStatus("Past check-ins unavailable.", colors) { retry++ }
            counts == null -> BoardStatus("Loading history…", colors)
        }
        error?.let { BoardStatus(it, colors) }
        Row(Modifier.fillMaxWidth().clearAndSetSemantics {}) {
            "MTWTFSS".forEach { Text(it.toString(), color = colors.muted, style = TaskoTypography.bodySmall,
                modifier = Modifier.weight(1f), textAlign = TextAlign.Center) }
        }
        AnimatedContent(month, transitionSpec = {
            if (reduce) EnterTransition.None togetherWith ExitTransition.None else TaskoMotion.pageChange(targetState > initialState)
        }, label = "Habit month") { shown ->
            val weeks = remember(shown) { monthCells(shown).chunked(7) }
            Column {
                for (week in weeks) Row(Modifier.fillMaxWidth()) {
                    for (date in week) {
                        if (date == null) {
                            Spacer(Modifier.weight(1f))
                            continue
                        }
                        val target = habit.dailyTarget
                        val cell = habitDay(habit, date, day, created, counts)
                        val count = cell.count ?: 0
                        val done = count >= target
                        val missed = cell.missed
                        val editable = !saving && shown == month && cell.editable && !(habit.archived && date == day)
                        val fill = when {
                            done -> colors.habit
                            count > 0 -> colors.habit.copy(alpha = .22f)
                            missed -> colors.high.copy(alpha = .14f)
                            else -> Color.Transparent
                        }
                        val surface = if (reduce || !cell.editable) fill else animateColorAsState(
                            fill, tween(TaskoMotion.Change), label = "Day check-in",
                        ).value
                        val description = remember(date) { LocalDate.parse(date).format(DateTimeFormatter.ofPattern("EEEE d MMMM yyyy")) }
                        Box(Modifier.weight(1f).heightIn(min = 48.dp).clip(CircleShape)
                            .semantics {
                                contentDescription = description
                                stateDescription = when {
                                    cell.upcoming -> "Upcoming"
                                    cell.count == null -> "History unavailable"
                                    missed -> "Missed"
                                    else -> "$count of $target check-ins"
                                }
                            }.clickable(enabled = editable, role = Role.Button, onClickLabel = if (done) "Clear check-ins" else "Check in") {
                                if (saving) return@clickable
                                val next = if (done) 0 else count + 1
                                val previous = counts
                                if (previous != null) counts = previous + (date to next)
                                saving = true
                                error = null
                                scope.launch {
                                    try {
                                        error = model.toggleHabitOn(habit.id, date, next)
                                        if (error != null) counts = previous
                                    } finally {
                                        saving = false
                                    }
                                }
                            }, contentAlignment = Alignment.Center) {
                            Box(Modifier.sizeIn(minWidth = 34.dp, minHeight = 34.dp)
                                .then(if (date == day) Modifier.border(1.5.dp, colors.habit, CircleShape) else Modifier)
                                .background(surface, CircleShape), contentAlignment = Alignment.Center) {
                                Text(date.takeLast(2).toInt().toString(), fontFamily = TaskoFont, fontSize = 13.sp,
                                    fontWeight = if (date == day || done) FontWeight.Bold else FontWeight.Normal,
                                    color = if (done) onPaint(colors.habit) else if (date > day) colors.faint else colors.ink,
                                    modifier = Modifier.clearAndSetSemantics {})
                            }
                        }
                    }
                }
            }
        }
    }
}
