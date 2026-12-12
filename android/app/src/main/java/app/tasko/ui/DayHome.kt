package app.tasko.ui

import android.Manifest
import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import sh.calvin.reorderable.ReorderableColumn
import sh.calvin.reorderable.ReorderableItem
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.zIndex
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import app.tasko.data.Api
import app.tasko.data.Draft
import app.tasko.data.HabitItem
import app.tasko.data.Mark
import app.tasko.data.Partner
import app.tasko.data.Prefs
import app.tasko.data.Project
import app.tasko.data.REMIND_EARLY
import app.tasko.data.TaskItem
import app.tasko.data.addDays
import app.tasko.data.categoryColors
import app.tasko.data.dayName
import app.tasko.data.daysOf
import app.tasko.data.earlyLabel
import app.tasko.data.occursOn
import app.tasko.data.omitMarks
import app.tasko.data.parseSentence
import app.tasko.data.priorityLabel
import app.tasko.data.remindLabel
import app.tasko.data.repeatFromDays
import app.tasko.data.repeatLabel
import app.tasko.data.weekday
import app.tasko.data.weekdayLetter
import app.tasko.remind.ReminderScheduler
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.launch

private data class BoardFrame(val focus: String, val habits: Boolean, val completed: Boolean, val archive: Boolean)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DayHome(
    model: TaskoModel,
    colors: TaskoColors,
    displayName: String,
    themeMode: String,
    onTheme: (String) -> Unit,
    onNamed: (String) -> Unit,
) {
    val state = model.state
    val day = Api.deviceToday()
    var focus by remember { mutableStateOf(day) }
    var completed by remember { mutableStateOf(false) }
    var archive by remember { mutableStateOf(false) }
    var settings by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var taskGroup by remember { mutableStateOf(if (state.projectId.isNullOrBlank() || state.projectId == "all") "all" else state.projectId!!) }
    var habitGroup by remember { mutableStateOf("all") }
    val habitsMode = state.screen == "habits"
    val reduceMotion = prefersReducedMotion()
    val tone = if (habitsMode) colors.habit else colors.task
    val onTone = if (habitsMode) colors.onAccent else colors.onTask
    val group = if (habitsMode) habitGroup else taskGroup
    val scope = rememberCoroutineScope()
    val openTasks = state.rosterOpen
    val doneTasks = state.rosterDone
    val habits = state.rosterHabits
    val archived = state.rosterArchived
    fun matches(project: Project?, selected: String) = when (selected) {
        "all" -> true
        "inbox" -> project == null
        else -> project?.id == selected
    }
    val overdue = openTasks.filter { it.dueOn != null && it.dueOn < day && matches(it.project, taskGroup) }.sortedBy { it.dueOn }
    val dueTasks = (openTasks.filter { it.dueOn == focus } + doneTasks.filter { it.dueOn == focus })
        .filter { matches(it.project, taskGroup) }
        .distinctBy { it.id }
        .sortedWith(compareBy<TaskItem> { it.done }.thenBy { it.title.lowercase() })
    val anytime = if (focus == day) openTasks.filter { it.dueOn == null && matches(it.project, taskGroup) }.sortedBy { it.title.lowercase() } else emptyList()
    val finished = doneTasks.filter { matches(it.project, taskGroup) }.sortedBy { it.title.lowercase() }
    val habitSource = if (archive) archived else habits
    val habitDay = habitSource.filter { matches(it.project, habitGroup) && (archive || occursOn(it.repeat, focus)) }
        .sortedWith(compareBy<HabitItem> { it.position }.thenBy { it.title.lowercase() })
    val taskShown = overdue.size + dueTasks.size + anytime.size
    val taskDone = dueTasks.count { it.done }
    val habitChecked = habits.count { matches(it.project, habitGroup) && occursOn(it.repeat, focus) && it.doneToday }
    val habitScheduled = habits.count { matches(it.project, habitGroup) && occursOn(it.repeat, focus) }
    val archivedShown = archived.count { matches(it.project, habitGroup) }
    val summary = when {
        habitsMode && archive -> if (archivedShown == 0) "No archived habits" else "$archivedShown archived"
        habitsMode && focus == day -> if (habitScheduled == 0) "No habits" else "$habitChecked of $habitScheduled"
        habitsMode -> if (habitDay.isEmpty()) "Nothing scheduled" else "${habitDay.size} scheduled"
        completed -> if (finished.isEmpty()) "Nothing finished" else "${finished.size} finished"
        taskShown == 0 -> "Nothing due"
        else -> "$taskDone of $taskShown"
    }
    val fraction = when {
        habitsMode && focus == day && habitScheduled > 0 -> habitChecked.toFloat() / habitScheduled
        !habitsMode && !completed && taskShown > 0 -> taskDone.toFloat() / taskShown
        else -> 0f
    }
    BackHandler(enabled = menu && state.sheet == null) { menu = false }
    BackHandler(enabled = (completed || archive) && state.sheet == null && !menu) {
        completed = false
        archive = false
    }
    val showMeter = !archive && !completed && ((habitsMode && focus == day && habitScheduled > 0) || (!habitsMode && taskShown > 0))
    val title = when {
        archive -> "Archived"
        completed -> "Completed"
        else -> dayName(focus, day)
    }
    AnimatedContent(
        targetState = settings,
        modifier = Modifier.fillMaxSize(),
        transitionSpec = {
            if (reduceMotion) {
                fadeIn(snap()) togetherWith fadeOut(snap())
            } else {
                val forward = targetState
                val enter = slideInHorizontally(tween(340, easing = FastOutSlowInEasing)) { full -> if (forward) full / 3 else -full / 4 } + fadeIn(tween(200))
                val exit = slideOutHorizontally(tween(260, easing = FastOutSlowInEasing)) { full -> if (forward) -full / 5 else full / 3 } + fadeOut(tween(160))
                enter togetherWith exit
            }
        },
        label = "settings",
    ) { open ->
        if (open) {
            SettingsPage(model, colors, displayName, themeMode, onTheme, onNamed, {
                settings = false
            }, {
                completed = true
                archive = false
                model.setScreen("tasks")
                settings = false
            }, {
                archive = true
                completed = false
                model.setScreen("habits")
                settings = false
            })
        } else {
    Box(Modifier.fillMaxSize().background(colors.bg).edgeBack(completed || archive) {
        menu = false
        completed = false
        archive = false
    }.statusBarsPadding()) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 22.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(displayName, color = colors.ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, letterSpacing = (-0.2).sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Icon(
                    Cog,
                    contentDescription = "Settings",
                    tint = colors.muted,
                    modifier = Modifier.clip(CircleShape).clickable { menu = false; settings = true }.padding(10.dp).size(22.dp),
                )
                Icon(
                    Archive,
                    contentDescription = if (archive) "Show active" else "Archived",
                    tint = if (archive) colors.ink else colors.muted,
                    modifier = Modifier.clip(CircleShape).clickable {
                        menu = false
                        if (archive) {
                            archive = false
                        } else {
                            archive = true
                            completed = false
                            model.setScreen("habits")
                        }
                    }.padding(10.dp).size(22.dp),
                )
            }
            HomeChrome(
                colors = colors,
                reduceMotion = reduceMotion,
                habitsMode = habitsMode,
                completed = completed,
                archive = archive,
                focus = focus,
                day = day,
                title = title,
                summary = summary,
                showMeter = showMeter,
                fraction = fraction,
                group = group,
                menu = menu,
                projects = state.projects,
                openTasks = openTasks,
                doneTasks = doneTasks,
                habits = habits,
                archived = archived,
                onFocus = { focus = it },
                onToday = { focus = day },
                onMenu = { menu = !menu },
                onDismissMenu = { menu = false },
                onGroup = { id -> if (habitsMode) habitGroup = id else taskGroup = id },
                onTasks = {
                    completed = false
                    archive = false
                    model.setScreen("tasks")
                },
                onHabits = {
                    completed = false
                    model.setScreen("habits")
                },
            )
            if (state.offline && (openTasks.isNotEmpty() || habits.isNotEmpty() || finished.isNotEmpty())) {
                Text("Saved on this phone. Syncs when the connection returns.", color = colors.muted, fontFamily = Plex, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 22.dp, vertical = 4.dp).clickable { model.load() })
            }
            if (state.error != null && openTasks.isEmpty() && habits.isEmpty()) {
                Text("Can't reach Tasko.", color = colors.muted, fontFamily = Plex, modifier = Modifier.padding(22.dp).clickable { model.load() })
                Spacer(Modifier.weight(1f))
            } else {
                val frame = BoardFrame(focus, habitsMode, completed, archive)
                AnimatedContent(
                    targetState = frame,
                    modifier = Modifier.weight(1f).flick(enabled = !archive && !completed && state.sheet == null) { delta ->
                        menu = false
                        focus = addDays(focus, delta)
                    },
                    transitionSpec = {
                        if (reduceMotion) {
                            fadeIn(snap()) togetherWith fadeOut(snap())
                        } else {
                            val forward = when {
                                initialState.archive != targetState.archive -> targetState.archive
                                initialState.completed != targetState.completed -> targetState.completed
                                initialState.habits != targetState.habits -> targetState.habits
                                else -> targetState.focus > initialState.focus
                            }
                            val enter = slideInHorizontally(tween(280, easing = FastOutSlowInEasing)) { full -> if (forward) full else -full } + fadeIn(tween(160))
                            val exit = slideOutHorizontally(tween(220, easing = FastOutSlowInEasing)) { full -> if (forward) -full else full } + fadeOut(tween(140))
                            enter togetherWith exit
                        }
                    },
                    label = "board",
                ) { board ->
                val shown = board.focus
                val mode = board.habits
                val showCompleted = board.completed
                val showArchive = board.archive
                val selected = if (mode) habitGroup else taskGroup
                val late = openTasks.filter { it.dueOn != null && it.dueOn < day && matches(it.project, selected) }.sortedBy { it.dueOn }
                val due = (openTasks.filter { it.dueOn == shown } + doneTasks.filter { it.dueOn == shown }).filter { matches(it.project, selected) }.distinctBy { it.id }.sortedWith(compareBy<TaskItem> { it.done }.thenBy { it.title.lowercase() })
                val anyTime = if (shown == day) openTasks.filter { it.dueOn == null && matches(it.project, selected) }.sortedBy { it.title.lowercase() } else emptyList()
                val done = doneTasks.filter { matches(it.project, selected) }.sortedBy { it.title.lowercase() }
                val habitRows = (if (showArchive) archived else habits).filter { matches(it.project, selected) && (showArchive || occursOn(it.repeat, shown)) }.sortedWith(compareBy<HabitItem> { it.position }.thenBy { it.title.lowercase() })
                val nothing = if (mode) habitRows.isEmpty() else if (showCompleted) done.isEmpty() else late.isEmpty() && due.isEmpty() && anyTime.isEmpty()
                val listState = rememberLazyListState()
                LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), state = listState, verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(top = 2.dp, bottom = 4.dp)) {
                    if (nothing) item(key = "empty") {
                        Column(settle(reduceMotion).padding(horizontal = 8.dp, vertical = 28.dp)) {
                            Text(
                                when {
                                    mode && showArchive -> if (selected == "all") "No archived habits." else "None archived in this group."
                                    mode -> if (selected == "all") "Nothing scheduled." else "Nothing scheduled in this group."
                                    showCompleted -> if (selected == "all") "Nothing finished yet." else "Nothing finished in this group."
                                    selected == "all" -> "The day is clear."
                                    selected == "inbox" -> "Inbox is clear."
                                    else -> "Nothing in this group."
                                },
                                color = colors.ink,
                                fontFamily = Plex,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 20.sp,
                                letterSpacing = (-0.4).sp,
                            )
                            Text(
                                if (showArchive || showCompleted) "They will gather here." else "Add one, or leave the day open.",
                                color = colors.muted,
                                fontFamily = Plex,
                                fontSize = 15.sp,
                                modifier = Modifier.padding(top = 6.dp),
                            )
                        }
                    }
                    if (mode && selected == "all") {
                        val bands = stackBands(habitRows, state.projects, true) { it.project }
                        if (!showArchive && bands.any { it.items.size > 1 }) {
                            item(key = "reorder-hint") {
                                Text("Hold to reorder", color = colors.faint, fontFamily = Plex, fontSize = 12.sp, modifier = settle(reduceMotion).padding(start = 8.dp, top = 2.dp))
                            }
                        }
                        items(bands, key = { "habit-${it.id}" }) { band ->
                            HabitBand(
                                band,
                                colors,
                                shown == day && !showArchive,
                                !showArchive,
                                { scope.launch { model.toggleHabit(it.id) } },
                                { ids -> model.reorderHabits(ids) },
                                modifier = settle(reduceMotion),
                            ) { habit -> model.showHabit(habit.id) }
                        }
                    } else if (mode) {
                        if (!showArchive && habitRows.size > 1) {
                            item(key = "reorder-hint") {
                                Text("Hold to reorder", color = colors.faint, fontFamily = Plex, fontSize = 12.sp, modifier = settle(reduceMotion).padding(start = 8.dp, top = 2.dp))
                            }
                        }
                        item(key = "habit-rows") {
                            HabitReorder(
                                habitRows,
                                colors,
                                shown == day && !showArchive,
                                !showArchive && habitRows.size > 1,
                                nested = false,
                                spaced = true,
                                onToggle = { scope.launch { model.toggleHabit(it.id) } },
                                onReorder = { model.reorderHabits(it) },
                                onOpen = { model.showHabit(it.id) },
                            )
                        }
                    } else if (selected == "all") {
                        val faces = buildList {
                            if (showCompleted) done.forEach { add(TaskFace(it, late = false, anytime = false)) }
                            else {
                                if (shown == day) late.forEach { add(TaskFace(it, late = true, anytime = false)) }
                                due.forEach { add(TaskFace(it, late = false, anytime = false)) }
                                if (shown == day) anyTime.forEach { add(TaskFace(it, late = false, anytime = true)) }
                            }
                        }
                        items(stackBands(faces, state.projects, false) { it.task.project }, key = { "task-${it.id}" }) { band ->
                            GroupShell(band.name, band.color, band.items.size, colors, settle(reduceMotion)) {
                                band.items.forEachIndexed { index, face ->
                                    if (index > 0) Box(Modifier.padding(start = 48.dp).fillMaxWidth().height(1.dp).background(colors.line))
                                    TaskCard(face.task, colors, false, face.late, { scope.launch { model.toggleTask(face.task.id) } }, nested = true, anytime = face.anytime) { model.openTask(face.task.id) }
                                }
                            }
                        }
                    } else if (showCompleted) {
                        items(done, key = { it.id }) { task ->
                            TaskCard(task, colors, false, false, { scope.launch { model.toggleTask(task.id) } }, modifier = settle(reduceMotion)) { model.openTask(task.id) }
                        }
                    } else {
                        if (shown == day && late.isNotEmpty()) {
                            item(key = "overdue") { SectionMark("Overdue", colors.high) }
                            items(late, key = { "late-${it.id}" }) { task ->
                                TaskCard(task, colors, selected == "all", true, { scope.launch { model.toggleTask(task.id) } }, modifier = settle(reduceMotion)) { model.openTask(task.id) }
                            }
                        }
                        items(due, key = { it.id }) { task ->
                            TaskCard(task, colors, selected == "all", false, { scope.launch { model.toggleTask(task.id) } }, modifier = settle(reduceMotion)) { model.openTask(task.id) }
                        }
                        if (anyTime.isNotEmpty()) {
                            item(key = "anytime") { SectionMark("Anytime", colors.muted) }
                            items(anyTime, key = { "any-${it.id}" }) { task ->
                                TaskCard(task, colors, selected == "all", false, { scope.launch { model.toggleTask(task.id) } }, modifier = settle(reduceMotion)) { model.openTask(task.id) }
                            }
                        }
                    }
                    item(key = "pad") {
                        if (showArchive) Spacer(Modifier.navigationBarsPadding().height(12.dp)) else Spacer(Modifier.height(8.dp))
                    }
                }
                }
            }
            if (!archive) AddBar(habitsMode, colors) { menu = false; model.openNew() }
        }
    }
        }
    }
    if (state.sheet == "compose" || state.sheet == "detail") {
        val task = (openTasks + doneTasks).find { it.id == state.editingTaskId }
        val habit = (habits + archived).find { it.id == state.editingHabitId }
        ModalBottomSheet(
            onDismissRequest = { model.closeSheet() },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = colors.surface,
            tonalElevation = 0.dp,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            dragHandle = { BottomSheetDefaults.DragHandle(color = colors.line, width = 36.dp, height = 4.dp) },
        ) {
            AnimatedContent(
                targetState = state.sheet,
                transitionSpec = {
                    fadeIn(tween(if (reduceMotion) 0 else 180)) togetherWith fadeOut(tween(if (reduceMotion) 0 else 120))
                },
                label = "sheet",
            ) { sheet ->
                if (sheet == "detail" && habit != null) {
                    HabitDetail(model, habit, colors) { model.editShown() }
                } else {
                    ComposerSheet(model, task, if (state.editingTaskId != null) null else habit, state.projects, if (habitsMode) "habit" else "task", focus, if (group == "all" || group == "inbox") null else group, colors, tone, onTone)
                }
            }
        }
    }
}

