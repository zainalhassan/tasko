package app.tasko.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.tasko.data.ActivityEvent
import app.tasko.data.Api
import app.tasko.data.HabitItem
import app.tasko.data.SearchHit
import app.tasko.data.TaskItem
import app.tasko.data.dayName
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.launch

@Composable
internal fun UpcomingPage(
    tasks: List<TaskItem>,
    deferred: List<TaskItem>,
    day: String,
    colors: TaskoColors,
    onClose: () -> Unit,
    onOpen: (TaskItem) -> Unit,
    onToggle: (TaskItem) -> Unit,
    onWontDo: (TaskItem) -> Unit,
) {
    val open = tasks.filter { !it.done && !it.wontDo }
    val overdue = open.filter { it.dueOn != null && it.dueOn < day }.sortedBy { it.dueOn }
    val later = open.filter { it.dueOn == null }.sortedBy { it.position }
    val schedule = remember(tasks, deferred, day) { scheduledTasks(tasks, deferred, day) }
    val total = schedule.values.sumOf { it.size }
    val reduce = prefersReducedMotion()
    Column(Modifier.fillMaxSize().background(colors.bg).statusBarsPadding().navigationBarsPadding()) {
        ScreenHeading("Upcoming", if (total == 0) "Nothing scheduled" else "$total in the next 30 days", colors, "Close", onClose)
        LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 24.dp)) {
            fun androidx.compose.foundation.lazy.LazyListScope.section(key: String, title: String, rows: List<TaskItem>, late: Boolean = false) {
                if (rows.isEmpty()) return
                item(key = "heading-$key") { SectionMark(title, if (late) colors.today else colors.ink) }
                itemsIndexed(rows, key = { _, task -> "up-${task.id}" }) { index, task ->
                    val top = if (index == 0) 18.dp else 0.dp
                    val bottom = if (index == rows.lastIndex) 18.dp else 0.dp
                    TaskCard(task, colors, true, late, onToggle = { onToggle(task) },
                        modifier = settle(reduce), rowShape = RoundedCornerShape(top, top, bottom, bottom),
                        rowSeparator = index < rows.lastIndex, animateEntry = false,
                        onWontDo = { onWontDo(task) }) { onOpen(task) }
                }
            }
            section("late", "Overdue", overdue, late = true)
            schedule.forEach { (date, rows) -> section(date, dayName(date, day), rows) }
            section("anytime", "Anytime", later)
            if (overdue.isEmpty() && total == 0 && later.isEmpty()) {
                item(key = "up-empty") {
                    Text("Nothing scheduled in the next 30 days.", color = colors.muted, fontFamily = TaskoFont, fontSize = 14.sp, modifier = Modifier.padding(top = 24.dp, start = 4.dp))
                }
            }
        }
    }
}


@Composable
internal fun ActivityPage(
    model: TaskoModel,
    colors: TaskoColors,
    onClose: () -> Unit,
    onTask: (String) -> Unit,
    onHabit: (String) -> Unit,
) {
    var rows by remember { mutableStateOf(listOf<ActivityEvent>()) }
    var loading by remember { mutableStateOf(true) }
    var failed by remember { mutableStateOf(false) }
    var hasMore by remember { mutableStateOf(true) }
    val scope = rememberCoroutineScope()
    suspend fun load(older: Boolean) {
        loading = true
        failed = false
        val next = model.activity(if (older) rows.lastOrNull()?.createdAt else null)
        if (next == null) failed = true
        else {
            val seen = if (older) rows.mapTo(hashSetOf()) { it.id } else hashSetOf()
            val fresh = next.filter { seen.add(it.id) }
            rows = if (older) rows + fresh else fresh
            hasMore = fresh.isNotEmpty()
        }
        loading = false
    }
    LaunchedEffect(Unit) { load(false) }
    Column(Modifier.fillMaxSize().background(colors.bg).statusBarsPadding().navigationBarsPadding()) {
        ScreenHeading("Activity", if (rows.isEmpty()) null else "${rows.size} recent", colors, "Close", onClose)
        if (loading) BoardStatus("Loading activity…", colors)
        if (failed) BoardStatus("Couldn’t load activity.", colors) { scope.launch { load(rows.isNotEmpty()) } }
        LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 24.dp)) {
            if (!loading && !failed && rows.isEmpty()) {
                item(key = "act-empty") {
                    Text("When you finish a task or leave a note, it shows up here.", color = colors.muted, fontFamily = TaskoFont, fontSize = 14.sp, modifier = Modifier.padding(top = 24.dp, start = 4.dp))
                }
            }
            var lastDay = ""
            rows.forEach { event ->
                val day = Instant.ofEpochMilli(event.createdAt).atZone(ZoneId.systemDefault()).toLocalDate().toString()
                if (day != lastDay) {
                    item(key = "act-day-$day-${event.id}") { SectionMark(dayName(day, Api.deviceToday()), colors.muted) }
                    lastDay = day
                }
                item(key = "act-${event.id}") {
                    ActivityRow(event, colors, onClick = {
                        when {
                            event.taskId != null -> onTask(event.taskId)
                            event.habitId != null -> onHabit(event.habitId)
                        }
                    })
                }
            }
            if (rows.isNotEmpty() && hasMore && !loading && !failed) {
                item(key = "act-more") {
                    TextButton(onClick = { scope.launch { load(true) } }) { Text("Earlier", color = colors.accent) }
                }
            }
        }
    }
}

