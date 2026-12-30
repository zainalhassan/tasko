package app.tasko.ui

import android.app.TimePickerDialog
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.tasko.data.HabitItem
import app.tasko.data.Prefs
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

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
internal fun DayAgenda(
    date: String, today: String, tasks: List<TaskItem>, habits: List<HabitItem>, colors: TaskoColors,
    onTask: (TaskItem) -> Unit, onHabit: (HabitItem) -> Unit, onAside: (TaskItem) -> Unit,
    onMute: (HabitItem) -> Unit, openTask: (TaskItem) -> Unit, openHabit: (HabitItem) -> Unit,
    onSchedule: (AgendaEntry, String) -> Unit,
) {
    val context = LocalContext.current
    var filter by remember { mutableStateOf("day") }
    var showAnytime by remember { mutableStateOf(Prefs.showAnytime(context)) }
    var dayExpanded by remember { mutableStateOf(Prefs.dayExpanded(context)) }
    val entries = remember(date, today, tasks, habits, filter, showAnytime) { agendaEntries(date, today, filter, tasks, habits).filter { showAnytime || it.minute != null } }
    val now by produceState(minuteNow(), date) {
        while (true) { value = minuteNow(); delay(60_000L - System.currentTimeMillis() % 60_000L) }
    }
    val cutoff = when { date < today -> 1440; date > today -> 0; else -> now }
    val summary = agendaSummary(entries, cutoff)
    val next = summary.next
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val reduce = prefersReducedMotion()
    val schedule by rememberUpdatedState(onSchedule)
    var moving by remember(date, filter) { mutableStateOf<AgendaEntry?>(null) }
    var preview by remember { mutableFloatStateOf(0f) }
    var edge by remember { mutableIntStateOf(0) }
    var highlight by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(highlight) { if (highlight != null) { delay(1300); highlight = null } }
    var ready by remember { mutableStateOf(false) }
    LaunchedEffect(date, filter) {
        ready = false
        val target = if (date == today) {
            val idx = entries.indexOfFirst { it.minute != null && it.minute!! >= minuteNow() }
            if (idx >= 0) idx else 0
        } else 0
        if (reduce) list.scrollToItem(target) else list.animateScrollToItem(target)
        ready = true
    }
    val currentTimeIndex = remember(entries) {
        val idx = entries.indexOfFirst { it.minute != null && it.minute!! >= minuteNow() }
        idx.coerceIn(0, (entries.size - 1).coerceAtLeast(0))
    }
    val haptic = LocalHapticFeedback.current
    var lastFirst by remember { mutableIntStateOf(list.firstVisibleItemIndex) }
    var snapped by remember { mutableStateOf(false) }
    LaunchedEffect(list.isScrollInProgress) {
        if (list.isScrollInProgress) snapped = false
    }
    LaunchedEffect(list.firstVisibleItemIndex) {
        val current = list.firstVisibleItemIndex
        if (ready && lastFirst != currentTimeIndex && current == currentTimeIndex) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
        lastFirst = current
    }
    LaunchedEffect(list.isScrollInProgress) {
        if (ready && !list.isScrollInProgress && !snapped && entries.isNotEmpty()) {
            val first = list.firstVisibleItemIndex
            if (first != currentTimeIndex && kotlin.math.abs(first - currentTimeIndex) <= 2 && currentTimeIndex < entries.size) {
                snapped = true
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                if (reduce) list.scrollToItem(currentTimeIndex) else list.animateScrollToItem(currentTimeIndex)
            }
        }
    }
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
        Column(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxWidth().padding(horizontal = TaskoSize.gutter).padding(top = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.weight(1f)) {
                        DayFilterTabs(listOf("All", "Tasks", "Habits"), if (filter == "day") "All" else filter.replaceFirstChar { it.uppercase() },
                            colors, reduce) { label -> filter = if (label == "All") "day" else label.lowercase() }
                    }
                    BoardToggle(InfinityMark, "Show anytime tasks", showAnytime, colors, reduce) {
                        val next = !showAnytime
                        showAnytime = next
                        Prefs.setShowAnytime(context, next)
                    }
                }
                DayStrip(entries, if (date == today) now else null, summary, colors, dayExpanded, { dayExpanded = !dayExpanded; Prefs.setDayExpanded(context, dayExpanded) }) { entry ->
                    highlight = entry.kind + entry.id
                    scope.launch {
                        val index = entries.indexOf(entry)
                        if (reduce) list.scrollToItem(index) else list.animateScrollToItem(index)
                    }
                }
            }
        LazyColumn(state = list, modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(start = TaskoSize.gutter, end = TaskoSize.gutter, top = 8.dp, bottom = 132.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
                    Row(Modifier.fillMaxWidth().then(drag).clip(RoundedCornerShape(24.dp))
                        .background(if (current) colors.accent.copy(alpha = .13f) else Color.Transparent).padding(2.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        val start = time ?: 540
                        val ink = when {
                            row.checked -> colors.complete
                            date == today && time != null && time < now -> colors.danger
                            current -> colors.accent
                            else -> colors.muted
                        }
                        Box(Modifier.width(80.dp).heightIn(min = 64.dp).clickable(enabled = available, role = Role.Button,
                            onClickLabel = "Set time for ${row.title}") {
                            TimePickerDialog(context, { _, h, m -> schedule(row, agendaClock(h * 60 + m)) },
                                start / 60, start % 60, false).show()
                        }, contentAlignment = Alignment.Center) {
                            val time = row.clock?.let(::timeLabel)
                            if (time == null) Text("Set time", color = ink, style = TaskoTypography.labelMedium)
                            else {
                                val hour = time.substringBefore(":")
                                val minuteAm = time.substringAfter(":")
                                Row(horizontalArrangement = Arrangement.spacedBy(0.dp)) {
                                    Text(hour, fontWeight = FontWeight.Black, color = ink, fontSize = 32.sp, lineHeight = 32.sp,
                                        letterSpacing = (-1.5).sp, modifier = Modifier.alignByBaseline())
                                    Text(":", fontWeight = FontWeight.Black, color = ink.copy(alpha = 0.6f), fontSize = 20.sp,
                                        lineHeight = 20.sp, modifier = Modifier.alignByBaseline())
                                    Text(minuteAm.substringBefore(" "), color = ink.copy(alpha = 0.7f), fontSize = 16.sp,
                                        lineHeight = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.alignByBaseline())
                                }
                            }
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

internal data class AgendaSummary(val cutoff: Int, val done: Int, val late: Int, val upcoming: Int, val anytime: Int, val next: AgendaEntry?)

internal fun agendaSummary(entries: List<AgendaEntry>, cutoff: Int): AgendaSummary {
    val remaining = entries.filterNot { it.checked }
    val scheduled = remaining.filter { it.minute != null }
    val upcoming = scheduled.filter { it.minute!! >= cutoff }
    return AgendaSummary(cutoff, entries.size - remaining.size, scheduled.size - upcoming.size, upcoming.size,
        remaining.size - scheduled.size, upcoming.minByOrNull { it.minute!! })
}

@Composable
internal fun DayStrip(entries: List<AgendaEntry>, now: Int?, summary: AgendaSummary, colors: TaskoColors, expanded: Boolean, onToggle: () -> Unit, onPick: (AgendaEntry) -> Unit) {
    val next = summary.next
    val timed = entries.filter { it.minute != null }
    val start = minOf(360, now ?: 360, timed.firstOrNull()?.minute ?: 360) / 60 * 60
    val end = ((maxOf(1320, now ?: 0, timed.lastOrNull()?.minute ?: 0) + 59) / 60 * 60)
    fun position(minute: Int) = (minute - start).toFloat() / (end - start)
    val large = LocalDensity.current.fontScale >= 1.3f
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Brush.verticalGradient(listOf(colors.card, lerp(colors.card, colors.bg, 0.35f)))).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable(role = Role.Button) { onToggle() }) {
            Text("Your day", style = TaskoTypography.titleMedium, color = colors.ink, modifier = Modifier.weight(1f))
            Box(Modifier.width(96.dp).height(6.dp).clip(CircleShape).background(colors.line)) {
                Box(Modifier.fillMaxHeight().fillMaxWidth((summary.done.toFloat() / entries.size.coerceAtLeast(1)).coerceIn(0f, 1f)).clip(CircleShape).background(colors.accent))
            }
            Spacer(Modifier.width(8.dp))
            Text("${summary.done}/${entries.size}", color = colors.muted, style = TaskoTypography.labelSmall)
            Spacer(Modifier.width(8.dp))
            Icon(Icons.Default.KeyboardArrowDown, null, tint = colors.muted, modifier = Modifier.size(18.dp).graphicsLayer { rotationZ = if (expanded) 180f else 0f })
        }
        AnimatedVisibility(visible = expanded, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
            Column {
                if (timed.isNotEmpty()) {
            BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 6.dp)) {
                val width = (maxWidth - 32.dp).coerceAtLeast(1.dp)
                val slots = (width.value / 44).toInt().coerceAtLeast(1)
                val groups = timed.groupBy { (position(it.minute!!) * slots).toInt().coerceAtMost(slots - 1) }
                val top = if (large) 30.dp else 20.dp
                val y = top + 24.dp
                Canvas(Modifier.fillMaxWidth().height(y + 20.dp).padding(horizontal = 16.dp)) {
                    val mid = y.toPx()
                    drawLine(colors.line, Offset(0f, mid), Offset(size.width, mid), 2.dp.toPx())
                    now?.let {
                        val x = position(it) * size.width
                        drawLine(colors.ink, Offset(x, top.toPx()), Offset(x, size.height), 2.dp.toPx(), StrokeCap.Round)
                    }
                    val levels = FloatArray(3) { -100.dp.toPx() }
                    for (group in groups.values) {
                        val selected = group.take(3).toMutableList()
                        if (next != null && next in group && next !in selected) selected[2] = next
                        for (row in selected) {
                            val x = position(row.minute!!) * size.width
                            val level = levels.indexOfFirst { x - it >= 16.dp.toPx() }.coerceAtLeast(0)
                            levels[level] = x
                            val p = Offset(x, mid + listOf(0f, -15f, 15f)[level].dp.toPx())
                            val late = !row.checked && row.minute < summary.cutoff
                            val ink = when {
                                row.checked -> colors.complete
                                late -> colors.danger
                                row.task != null -> colors.task
                                else -> colors.habit
                            }
                            if (row == next) drawCircle(ink.copy(alpha = .22f), 10.dp.toPx(), p)
                            drawCircle(ink, if (row.checked || late) 7.dp.toPx() else 5.dp.toPx(), p)
                            fun mark(x1: Float, y1: Float, x2: Float, y2: Float) = drawLine(Color.White,
                                p + Offset(x1.dp.toPx(), y1.dp.toPx()), p + Offset(x2.dp.toPx(), y2.dp.toPx()), 1.7.dp.toPx(), StrokeCap.Round)
                            if (row.checked) {
                                mark(-3f, 0f, -1f, 2f)
                                mark(-1f, 2f, 3f, -2f)
                            } else if (late) {
                                mark(0f, -3f, 0f, .5f)
                                mark(0f, 3f, 0f, 3.1f)
                            }
                        }
                    }
                }
                if (now != null) Text("Now", color = colors.ink, style = TaskoTypography.labelSmall,
                    modifier = Modifier.offset(x = (maxWidth - 48.dp) * position(now)).width(48.dp),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                Row(Modifier.matchParentSize().padding(horizontal = 16.dp)) {
                    repeat(slots) { index ->
                        val group = groups[index]
                        if (group == null) Spacer(Modifier.weight(1f)) else {
                            val target = group.firstOrNull { it == next } ?: group.first()
                            Box(Modifier.weight(1f).fillMaxHeight().semantics {
                                contentDescription = group.joinToString { "${timeLabel(it.clock!!)} ${it.title}" }
                            }.clickable(role = Role.Button, onClickLabel = "Jump to ${target.title}") { onPick(target) },
                                contentAlignment = Alignment.TopCenter) {
                                if (group.size > 3) Text("+${group.size - 3}", color = colors.muted,
                                    style = TaskoTypography.labelSmall, modifier = Modifier.align(Alignment.CenterEnd).background(colors.card))
                            }
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                for (i in 0..4 step (if (large) 2 else 1)) {
                    val tick = (start + (end - start) * i / 4) % 1440
                    val time = timeLabel(agendaClock(tick))
                    val hour = time.substringBefore(":")
                    val minuteAm = time.substringAfter(":")
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(hour, fontWeight = FontWeight.Bold, color = colors.muted, style = TaskoTypography.labelSmall)
                        Text(minuteAm, color = colors.muted, style = TaskoTypography.labelSmall)
                    }
                }
            }
        }
        if (summary.done < entries.size) {
            Spacer(Modifier.padding(vertical = 12.dp).fillMaxWidth().height(1.dp).background(colors.line))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                listOf("${summary.late} past due", "${summary.upcoming} upcoming", "${summary.anytime} anytime").forEachIndexed { i, label ->
                    Text(if (large) label.replaceFirst(" ", "\n") else label, style = TaskoTypography.labelMedium,
                        color = if (i == 0 && summary.late > 0) colors.danger else colors.muted)
                }
            }
        }
            }
        }
    }
}

@Composable
internal fun DayFilterTabs(labels: List<String>, selected: String, colors: TaskoColors, reduce: Boolean, onPick: (String) -> Unit) {
    val largeText = LocalDensity.current.fontScale > 1.4f
    val tabHeight = if (largeText) 46.dp else 40.dp
    val view = LocalView.current
    BoxWithConstraints(Modifier.fillMaxWidth().clip(CircleShape).background(colors.sunken).padding(3.dp)) {
        val unit = maxWidth / labels.size
        val index = labels.indexOf(selected).coerceAtLeast(0)
        val left by animateDpAsState(unit * index, if (reduce) snap() else TaskoMotion.surface(), label = "Day filter selection")
        Box(Modifier.offset(x = left).width(unit).height(tabHeight).background(Brush.horizontalGradient(listOf(colors.surface, lerp(colors.surface, colors.accent, 0.08f))), CircleShape))
        Row(Modifier.fillMaxWidth()) {
            labels.forEach { label ->
                val active = label == selected
                val ink by animateColorAsState(
                    if (active) colors.accent else colors.muted,
                    tween(if (reduce) 0 else TaskoMotion.Change, easing = TaskoMotion.Ease), label = "Day filter ink",
                )
                Box(
                    Modifier.weight(1f).height(tabHeight).clip(CircleShape)
                        .semantics { this.selected = active }
                        .clickable(
                            interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                            indication = null, role = androidx.compose.ui.semantics.Role.Tab,
                        ) {
                            view.pulse()
                            onPick(label)
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(label, color = ink, fontFamily = TaskoFont, fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                        fontSize = 13.sp, lineHeight = 15.sp, modifier = Modifier.padding(horizontal = 13.dp))
                }
            }
        }
    }
}