@Composable
private fun WeekRail(
    focus: String,
    today: String,
    accent: Color,
    onAccent: Color,
    colors: TaskoColors,
    openTasks: List<TaskItem>,
    doneTasks: List<TaskItem>,
    habits: List<HabitItem>,
    onPick: (String) -> Unit,
) {
    val todayDate = LocalDate.parse(today)
    val anchor = weekStart(todayDate).minusWeeks(52)
    val pages = 104
    fun pageOf(date: LocalDate): Int {
        val days = ChronoUnit.DAYS.between(anchor, weekStart(date))
        return (days / 7).toInt().coerceIn(0, pages - 1)
    }
    val reduce = prefersReducedMotion()
    val pager = rememberPagerState(initialPage = pageOf(LocalDate.parse(focus))) { pages }
    val latestFocus = rememberUpdatedState(focus)
    val latestPick = rememberUpdatedState(onPick)
    LaunchedEffect(focus) {
        val page = pageOf(LocalDate.parse(focus))
        if (pager.currentPage != page && !pager.isScrollInProgress) {
            if (reduce) pager.scrollToPage(page) else pager.animateScrollToPage(page)
        }
    }
    LaunchedEffect(pager) {
        snapshotFlow { pager.settledPage }.collect { page ->
            val start = anchor.plusWeeks(page.toLong())
            val current = LocalDate.parse(latestFocus.value)
            if (current < start || !current.isBefore(start.plusDays(7))) {
                val sameWeekday = start.plusDays((current.dayOfWeek.value % 7).toLong())
                latestPick.value(sameWeekday.toString())
            }
        }
    }
    val shown = anchor.plusWeeks(pager.currentPage.toLong())
    Column(Modifier.fillMaxWidth().padding(top = 2.dp)) {
        Text(
            monthTitle(shown),
            color = colors.muted,
            fontFamily = Plex,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
            letterSpacing = (-0.1).sp,
            modifier = Modifier.padding(start = 22.dp, bottom = 8.dp),
        )
        HorizontalPager(state = pager, modifier = Modifier.fillMaxWidth().height(78.dp), beyondViewportPageCount = 1) { page ->
            val start = anchor.plusWeeks(page.toLong())
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
                repeat(7) { offset ->
                    val date = start.plusDays(offset.toLong()).toString()
                    WeekDay(
                        date = date,
                        selected = date == focus,
                        today = date == today,
                        late = openTasks.any { it.dueOn == date && date < today },
                        task = (openTasks + doneTasks).any { it.dueOn == date },
                        habit = habits.any { occursOn(it.repeat, date) },
                        accent = accent,
                        onAccent = onAccent,
                        colors = colors,
                        reduce = reduce,
                        onPick = { onPick(date) },
                    )
                }
            }
        }
    }
}