@Composable
private fun ActivityRow(event: ActivityEvent, colors: TaskoColors, onClick: () -> Unit) {
    val verb = activityVerb(event.kind)
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(enabled = event.taskId != null || event.habitId != null, onClick = onClick).padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(Modifier.size(34.dp).clip(CircleShape).background(colors.sunken), contentAlignment = Alignment.Center) {
            Text(event.actor.name.take(1).uppercase(), color = colors.ink, fontFamily = TaskoFont, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("${event.actor.name} $verb", color = colors.ink, fontFamily = TaskoFont, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
            event.title?.takeIf { it.isNotBlank() }?.let {
                Text(it, color = colors.muted, fontFamily = TaskoFont, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            event.body?.takeIf { it.isNotBlank() }?.let {
                Text(it, color = colors.ink, fontFamily = TaskoFont, fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp))
            }
        }
        Text(relativeTime(event.createdAt), color = colors.faint, fontFamily = TaskoFont, fontSize = 12.sp, modifier = Modifier.padding(start = 8.dp, top = 2.dp))
    }
}

@Composable
internal fun ItemActivityStrip(
    model: TaskoModel,
    taskId: String?,
    habitId: String?,
    title: String?,
    colors: TaskoColors,
    tone: Color,
) {
    var rows by remember(taskId, habitId) { mutableStateOf(listOf<ActivityEvent>()) }
    var draft by remember(taskId, habitId) { mutableStateOf("") }
    var message by remember(taskId, habitId) { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    var retry by remember(taskId, habitId) { mutableStateOf(0) }
    var loading by remember(taskId, habitId) { mutableStateOf(true) }
    var failed by remember(taskId, habitId) { mutableStateOf(false) }
    var posting by remember(taskId, habitId) { mutableStateOf(false) }
    LaunchedEffect(taskId, habitId, retry) {
        loading = true
        val history = model.itemActivity(taskId, habitId)
        failed = history == null
        if (history != null) rows = (rows + history).distinctBy { it.id }
        loading = false
    }
    Column(Modifier.fillMaxWidth().padding(top = 16.dp).paper(colors).padding(horizontal = 14.dp, vertical = 12.dp)) {
        Text("Activity", color = colors.ink, fontFamily = TaskoFont, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
        if (loading) BoardStatus("Loading activity…", colors)
        else if (failed) BoardStatus("Couldn’t load activity.", colors) { retry++ }
        if (!loading && !failed && rows.isEmpty()) {
            Text("No activity yet.", color = colors.muted, fontFamily = TaskoFont, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
        } else {
            rows.take(6).forEach { event ->
                Text("${event.actor.name} ${activityVerb(event.kind)}${event.body?.let { ": $it" } ?: ""}", color = colors.muted, fontFamily = TaskoFont, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
            }
        }
        BasicTextField(
            draft,
            { draft = it },
            textStyle = TextStyle(color = colors.ink, fontFamily = TaskoFont, fontSize = 15.sp),
            cursorBrush = SolidColor(tone),
            modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
            decorationBox = { inner ->
                Box {
                    if (draft.isEmpty()) Text("Add a note", color = colors.faint, fontFamily = TaskoFont, fontSize = 15.sp)
                    inner()
                }
            },
        )
        if (message.isNotBlank()) Text(message, color = colors.danger, fontFamily = TaskoFont, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
        TextButton(enabled = draft.isNotBlank() && !posting, onClick = {
            val submitted = draft
            posting = true
            scope.launch {
                val (event, error) = model.postActivityNote(submitted, taskId, habitId)
                posting = false
                if (error != null) message = error
                else if (event != null) {
                    rows = (listOf(event.copy(title = title)) + rows).distinctBy { it.id }
                    if (draft == submitted) draft = ""
                    message = ""
                }
            }
        }) {
            Text(if (posting) "Posting…" else "Post", color = if (draft.isBlank() || posting) colors.faint else tone,
                fontFamily = TaskoFont, fontWeight = FontWeight.SemiBold)
        }
    }
}

private fun activityVerb(kind: String): String = when (kind) {
    "created" -> "created"
    "done" -> "finished"
    "undone" -> "reopened"
    "wont_do" -> "set aside"
    "restored" -> "restored"
    "assigned" -> "assigned"
    "habit_done" -> "checked"
    "habit_undone" -> "unchecked"
    "note" -> "noted"
    else -> kind.replace('_', ' ')
}

private fun relativeTime(at: Long): String {
    if (at <= 0L) return ""
    val minutes = ChronoUnit.MINUTES.between(Instant.ofEpochMilli(at), Instant.now()).coerceAtLeast(0)
    return when {
        minutes < 1 -> "now"
        minutes < 60 -> "${minutes}m"
        minutes < 60 * 24 -> "${minutes / 60}h"
        else -> "${minutes / (60 * 24)}d"
    }
}

@Composable
internal fun TimelinePage(
    tasks: List<TaskItem>,
    day: String,
    colors: TaskoColors,
    onClose: () -> Unit,
    onOpen: (TaskItem) -> Unit,
) {
    val today = LocalDate.parse(day)
    val start = today.minusWeeks(1)
    val days = (0 until 42).map { start.plusDays(it.toLong()) }
    val dayWidth = 28.dp
    val open = tasks.filter { !it.done && !it.wontDo && (it.dueOn != null || it.startOn != null) }
    val anytime = tasks.filter { !it.done && !it.wontDo && it.dueOn == null && it.startOn == null }.sortedWith(compareBy<TaskItem> { it.position }.thenBy { it.title.lowercase() })
    val rows = open.sortedWith(compareBy<TaskItem> { it.startOn ?: it.dueOn!! }.thenBy { it.dueOn }.thenBy { it.title.lowercase() })
    Column(Modifier.fillMaxSize().background(colors.bg).statusBarsPadding().navigationBarsPadding()) {
        ScreenHeading("Timeline", if (rows.isEmpty()) "Nothing dated" else "${rows.size} open", colors, "Close", onClose)
        if (rows.isEmpty() && anytime.isEmpty()) {
            Text("Give a task a start or due date to place it on the timeline.", color = colors.muted, fontFamily = TaskoFont, fontSize = 14.sp, modifier = Modifier.padding(horizontal = 22.dp, vertical = 24.dp))
            return
        }
        val scroll = rememberScrollState(with(LocalDensity.current) { (dayWidth * 4).roundToPx() })
        Column(Modifier.fillMaxSize().padding(bottom = 16.dp)) {
            Row(Modifier.padding(start = 152.dp, top = 8.dp).horizontalScroll(scroll)) {
                days.forEach { date ->
                    val iso = date.toString()
                    val label = if (date.dayOfMonth == 1 || date == start) date.month.name.take(3).lowercase().replaceFirstChar { it.titlecase() } else date.dayOfMonth.toString()
                    Text(
                        label,
                        color = if (iso == day) colors.task else colors.faint,
                        fontFamily = TaskoFont,
                        fontWeight = if (iso == day) FontWeight.Bold else FontWeight.SemiBold,
                        fontSize = 11.sp,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        modifier = Modifier.width(dayWidth),
                    )
                }
            }
            LazyColumn(Modifier.fillMaxSize().padding(top = 8.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 24.dp)) {
                items(rows, key = { it.id }) { task ->
                    val barStart = LocalDate.parse(task.startOn ?: task.dueOn!!)
                    val barEnd = task.dueOn?.let { LocalDate.parse(it) } ?: barStart
                    val from = ChronoUnit.DAYS.between(start, barStart).toInt().coerceIn(0, days.lastIndex)
                    val to = ChronoUnit.DAYS.between(start, barEnd).toInt().coerceIn(0, days.lastIndex)
                    val late = task.dueOn != null && task.dueOn < day
                    val tint = if (late) colors.today else task.project?.color?.let { parseHex(it) } ?: colors.task
                    Row(
                        Modifier.fillMaxWidth().height(IntrinsicSize.Min).clickable { onOpen(task) },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.width(152.dp).heightIn(min = 58.dp).padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.Center) {
                            Text(task.title, color = colors.ink, fontFamily = TaskoFont, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 18.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
                            Text(dayName(barEnd.toString(), day), color = if (late) colors.today else colors.muted, fontFamily = TaskoFont, fontSize = 12.sp)
                        }
                        Box(Modifier.fillMaxHeight().horizontalScroll(scroll)) {
                            Box(Modifier.width(dayWidth * days.size).fillMaxHeight(), contentAlignment = Alignment.CenterStart) {
                                Box(Modifier.padding(start = dayWidth * 7).width(dayWidth).fillMaxHeight().background(colors.task.copy(alpha = .09f)))
                                if (barEnd >= start && barStart <= days.last()) Box(
                                    Modifier
                                        .padding(start = dayWidth * from)
                                        .width(dayWidth * (to - from + 1).coerceAtLeast(1))
                                        .height(24.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(tint.copy(alpha = 0.85f)),
                                )
                            }
                        }
                    }
                }
                if (anytime.isNotEmpty()) {
                    item(key = "tl-anytime") { SectionMark("Anytime", colors.muted) }
                    items(anytime, key = { "tl-any-${it.id}" }) { task ->
                        Text(task.title, color = colors.muted, fontFamily = TaskoFont, fontSize = 14.sp, modifier = Modifier.fillMaxWidth().clickable { onOpen(task) }.padding(horizontal = 16.dp, vertical = 10.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
internal fun SearchPanel(
    active: Boolean,
    query: String,
    onQuery: (String) -> Unit,
    hit: SearchHit?,
    searching: Boolean,
    showingSavedResults: Boolean,
    colors: TaskoColors,
    onClose: () -> Unit,
    onTask: (TaskItem) -> Unit,
    onHabit: (HabitItem) -> Unit,
) {
    val results = hit ?: SearchHit()
    val focus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    LaunchedEffect(active) {
        if (active) focus.requestFocus() else focusManager.clearFocus(force = true)
    }
    Column(Modifier.fillMaxSize().background(colors.bg).statusBarsPadding().navigationBarsPadding().imePadding().padding(horizontal = 16.dp)) {
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp).paper(colors, radius = 12.dp).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Look, contentDescription = null, tint = colors.muted, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            BasicTextField(
                query,
                onQuery,
                singleLine = true,
                textStyle = TaskoTypography.titleMedium.copy(color = colors.ink),
                cursorBrush = SolidColor(colors.accent),
                modifier = Modifier.weight(1f).focusRequester(focus).padding(vertical = 12.dp),
                decorationBox = { inner ->
                    Box {
                        if (query.isEmpty()) Text("Search tasks and habits", color = colors.muted, style = TaskoTypography.titleMedium)
                        inner()
                    }
                },
            )
            if (query.isNotEmpty()) {
                Icon(CloseMark, contentDescription = "Clear search", tint = colors.muted,
                    modifier = Modifier.size(48.dp).clip(CircleShape).clickable { onQuery(""); focus.requestFocus() }.padding(14.dp))
            }
            TextButton(onClick = onClose) { Text("Close", color = colors.accent, fontFamily = TaskoFont) }
        }
        if (query.trim().length >= 2 && !searching && showingSavedResults) {
            BoardStatus("Searching the saved list. Connect for all results.", colors)
        }
        when {
            query.trim().length < 2 -> Text("Enter at least two characters.", color = colors.muted, fontFamily = TaskoFont, fontSize = 14.sp, modifier = Modifier.padding(top = 20.dp))
            searching -> BoardStatus("Searching…", colors)
            results.tasks.isEmpty() && results.habits.isEmpty() -> Text("No matches. Try a different title or note.", color = colors.muted, fontFamily = TaskoFont, fontSize = 14.sp, modifier = Modifier.padding(top = 20.dp))
            else -> LazyColumn(Modifier.fillMaxSize().padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                if (results.tasks.isNotEmpty()) {
                    item { SectionMark("Tasks", colors.muted) }
                    items(results.tasks, key = { "hit-${it.id}" }) { task ->
                        val meta = listOfNotNull(task.project?.name, task.milestone?.name, task.dueOn?.let { dayName(it, Api.deviceToday()) },
                            when { task.done -> "Done"; task.wontDo -> "Won’t do"; else -> null })
                        SearchResultRow(task.title, meta, colors, task.project.controlColor(colors.task)) { onTask(task) }
                    }
                }
                if (results.habits.isNotEmpty()) {
                    item { SectionMark("Habits", colors.muted) }
                    items(results.habits, key = { "habit-${it.id}" }) { habit ->
                        val meta = listOfNotNull(habit.project?.name, "${habit.streak} day streak", if (habit.archived) "Archived" else null)
                        SearchResultRow(habit.title, meta, colors, colors.habit) { onHabit(habit) }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchResultRow(title: String, meta: List<String>, colors: TaskoColors, tone: Color, open: () -> Unit) {
    Row(Modifier.fillMaxWidth().paper(colors, radius = 14.dp).clickable(onClick = open)
        .heightIn(min = 56.dp).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).background(tone, CircleShape))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = colors.ink, style = TaskoTypography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (meta.isNotEmpty()) Text(meta.joinToString("  ·  "), color = colors.muted, fontFamily = TaskoFont,
                fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text("›", color = colors.muted, fontSize = 20.sp, modifier = Modifier.padding(start = 8.dp))
    }
}
