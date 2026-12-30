package app.tasko.ui

import android.app.TimePickerDialog
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.tasko.data.HabitItem
import app.tasko.data.TaskItem
import app.tasko.data.occursOn
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.util.Locale
import kotlin.math.roundToInt

internal fun agendaClock(minutes: Int) = String.format(Locale.ROOT, "%02d:%02d", minutes / 60, minutes % 60)
internal fun snapAgendaTime(minutes: Float) = (minutes / 15).roundToInt().coerceIn(0, 95) * 15
private fun countdown(minutes: Int) = when {
    minutes == 0 -> "now"
    minutes < 60 -> "in $minutes min"
    minutes % 60 == 0 -> "in ${minutes / 60}h"
    else -> "in ${minutes / 60}h ${minutes % 60}m"
}

private fun minuteNow() = LocalTime.now().toSecondOfDay() / 60

internal data class AgendaEntry(val date: String, val task: TaskItem? = null, val habit: HabitItem? = null) {
    val kind = if (task != null) "task" else "habit"
    val id = task?.id ?: requireNotNull(habit).id
    val title = task?.title ?: requireNotNull(habit).title
    val checked = task?.checked ?: requireNotNull(habit).checked
    val override = task?.dayTimes?.get(date) ?: habit?.dayTimes?.get(date)
    val clock = override ?: task?.remindAt ?: habit?.remindAt
    val minute = clock?.let { LocalTime.parse(it).toSecondOfDay() / 60 }
}

internal fun agendaEntries(date: String, today: String, filter: String, tasks: List<TaskItem>, habits: List<HabitItem>): List<AgendaEntry> {
    val rows = mutableListOf<AgendaEntry>()
    if (filter != "habits") tasks.distinctBy { it.id }.filter {
        !it.wontDo && (it.dueOn == date || (it.dueOn == null && (date in it.dayTimes || (!it.done && date == today && it.dayTimes.isEmpty()))))
    }.forEach { rows += AgendaEntry(date, task = it) }
    if (filter != "tasks") habits.filter {
        !it.archived && occursOn(it.repeat, date) && (it.createdAt <= 0 || date >= Instant.ofEpochMilli(it.createdAt)
            .atZone(ZoneId.systemDefault()).toLocalDate().toString() || it.calendarCounts?.containsKey(date) == true)
    }.forEach {
        val occurrence = if (date == today) it else it.withCount(it.calendarCounts?.get(date) ?: 0)
        rows += AgendaEntry(date, habit = occurrence)
    }
    return rows.sortedBy { it.minute ?: 1440 }
}

private fun period(minute: Int?) = when {
    minute == null -> "Anytime"
    minute < 360 -> "Overnight"
    minute < 720 -> "Morning"
    minute < 1020 -> "Afternoon"
    else -> "Evening"
}

