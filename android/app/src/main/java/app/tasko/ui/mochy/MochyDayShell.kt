package app.tasko.ui.mochy

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import app.tasko.data.HabitItem
import app.tasko.data.Project
import app.tasko.data.TaskItem
import app.tasko.data.addDays
import app.tasko.data.occursOn
import app.tasko.data.weekdayLetter
import app.tasko.ui.Dot
import app.tasko.ui.GroupMenu
import app.tasko.ui.HabitBand
import app.tasko.ui.HabitReorder
import app.tasko.ui.InfinityMark
import app.tasko.ui.ModePills
import app.tasko.ui.Plex
import app.tasko.ui.SectionMark
import app.tasko.ui.TaskBand
import app.tasko.ui.TaskCard
import app.tasko.ui.TaskFace
import app.tasko.ui.TaskReorder
import app.tasko.ui.TaskoColors
import app.tasko.ui.TaskoModel
import app.tasko.ui.WontDoRow
import app.tasko.ui.edgeBack
import app.tasko.ui.flick
import app.tasko.ui.pulse
import app.tasko.ui.stackBands
import java.time.LocalDate

@Composable
internal fun MochyDayShell(
    model: TaskoModel,
    colors: TaskoColors,
    displayName: String,
    focus: String,
    day: String,
    habitsMode: Boolean,
    completed: Boolean,
    archive: Boolean,
    showAnytime: Boolean,
    group: String,
    projects: List<Project>,
    openTasks: List<TaskItem>,
    doneTasks: List<TaskItem>,
    habits: List<HabitItem>,
    archived: List<HabitItem>,
    wontRows: List<TaskItem>,
    title: String,
    summary: String,
    fraction: Float,
    showMeter: Boolean,
    offline: Boolean,
    error: String?,
    onFocus: (String) -> Unit,
    onToday: () -> Unit,
    onGroup: (String) -> Unit,
    onTasks: () -> Unit,
    onHabits: () -> Unit,
    onSettings: () -> Unit,
    onSearch: () -> Unit,
    onArchive: () -> Unit,
    onUpcoming: () -> Unit,
    onTimeline: () -> Unit,
    onActivity: () -> Unit,
    onAnytime: () -> Unit,
    onAdd: () -> Unit,
    onToggleTask: (TaskItem) -> Unit,
    onToggleHabit: (HabitItem) -> Unit,
    onOpenTask: (TaskItem) -> Unit,
    onOpenHabit: (HabitItem) -> Unit,
    onRestoreWont: (TaskItem) -> Unit,
    onEdgeBack: () -> Unit,
) {
    val reduce = mochyReducedMotion()
    val haptic = LocalHapticFeedback.current
    val tokens = MochyTokensDefault
    val accent = if (habitsMode) colors.habit else MochyAccent

    fun matches(project: Project?, selected: String) = when (selected) {
        "all" -> true
        "inbox" -> project == null
        else -> project?.id == selected
    }

    val due = (openTasks.filter { it.dueOn == focus } + doneTasks.filter { it.dueOn == focus })
        .filter { matches(it.project, group) }
        .distinctBy { it.id }
        .sortedWith(compareBy<TaskItem> { it.done }.thenBy { it.position }.thenBy { it.title.lowercase() })
    val anytime = if (!habitsMode && !completed && !archive && showAnytime) {
        openTasks.filter { it.dueOn == null && matches(it.project, group) }
            .sortedWith(compareBy<TaskItem> { it.position }.thenBy { it.title.lowercase() })
    } else emptyList()
    val finished = doneTasks.filter { matches(it.project, group) }.sortedBy { it.title.lowercase() }
    val habitRows = (if (archive) archived else habits)
        .filter { matches(it.project, group) && (archive || occursOn(it.repeat, focus)) }
        .sortedWith(compareBy<HabitItem> { it.position }.thenBy { it.title.lowercase() })

    var menu by remember { mutableStateOf(false) }
    val onAccent = if (habitsMode) colors.onAccent else colors.onTask
    val view = LocalView.current

    Box(
        Modifier
            .fillMaxSize()
            .mochyScrim(colors)
            .edgeBack(completed || archive, onEdgeBack)
            .statusBarsPadding(),
    ) {
        Column(Modifier.fillMaxSize()) {
            MochyTopBar(
                name = displayName,
                colors = colors,
                archive = archive,
                onSettings = onSettings,
                onArchive = onArchive,
                onSearch = onSearch,
            )

            Column(
                Modifier
                    .flick(enabled = !archive && !completed) { delta ->
                        menu = false
                        if (delta > 0) onHabits() else onTasks()
                    }
                    .padding(horizontal = tokens.pagePad),
            ) {
                AnimatedContent(
                    targetState = title,
                    transitionSpec = {
                        if (reduce) fadeIn(snap()) togetherWith fadeOut(snap())
                        else (fadeIn(tween(180)) + slideInHorizontally { it / 12 }) togetherWith
                            (fadeOut(tween(110)) + slideOutHorizontally { -it / 14 })
                    },
                    label = "title",
                ) { value ->
                    Text(
                        value,
                        color = colors.ink,
                        fontFamily = Plex,
                        fontWeight = FontWeight.Bold,
                        fontSize = 32.sp,
                        letterSpacing = (-0.5).sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(
                    Modifier.padding(top = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (!completed && !archive && focus != day) {
                        Text("Today", color = colors.muted, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, modifier = Modifier.clickable(onClick = onToday))
                    }
                    if (!completed && !archive) {
                        Text("Upcoming", color = colors.muted, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, modifier = Modifier.clickable { menu = false; onUpcoming() })
                        Text("Timeline", color = colors.muted, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, modifier = Modifier.clickable { menu = false; onTimeline() })
                        Text("Activity", color = colors.muted, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, modifier = Modifier.clickable { menu = false; onActivity() })
                    }
                }

                if (!completed && !archive) {
                    Spacer(Modifier.height(14.dp))
                    MochyWeekPills(focus, day, colors, accent, openTasks, doneTasks, habits) {
                        menu = false
                        onFocus(it)
                    }
                    Spacer(Modifier.height(14.dp))
                    MochySummaryCard(
                        summary = summary,
                        fraction = fraction,
                        showMeter = showMeter,
                        accent = accent,
                        colors = colors,
                        reduce = reduce,
                        showToday = false,
                        onToday = onToday,
                    )
                    Spacer(Modifier.height(12.dp))
                    MochyGroupBar(
                        colors = colors,
                        accent = accent,
                        onAccent = onAccent,
                        habitsMode = habitsMode,
                        group = group,
                        menu = menu,
                        projects = projects,
                        archive = archive,
                        completed = completed,
                        focus = focus,
                        day = day,
                        openTasks = openTasks,
                        doneTasks = doneTasks,
                        habits = habits,
                        archived = archived,
                        showAnytime = showAnytime,
                        reduce = reduce,
                        onMenu = {
                            view.pulse()
                            menu = !menu
                        },
                        onDismissMenu = { menu = false },
                        onGroup = {
                            onGroup(it)
                            menu = false
                        },
                        onAnytime = {
                            view.pulse()
                            onAnytime()
                        },
                        onTasks = {
                            menu = false
                            onTasks()
                        },
                        onHabits = {
                            menu = false
                            onHabits()
                        },
                    )
                } else {
                    Text(
                        summary,
                        color = colors.muted,
                        fontFamily = Plex,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        modifier = Modifier.padding(top = 8.dp, bottom = 12.dp),
                    )
                }
            }

            if (offline && (openTasks.isNotEmpty() || habits.isNotEmpty() || finished.isNotEmpty())) {
                Text(
                    "Offline · syncs when back",
                    color = colors.faint,
                    fontFamily = Plex,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = tokens.pagePad, vertical = 4.dp).clickable { model.load() },
                )
            }

            if (error != null && openTasks.isEmpty() && habits.isEmpty()) {
                Text("Can't reach Tasko.", color = colors.muted, fontFamily = Plex, modifier = Modifier.padding(tokens.pagePad).clickable { model.load() })
                Spacer(Modifier.weight(1f))
            } else {
                val boardKey = "$focus-$habitsMode-$completed-$archive-$group"
                AnimatedContent(
                    targetState = boardKey,
                    modifier = Modifier
                        .weight(1f)
                        .flick(enabled = !archive && !completed) { delta -> onFocus(addDays(focus, delta)) },
                    transitionSpec = {
                        if (reduce) fadeIn(snap()) togetherWith fadeOut(snap())
                        else (fadeIn(tween(160)) + slideInHorizontally(spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMediumLow)) { it / 8 }) togetherWith
                            (fadeOut(tween(100)) + slideOutHorizontally(tween(140)) { -it / 10 })
                    },
                    label = "board",
                ) {
                    val nothing = if (habitsMode) habitRows.isEmpty() else if (completed) finished.isEmpty() else due.isEmpty() && anytime.isEmpty()
                    LazyColumn(
                        Modifier.fillMaxSize().padding(horizontal = 16.dp),
                        contentPadding = PaddingValues(top = 2.dp, bottom = 128.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (nothing) {
                            item(key = "empty") { MochyEmpty(habitsMode, completed, archive, group, colors) }
                        } else if (habitsMode && group == "all") {
                            val bands = stackBands(habitRows, projects, true) { it.project }
                            if (!archive && bands.any { it.items.size > 1 }) {
                                item(key = "reorder-hint") {
                                    Text("Hold to reorder", color = colors.faint, fontFamily = Plex, fontSize = 12.sp, modifier = Modifier.padding(start = 8.dp, top = 2.dp))
                                }
                            }
                            items(bands, key = { "habit-${it.id}" }) { band ->
                                HabitBand(
                                    band = band,
                                    colors = colors,
                                    canCheck = focus == day && !archive,
                                    canDrag = !archive,
                                    onToggle = onToggleHabit,
                                    onReorder = { model.reorderHabits(it) },
                                    onOpen = onOpenHabit,
                                )
                            }
                        } else if (habitsMode) {
                            if (!archive && habitRows.size > 1) {
                                item(key = "reorder-hint") {
                                    Text("Hold to reorder", color = colors.faint, fontFamily = Plex, fontSize = 12.sp, modifier = Modifier.padding(start = 8.dp, top = 2.dp))
                                }
                            }
                            item(key = "habit-rows") {
                                HabitReorder(
                                    habits = habitRows,
                                    colors = colors,
                                    canCheck = focus == day && !archive,
                                    canDrag = !archive && habitRows.size > 1,
                                    nested = false,
                                    spaced = true,
                                    onToggle = onToggleHabit,
                                    onReorder = { model.reorderHabits(it) },
                                    onOpen = onOpenHabit,
                                )
                            }
                        } else if (group == "all") {
                            val faces = buildList {
                                if (completed) finished.forEach { add(TaskFace(it, late = false, anytime = false)) }
                                else {
                                    due.forEach { add(TaskFace(it, late = false, anytime = false)) }
                                    anytime.forEach { add(TaskFace(it, late = false, anytime = true)) }
                                }
                            }
                            val bands = stackBands(faces, projects, false) { it.task.project }
                            if (!completed && bands.any { band -> band.items.count { !it.task.done } > 1 }) {
                                item(key = "reorder-hint") {
                                    Text("Hold to reorder", color = colors.faint, fontFamily = Plex, fontSize = 12.sp, modifier = Modifier.padding(start = 8.dp, top = 2.dp))
                                }
                            }
                            items(bands, key = { "task-${it.id}" }) { band ->
                                TaskBand(
                                    band = band,
                                    colors = colors,
                                    canDrag = !completed,
                                    onToggle = onToggleTask,
                                    onReorder = { model.reorderTasks(it) },
                                    onOpen = onOpenTask,
                                )
                            }
                        } else if (completed) {
                            items(finished, key = { it.id }) { task ->
                                TaskCard(
                                    task = task,
                                    colors = colors,
                                    showGroup = false,
                                    late = false,
                                    onToggle = { onToggleTask(task) },
                                    onOpen = { onOpenTask(task) },
                                )
                            }
                        } else {
                            val dueOpen = due.filter { !it.done }
                            val dueDone = due.filter { it.done }
                            if (dueOpen.size > 1 || anytime.size > 1) {
                                item(key = "reorder-hint") {
                                    Text("Hold to reorder", color = colors.faint, fontFamily = Plex, fontSize = 12.sp, modifier = Modifier.padding(start = 8.dp, top = 2.dp))
                                }
                            }
                            if (dueOpen.isNotEmpty()) {
                                item(key = "due-rows") {
                                    TaskReorder(
                                        tasks = dueOpen,
                                        colors = colors,
                                        canDrag = dueOpen.size > 1,
                                        nested = false,
                                        spaced = true,
                                        anytime = false,
                                        onToggle = onToggleTask,
                                        onReorder = { model.reorderTasks(it) },
                                        onOpen = onOpenTask,
                                    )
                                }
                            }
                            items(dueDone, key = { "done-${it.id}" }) { task ->
                                TaskCard(
                                    task = task,
                                    colors = colors,
                                    showGroup = false,
                                    late = false,
                                    onToggle = { onToggleTask(task) },
                                    onOpen = { onOpenTask(task) },
                                )
                            }
                            if (anytime.isNotEmpty()) {
                                item(key = "anytime") { SectionMark("Anytime", colors.muted) }
                                item(key = "any-rows") {
                                    TaskReorder(
                                        tasks = anytime,
                                        colors = colors,
                                        canDrag = anytime.size > 1,
                                        nested = false,
                                        spaced = true,
                                        anytime = true,
                                        onToggle = onToggleTask,
                                        onReorder = { model.reorderTasks(it) },
                                        onOpen = onOpenTask,
                                    )
                                }
                            }
                            if (wontRows.isNotEmpty()) {
                                item(key = "wontdo") { SectionMark("Won't do", colors.muted) }
                                items(wontRows, key = { "wont-${it.id}" }) { task ->
                                    WontDoRow(task, colors) { onRestoreWont(task) }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (!archive) {
            MochyDock(
                habitsMode = habitsMode,
                colors = colors,
                accent = accent,
                reduce = reduce,
                onTasks = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onTasks()
                },
                onHabits = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onHabits()
                },
                onSearch = onSearch,
                onAdd = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onAdd()
                },
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}

@Composable
private fun MochyTopBar(
    name: String,
    colors: TaskoColors,
    archive: Boolean,
    onSettings: () -> Unit,
    onArchive: () -> Unit,
    onSearch: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = MochyTokensDefault.pagePad, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("Hello again,", color = colors.faint, fontFamily = Plex, fontSize = 13.sp)
            Text(
                name.ifBlank { "you" },
                color = colors.ink,
                fontFamily = Plex,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                letterSpacing = (-0.3).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(colors.surface)
                    .clickable(onClick = onSearch),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(Modifier.size(18.dp)) {
                    drawCircle(Color.White.copy(0.9f), radius = size.minDimension * 0.28f, center = Offset(size.width * 0.38f, size.height * 0.38f), style = Stroke(1.8.dp.toPx()))
                    drawLine(Color.White.copy(0.9f), Offset(size.width * 0.55f, size.height * 0.55f), Offset(size.width * 0.78f, size.height * 0.78f), 1.8.dp.toPx(), StrokeCap.Round)
                }
            }
            Box(
                Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(if (archive) MochyAccent else colors.surface)
                    .clickable(onClick = onArchive),
                contentAlignment = Alignment.Center,
            ) {
                val stroke = if (archive) colors.onAccent else Color.White.copy(0.9f)
                Canvas(Modifier.size(18.dp)) {
                    val p = Path().apply {
                        moveTo(size.width * 0.2f, size.height * 0.38f)
                        lineTo(size.width * 0.8f, size.height * 0.38f)
                        lineTo(size.width * 0.76f, size.height * 0.8f)
                        lineTo(size.width * 0.24f, size.height * 0.8f)
                        close()
                    }
                    drawPath(p, stroke, style = Stroke(1.8.dp.toPx()))
                }
            }
            Box(
                Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(MochyAccent)
                    .clickable(onClick = onSettings),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "T",
                    color = colors.onAccent,
                    fontFamily = Plex,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                )
            }
        }
    }
}

@Composable
private fun MochyWeekPills(
    focus: String,
    today: String,
    colors: TaskoColors,
    accent: Color,
    openTasks: List<TaskItem>,
    doneTasks: List<TaskItem>,
    habits: List<HabitItem>,
    onPick: (String) -> Unit,
) {
    val focusDate = LocalDate.parse(focus)
    val start = focusDate.minusDays(3)
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        (0..6).forEach { offset ->
            val date = start.plusDays(offset.toLong()).toString()
            val selected = date == focus
            val isToday = date == today
            val has = (openTasks + doneTasks).any { it.dueOn == date } || habits.any { occursOn(it.repeat, date) }
            Column(
                Modifier
                    .width(48.dp)
                    .height(66.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(if (selected) accent else colors.surface)
                    .clickable { onPick(date) }
                    .padding(vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    weekdayLetter(date),
                    color = if (selected) colors.onAccent else if (isToday) accent else colors.faint,
                    fontFamily = Plex,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp,
                )
                Text(
                    LocalDate.parse(date).dayOfMonth.toString(),
                    color = if (selected) colors.onAccent else colors.ink,
                    fontFamily = Plex,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                )
                Box(
                    Modifier
                        .size(4.dp)
                        .clip(CircleShape)
                        .background(if (has) (if (selected) colors.onAccent else accent.copy(alpha = 0.7f)) else Color.Transparent),
                )
            }
        }
    }
}

@Composable
private fun MochySummaryCard(
    summary: String,
    fraction: Float,
    showMeter: Boolean,
    accent: Color,
    colors: TaskoColors,
    reduce: Boolean,
    showToday: Boolean,
    onToday: () -> Unit,
) {
    val filled by animateFloatAsState(
        if (showMeter) fraction.coerceIn(0f, 1f) else 0f,
        if (reduce) snap() else mochySpring(false),
        label = "progress",
    )
    Row(
        Modifier
            .fillMaxWidth()
            .mochyCard(colors, raised = true)
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("Today’s progress", color = colors.faint, fontFamily = Plex, fontSize = 12.sp)
            Text(
                summary,
                color = colors.ink,
                fontFamily = Plex,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                letterSpacing = (-0.3).sp,
                modifier = Modifier.padding(top = 2.dp),
            )
            if (showToday) {
                Text(
                    "Jump to today",
                    color = accent,
                    fontFamily = Plex,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(top = 8.dp).clickable(onClick = onToday),
                )
            } else {
                Box(
                    Modifier
                        .padding(top = 12.dp)
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color.White.copy(alpha = 0.08f)),
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth(filled)
                            .height(6.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(accent),
                    )
                }
            }
        }
        Spacer(Modifier.width(14.dp))
        Box(Modifier.size(64.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val stroke = 6.dp.toPx()
                val pad = stroke / 2
                drawArc(
                    color = Color.White.copy(alpha = 0.08f),
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = Offset(pad, pad),
                    size = Size(size.width - stroke, size.height - stroke),
                    style = Stroke(stroke, cap = StrokeCap.Round),
                )
                drawArc(
                    color = accent,
                    startAngle = -90f,
                    sweepAngle = 360f * filled,
                    useCenter = false,
                    topLeft = Offset(pad, pad),
                    size = Size(size.width - stroke, size.height - stroke),
                    style = Stroke(stroke, cap = StrokeCap.Round),
                )
            }
            Text(
                if (showMeter) "${(filled * 100).toInt()}" else "—",
                color = colors.ink,
                fontFamily = Plex,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
            )
        }
    }
}

@Composable
private fun MochyGroupBar(
    colors: TaskoColors,
    accent: Color,
    onAccent: Color,
    habitsMode: Boolean,
    group: String,
    menu: Boolean,
    projects: List<Project>,
    archive: Boolean,
    completed: Boolean,
    focus: String,
    day: String,
    openTasks: List<TaskItem>,
    doneTasks: List<TaskItem>,
    habits: List<HabitItem>,
    archived: List<HabitItem>,
    showAnytime: Boolean,
    reduce: Boolean,
    onMenu: () -> Unit,
    onDismissMenu: () -> Unit,
    onGroup: (String) -> Unit,
    onAnytime: () -> Unit,
    onTasks: () -> Unit,
    onHabits: () -> Unit,
) {
    val label = when (group) {
        "all" -> "All"
        "inbox" -> "Inbox"
        else -> projects.find { it.id == group }?.name ?: "All"
    }
    val chipProject = projects.find { it.id == group }
    Row(
        Modifier.fillMaxWidth().padding(bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box {
            Row(
                Modifier
                    .height(40.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(colors.surface)
                    .clickable(onClick = onMenu)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (chipProject != null) {
                    Dot(chipProject.color)
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    label,
                    color = colors.ink,
                    fontFamily = Plex,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 88.dp),
                )
                Text("  ▾", color = colors.faint, fontFamily = Plex, fontSize = 12.sp)
            }
            if (menu) {
                val density = LocalDensity.current
                Popup(
                    alignment = Alignment.TopStart,
                    onDismissRequest = onDismissMenu,
                    offset = IntOffset(0, with(density) { 44.dp.roundToPx() }),
                    properties = PopupProperties(focusable = true),
                ) {
                    var appear by remember { mutableStateOf(false) }
                    LaunchedEffect(Unit) { appear = true }
                    val scale by animateFloatAsState(
                        if (appear) 1f else 0.94f,
                        tween(if (reduce) 0 else 160, easing = FastOutSlowInEasing),
                        label = "menu",
                    )
                    val alpha by animateFloatAsState(
                        if (appear) 1f else 0f,
                        tween(if (reduce) 0 else 120),
                        label = "menu-alpha",
                    )
                    Box(Modifier.graphicsLayer { scaleX = scale; scaleY = scale; this.alpha = alpha }) {
                        GroupMenu(
                            projects,
                            habitsMode,
                            group,
                            accent,
                            colors,
                            archive,
                            completed,
                            focus,
                            day,
                            openTasks,
                            doneTasks,
                            habits,
                            archived,
                            onPick = onGroup,
                        )
                    }
                }
            }
        }
        if (!habitsMode && !completed && !archive) {
            Spacer(Modifier.width(8.dp))
            Box(
                Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(if (showAnytime) accent else colors.surface)
                    .clickable(onClick = onAnytime),
                contentAlignment = Alignment.Center,
            ) {
                Icon(InfinityMark, "Anytime", tint = if (showAnytime) onAccent else colors.muted, modifier = Modifier.size(20.dp))
            }
        }
        Spacer(Modifier.weight(1f))
        ModePills(
            habitsMode = habitsMode,
            accent = accent,
            onAccent = onAccent,
            colors = colors,
            onTasks = onTasks,
            onHabits = onHabits,
        )
    }
}

@Composable
private fun MochyEmpty(habitsMode: Boolean, completed: Boolean, archive: Boolean, group: String, colors: TaskoColors) {
    Column(
        Modifier
            .fillMaxWidth()
            .mochyCard(colors)
            .padding(horizontal = 20.dp, vertical = 26.dp),
    ) {
        Text(
            when {
                habitsMode && archive -> "Archive is quiet"
                habitsMode -> "No habits here"
                completed -> "Nothing finished"
                group == "inbox" -> "Inbox is clear"
                else -> "The day is open"
            },
            color = colors.ink,
            fontFamily = Plex,
            fontWeight = FontWeight.Bold,
            fontSize = 22.sp,
            letterSpacing = (-0.3).sp,
        )
        Text(
            if (archive || completed) "They gather here when ready." else "Add something, or leave it.",
            color = colors.muted,
            fontFamily = Plex,
            fontSize = 14.sp,
            modifier = Modifier.padding(top = 6.dp),
        )
    }
}

@Composable
private fun MochyDock(
    habitsMode: Boolean,
    colors: TaskoColors,
    accent: Color,
    reduce: Boolean,
    onTasks: () -> Unit,
    onHabits: () -> Unit,
    onSearch: () -> Unit,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val addInteraction = remember { MutableInteractionSource() }
    val addPressed by addInteraction.collectIsPressedAsState()
    val addScale by animateFloatAsState(
        if (addPressed) 0.94f else 1f,
        if (reduce) snap() else spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium),
        label = "add",
    )

    Row(
        modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .height(MochyTokensDefault.dockHeight)
            .mochyFrost(colors)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            if (habitsMode) "Habits" else "Tasks",
            color = colors.ink,
            fontFamily = Plex,
            fontWeight = FontWeight.SemiBold,
            fontSize = 15.sp,
            modifier = Modifier.weight(1f).padding(start = 8.dp),
        )
        Box(
            Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.08f))
                .clickable(onClick = onSearch),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.size(18.dp)) {
                drawCircle(Color.White.copy(0.9f), radius = size.minDimension * 0.28f, center = Offset(size.width * 0.38f, size.height * 0.38f), style = Stroke(1.8.dp.toPx()))
                drawLine(Color.White.copy(0.9f), Offset(size.width * 0.55f, size.height * 0.55f), Offset(size.width * 0.78f, size.height * 0.78f), 1.8.dp.toPx(), StrokeCap.Round)
            }
        }
        Spacer(Modifier.width(8.dp))
        Box(
            Modifier
                .graphicsLayer { scaleX = addScale; scaleY = addScale }
                .height(48.dp)
                .widthIn(min = 72.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(accent)
                .clickable(interactionSource = addInteraction, indication = null, onClick = onAdd)
                .padding(horizontal = 22.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text("+", color = colors.onAccent, fontFamily = Plex, fontWeight = FontWeight.Bold, fontSize = 26.sp)
        }
    }
}