@Composable
private fun RowScope.WeekDay(
    date: String,
    selected: Boolean,
    today: Boolean,
    late: Boolean,
    task: Boolean,
    habit: Boolean,
    accent: Color,
    onAccent: Color,
    colors: TaskoColors,
    reduce: Boolean,
    onPick: () -> Unit,
) {
    val fill by animateColorAsState(if (selected) accent else Color.Transparent, tween(if (reduce) 0 else 160), label = "day")
    val letter = if (selected) onAccent.copy(alpha = 0.7f) else if (today) colors.today else colors.faint
    val number = if (selected) onAccent else if (today) colors.today else colors.ink
    Column(Modifier.weight(1f).clickable(onClick = onPick), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(
            Modifier.width(42.dp).clip(RoundedCornerShape(16.dp)).background(fill).padding(top = 7.dp, bottom = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(weekdayLetter(date), color = letter, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, letterSpacing = 0.3.sp)
            Text(LocalDate.parse(date).dayOfMonth.toString(), color = number, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, letterSpacing = (-0.4).sp, modifier = Modifier.padding(top = 1.dp))
        }
        Row(Modifier.padding(top = 5.dp).height(6.dp), horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
            if (late) Box(Modifier.size(4.dp).clip(CircleShape).background(colors.high))
            else if (task) Box(Modifier.size(4.dp).clip(CircleShape).background(colors.task))
            if (habit) Box(Modifier.size(4.dp).clip(CircleShape).background(colors.habit))
        }
    }
}

private fun weekStart(date: LocalDate): LocalDate = date.minusDays((date.dayOfWeek.value % 7).toLong())

private fun monthTitle(start: LocalDate): String {
    val end = start.plusDays(6)
    fun name(date: LocalDate) = date.month.name.lowercase().replaceFirstChar { it.titlecase() }
    return if (start.month == end.month) name(start) else "${name(start).take(3)} – ${name(end).take(3)}"
}

@Composable
private fun TaskCard(task: TaskItem, colors: TaskoColors, showGroup: Boolean, late: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier, nested: Boolean = false, anytime: Boolean = false, onOpen: () -> Unit) {
    val reminder = remindLabel(task.remindAt, task.remindEarly)
    val priority = priorityLabel(task.priority)
    val groupName = task.project?.name ?: "Inbox"
    val groupColor = task.project?.color?.let(::parseHex) ?: colors.faint
    val surface = if (nested) modifier.fillMaxWidth().background(colors.surface) else modifier.fillMaxWidth().paper(colors, radius = 18.dp)
    SwipeCard(task.done, true, colors.task, colors.onTask, colors, nested, onComplete = onToggle, onOpen = onOpen) {
    Row(
        surface.clickable(onClick = onOpen).padding(horizontal = 14.dp, vertical = if (nested) 8.dp else 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CheckBox(task.done, colors.task, colors.onTask, onToggle)
        Spacer(Modifier.width(12.dp))
        val titleColor by animateColorAsState(if (task.done) colors.muted else colors.ink, tween(if (prefersReducedMotion()) 0 else 180), label = "title")
        Column(Modifier.weight(1f)) {
            Text(task.title, color = titleColor, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, letterSpacing = (-0.3).sp, lineHeight = 20.sp, textDecoration = if (task.done) TextDecoration.LineThrough else null, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val detail = listOfNotNull(
                task.assignee?.name,
                task.subtasks.takeIf { it.isNotEmpty() }?.let { steps -> "${steps.count { !it.done }} of ${steps.size}" },
            )
            if (detail.isNotEmpty()) Text(detail.joinToString("  ·  "), color = colors.muted, fontFamily = Plex, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            noteGlance(task.notes)?.let { Text(it, color = colors.muted, fontFamily = Plex, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
        if (late || anytime || showGroup || priority != null || reminder != null) {
            Spacer(Modifier.width(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                if (late) MetaChip("Late", colors, tint = colors.high, fill = colors.high.copy(alpha = 0.12f))
                if (anytime) MetaChip("Anytime", colors)
                if (showGroup) MetaChip(groupName, colors, dot = groupColor)
                if (priority != null) {
                    val tint = when (task.priority) {
                        3 -> colors.high
                        2 -> colors.today
                        else -> colors.task
                    }
                    MetaChip(priority, colors, tint = tint)
                }
                if (reminder != null) MetaChip(reminder, colors)
            }
        }
    }
    }
}

@Composable
private fun HabitCard(habit: HabitItem, colors: TaskoColors, canCheck: Boolean, showGroup: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier, gesture: Modifier = Modifier, raised: Boolean = false, nested: Boolean = false, onOpen: () -> Unit) {
    val reminder = remindLabel(habit.remindAt, habit.remindEarly)
    val groupName = habit.project?.name ?: "Inbox"
    val groupColor = habit.project?.color?.let(::parseHex) ?: colors.habit
    val frame = if (nested) Modifier.fillMaxWidth().background(colors.surface) else Modifier.fillMaxWidth().paper(colors, raised, radius = 18.dp)
    SwipeCard(habit.doneToday, canCheck, colors.habit, colors.onAccent, colors, nested, gesturesEnabled = !raised, onComplete = onToggle, onOpen = onOpen) {
    Row(
        modifier.then(frame).clickable(onClick = onOpen).then(gesture).padding(start = 14.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (canCheck) {
            CheckBox(habit.doneToday, colors.habit, colors.onAccent, onToggle)
            Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(habit.title, color = colors.ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, letterSpacing = (-0.3).sp, lineHeight = 20.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (habit.partners.isNotEmpty()) {
                Text(
                    habit.partners.joinToString("  ·  ") { "${it.name} ${if (it.doneToday) "done" else "not yet"}" },
                    color = colors.muted,
                    fontFamily = Plex,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (showGroup && !nested) {
            Spacer(Modifier.width(8.dp))
            MetaChip(groupName, colors, dot = groupColor)
        }
        if (reminder != null) {
            Spacer(Modifier.width(8.dp))
            Text(reminder, color = colors.muted, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, maxLines = 1)
        }
        StreakPill(habit.streak, habit.doneToday, colors)
    }
    }
}

@Composable
private fun StreakPill(streak: Int, done: Boolean, colors: TaskoColors) {
    val reduce = prefersReducedMotion()
    val shine = remember { Animatable(1f) }
    val scale = remember { Animatable(1f) }
    var armed by remember { mutableStateOf(false) }
    LaunchedEffect(done) {
        if (armed && done && !reduce) {
            shine.snapTo(0f)
            scale.snapTo(0.84f)
            launch { scale.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium)) }
            shine.animateTo(1f, tween(760, easing = FastOutSlowInEasing))
        }
        armed = true
    }
    val gold = done && streak > 0
    val fill = when {
        gold -> Color(0xFFF0C14B)
        streak > 0 -> colors.habit.copy(alpha = 0.14f)
        else -> colors.sunken
    }
    val ink = when {
        gold -> Color(0xFF4A3008)
        streak > 0 -> colors.habit
        else -> colors.faint
    }
    Box(
        Modifier.padding(start = 10.dp).graphicsLayer {
            scaleX = scale.value
            scaleY = scale.value
        }.then(if (gold && shine.value < 1f) Modifier.shadow(10.dp, RoundedCornerShape(8.dp), ambientColor = Color(0x66F0C14B), spotColor = Color(0xAAF0C14B)) else Modifier)
            .clip(RoundedCornerShape(8.dp))
            .background(fill),
    ) {
        Text(streak.toString(), color = ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, letterSpacing = (-0.3).sp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
        if (shine.value < 1f) {
            Box(
                Modifier.matchParentSize().graphicsLayer { translationX = (shine.value * 2.2f - 1.1f) * size.width }.background(
                    Brush.horizontalGradient(
                        0f to Color.Transparent,
                        0.35f to Color.Transparent,
                        0.5f to Color(0xFFFFF6D0),
                        0.65f to Color.Transparent,
                        1f to Color.Transparent,
                    ),
                ),
            )
        }
    }
}

@Composable
private fun MetaChip(text: String, colors: TaskoColors, modifier: Modifier = Modifier, dot: Color? = null, tint: Color = colors.muted, fill: Color = colors.sunken) {
    Row(
        modifier.clip(RoundedCornerShape(6.dp)).background(fill).padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (dot != null) {
            Box(Modifier.size(6.dp).clip(CircleShape).background(dot))
            Spacer(Modifier.width(5.dp))
        }
        Text(text, color = tint, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun CheckBox(done: Boolean, fill: Color, onFill: Color, onClick: () -> Unit) {
    val reduce = prefersReducedMotion()
    val view = LocalView.current
    val bg by animateColorAsState(if (done) fill else Color.Transparent, tween(if (reduce) 0 else 180), label = "check")
    val line by animateColorAsState(if (done) fill else fill.copy(alpha = 0.55f), tween(if (reduce) 0 else 180), label = "check-line")
    val pop by animateFloatAsState(
        targetValue = if (done) 1f else 0f,
        animationSpec = when {
            reduce -> snap()
            done -> spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)
            else -> tween(140)
        },
        label = "check-pop",
    )
    val ring = remember { Animatable(1f) }
    var armed by remember { mutableStateOf(false) }
    LaunchedEffect(done) {
        if (armed && done) {
            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            if (!reduce) {
                ring.snapTo(0f)
                ring.animateTo(1f, tween(460, easing = FastOutSlowInEasing))
            }
        }
        armed = true
    }
    Box(Modifier.size(22.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier.matchParentSize().graphicsLayer {
                val spread = 0.85f + ring.value * 1.25f
                scaleX = spread
                scaleY = spread
                alpha = (1f - ring.value) * 0.5f
            }.border(1.5.dp, fill, CircleShape),
        )
        Box(
            Modifier.fillMaxSize().clip(CircleShape).background(bg).border(1.5.dp, line, CircleShape).clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            if (pop > 0.01f) {
                Text(
                    "✓",
                    color = onFill,
                    fontSize = 12.sp,
                    fontFamily = Plex,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.graphicsLayer {
                        scaleX = pop
                        scaleY = pop
                        alpha = if (done) 1f else pop
                    },
                )
            }
        }
    }
}

private fun countFor(id: String, habitsMode: Boolean, archive: Boolean, completed: Boolean, focus: String, day: String, openTasks: List<TaskItem>, doneTasks: List<TaskItem>, habits: List<HabitItem>, archived: List<HabitItem>): Int {
    fun matches(project: Project?) = id == "all" || (id == "inbox" && project == null) || project?.id == id
    if (habitsMode) {
        val source = if (archive) archived else habits
        return source.count { matches(it.project) && (archive || occursOn(it.repeat, focus)) }
    }
    if (completed) return doneTasks.count { matches(it.project) }
    val due = (openTasks + doneTasks).filter { matches(it.project) && it.dueOn == focus }.distinctBy { it.id }.size
    if (focus != day) return due
    val extra = openTasks.count { matches(it.project) && (it.dueOn == null || it.dueOn < day) }
    return due + extra
}

@Composable
private fun HabitDetail(model: TaskoModel, habit: HabitItem, colors: TaskoColors, onEdit: () -> Unit) {
    val day = Api.deviceToday()
    var month by remember(habit.id) { mutableStateOf(day.take(7)) }
    var marks by remember(habit.id) { mutableStateOf(emptyList<String>()) }
    var confirmDelete by remember(habit.id) { mutableStateOf(false) }
    var message by remember(habit.id) { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    LaunchedEffect(habit.id, habit.total, habit.doneToday) { marks = runCatching { model.habitMarks(habit.id) }.getOrDefault(emptyList()) }
    val marked = marks.toSet()
    val created = if (habit.createdAt > 0) Instant.ofEpochMilli(habit.createdAt).atZone(ZoneId.systemDefault()).toLocalDate().toString() else day
    Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 22.dp, vertical = 8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(habit.title, color = colors.ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 28.sp, letterSpacing = (-0.8).sp, modifier = Modifier.weight(1f))
            if (habit.mine) Text("Edit", color = colors.habit, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, modifier = Modifier.padding(start = 12.dp).clickable(onClick = onEdit).padding(vertical = 8.dp))
        }
        remindLabel(habit.remindAt, habit.remindEarly)?.let { Text(it, color = colors.muted, fontFamily = Plex, modifier = Modifier.padding(top = 4.dp)) }
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(colors.sunken).padding(vertical = 14.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            Stat("Streak", habit.streak, colors)
            Stat("Total", habit.total, colors)
            Stat("Best", habit.best, colors)
        }
        val label = LocalDate.parse("$month-01").month.name.lowercase().replaceFirstChar { it.titlecase() } + " " + month.take(4)
        Column(Modifier.padding(top = 16.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(colors.sunken).flick { month = shiftMonth(month, it) }.padding(horizontal = 10.dp, vertical = 12.dp)) {
            Text("History", color = colors.muted, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, modifier = Modifier.padding(start = 6.dp))
            Row(Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(label, color = colors.ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, letterSpacing = (-0.3).sp, modifier = Modifier.weight(1f).padding(start = 6.dp))
                Text("‹", color = colors.ink, fontFamily = Plex, fontSize = 18.sp, modifier = Modifier.clip(CircleShape).clickable { month = shiftMonth(month, -1) }.padding(horizontal = 12.dp, vertical = 4.dp))
                Text("›", color = colors.ink, fontFamily = Plex, fontSize = 18.sp, modifier = Modifier.clip(CircleShape).clickable { month = shiftMonth(month, 1) }.padding(horizontal = 12.dp, vertical = 4.dp))
            }
            val heads = listOf("M", "T", "W", "T", "F", "S", "S")
            Row(Modifier.fillMaxWidth().padding(bottom = 4.dp)) { heads.forEach { Text(it, color = colors.faint, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, modifier = Modifier.weight(1f), textAlign = TextAlign.Center) } }
            AnimatedContent(
                targetState = month,
                transitionSpec = {
                    val forward = targetState > initialState
                    (fadeIn(tween(180)) + slideInHorizontally { if (forward) it / 5 else -it / 5 }) togetherWith (fadeOut(tween(120)) + slideOutHorizontally { if (forward) -it / 5 else it / 5 })
                },
                label = "month",
            ) { shown ->
                Column {
                    monthCells(shown).chunked(7).forEach { week ->
                        Row(Modifier.fillMaxWidth()) {
                            week.forEach { date ->
                                val inside = date != null && date.startsWith(shown)
                                val done = date != null && marked.contains(date)
                                val missed = date != null && inside && date >= created && date < day && occursOn(habit.repeat, date) && !done
                                val today = date == day
                                val fill by animateColorAsState(when {
                                    done -> colors.habit
                                    missed -> colors.high.copy(alpha = 0.18f)
                                    else -> Color.Transparent
                                }, tween(180), label = "cell")
                                Box(Modifier.weight(1f).height(40.dp).padding(3.dp).clip(RoundedCornerShape(12.dp)).background(fill).border(if (today && !done) 1.dp else 0.dp, colors.today.copy(alpha = 0.7f), RoundedCornerShape(12.dp)).clickable(enabled = date != null && date <= day) {
                                    if (date != null) {
                                        val before = marks
                                        marks = if (date in before) before.filter { it != date } else (before + date).sorted()
                                        scope.launch {
                                            if (model.toggleHabitOn(habit.id, date) != null) marks = before
                                        }
                                    }
                                }, contentAlignment = Alignment.Center) {
                                    if (date != null && inside) Text(LocalDate.parse(date).dayOfMonth.toString(), color = if (done) colors.onAccent else colors.ink, fontFamily = Plex, fontSize = 13.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
        Together(model, habit, colors)
        if (habit.mine) {
            Spacer(Modifier.height(20.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(colors.line))
            if (message.isNotBlank()) Text(message, color = colors.danger, fontFamily = Plex, fontSize = 13.sp, modifier = Modifier.fillMaxWidth().padding(top = 12.dp))
            if (confirmDelete) {
                Text("This removes the habit and its history.", color = colors.muted, fontFamily = Plex, fontSize = 13.sp, modifier = Modifier.fillMaxWidth().padding(top = 12.dp))
                Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                    Text("Cancel", color = colors.ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable { confirmDelete = false }.padding(horizontal = 8.dp, vertical = 14.dp))
                    Text("Delete habit", color = colors.danger, fontFamily = Plex, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 8.dp).clickable {
                        scope.launch {
                            val error = model.deleteHabit(habit.id)
                            if (error == null) model.closeSheet() else message = error
                        }
                    }.padding(horizontal = 8.dp, vertical = 14.dp))
                }
            } else {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(if (habit.archived) "Restore" else "Archive", color = colors.ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable {
                        scope.launch { model.archiveHabit(habit.id, !habit.archived) }
                    }.padding(vertical = 14.dp))
                    Text("Delete", color = colors.danger, fontFamily = Plex, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable { confirmDelete = true }.padding(vertical = 14.dp))
                }
            }
        }
    }
}

@Composable
private fun Together(model: TaskoModel, habit: HabitItem, colors: TaskoColors) {
    val context = LocalContext.current
    var username by remember(habit.id) { mutableStateOf("") }
    var note by remember(habit.id) { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val signedIn = Prefs.accountToken(context).isNotBlank()
    if (habit.partners.isEmpty() && !habit.mine) return
    Spacer(Modifier.height(16.dp))
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(colors.sunken).padding(14.dp)) {
    Text("With", color = colors.ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
    Text("Each person keeps their own streak.", color = colors.muted, fontFamily = Plex, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp, bottom = 8.dp))
    habit.partners.forEach { person ->
        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(person.name, color = colors.ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Text(if (person.doneToday) "Done" else "Not yet", color = if (person.doneToday) colors.habit else colors.muted, fontFamily = Plex, fontSize = 13.sp)
            Text("${person.streak}", color = colors.faint, fontFamily = Plex, fontSize = 13.sp, modifier = Modifier.padding(start = 10.dp))
            if (habit.mine) Text("Remove", color = colors.danger, fontFamily = Plex, fontSize = 13.sp, modifier = Modifier.clickable {
                scope.launch { note = model.unshareHabit(habit.id, person.id).orEmpty() }
            }.padding(start = 12.dp))
        }
    }
    if (!habit.mine) return
    if (!signedIn) {
        Text("Create an account to share this habit.", color = colors.muted, fontFamily = Plex, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
        return
    }
    Spacer(Modifier.height(8.dp))
    Field(username, { username = it }, "Username", colors)
    if (note.isNotBlank()) Text(note, color = colors.danger, fontFamily = Plex, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
    Text("Share", color = colors.ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable {
        val handle = username.trim()
        if (handle.isBlank()) return@clickable
        scope.launch {
            note = model.shareHabit(habit.id, handle).orEmpty()
            if (note.isBlank()) username = ""
        }
    }.padding(top = 8.dp))
    }
}

@Composable
private fun Stat(label: String, value: Int, colors: TaskoColors) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value.toString(), color = colors.habit, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 28.sp)
        Text(label, color = colors.muted, fontFamily = Plex, fontSize = 13.sp)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ComposerSheet(
    model: TaskoModel,
    task: TaskItem?,
    habit: HabitItem?,
    projects: List<Project>,
    prefer: String,
    anchor: String,
    defaultProjectId: String?,
    colors: TaskoColors,
    accent: Color,
    onAccent: Color,
) {
    val day = Api.deviceToday()
    var text by remember(task?.id, habit?.id) { mutableStateOf(task?.title ?: habit?.title ?: "") }
    var heldDate by remember(task?.id, habit?.id) { mutableStateOf(false) }
    var holdDate by remember(task?.id, habit?.id) { mutableStateOf<String?>(null) }
    var heldRepeat by remember(task?.id, habit?.id) { mutableStateOf(false) }
    var holdRepeat by remember(task?.id, habit?.id) { mutableStateOf<String?>(null) }
    var heldPriority by remember(task?.id, habit?.id) { mutableStateOf(false) }
    var holdPriority by remember(task?.id, habit?.id) { mutableStateOf(0) }
    var heldGroup by remember(task?.id, habit?.id) { mutableStateOf(false) }
    var holdGroup by remember(task?.id, habit?.id) { mutableStateOf<String?>(null) }
    var heldNotes by remember(task?.id, habit?.id) { mutableStateOf(false) }
    var holdNotes by remember(task?.id, habit?.id) { mutableStateOf(task?.notes ?: habit?.notes ?: "") }
    var heldRemind by remember(task?.id, habit?.id) { mutableStateOf(false) }
    var holdRemind by remember(task?.id, habit?.id) { mutableStateOf<String?>(null) }
    var holdEarly by remember(task?.id, habit?.id) { mutableStateOf<Int?>(null) }
    var panel by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf("") }
    var pickingDate by remember { mutableStateOf(false) }
    var pickingTime by remember { mutableStateOf(false) }
    var assignee by remember(task?.id) { mutableStateOf(task?.assignee) }
    var steps by remember(task?.id) { mutableStateOf<List<Pair<String?, String>>>(task?.subtasks?.map { step -> Pair(step.id, step.title) } ?: emptyList()) }
    var removedSteps by remember(task?.id) { mutableStateOf(listOf<String>()) }
    var stepDraft by remember(task?.id) { mutableStateOf("") }
    var people by remember(task?.id) { mutableStateOf(listOf<Partner>()) }
    val scope = rememberCoroutineScope()
    val kind = when {
        task != null -> "task"
        habit != null -> "habit"
        else -> prefer
    }
    val names = projects.filter { it.kind == kind }.map { it.name }
    val draft = parseSentence(text, day, names, if (task != null) "task" else if (habit != null) "habit" else prefer)
    val repeat = when {
        heldRepeat -> holdRepeat
        draft.heardRepeat -> draft.repeat
        else -> task?.repeat ?: habit?.repeat
    }
    val schedule = if (kind == "habit") repeat ?: "daily" else repeat
    val dueOn = when {
        heldDate -> holdDate
        draft.heardDate -> draft.dueOn
        task != null -> task.dueOn
        habit != null -> null
        kind == "task" -> anchor
        else -> null
    }
    val priority = when {
        heldPriority -> holdPriority
        draft.heardPriority -> draft.priority
        else -> task?.priority ?: habit?.priority ?: 0
    }
    val allowed = projects.filter { it.kind == kind }
    val savedGroup = task?.project?.id ?: habit?.project?.id ?: defaultProjectId
    val projectId = when {
        heldGroup -> holdGroup
        draft.heardGroup -> allowed.find { it.name.equals(draft.group, true) }?.id
        allowed.any { it.id == savedGroup } || savedGroup == null -> savedGroup
        else -> null
    }
    val notes = when {
        heldNotes -> holdNotes
        draft.heardNotes -> draft.notes
        else -> task?.notes ?: habit?.notes ?: ""
    }
    val remindAt = when {
        heldRemind -> holdRemind
        draft.heardRemind -> draft.remindAt
        else -> task?.remindAt ?: habit?.remindAt
    }
    val remindEarly = when {
        heldRemind -> holdEarly
        draft.heardRemind -> draft.remindEarly
        else -> task?.remindEarly ?: habit?.remindEarly
    }
    fun drop(fields: Set<String>, marks: List<Mark> = draft.marks) {
        text = omitMarks(text, marks, fields)
    }
    val dateText = dateSummary(kind, dueOn, schedule, day)
    val tone = if (kind == "habit") colors.habit else colors.task
    val onTone = if (kind == "habit") colors.onAccent else colors.onTask
    Column(Modifier.heightIn(max = 680.dp).verticalScroll(rememberScrollState()).imePadding().navigationBarsPadding().padding(horizontal = 22.dp).padding(top = 8.dp)) {
        SentenceField(text, draft, colors, tone) { text = it }
        if (kind == "task") {
            Column(Modifier.padding(top = 12.dp)) {
                Text("Subtasks", color = colors.muted, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                for ((stepId, stepTitle) in steps) {
                    Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (stepId != null) {
                            val done = task?.subtasks?.find { it.id == stepId }?.done == true
                            CheckBox(done, colors.task, colors.onTask) { scope.launch { model.toggleTask(stepId) } }
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(stepTitle, color = colors.ink, fontFamily = Plex, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("Remove", color = colors.danger, fontFamily = Plex, fontSize = 13.sp, modifier = Modifier.clickable {
                            if (stepId != null) removedSteps = removedSteps + stepId
                            steps = steps.filterNot { it.first == stepId && it.second == stepTitle }
                        })
                    }
                }
                Field(stepDraft, { stepDraft = it }, "Add a step", colors)
                Text("Add", color = onTone, fontFamily = Plex, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp).align(Alignment.End).clip(RoundedCornerShape(12.dp)).background(if (stepDraft.isBlank()) tone.copy(alpha = 0.4f) else tone).clickable(enabled = stepDraft.isNotBlank()) {
                    steps = steps + (null to stepDraft.trim())
                    stepDraft = ""
                }.padding(horizontal = 12.dp, vertical = 10.dp))
            }
            Text("Note", color = colors.muted, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, modifier = Modifier.padding(top = 14.dp))
            NoteEditor(notes, { heldNotes = true; holdNotes = it }, colors, tone, onTone)
        } else {
            BasicTextField(notes, { heldNotes = true; holdNotes = it }, textStyle = TextStyle(color = colors.muted, fontFamily = Plex, fontSize = 15.sp), cursorBrush = SolidColor(colors.ink), modifier = Modifier.fillMaxWidth().padding(top = 8.dp), decorationBox = { inner ->
                if (notes.isEmpty()) Text("Add a note", color = colors.faint, fontFamily = Plex, fontSize = 15.sp)
                inner()
            })
        }
        Spacer(Modifier.height(8.dp))
        PropRow("When", if (dateText == "Date") "Anytime" else dateText, dateText != "Date", colors.today, colors, panel == "date") { panel = if (panel == "date") null else "date" }
        Chooser(panel == "date") {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(colors.sunken).padding(12.dp)) {
                ChipRow(listOf("Today", "Tomorrow", "Next week", "No date"), when {
                    kind == "task" && dueOn == day && schedule == null -> "Today"
                    dueOn == addDays(day, 1) && schedule == null -> "Tomorrow"
                    dueOn == addDays(day, 7) && schedule == null -> "Next week"
                    dueOn == null && schedule == null -> "No date"
                    else -> ""
                }, tone, onTone, colors) { label ->
                    heldDate = true
                    heldRepeat = true
                    when (label) {
                        "Today" -> { holdDate = day; holdRepeat = null }
                        "Tomorrow" -> { holdDate = addDays(day, 1); holdRepeat = null }
                        "Next week" -> { holdDate = addDays(day, 7); holdRepeat = null }
                        else -> { holdDate = null; holdRepeat = null }
                    }
                    drop(setOf("date", "repeat"))
                }
                Text(dueOn ?: "Pick a date", color = colors.ink, fontFamily = Plex, modifier = Modifier.padding(top = 8.dp).clickable { pickingDate = true })
                Spacer(Modifier.height(8.dp))
                ChipRow(listOf("Every day", "Weekdays", "Every month", "Once"), when (schedule) {
                    "daily" -> "Every day"
                    "weekdays" -> "Weekdays"
                    else -> if (schedule?.startsWith("monthly:") == true) "Every month" else if (schedule == null) "Once" else ""
                }, tone, onTone, colors) { label ->
                    heldRepeat = true
                    when (label) {
                        "Every day" -> { holdRepeat = "daily"; heldDate = true; holdDate = null }
                        "Weekdays" -> { holdRepeat = "weekdays"; heldDate = true; holdDate = null }
                        "Every month" -> holdRepeat = "monthly:${(dueOn ?: day).takeLast(2).toInt()}"
                        else -> holdRepeat = null
                    }
                    drop(setOf("repeat", "date"))
                }
                Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    listOf(1 to "M", 2 to "T", 3 to "W", 4 to "T", 5 to "F", 6 to "S", 0 to "S").forEach { (index, letter) ->
                        val on = schedule != null && !schedule.startsWith("monthly:") && daysOf(schedule).contains(index)
                        Box(Modifier.size(36.dp).clip(CircleShape).background(if (on) tone else colors.surface).clickable {
                            val base = if (schedule != null && !schedule.startsWith("monthly:")) daysOf(schedule) else emptyList()
                            val next = if (base.contains(index)) base.filter { it != index } else base + index
                            heldRepeat = true
                            holdRepeat = repeatFromDays(next)
                            drop(setOf("repeat"))
                        }, contentAlignment = Alignment.Center) {
                            Text(letter, color = if (on) onTone else colors.muted, fontFamily = Plex, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
        PropRow("Priority", priorityLabel(priority) ?: "None", priority > 0, when (priority) { 3 -> colors.high; 2 -> colors.today; 1 -> colors.task; else -> colors.faint }, colors, panel == "priority") { panel = if (panel == "priority") null else "priority" }
        Chooser(panel == "priority") {
            ChipRow(listOf("None", "Low", "Medium", "High"), priorityLabel(priority) ?: "None", tone, onTone, colors) { label ->
                heldPriority = true
                holdPriority = when (label) { "Low" -> 1; "Medium" -> 2; "High" -> 3; else -> 0 }
                drop(setOf("priority"))
            }
        }
        if (kind == "task") {
            val groupId = projectId
            LaunchedEffect(groupId) {
                if (groupId.isNullOrBlank()) {
                    people = emptyList()
                    assignee = null
                } else {
                    val loaded = model.people(groupId)
                    people = loaded
                    if (loaded.isNotEmpty() && loaded.none { it.id == assignee?.id }) assignee = null
                }
            }
            if (people.size > 1) {
                PropRow("Assign", assignee?.name ?: "Anyone", assignee != null, tone, colors, panel == "assign") { panel = if (panel == "assign") null else "assign" }
                Chooser(panel == "assign") {
                    ChipRow(listOf("Anyone") + people.map { it.name }, assignee?.name ?: "Anyone", tone, onTone, colors) { label ->
                        assignee = people.find { it.name == label }
                        drop(setOf("assign"))
                    }
                }
            }
        }
        PropRow("Group", allowed.find { it.id == projectId }?.name ?: "Inbox", true, colors.ink, colors, panel == "group") { panel = if (panel == "group") null else "group" }
        Chooser(panel == "group") {
            ChipRow(listOf("Inbox") + allowed.map { it.name }, allowed.find { it.id == projectId }?.name ?: "Inbox", tone, onTone, colors) { label ->
                heldGroup = true
                holdGroup = allowed.find { it.name == label }?.id
                drop(setOf("group"))
            }
        }
        PropRow("Remind", remindLabel(remindAt, remindEarly) ?: "None", remindAt != null, tone, colors, panel == "remind") { panel = if (panel == "remind") null else "remind" }
        Chooser(panel == "remind") {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(colors.sunken).padding(12.dp)) {
                Text(remindAt?.let { app.tasko.data.clockLabel(it) } ?: "Set a time", color = colors.ink, fontFamily = Plex, modifier = Modifier.clickable { pickingTime = true }.padding(bottom = 8.dp))
                ChipRow(REMIND_EARLY.map { earlyLabel(it) } + "None", if (remindAt == null) "None" else earlyLabel(remindEarly ?: 0), tone, onTone, colors) { label ->
                    heldRemind = true
                    if (label == "None") { holdRemind = null; holdEarly = null }
                    else {
                        holdEarly = REMIND_EARLY.first { earlyLabel(it) == label }
                        holdRemind = remindAt ?: "09:00"
                        if (kind == "task" && dueOn == null) { heldDate = true; holdDate = day }
                    }
                    drop(setOf("remind"))
                }
                Text("Rings on this phone, even when Tasko is closed.", color = colors.muted, fontFamily = Plex, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
            }
        }
        if (message.isNotBlank()) Text(message, color = colors.danger, fontFamily = Plex, modifier = Modifier.padding(top = 8.dp))
        val title = draft.title
        Text(if (task != null || habit != null) "Save" else "Add", color = onTone, fontFamily = Plex, fontWeight = FontWeight.SemiBold, textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.padding(top = 16.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(tone.copy(alpha = if (title.isBlank()) 0.4f else 1f)).clickable(enabled = title.isNotBlank()) {
            scope.launch {
                val error = if (kind == "habit") model.saveHabit(title, projectId, null, habit?.category?.id, null, categoryColors.first(), priority, notes.ifBlank { null }, schedule ?: "daily", remindAt, remindEarly)
                else model.saveTask(title, projectId, null, task?.category?.id, null, categoryColors.first(), if (remindAt != null && dueOn == null) day else dueOn, priority, storedNote(notes), repeat, remindAt, remindEarly, assignee, steps, removedSteps)
                message = error.orEmpty()
            }
        }.padding(vertical = 16.dp))
        if (task != null || habit != null) {
            Text("Delete", color = colors.danger, fontFamily = Plex, fontWeight = FontWeight.SemiBold, modifier = Modifier.fillMaxWidth().clickable {
                scope.launch {
                    val error = if (task != null) model.deleteTask(task.id) else model.deleteHabit(habit!!.id)
                    if (error == null) model.closeSheet() else message = error
                }
            }.padding(vertical = 12.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
        Spacer(Modifier.height(8.dp))
    }
    if (pickingDate) {
        val picker = rememberDatePickerState()
        DatePickerDialog(onDismissRequest = { pickingDate = false }, confirmButton = {
            TextButton(onClick = {
                picker.selectedDateMillis?.let {
                    heldDate = true
                    holdDate = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toString()
                    drop(setOf("date"))
                }
                pickingDate = false
            }) { Text("Set") }
        }) { DatePicker(picker) }
    }
    if (pickingTime) {
        val initial = remindAt?.split(":") ?: listOf("9", "0")
        val picker = rememberTimePickerState(initial.getOrNull(0)?.toIntOrNull() ?: 9, initial.getOrNull(1)?.toIntOrNull() ?: 0)
        AlertDialog(onDismissRequest = { pickingTime = false }, confirmButton = {
            TextButton(onClick = {
                heldRemind = true
                holdRemind = "%02d:%02d".format(picker.hour, picker.minute)
                holdEarly = remindEarly ?: 0
                if (kind == "task" && dueOn == null) { heldDate = true; holdDate = day }
                drop(setOf("remind"))
                pickingTime = false
            }) { Text("Set") }
        }, dismissButton = { TextButton(onClick = { pickingTime = false }) { Text("Cancel") } }, text = { TimePicker(picker) })
    }
}

@Composable
private fun SentenceField(text: String, draft: Draft, colors: TaskoColors, accent: Color, onChange: (String) -> Unit) {
    val styled = buildAnnotatedString {
        if (text.isEmpty()) return@buildAnnotatedString
        val marks = draft.marks.sortedBy { it.start }
        var cursor = 0
        for (mark in marks) {
            if (mark.start < cursor || mark.start > text.length) continue
            append(text.substring(cursor, mark.start))
            withStyle(SpanStyle(color = accent, background = accent.copy(alpha = 0.24f))) { append(text.substring(mark.start, mark.end.coerceAtMost(text.length))) }
            cursor = mark.end
        }
        if (cursor < text.length) append(text.substring(cursor))
    }
    BasicTextField(text, onChange, textStyle = TextStyle(color = Color.Transparent, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 26.sp), cursorBrush = SolidColor(colors.ink), modifier = Modifier.fillMaxWidth().padding(top = 8.dp), decorationBox = { inner ->
        Box {
            if (text.isEmpty()) Text("Buy milk tomorrow, or shower every day", color = colors.faint, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 26.sp)
            else Text(styled, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 26.sp, color = colors.ink)
            inner()
        }
    })
}

@Composable
private fun PropRow(label: String, value: String, set: Boolean, valueColor: Color, colors: TaskoColors, open: Boolean, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(label, color = colors.muted, fontFamily = Plex, fontSize = 15.sp, modifier = Modifier.weight(1f))
            Text(value, color = if (set) valueColor else colors.faint, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val turn by animateFloatAsState(if (open) 90f else 0f, tween(200), label = "chevron")
            Text("  ›", color = colors.faint, fontFamily = Plex, modifier = Modifier.graphicsLayer { rotationZ = turn })
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(colors.line))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChipRow(labels: List<String>, selected: String, accent: Color, onAccent: Color, colors: TaskoColors, onPick: (String) -> Unit) {
    FlowRow(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        labels.forEach { label ->
            val on = label == selected
            val bg by animateColorAsState(if (on) accent else colors.surface, tween(160), label = "chip")
            val fg by animateColorAsState(if (on) onAccent else colors.ink, tween(160), label = "chip-ink")
            val edge by animateColorAsState(if (on) accent else colors.line, tween(160), label = "chip-edge")
            Text(label, color = fg, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, modifier = Modifier.clip(CircleShape).background(bg).border(1.dp, edge, CircleShape).clickable { onPick(label) }.padding(horizontal = 14.dp, vertical = 9.dp))
        }
    }
}

@Composable
private fun SettingsPage(
    model: TaskoModel,
    colors: TaskoColors,
    displayName: String,
    themeMode: String,
    onTheme: (String) -> Unit,
    onNamed: (String) -> Unit,
    onBack: () -> Unit,
    onCompleted: () -> Unit,
    onArchived: () -> Unit,
) {
    val context = LocalContext.current
    var name by remember { mutableStateOf(displayName) }
    var server by remember { mutableStateOf(Prefs.baseUrl(context)) }
    var message by remember { mutableStateOf("") }
    var pending by remember { mutableStateOf<Project?>(null) }
    var collaboration by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    BackHandler(enabled = pending == null) { if (collaboration) collaboration = false else onBack() }
    if (collaboration) {
        CollaborationPage(model, colors, message, onBack = { collaboration = false }, onDelete = { pending = it })
    } else Column(Modifier.fillMaxSize().background(colors.bg).edgeBack(onBack = onBack).statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp)) {
        Text("Back", color = colors.muted, fontFamily = Plex, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable(onClick = onBack).padding(vertical = 14.dp))
        Text("Settings", color = colors.ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 34.sp, letterSpacing = (-1).sp)
        SettingsCard("You", colors) {
            Field(name, { name = it }, "Your name", colors)
            Text("Save name", color = colors.ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable {
                val next = name.trim().replace(Regex("\\s+"), " ")
                if (next.isNotBlank()) { Prefs.setName(context, next); onNamed(next) }
            }.padding(top = 12.dp, bottom = 4.dp))
        }
        SettingsCard("Account", colors) {
            AccountPanel(colors, displayName) { next ->
                onNamed(next)
                scope.launch { model.load() }
            }
        }
        SettingsCard("Appearance", colors) {
            ThemeSwitch(themeMode, colors.copy(accent = colors.ink, onAccent = colors.bg)) {
                Prefs.setTheme(context, it)
                onTheme(it)
            }
        }
        SettingsCard("Reminders", colors) { ReminderSettings(colors) }
        SettingsCard("Collaboration", colors) {
            Text("Task groups and habit groups.", color = colors.muted, fontFamily = Plex, fontSize = 13.sp)
            Text("Open  ›", color = colors.ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold, modifier = Modifier.fillMaxWidth().clickable { collaboration = true }.padding(top = 10.dp, bottom = 2.dp))
        }
        SettingsCard("Library", colors) {
            Text("Completed tasks  ›", color = colors.ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold, modifier = Modifier.fillMaxWidth().clickable(onClick = onCompleted).padding(vertical = 8.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(colors.line))
            Text("Archived habits  ›", color = colors.ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold, modifier = Modifier.fillMaxWidth().clickable(onClick = onArchived).padding(vertical = 8.dp))
        }
        SettingsCard("Server", colors) {
            Field(server, { server = it }, "http://192.168.4.31:8787", colors, androidx.compose.ui.text.input.KeyboardType.Uri)
            Text("Save server", color = colors.ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable { scope.launch { message = model.saveServer(server).orEmpty() } }.padding(top = 12.dp))
            if (message.isNotBlank()) Text(message, color = colors.danger, fontFamily = Plex, modifier = Modifier.padding(top = 8.dp))
        }
        Spacer(Modifier.height(28.dp))
    }
    val target = pending
    if (target != null) {
        AlertDialog(
            onDismissRequest = { pending = null },
            containerColor = colors.surface,
            title = { Text("Delete ${target.name}?", color = colors.ink, fontFamily = Plex) },
            text = { Text("Move open items to Inbox, or delete them with the group.", color = colors.muted, fontFamily = Plex) },
            confirmButton = { TextButton(onClick = { pending = null; scope.launch { message = model.deleteGroup(target.id, "none").orEmpty() } }) { Text("Move to Inbox") } },
            dismissButton = {
                TextButton(onClick = { pending = null; scope.launch { message = model.deleteGroup(target.id, if (target.kind == "habit") "habits" else "tasks").orEmpty() } }) { Text("Delete them", color = colors.danger) }
            },
        )
    }
}


@Composable
private fun AddBar(habitsMode: Boolean, colors: TaskoColors, onAdd: () -> Unit) {
    val reduce = prefersReducedMotion()
    val fill by animateColorAsState(if (habitsMode) colors.habit else colors.task, tween(if (reduce) 0 else 160), label = "add")
    val ink by animateColorAsState(if (habitsMode) colors.onAccent else colors.onTask, tween(if (reduce) 0 else 160), label = "add-ink")
    Row(
        Modifier.padding(horizontal = 16.dp).padding(top = 6.dp, bottom = 10.dp).navigationBarsPadding().fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(fill).clickable(onClick = onAdd).padding(vertical = 16.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("+", color = ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 20.sp)
        Spacer(Modifier.width(8.dp))
        Text(if (habitsMode) "Add habit" else "Add task", color = ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, letterSpacing = (-0.2).sp)
    }
}

@Composable
private fun HomeChrome(
    colors: TaskoColors,
    reduceMotion: Boolean,
    habitsMode: Boolean,
    completed: Boolean,
    archive: Boolean,
    focus: String,
    day: String,
    title: String,
    summary: String,
    showMeter: Boolean,
    fraction: Float,
    group: String,
    menu: Boolean,
    projects: List<Project>,
    openTasks: List<TaskItem>,
    doneTasks: List<TaskItem>,
    habits: List<HabitItem>,
    archived: List<HabitItem>,
    onFocus: (String) -> Unit,
    onToday: () -> Unit,
    onMenu: () -> Unit,
    onDismissMenu: () -> Unit,
    onGroup: (String) -> Unit,
    onTasks: () -> Unit,
    onHabits: () -> Unit,
) {
    val accent by animateColorAsState(if (habitsMode) colors.habit else colors.task, tween(if (reduceMotion) 0 else 160), label = "accent")
    val onAccent by animateColorAsState(if (habitsMode) colors.onAccent else colors.onTask, tween(if (reduceMotion) 0 else 160), label = "onAccent")
    if (!completed && !archive) {
        WeekRail(focus, day, accent, onAccent, colors, openTasks, doneTasks, habits, onFocus)
    }
    Column(Modifier.flick(enabled = !completed && !archive) { delta ->
        onDismissMenu()
        if (delta > 0) onHabits() else onTasks()
    }.fillMaxWidth().padding(start = 22.dp, end = 22.dp, top = 18.dp, bottom = 4.dp)) {
            AnimatedContent(
                targetState = title,
                transitionSpec = {
                    if (reduceMotion) fadeIn(snap()) togetherWith fadeOut(snap())
                    else (fadeIn(tween(200)) + slideInVertically { it / 3 }) togetherWith (fadeOut(tween(140)) + slideOutVertically { -it / 3 })
                },
                label = "day",
            ) { value ->
                Text(value, color = colors.ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 34.sp, letterSpacing = (-1).sp, lineHeight = 38.sp)
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
                AnimatedContent(summary, transitionSpec = { fadeIn(tween(if (reduceMotion) 0 else 120)) togetherWith fadeOut(tween(if (reduceMotion) 0 else 80)) }, label = "summary") { value ->
                    Text(value, color = accent, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                }
                if (!completed && !archive && focus != day) {
                    Spacer(Modifier.width(14.dp))
                    Text("Today", color = colors.muted, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, modifier = Modifier.clickable(onClick = onToday).padding(vertical = 4.dp))
                }
            }
    }
    AnimatedVisibility(
        visible = showMeter,
        enter = if (reduceMotion) fadeIn(snap()) else fadeIn(tween(160)) + expandVertically(tween(200, easing = FastOutSlowInEasing)),
        exit = if (reduceMotion) fadeOut(snap()) else fadeOut(tween(100)) + shrinkVertically(tween(140)),
    ) {
        val filled by animateFloatAsState(fraction.coerceIn(0f, 1f), tween(if (reduceMotion) 0 else 320, easing = FastOutSlowInEasing), label = "meter")
        Box(Modifier.padding(start = 22.dp, end = 22.dp, top = 12.dp).fillMaxWidth().height(3.dp).clip(CircleShape).background(accent.copy(alpha = 0.16f))) {
            Box(Modifier.fillMaxWidth(filled).fillMaxHeight().clip(CircleShape).background(accent))
        }
    }
    Row(Modifier.flick(enabled = !completed && !archive) { delta ->
        onDismissMenu()
        if (delta > 0) onHabits() else onTasks()
    }.fillMaxWidth().padding(horizontal = 22.dp).padding(top = 16.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        val label = when (group) {
            "all" -> "All"
            "inbox" -> "Inbox"
            else -> projects.find { it.id == group }?.name ?: "All"
        }
        val chipProject = projects.find { it.id == group }
        Box {
            Row(
                Modifier.height(40.dp).clip(CircleShape).background(colors.surface).border(1.dp, colors.line, CircleShape).clickable(onClick = onMenu).padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (chipProject != null) {
                    Dot(chipProject.color)
                    Spacer(Modifier.width(8.dp))
                }
                Text(label, color = colors.ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 88.dp))
                Text("  ▾", color = colors.faint, fontFamily = Plex, fontSize = 12.sp)
            }
            if (menu) {
                val density = LocalDensity.current
                Popup(alignment = Alignment.TopStart, onDismissRequest = onDismissMenu, offset = IntOffset(0, with(density) { 44.dp.roundToPx() })) {
                    var appear by remember { mutableStateOf(false) }
                    LaunchedEffect(Unit) { appear = true }
                    val scale by animateFloatAsState(if (appear) 1f else 0.94f, tween(if (reduceMotion) 0 else 160, easing = FastOutSlowInEasing), label = "menu")
                    val alpha by animateFloatAsState(if (appear) 1f else 0f, tween(if (reduceMotion) 0 else 120), label = "menu-alpha")
                    Box(Modifier.graphicsLayer { scaleX = scale; scaleY = scale; this.alpha = alpha }) {
                        GroupMenu(projects, habitsMode, group, accent, colors, archive, completed, focus, day, openTasks, doneTasks, habits, archived) { id ->
                            onGroup(id)
                            onDismissMenu()
                        }
                    }
                }
            }
        }
        Spacer(Modifier.weight(1f))
        ModePills(habitsMode, accent, onAccent, colors, onTasks = onTasks, onHabits = onHabits)
    }
}

@Composable
private fun ModePills(
    habitsMode: Boolean,
    accent: Color,
    onAccent: Color,
    colors: TaskoColors,
    modifier: Modifier = Modifier,
    onTasks: () -> Unit,
    onHabits: () -> Unit,
) {
    val reduce = prefersReducedMotion()
    val shift by animateFloatAsState(if (habitsMode) 1f else 0f, tween(if (reduce) 0 else 140, easing = FastOutSlowInEasing), label = "pills")
    Box(modifier.width(172.dp).height(40.dp).clip(CircleShape).background(colors.sunken).padding(3.dp)) {
        Box(
            Modifier
                .fillMaxHeight()
                .fillMaxWidth(0.5f)
                .graphicsLayer { translationX = shift * size.width }
                .clip(CircleShape)
                .background(accent),
        )
        Row(Modifier.fillMaxSize()) {
            PillLabel("Tasks", !habitsMode, onAccent, colors.muted, onTasks)
            PillLabel("Habits", habitsMode, onAccent, colors.muted, onHabits)
        }
    }
}

@Composable
private fun RowScope.PillLabel(label: String, selected: Boolean, onAccent: Color, idle: Color, onClick: () -> Unit) {
    val reduce = prefersReducedMotion()
    val ink by animateColorAsState(if (selected) onAccent else idle, tween(if (reduce) 0 else 120), label = "pill")
    Box(Modifier.weight(1f).fillMaxHeight().clip(CircleShape).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Text(label, color = ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
    }
}

private data class TaskFace(val task: TaskItem, val late: Boolean, val anytime: Boolean)

private data class StackBand<T>(val id: String, val name: String, val color: String?, val items: List<T>)

private fun <T> stackBands(items: List<T>, projects: List<Project>, habit: Boolean, projectOf: (T) -> Project?): List<StackBand<T>> {
    val known = projects.filter { if (habit) it.kind == "habit" else it.kind != "habit" }.sortedBy { it.position }
    val buckets = linkedMapOf<String, MutableList<T>>()
    for (item in items) buckets.getOrPut(projectOf(item)?.id ?: "inbox") { mutableListOf() }.add(item)
    val used = mutableSetOf<String>()
    val out = mutableListOf<StackBand<T>>()
    fun take(id: String, name: String, color: String?) {
        val list = buckets[id] ?: return
        used += id
        out += StackBand(id, name, color, list)
    }
    take("inbox", "Inbox", null)
    for (project in known) take(project.id, project.name, project.color)
    for ((id, list) in buckets) {
        if (id in used) continue
        val project = list.firstNotNullOfOrNull(projectOf)
        out += StackBand(id, project?.name ?: "Inbox", project?.color, list)
    }
    return out
}

@Composable
private fun GroupShell(name: String, color: String?, count: Int, colors: TaskoColors, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val dot = color?.let(::parseHex) ?: colors.faint
    Column(modifier.fillMaxWidth().paper(colors, radius = 18.dp)) {
        Row(
            Modifier.fillMaxWidth().background(if (color != null) dot.copy(alpha = 0.12f) else Color.Transparent).padding(horizontal = 14.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(6.dp).clip(CircleShape).background(dot))
            Spacer(Modifier.width(8.dp))
            Text(name, color = colors.ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, letterSpacing = (-0.1).sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Text(count.toString(), color = colors.muted, fontFamily = Plex, fontSize = 12.sp)
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(colors.line))
        content()
    }
}

@Composable
private fun HabitBand(
    band: StackBand<HabitItem>,
    colors: TaskoColors,
    canCheck: Boolean,
    canDrag: Boolean,
    onToggle: (HabitItem) -> Unit,
    onReorder: (List<String>) -> Unit,
    modifier: Modifier = Modifier,
    onOpen: (HabitItem) -> Unit,
) {
    GroupShell(band.name, band.color, band.items.size, colors, modifier) {
        HabitReorder(band.items, colors, canCheck, canDrag && band.items.size > 1, nested = true, spaced = false, onToggle = onToggle, onReorder = onReorder, onOpen = onOpen)
    }
}

@Composable
private fun HabitReorder(
    habits: List<HabitItem>,
    colors: TaskoColors,
    canCheck: Boolean,
    canDrag: Boolean,
    nested: Boolean,
    spaced: Boolean,
    onToggle: (HabitItem) -> Unit,
    onReorder: (List<String>) -> Unit,
    onOpen: (HabitItem) -> Unit,
) {
    var rows by remember { mutableStateOf(habits) }
    LaunchedEffect(habits) { rows = habits }
    val view = LocalView.current
    ReorderableColumn(
        list = rows,
        onSettle = { from, to ->
            if (from == to) return@ReorderableColumn
            val next = rows.toMutableList().apply { add(to, removeAt(from)) }
            rows = next
            onReorder(next.map { it.id })
        },
        onMove = { view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK) },
        verticalArrangement = if (spaced) Arrangement.spacedBy(8.dp) else Arrangement.Top,
        modifier = Modifier.fillMaxWidth(),
    ) { index, habit, isDragging ->
        key(habit.id) {
            ReorderableItem {
                if (nested && index > 0) {
                    Box(Modifier.padding(start = if (canCheck) 48.dp else 14.dp).fillMaxWidth().height(1.dp).background(colors.line))
                }
                HabitCard(
                    habit,
                    colors,
                    canCheck,
                    false,
                    { onToggle(habit) },
                    modifier = Modifier.zIndex(if (isDragging) 1f else 0f),
                    gesture = Modifier.longPressDraggableHandle(
                        enabled = canDrag,
                        onDragStarted = { view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS) },
                        onDragStopped = {},
                    ),
                    raised = isDragging,
                    nested = nested,
                ) { onOpen(habit) }
            }
        }
    }
}

@Composable
private fun SectionMark(label: String, color: Color) {
    Text(label.uppercase(), color = color, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, letterSpacing = 1.1.sp, modifier = Modifier.padding(start = 8.dp, top = 8.dp, bottom = 2.dp))
}

@Composable
private fun GroupMenu(
    projects: List<Project>,
    habitsMode: Boolean,
    group: String,
    accent: Color,
    colors: TaskoColors,
    archive: Boolean,
    completed: Boolean,
    focus: String,
    day: String,
    openTasks: List<TaskItem>,
    doneTasks: List<TaskItem>,
    habits: List<HabitItem>,
    archived: List<HabitItem>,
    onPick: (String) -> Unit,
) {
    val kind = if (habitsMode) "habit" else "task"
    val options = listOf("all" to "All", "inbox" to "Inbox") + projects.filter { it.kind == kind }.sortedBy { it.position }.map { it.id to it.name }
    Column(Modifier.width(240.dp).paper(colors).padding(vertical = 6.dp)) {
        options.forEach { (id, name) ->
            val count = countFor(id, habitsMode, archive, completed, focus, day, openTasks, doneTasks, habits, archived)
            val project = projects.find { it.id == id }
            Row(Modifier.fillMaxWidth().clickable { onPick(id) }.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                if (project != null) {
                    Dot(project.color)
                    Spacer(Modifier.width(8.dp))
                } else Spacer(Modifier.width(16.dp))
                Text(name, color = if (group == id) accent else colors.ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                Text(count.toString(), color = colors.muted, fontFamily = Plex, fontSize = 13.sp)
            }
        }
    }
}

@Composable
private fun ReminderSettings(colors: TaskoColors) {
    val context = LocalContext.current
    var shorter by remember { mutableStateOf(Prefs.postponeFirst(context)) }
    var longer by remember { mutableStateOf(Prefs.postponeSecond(context)) }
    var tick by remember { mutableIntStateOf(0) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ReminderScheduler.arm(context) }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) tick++
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    val labels = Prefs.POSTPONE_CHOICES.map { Prefs.postponeLabel(it) }
    Text("Rings on this phone at the time you set, even when Tasko is closed.", color = colors.muted, fontFamily = Plex, fontSize = 14.sp)
    Text("Postpone rings again later. The saved time stays the same.", color = colors.muted, fontFamily = Plex, fontSize = 14.sp, modifier = Modifier.padding(top = 6.dp))
    Text(Prefs.postponeAction(shorter), color = colors.ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 14.dp))
    ChipRow(labels, Prefs.postponeLabel(shorter), colors.ink, colors.bg, colors) { label ->
        val minutes = Prefs.minutesForLabel(label) ?: return@ChipRow
        val nextLonger = if (minutes == longer) shorter else longer
        if (minutes == nextLonger) return@ChipRow
        shorter = minutes
        longer = nextLonger
        Prefs.setPostponeFirst(context, minutes)
        Prefs.setPostponeSecond(context, nextLonger)
    }
    Text(Prefs.postponeAction(longer), color = colors.ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 12.dp))
    ChipRow(labels, Prefs.postponeLabel(longer), colors.ink, colors.bg, colors) { label ->
        val minutes = Prefs.minutesForLabel(label) ?: return@ChipRow
        val nextShorter = if (minutes == shorter) longer else shorter
        if (minutes == nextShorter) return@ChipRow
        longer = minutes
        shorter = nextShorter
        Prefs.setPostponeFirst(context, nextShorter)
        Prefs.setPostponeSecond(context, minutes)
    }
    if (tick >= 0 && !ReminderScheduler.notificationsAllowed(context)) {
        Text("Turn notifications on", color = colors.ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 12.dp).clickable {
            if (Build.VERSION.SDK_INT >= 33 && !Prefs.askedNotifications(context)) {
                Prefs.setAskedNotifications(context)
                ask.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else ReminderScheduler.openNotificationSettings(context)
        })
    }
    if (tick >= 0 && !ReminderScheduler.exactAlarmsAllowed(context)) {
        Text("Allow exact alarms", color = colors.ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 10.dp).clickable { ReminderScheduler.openExactAlarmSettings(context) })
    }
    if (tick >= 0 && !ReminderScheduler.batteryUnrestricted(context)) {
        Text("Allow background activity", color = colors.ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 10.dp).clickable { ReminderScheduler.openBatterySettings(context) })
    }
}

@Composable
private fun SettingsCard(title: String, colors: TaskoColors, content: @Composable () -> Unit) {
    Text(title.uppercase(), color = colors.muted, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, letterSpacing = 1.1.sp, modifier = Modifier.padding(top = 22.dp, bottom = 8.dp))
    Column(Modifier.fillMaxWidth().paper(colors).padding(16.dp)) { content() }
}

internal fun Modifier.paper(colors: TaskoColors, raised: Boolean = false, radius: Dp = 20.dp): Modifier {
    val light = colors.ink.red < 0.5f
    val elevation = when {
        raised && light -> 16.dp
        raised -> 12.dp
        light -> 4.dp
        else -> 8.dp
    }
    val shape = RoundedCornerShape(radius)
    val ambient = if (light) Color(0x14281C10) else Color(0x66040A16)
    val spot = if (light) Color(0x33281C10) else Color(0x99040A16)
    return this
        .shadow(elevation, shape, ambientColor = ambient, spotColor = spot)
        .clip(shape)
        .background(colors.surface)
        .border(1.dp, colors.line, shape)
}

private fun parseHex(hex: String): Color = runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(Color.Gray)

private fun dateSummary(kind: String, dueOn: String?, schedule: String?, day: String): String {
    val whenLabel = when (dueOn) {
        null -> null
        day -> "Today"
        addDays(day, 1) -> "Tomorrow"
        else -> LocalDate.parse(dueOn).month.name.take(3).lowercase().replaceFirstChar { it.titlecase() } + " " + LocalDate.parse(dueOn).dayOfMonth
    }
    val repeat = schedule?.let { repeatLabel(it) }
    if (kind == "habit") return repeat ?: "Every day"
    if (whenLabel != null && repeat != null) return "$whenLabel · $repeat"
    return whenLabel ?: repeat ?: "Date"
}

private fun monthCells(month: String): List<String?> {
    val first = LocalDate.parse("$month-01")
    val lead = (first.dayOfWeek.value + 6) % 7
    val cells = MutableList<String?>(lead) { null }
    for (day in 1..first.lengthOfMonth()) cells.add(first.withDayOfMonth(day).toString())
    while (cells.size % 7 != 0) cells.add(null)
    return cells
}

private fun shiftMonth(month: String, delta: Int): String = LocalDate.parse("$month-01").plusMonths(delta.toLong()).toString().take(7)

private val Cog: ImageVector = ImageVector.Builder("Cog", 24.dp, 24.dp, 24f, 24f).apply {
    addPath(
        PathParser().parsePathString("M19.14,12.94c0.04,-0.31 0.06,-0.63 0.06,-0.94c0,-0.32 -0.02,-0.64 -0.07,-0.94l2.03,-1.58c0.18,-0.14 0.23,-0.41 0.12,-0.61l-1.92,-3.32c-0.12,-0.22 -0.37,-0.29 -0.59,-0.22l-2.39,0.96c-0.5,-0.38 -1.03,-0.7 -1.62,-0.94L14.4,2.81c-0.04,-0.24 -0.24,-0.41 -0.48,-0.41h-3.84c-0.24,0 -0.43,0.17 -0.47,0.41L9.25,5.35C8.66,5.59 8.12,5.92 7.63,6.29L5.24,5.33c-0.22,-0.08 -0.47,0 -0.59,0.22L2.74,8.87C2.62,9.08 2.66,9.34 2.86,9.48l2.03,1.58C4.84,11.36 4.8,11.69 4.8,12s0.02,0.64 0.07,0.94l-2.03,1.58c-0.18,0.14 -0.23,0.41 -0.12,0.61l1.92,3.32c0.12,0.22 0.37,0.29 0.59,0.22l2.39,-0.96c0.5,0.38 1.03,0.7 1.62,0.94l0.36,2.54c0.05,0.24 0.24,0.41 0.48,0.41h3.84c0.24,0 0.44,-0.17 0.47,-0.41l0.36,-2.54c0.59,-0.24 1.13,-0.56 1.62,-0.94l2.39,0.96c0.22,0.08 0.47,0 0.59,-0.22l1.92,-3.32c0.12,-0.22 0.07,-0.47 -0.12,-0.61L19.14,12.94zM12,15.6c-1.98,0 -3.6,-1.62 -3.6,-3.6s1.62,-3.6 3.6,-3.6s3.6,1.62 3.6,3.6S13.98,15.6 12,15.6z").toNodes(),
        fill = SolidColor(Color.Black),
    )
}.build()

private val Archive: ImageVector = ImageVector.Builder("Archive", 24.dp, 24.dp, 24f, 24f).apply {
    addPath(
        PathParser().parsePathString("M20.54,5.23l-1.39,-1.68C18.88,3.21 18.47,3 18,3H6C5.53,3 5.12,3.21 4.85,3.55L3.46,5.23C3.17,5.57 3,6.02 3,6.5V19c0,1.1 0.9,2 2,2h14c1.1,0 2,-0.9 2,-2V6.5C21,6.02 20.83,5.57 20.54,5.23zM12,17.5L6.5,12H10v-2h4v2h3.5L12,17.5zM5.12,5l0.81,-1h12l0.94,1H5.12z").toNodes(),
        fill = SolidColor(Color.Black),
    )
}.build()

@Composable
private fun prefersReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember {
        android.provider.Settings.Global.getFloat(context.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
}

private fun LazyItemScope.settle(reduce: Boolean): Modifier {
    if (reduce) return Modifier
    return Modifier.animateItem(
        fadeInSpec = tween(220, easing = FastOutSlowInEasing),
        placementSpec = tween(340, easing = FastOutSlowInEasing),
        fadeOutSpec = tween(140),
    )
}

@Composable
private fun Chooser(open: Boolean, content: @Composable () -> Unit) {
    val reduce = prefersReducedMotion()
    AnimatedVisibility(
        visible = open,
        enter = if (reduce) fadeIn(snap()) else expandVertically(tween(260, easing = FastOutSlowInEasing)) + fadeIn(tween(180)),
        exit = if (reduce) fadeOut(snap()) else shrinkVertically(tween(180)) + fadeOut(tween(120)),
    ) { content() }
}