@Composable
internal fun DayAgenda(
    date: String, today: String, tasks: List<TaskItem>, habits: List<HabitItem>, colors: TaskoColors,
    onTask: (TaskItem) -> Unit, onHabit: (HabitItem) -> Unit, onAside: (TaskItem) -> Unit,
    onMute: (HabitItem) -> Unit, openTask: (TaskItem) -> Unit, openHabit: (HabitItem) -> Unit,
    onSchedule: (AgendaEntry, String) -> Unit,
) {
    var filter by remember { mutableStateOf("day") }
    val entries = remember(date, today, tasks, habits, filter) { agendaEntries(date, today, filter, tasks, habits) }
    val now by produceState(minuteNow(), date) {
        while (true) { value = minuteNow(); delay(60_000L - System.currentTimeMillis() % 60_000L) }
    }
    val next = entries.firstOrNull { !it.checked && date >= today && it.minute != null && (date != today || it.minute >= now) }
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val reduce = prefersReducedMotion()
    val context = LocalContext.current
    val schedule by rememberUpdatedState(onSchedule)
    var moving by remember(date, filter) { mutableStateOf<AgendaEntry?>(null) }
    var preview by remember { mutableFloatStateOf(0f) }
    var edge by remember { mutableIntStateOf(0) }
    var highlight by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(highlight) { if (highlight != null) { delay(1300); highlight = null } }
    LaunchedEffect(date, filter) { list.scrollToItem(0) }
    LaunchedEffect(edge, moving) {
        while (moving != null && edge != 0) {
            delay(120)
            preview = (preview + edge * 15).coerceIn(0f, 1425f)
        }
    }
    val overdue = if (date == today && filter != "habits") tasks.filter {
        !it.wontDo && !it.done && it.dueOn != null && it.dueOn < today
    } else emptyList()
    Box(Modifier.fillMaxSize()) {
        LazyColumn(state = list, modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = TaskoSize.gutter, end = TaskoSize.gutter, bottom = 132.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)) {
            item("overview") {
                Column {
                    ChipRow(listOf("All", "Tasks", "Habits"), if (filter == "day") "All" else filter.replaceFirstChar { it.uppercase() },
                        colors.accent, colors.onAccent, colors) { filter = if (it == "All") "day" else it.lowercase() }
                    DayStrip(entries, if (date == today) now else null, next, colors) { entry ->
                        highlight = entry.kind + entry.id
                        scope.launch {
                            val index = entries.indexOf(entry) + 1
                            if (reduce) list.scrollToItem(index) else list.animateScrollToItem(index)
                        }
                    }
                }
            }
            itemsIndexed(entries, key = { _, row -> row.kind + row.id }) { index, row ->
                val time = row.minute
                val available = date >= today && !row.checked
                val current = row == next || highlight == row.kind + row.id
                val previous = entries.getOrNull(index - 1)?.minute
                Column {
                    if (date == today && (time ?: 1440) >= now && (previous ?: -1) < now && (index == 0 || previous != null)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Now · ${timeLabel(agendaClock(now))}", color = colors.accent, style = TaskoTypography.labelMedium)
                            Spacer(Modifier.padding(start = 8.dp).height(1.dp).weight(1f).background(colors.accent))
                        }
                    }
                    if (index == 0 || period(time) != period(previous)) Text(period(time), color = colors.ink,
                        style = TaskoTypography.titleMedium, modifier = Modifier.padding(top = 10.dp, bottom = 6.dp))
                    val drag = if (!available) Modifier else Modifier.pointerInput(date, row.id, time) {
                        var moved = false
                        detectDragGesturesAfterLongPress(
                            onDragStart = { moved = false; moving = row; preview = (time ?: if (date == today) now + 15 else 540).toFloat() },
                            onDragCancel = { moving = null; edge = 0 },
                            onDragEnd = {
                                if (moving != null && moved) schedule(row, agendaClock(snapAgendaTime(preview)))
                                moving = null; edge = 0
                            },
                        ) { change, amount ->
                            if (amount.y != 0f) moved = true
                            change.consume()
                            preview = (preview + amount.y / density * 2f).coerceIn(0f, 1425f)
                            edge = when {
                                change.position.y < -65.dp.toPx() -> -1
                                change.position.y > size.height + 65.dp.toPx() -> 1
                                else -> 0
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth().then(drag).clip(RoundedCornerShape(14.dp))
                        .background(if (current) colors.accent.copy(alpha = .13f) else Color.Transparent).padding(2.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        val start = time ?: 540
                        val ink = when {
                            row.checked -> colors.complete
                            date == today && time != null && time < now -> colors.danger
                            current -> colors.accent
                            else -> colors.muted
                        }
                        Box(Modifier.width(72.dp).heightIn(min = 52.dp).clickable(enabled = available, role = Role.Button,
                            onClickLabel = "Set time for ${row.title}") {
                            TimePickerDialog(context, { _, h, m -> schedule(row, agendaClock(h * 60 + m)) },
                                start / 60, start % 60, false).show()
                        }, contentAlignment = Alignment.CenterStart) {
                            Text(row.clock?.let(::timeLabel) ?: "Set time", color = ink, style = TaskoTypography.labelMedium)
                        }
                        Box(Modifier.weight(1f)) {
                            row.task?.let { task ->
                                TaskCard(task.copy(remindAt = null, dayTimes = emptyMap()), colors, true, false, { onTask(task) },
                                    onWontDo = if (task.done) null else ({ onAside(task) })) { openTask(task) }
                            }
                            row.habit?.let { habit ->
                                HabitCard(habit.copy(remindAt = null), colors, date == today, true, { onHabit(habit) },
                                    onWontDo = if (date < today) null else ({ onMute(habit) })) { openHabit(habit) }
                            }
                        }
                    }
                }
            }
            if (overdue.isNotEmpty()) item("late") { OverdueStrip(overdue, colors, onTask, onAside, openTask) }
        }
        moving?.let { row ->
            val time = snapAgendaTime(preview)
            Column(Modifier.align(Alignment.Center).width(224.dp).clip(RoundedCornerShape(18.dp))
                .background(colors.sunken).padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(row.title, color = colors.ink, style = TaskoTypography.labelLarge)
                for (step in -2..2) {
                    val tick = time + step * 15
                    Text(if (tick in 0..1439) timeLabel(agendaClock(tick)) else "", color = if (step == 0) colors.accent else colors.muted,
                        style = if (step == 0) TaskoTypography.titleLarge else TaskoTypography.bodyMedium, modifier = Modifier.padding(5.dp))
                }
            }
        }
    }
}

@Composable
private fun DayStrip(entries: List<AgendaEntry>, now: Int?, next: AgendaEntry?, colors: TaskoColors, onPick: (AgendaEntry) -> Unit) {
    val timed = entries.filter { it.minute != null }
    val start = minOf(360, now ?: 360, timed.firstOrNull()?.minute ?: 360) / 60 * 60
    val end = ((maxOf(1320, now ?: 0, timed.lastOrNull()?.minute ?: 0) + 59) / 60 * 60)
    fun position(minute: Int) = (minute - start).toFloat() / (end - start)
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(colors.card).padding(14.dp)) {
        Row {
            Text("Your day", style = TaskoTypography.titleMedium, color = colors.ink, modifier = Modifier.weight(1f))
            Text("${entries.count { it.checked }} of ${entries.size}", color = colors.muted, style = TaskoTypography.labelLarge)
        }
        if (timed.isNotEmpty()) {
            BoxWithConstraints(Modifier.fillMaxWidth().height(58.dp)) {
                val slots = (maxWidth.value / 44).toInt().coerceAtLeast(1)
                val groups = timed.groupBy { (position(it.minute!!) * slots).toInt().coerceAtMost(slots - 1) }
                Canvas(Modifier.fillMaxSize().padding(horizontal = 8.dp)) {
                    val y = size.height / 2
                    drawLine(colors.line, Offset(0f, y), Offset(size.width, y), 2.dp.toPx())
                    for (group in groups.values) group.take(3).forEachIndexed { i, row ->
                        val p = Offset(position(row.minute!!) * size.width, y - i * 11.dp.toPx())
                        val ink = when { row.checked -> colors.complete; row.task != null -> colors.task; else -> colors.habit }
                        val r = 4.dp.toPx()
                        if (row == next) drawCircle(ink.copy(alpha = .22f), r * 2, p)
                        if (row.task != null) drawCircle(ink, r, p) else drawPath(Path().apply {
                            moveTo(p.x, p.y - r); lineTo(p.x + r, p.y); lineTo(p.x, p.y + r); lineTo(p.x - r, p.y); close()
                        }, ink)
                    }
                    if (now != null) {
                        val x = position(now) * size.width
                        drawLine(colors.accent, Offset(x, 0f), Offset(x, size.height), 2.dp.toPx(), StrokeCap.Round)
                    }
                }
                Row(Modifier.fillMaxSize()) {
                    repeat(slots) { index ->
                        val group = groups[index]
                        if (group == null) Spacer(Modifier.weight(1f)) else Box(Modifier.weight(1f).fillMaxHeight().clickable(
                            role = Role.Button, onClickLabel = "Jump to ${group.first().title}") { onPick(group.first()) },
                            contentAlignment = Alignment.BottomCenter) {
                            if (group.size > 3) Text("+${group.size - 3}", color = colors.muted, style = TaskoTypography.labelSmall)
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                for (i in 0..4) {
                    val tick = start + (end - start) * i / 4
                    Text(if (tick == 1440) "12 AM" else timeLabel(agendaClock(tick)).replace(":00", ""),
                        color = colors.muted, fontSize = 11.sp, fontFamily = TaskoFont)
                }
            }
        }
        val summary = when {
            next != null -> "Up next · ${next.title} · ${timeLabel(next.clock!!)}" + if (now != null) " (${countdown(next.minute!! - now)})" else ""
            entries.isEmpty() -> "Nothing scheduled"
            timed.isEmpty() -> "No times set"
            else -> "No more timed items"
        }
        Text(summary, color = if (next == null) colors.muted else colors.accent, fontFamily = TaskoFont,
            fontWeight = FontWeight.SemiBold, fontSize = 14.sp, modifier = Modifier.padding(top = 10.dp))
    }
}
