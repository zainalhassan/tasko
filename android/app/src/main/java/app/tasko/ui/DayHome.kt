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
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import sh.calvin.reorderable.ReorderableColumn
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.ReorderableLazyListState
import sh.calvin.reorderable.rememberReorderableLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.ime
import androidx.compose.ui.layout.layout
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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.invisibleToUser
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.core.view.WindowCompat
import android.app.Activity
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.zIndex
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.tasko.data.ActivityEvent
import app.tasko.data.Api
import app.tasko.data.Draft
import app.tasko.data.HabitItem
import app.tasko.data.Mark
import app.tasko.data.Partner
import app.tasko.data.Prefs
import app.tasko.widget.TaskoWidgetProvider
import app.tasko.data.Project
import app.tasko.data.HabitStats
import app.tasko.data.SearchHit
import app.tasko.data.StatsPayload
import app.tasko.data.REMIND_EARLY
import app.tasko.data.TaskItem
import app.tasko.data.addDays
import app.tasko.data.categoryColors
import app.tasko.data.dayName
import app.tasko.data.daysOf
import app.tasko.data.earlyLabel
import app.tasko.data.intervalOf
import app.tasko.data.intervalRule
import app.tasko.data.occursOn
import app.tasko.data.omitMarks
import app.tasko.data.parseSentence
import app.tasko.data.priorityLabel
import app.tasko.data.remindLabel
import app.tasko.data.clockLabel
import app.tasko.data.repeatFromDays
import app.tasko.data.repeatLabel
import app.tasko.data.weekday
import app.tasko.data.weekdayLetter
import app.tasko.remind.ReminderScheduler
import app.tasko.ui.mochy.mochyPop
import app.tasko.ui.mochy.mochySpring
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.time.Instant
import java.util.UUID
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
    val context = LocalContext.current
    val view = LocalView.current
    val day = Api.deviceToday()
    var showAnytime by remember { mutableStateOf(Prefs.showAnytime(context)) }
    var groupHabits by remember { mutableStateOf(Prefs.groupHabits(context)) }
    var groupTasks by remember { mutableStateOf(Prefs.groupTasks(context)) }
    var focus by remember { mutableStateOf(day) }
    var completed by remember { mutableStateOf(false) }
    var wontExpanded by remember { mutableStateOf(Prefs.wontExpanded(context)) }
    var completedExpanded by remember { mutableStateOf(Prefs.completedExpanded(context)) }
    var archive by remember { mutableStateOf(false) }
    var progressOpen by remember { mutableStateOf(false) }
    var settings by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var overflow by remember { mutableStateOf(false) }
    var aiming by remember { mutableStateOf(false) }
    BackHandler(enabled = aiming) { aiming = false }
    val aimPoint = remember { mutableStateOf(Offset.Zero) }
    var placeOverride by remember { mutableStateOf(false) }
    var placeId by remember { mutableStateOf<String?>(null) }
    var placeMilestoneId by remember { mutableStateOf<String?>(null) }
    var openProjectId by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<String?>(null) }
    val focusPrefs = remember(context) { context.getSharedPreferences("project_focus", 0) }
    var chosen by remember(openProjectId) { mutableStateOf(openProjectId?.let { focusPrefs.getString(it, null) }) }
    val projectMilestones = remember(state.milestones, openProjectId) {
        state.milestones.filter { it.projectId == openProjectId }.sortedBy { it.position }
    }
    val openMilestoneId = when (chosen) {
        "" -> null // Explicitly unassigned
        else -> (projectMilestones.find { it.id == chosen } ?: projectMilestones.find { it.current }
            ?: projectMilestones.find { !it.complete } ?: projectMilestones.firstOrNull())?.id
    }
    var addBarHeight by remember { mutableStateOf(0.dp) }
    val dockDensity = LocalDensity.current
    val aimZones = remember { mutableStateMapOf<String, Rect>() }
    val aimHover by remember {
        derivedStateOf { aimZones.entries.firstOrNull { it.value.contains(aimPoint.value) }?.key }
    }
    var taskGroup by remember { mutableStateOf(if (state.projectId.isNullOrBlank() || state.projectId == "all") "all" else state.projectId!!) }
    var habitGroup by remember { mutableStateOf("all") }
    val habitsMode = state.screen == "habits"
    val projectsMode = state.screen == "projects"
    val projectOverview = projectsMode && openProjectId == null
    var creatingProject by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    val reduceMotion = prefersReducedMotion()
    val tone = if (habitsMode) colors.habit else colors.task
    val onTone = if (habitsMode) colors.onAccent else colors.onTask
    val headerColors = colors
    val group = if (habitsMode) habitGroup else taskGroup
    val scope = rememberCoroutineScope()
    var upcoming by remember { mutableStateOf(false) }
    var timeline by remember { mutableStateOf(false) }
    var activityOpen by remember { mutableStateOf(false) }
    var monthOpen by remember { mutableStateOf(false) }
    var searchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var searchHit by remember { mutableStateOf<SearchHit?>(null) }
    var showingSavedResults by remember { mutableStateOf(false) }
    var searching by remember { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    fun toggle(task: TaskItem) {
        scope.launch {
            if (model.toggleTask(task.id) == null) {
                val shown = snackbar.showSnackbar(
                    message = if (task.checked) "Check removed" else "Marked done",
                    actionLabel = "Undo",
                    duration = SnackbarDuration.Short,
                )
                if (shown == SnackbarResult.ActionPerformed) model.toggleTask(task.id)
            }
        }
    }
    fun toggleHabit(habit: HabitItem) {
        scope.launch {
            val error = model.toggleHabit(habit.id)
            if (error != null) snackbar.showSnackbar(error)
            else {
                val result = snackbar.showSnackbar(
                    if (habit.checked) "Check-in removed" else if (habit.dailyTarget > 1) "${habit.progressCount + 1} of ${habit.dailyTarget} check-ins" else "Checked in",
                    "Undo", duration = SnackbarDuration.Short,
                )
                if (result == SnackbarResult.ActionPerformed) model.toggleHabitOn(habit.id, Api.deviceToday(), habit.progressCount)
            }
        }
    }
    fun setAside(task: TaskItem) {
        scope.launch {
            if (model.setTaskWontDo(task.id, true) == null) {
                val shown = snackbar.showSnackbar("Set aside", actionLabel = "Undo", duration = SnackbarDuration.Short)
                if (shown == SnackbarResult.ActionPerformed) model.setTaskWontDo(task.id, false)
            }
        }
    }
    fun muteHabit(habit: HabitItem, date: String) {
        scope.launch {
            val changed = withContext(Dispatchers.IO) { ReminderScheduler.muteHabitReminder(context, habit.id, date) }
            val whenLabel = if (date == day) "today" else "for ${postponeWhen(date)}"
            val shown = snackbar.showSnackbar(
                "Reminder muted $whenLabel",
                actionLabel = if (changed) "Undo" else null,
                duration = SnackbarDuration.Short,
            )
            if (shown == SnackbarResult.ActionPerformed) {
                withContext(Dispatchers.IO) { ReminderScheduler.muteHabitReminder(context, habit.id, date, muted = false) }
            }
        }
    }
    val wontDo: (TaskItem) -> Unit = { setAside(it) }
    LaunchedEffect(searchQuery) {
        val text = searchQuery.trim()
        if (text.length < 2) {
            searchHit = null
            searching = false
            return@LaunchedEffect
        }
        searching = true
        delay(220)
        val (results, fromSavedList) = model.search(text)
        searchHit = results
        showingSavedResults = fromSavedList
        searching = false
    }
    val openTasks = state.rosterOpen
    val doneTasks = state.rosterDone
    val habits = state.rosterHabits
    val archived = state.rosterArchived
    fun matches(project: Project?, selected: String) = when (selected) {
        "all" -> true
        "inbox" -> project == null
        else -> project?.id == selected
    }
    val overdue = remember(openTasks, day, taskGroup) { openTasks.filter { it.dueOn != null && it.dueOn < day && matches(it.project, taskGroup) }.sortedBy { it.dueOn } }
    val dueTasks = remember(openTasks, doneTasks, focus, taskGroup) { (openTasks.filter { it.dueOn == focus } + doneTasks.filter { it.dueOn == focus })
        .filter { matches(it.project, taskGroup) }
        .distinctBy { it.id }
        .sortedWith(compareBy<TaskItem> { it.done }.thenBy { it.title.lowercase() }) }
    val anytime = if (!habitsMode && !completed && !archive && showAnytime) openTasks.filter { it.dueOn == null && matches(it.project, taskGroup) }.sortedBy { it.title.lowercase() } else emptyList()
    val finished = remember(doneTasks, taskGroup) { doneTasks.filter { matches(it.project, taskGroup) }.sortedBy { it.title.lowercase() } }
    val habitSource = if (archive) archived else habits
    val habitDay = remember(habitSource, habitGroup, archive, focus) { habitSource.filter { matches(it.project, habitGroup) && (archive || occursOn(it.repeat, focus)) }
        .sortedWith(compareBy<HabitItem> { it.position }.thenBy { it.title.lowercase() }) }
    val taskShown = dueTasks.size + anytime.size
    val taskDone = (dueTasks + anytime).count { it.checked }
    val habitChecked = habits.count { matches(it.project, habitGroup) && occursOn(it.repeat, focus) && it.checked }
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
    val showMeter = !archive && !completed && ((habitsMode && focus == day && habitScheduled > 0) || (!habitsMode && taskShown > 0))
    val meterBands = when {
        habitsMode && !archive && focus == day -> meterBandsFor(
            habits.filter { matches(it.project, habitGroup) && occursOn(it.repeat, focus) },
            state.projects,
            habit = true,
        ) { it.project to it.checked }
        !habitsMode && !completed && !archive -> meterBandsFor(
            dueTasks + anytime,
            state.projects,
            habit = false,
        ) { it.project to it.checked }
        else -> emptyList()
    }
    val title = when {
        archive -> "Archived habits"
        completed -> "Completed tasks"
        projectsMode -> "Projects"
        else -> null
    }
    fun addFromBoard(destination: String? = if (projectsMode) openProjectId else null) {
        menu = false
        if (projectOverview && destination == null) {
            creatingProject = true
            return
        }
        placeOverride = destination != null
        placeId = destination
        placeMilestoneId = openMilestoneId.takeIf { projectsMode && destination == openProjectId }
        model.openNew()
    }

    fun chooseBoard(screen: String) {
        menu = false
        overflow = false
        completed = false
        archive = false
        model.setScreen(screen)
    }
    val lightBars = colors.ink.red < 0.5f
    SideEffect {
        val window = (view.context as? Activity)?.window ?: return@SideEffect
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = lightBars
            isAppearanceLightNavigationBars = colors.ink.red < 0.5f
        }
    }
    InlineTypingHost(colors, "${state.sheet}|${state.screen}|$focus|$settings") {
    AnimatedContent(
        targetState = settings,
        modifier = Modifier.fillMaxSize(),
        transitionSpec = {
            if (reduceMotion) {
                fadeIn(snap()) togetherWith fadeOut(snap())
            } else {
                TaskoMotion.pageChange(targetState)
            }
        },
        label = "settings",
    ) { open ->
        if (open) {
            SettingsPage(model, colors, displayName, themeMode, onTheme, onNamed, settings, {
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
    Box(Modifier.fillMaxSize().background(SolidColor(colors.bg)).edgeBack(completed || archive) {
        menu = false
        overflow = false
        completed = false
        archive = false
    }.statusBarsPadding()) {
        Column(Modifier.fillMaxSize().background(colors.bg)
            .then(if (upcoming) Modifier.clearAndSetSemantics { invisibleToUser() } else Modifier)) {
            Column(Modifier.weight(1f).fillMaxWidth().background(colors.bg)) {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp))
                .background(colors.bg).padding(bottom = 4.dp)) {
            Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 8.dp),
                verticalAlignment = Alignment.Top) {
                if (projectsMode && openProjectId != null) {
                    Box(Modifier.weight(1f)) {
                        TextButton(onClick = { openProjectId = null }) {
                            Text("‹  Projects", color = colors.accent, fontSize = 18.sp)
                        }
                    }
                } else DayCanvasHeading(focus, day, title, headerColors, reduceMotion, Modifier.weight(1f)) {
                    menu = false
                    overflow = false
                    monthOpen = false
                    focus = day
                    view.pulse()
                }
                Row(Modifier.clip(CircleShape),
                    verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { menu = false; overflow = false; searchOpen = true },
                    modifier = Modifier.size(48.dp)) {
                    Icon(Look, "Search", tint = headerColors.ink, modifier = Modifier.size(20.dp))
                }
                Box {
                    IconButton(onClick = {
                        menu = false
                        overflow = !overflow
                    }, modifier = Modifier.size(48.dp)) {
                        Icon(SettingsMark, "Settings and more", tint = headerColors.ink, modifier = Modifier.size(22.dp))
                    }
                    AnimatedMenu(overflow, alignEnd = true, onDismiss = { overflow = false }) {
                        OverflowMenu(
                            colors = colors,
                            archive = archive,
                            showBrowse = !completed && !archive,
                            onCalendar = { overflow = false; monthOpen = !monthOpen },
                            onProgress = { overflow = false; progressOpen = true },
                            onUpcoming = { overflow = false; upcoming = true },
                            onTimeline = {
                                overflow = false
                                timeline = true
                            },
                            onActivity = {
                                overflow = false
                                activityOpen = true
                            },
                            onArchive = {
                                overflow = false
                                if (archive) {
                                    archive = false
                                } else {
                                    archive = true
                                    completed = false
                                    model.setScreen("habits")
                                }
                            },
                            onSettings = {
                                overflow = false
                                settings = true
                            },
                        )
                    }
                }
                }
            }
            if (!archive && !completed && !projectsMode) {
                DayCalendar(focus, day, headerColors.accent, headerColors.onAccent, headerColors, openTasks, doneTasks, habits,
                    reduceMotion, monthOpen, { monthOpen = true }, { monthOpen = false }, {
                        focus = it
                        if (monthOpen) monthOpen = false
                    })
            }
            if (showMeter && meterBands.isNotEmpty() && !projectsMode) {
                HeaderProgress(meterBands, state.projects, headerColors, tone, reduceMotion)
            }
            }
            if (!projectsMode) BoardToolbar(
                colors = colors, habitsMode = habitsMode, reduceMotion = reduceMotion,
                completed = completed, archive = archive, focus = focus, day = day,
                summary = summary, showMeter = showMeter,
                group = group, menu = menu, projects = state.projects, openTasks = openTasks,
                doneTasks = doneTasks, habits = habits, archived = archived,
                onMenu = { overflow = false; menu = !menu },
                onDismissMenu = { menu = false },
                onGroup = { id -> if (habitsMode) habitGroup = id else taskGroup = id },
                groupTasks = if (habitsMode) groupHabits else groupTasks,
                onGroupTasks = {
                    if (habitsMode) {
                        groupHabits = !groupHabits
                        Prefs.setGroupHabits(context, groupHabits)
                    } else {
                        groupTasks = !groupTasks
                        Prefs.setGroupTasks(context, groupTasks)
                    }
                    TaskoWidgetProvider.refresh(context)
                },
                showAnytime = showAnytime,
                onAnytime = {
                    val next = !showAnytime
                    showAnytime = next
                    Prefs.setShowAnytime(context, next)
                },
                onTasks = { chooseBoard("tasks") },
                onHabits = { chooseBoard("habits") },
            )
            Row(Modifier.weight(1f).fillMaxWidth()) {
                Column(Modifier.weight(1f).fillMaxHeight()) {
            if (state.error != null || state.loading) {
                if (state.error != null) BoardStatus("Can’t reach Tasko.", colors, model::load)
                else BoardStatus("Loading your list…", colors)
                Spacer(Modifier.weight(1f))
            } else if (projectsMode) {
                if (state.offline) BoardStatus("Offline. Changes sync when you reconnect.", colors, model::load)
                ProjectsHome(
                    model, colors, openProjectId, projectMilestones, openMilestoneId,
                    onSelect = { openProjectId = it },
                    onMilestone = { id ->
                        chosen = id.orEmpty()
                        openProjectId?.let { focusPrefs.edit().putString(it, chosen).apply() }
                    },
                    onOpenTask = { model.openTask(it.id) },
                    onToggle = { toggle(it) },
                    onAddProject = { addFromBoard() },
                )
            } else {
                if (state.offline) BoardStatus("Offline. Changes sync when you reconnect.", colors, model::load)
                val frame = BoardFrame(focus, habitsMode, completed, archive)
                AnimatedContent(
                    targetState = frame,
                    modifier = Modifier
                        .weight(1f)
                        .flick(enabled = !archive && !completed && !projectsMode && state.sheet == null) { delta ->
                            menu = false
                            focus = addDays(focus, delta)
                        },
                    transitionSpec = {
                        if (reduceMotion) {
                            fadeIn(snap()) togetherWith fadeOut(snap())
                        } else if (initialState.focus != targetState.focus) {
                            TaskoMotion.pageChange(targetState.focus > initialState.focus)
                        } else {
                            fadeIn(tween(TaskoMotion.Feedback)) togetherWith fadeOut(tween(TaskoMotion.Feedback))
                        }
                    },
                    label = "board",
                ) { board ->
                val shown = board.focus
                val mode = board.habits
                val showCompleted = board.completed
                val showArchive = board.archive
                val selected = if (mode) habitGroup else taskGroup
                val due = remember(openTasks, doneTasks, shown, selected) { (openTasks.filter { it.dueOn == shown } + doneTasks.filter { it.dueOn == shown }).filter { matches(it.project, selected) }.distinctBy { it.id }.sortedWith(compareBy<TaskItem> { it.done }.thenBy { it.position }.thenBy { it.title.lowercase() }) }
                val anyTime = if (!mode && !showCompleted && !showArchive && showAnytime) openTasks.filter { it.dueOn == null && matches(it.project, selected) }.sortedWith(compareBy<TaskItem> { it.position }.thenBy { it.title.lowercase() }) else emptyList()
                val done = doneTasks.filter { matches(it.project, selected) }.sortedBy { it.title.lowercase() }
                val habitRows = remember(archived, habits, showArchive, selected, shown) { (if (showArchive) archived else habits).filter { matches(it.project, selected) && (showArchive || occursOn(it.repeat, shown)) }.sortedWith(compareBy<HabitItem> { it.position }.thenBy { it.title.lowercase() }) }
                val pastDue = if (!mode && !showCompleted && !showArchive && shown == day) overdue else emptyList()
                val setAsideRows = if (!mode && !showCompleted && !showArchive) {
                    state.rosterWontDo.filter { it.dueOn == shown && matches(it.project, selected) }
                } else emptyList()
                val dueOpen = due.filterNot { it.done }
                val dayFinished = if (groupTasks) emptyList() else due.filter { it.done }
                val nothing = when {
                    mode -> habitRows.isEmpty()
                    showCompleted -> done.isEmpty()
                    else -> pastDue.isEmpty() && due.isEmpty() && anyTime.isEmpty() && setAsideRows.isEmpty()
                }
                val listState = rememberLazyListState()
                val groupedTasks = groupTasks
                val dragGroups = when {
                    mode || showCompleted -> emptyList()
                    groupedTasks -> listOf(dueOpen, anyTime).flatMap { tasks ->
                        stackBands(tasks, state.projects, false) { it.project }.map { band ->
                            band.items.sortedBy { it.position }.map { it.id }
                        }
                    }
                    else -> listOf(dueOpen.map { it.id }, anyTime.map { it.id })
                }.filter { it.size > 1 }
                var dragOrder by remember(selected, showAnytime, groupTasks) { mutableStateOf(emptyList<String>()) }
                val taskDrag = rememberReorderableLazyListState(listState) move@{ from, to ->
                    val fromId = from.key as? String ?: return@move
                    val toId = to.key as? String ?: return@move
                    val group = dragGroups.find { fromId in it && toId in it } ?: return@move
                    val order = (dragOrder.takeIf { it.toSet() == group.toSet() } ?: group).toMutableList()
                    val fromIndex = order.indexOf(fromId)
                    val toIndex = order.indexOf(toId)
                    if (fromIndex == toIndex) return@move
                    order.add(toIndex, order.removeAt(fromIndex))
                    dragOrder = order
                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                }
                fun orderedOpen(tasks: List<TaskItem>): List<TaskItem> {
                    val open = tasks.filter { !it.done }.sortedBy { it.position }
                    if (dragOrder.isEmpty() || open.none { it.id in dragOrder }) return open
                    return open.sortedBy { dragOrder.indexOf(it.id).takeIf { index -> index >= 0 } ?: Int.MAX_VALUE }
                }
                val onDragStopped = {
                    if (dragOrder.isNotEmpty()) model.reorderTasks(dragOrder)
                    dragOrder = emptyList()
                }
                val onTaskToggle: (TaskItem) -> Unit = { task ->
                    val firstIndex = listState.firstVisibleItemIndex
                    val firstKey = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == firstIndex }?.key
                    // Keep the viewport in place when the first visible task moves to the other end.
                    if (firstKey == task.id) listState.requestScrollToItem(firstIndex, listState.firstVisibleItemScrollOffset)
                    toggle(task)
                }
                LazyColumn(
                    Modifier.fillMaxSize().padding(horizontal = 20.dp),
                    state = listState,
                    verticalArrangement = Arrangement.spacedBy(0.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(top = 2.dp, bottom = 96.dp),
                ) {
                    if (nothing) item(key = "empty") {
                        Column(
                            settle(reduceMotion).fillMaxWidth().padding(top = 24.dp, bottom = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(Modifier.size(76.dp).clip(RoundedCornerShape(24.dp)).background(tone.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
                                Icon(if (mode) HabitsMark else TasksMark, null, tint = tone, modifier = Modifier.size(32.dp))
                            }
                            Spacer(Modifier.height(20.dp))
                            Text(
                                when {
                                    mode && showArchive -> if (selected == "all") "No archived habits." else "None archived in this group."
                                    mode -> if (selected == "all") "Nothing scheduled." else "Nothing scheduled in this group."
                                    showCompleted -> if (selected == "all") "Nothing finished yet." else "Nothing finished in this project."
                                    selected == "all" -> "The day is clear."
                                    selected == "inbox" -> "Inbox is clear."
                                    else -> "Nothing in this project."
                                },
                                color = colors.ink, fontFamily = Display, fontWeight = FontWeight.SemiBold,
                                fontSize = 24.sp, lineHeight = 30.sp,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            )
                            if (!showArchive && !showCompleted) {
                                Text(
                                    if (mode) "Add a routine for this day." else "You have nothing planned for this day.",
                                    color = colors.muted, fontFamily = Plex, fontSize = 14.sp, lineHeight = 20.sp,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                    modifier = Modifier.padding(top = 8.dp),
                                )
                                Spacer(Modifier.height(18.dp))
                                Row(
                                    Modifier.clip(CircleShape).background(tone)
                                        .clickable(role = Role.Button, onClickLabel = if (mode) "New habit" else "New task") {
                                            placeOverride = false
                                            model.openNew()
                                        }
                                        .padding(horizontal = 22.dp, vertical = 13.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(AddStepMark, null, tint = onPaint(tone), modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (mode) "New habit" else "New task", color = onPaint(tone), fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                }
                            }
                        }
                    }
                    if (mode && habitRows.isNotEmpty() && !showArchive) item(key = "habit-heading") {
                        BoardHeading("Daily habits", habitRows.size, colors)
                    }
                    if (mode && groupHabits) {
                        val bands = stackBands(habitRows, state.projects, true) { it.project }
                        if (!showArchive && bands.any { it.items.size > 1 }) {
                            item(key = "reorder-hint") {
                                Spacer(Modifier.height(0.dp))
                            }
                        }
                        items(bands, key = { "habit-${it.id}" }) { band ->
                            HabitBand(
                                band,
                                colors,
                                !showArchive,
                                !showArchive,
                                ::toggleHabit,
                                { ids -> model.reorderHabits(ids) },
                                modifier = settle(reduceMotion),
                                onWontDo = if (showArchive) null else { habit -> muteHabit(habit, shown) },
                            ) { habit -> model.showHabit(habit.id) }
                        }
                    } else if (mode) {
                        if (!showArchive && habitRows.size > 1) {
                            item(key = "reorder-hint") {
                                Spacer(Modifier.height(0.dp))
                            }
                        }
                        item(key = "habit-rows") {
                            HabitReorder(
                                habitRows,
                                colors,
                                !showArchive,
                                !showArchive && habitRows.size > 1,
                                nested = false,
                                spaced = true,
                                showGroup = selected == "all",
                                onToggle = ::toggleHabit,
                                onReorder = { model.reorderHabits(it) },
                                onWontDo = if (showArchive) null else { habit -> muteHabit(habit, shown) },
                                onOpen = { model.showHabit(it.id) },
                            )
                        }
                    } else {
                        fun taskSection(
                            label: String?,
                            tasks: List<TaskItem>,
                            allowReorder: Boolean = false,
                            expanded: Boolean = true,
                            onToggle: (() -> Unit)? = null,
                        ) {
                            if (tasks.isEmpty()) return
                            if (label != null) item(key = "section-$label") {
                                Box(settle(reduceMotion)) {
                                    key(selected, showAnytime) {
                                        BoardHeading(label, tasks.size, colors, animateCount = allowReorder || onToggle != null, expanded = expanded, onToggle = onToggle)
                                    }
                                }
                            }
                            if (!expanded) return
                            val groups = if (groupedTasks) stackBands(tasks, state.projects, false) { it.project }
                                else listOf(StackBand(selected, "", null, tasks))
                            for (band in groups) {
                                val grouped = groupedTasks
                                val rows = if (allowReorder) orderedOpen(band.items) + band.items.filter { it.done } else band.items
                                if (grouped) item(key = "task-group-$label-${band.id}") {
                                    GroupShell(band.name, band.color, rows.size, colors, settle(reduceMotion), band.icon, rows.count { it.checked }) {
                                        GroupedTaskRows(rows, colors, allowReorder,
                                            onReorder = { model.reorderTasks(it) },
                                            onToggle = onTaskToggle,
                                            onWontDo = { wontDo(it) },
                                            onOpen = { model.openTask(it.id) })
                                    }
                                }
                                if (!grouped) items(rows, key = { it.id }) { task ->
                                    BoardTask(
                                        task, colors, taskDrag, allowReorder && !task.done && rows.count { !it.done } > 1,
                                        grouped = grouped, firstInGroup = task.id == rows.first().id, lastInGroup = task.id == rows.last().id,
                                        groupCaption = selected == "all" && !grouped,
                                        reduceMotion = reduceMotion, onDragStopped = onDragStopped, onToggle = { onTaskToggle(task) },
                                        onWontDo = if (task.done) null else { { wontDo(task) } },
                                        onOpen = { model.openTask(task.id) },
                                    )
                                }
                            }
                        }
                        if (pastDue.isNotEmpty()) item(key = "overdue") {
                            OverdueStrip(
                                pastDue, day, colors, onDone = { task -> toggle(task) },
                                onPostpone = { task, date ->
                                    scope.launch {
                                        if (model.rescheduleTask(task.id, date) == null) {
                                            val result = snackbar.showSnackbar("Moved to ${postponeWhen(date)}", "Undo", duration = SnackbarDuration.Short)
                                            if (result == SnackbarResult.ActionPerformed) task.dueOn?.let { model.rescheduleTask(task.id, it) }
                                        }
                                    }
                                },
                                onWont = { task -> setAside(task) }, onOpen = { task -> model.openTask(task.id) },
                            )
                        }
                        if (showCompleted) taskSection(null, done)
                        else {
                            taskSection(null, if (groupedTasks) due else dueOpen, allowReorder = true)
                            taskSection("Anytime", anyTime, allowReorder = true)
                            if (dayFinished.isNotEmpty()) item(key = "completed-accordion") {
                                BoardAccordion("Completed", dayFinished.size, completedExpanded, colors, TasksMark, colors.task, {
                                    completedExpanded = !completedExpanded
                                    Prefs.setCompletedExpanded(context, completedExpanded)
                                }) {
                                    dayFinished.forEach { task ->
                                        key(task.id) {
                                            TaskCard(task, colors, showGroup = selected == "all", late = false,
                                                onToggle = { onTaskToggle(task) }, animateEntry = false,
                                                onOpen = { model.openTask(task.id) })
                                        }
                                    }
                                }
                            }
                            if (setAsideRows.isNotEmpty()) item(key = "wontdo-accordion") {
                                BoardAccordion("Won’t do", setAsideRows.size, wontExpanded, colors, CloseMark, colors.muted, {
                                    wontExpanded = !wontExpanded
                                    Prefs.setWontExpanded(context, wontExpanded)
                                }) {
                                    setAsideRows.forEach { task ->
                                        key(task.id) {
                                            WontDoRow(task, colors) { scope.launch { model.setTaskWontDo(task.id, false) } }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    item(key = "pad") {
                        if (showArchive) Spacer(Modifier.navigationBarsPadding().height(12.dp)) else Spacer(Modifier.height(8.dp))
                    }
                }
                }
            }
                }
            }
        }
        }
        if (!archive) {
            Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, colors.bg, colors.bg)))
                .navigationBarsPadding()
                .onSizeChanged { addBarHeight = with(dockDensity) { it.height.toDp() } }
                .padding(start = 16.dp, end = 16.dp, top = 22.dp, bottom = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f).widthIn(max = 320.dp)) {
                    StructuredModeSwitch(state.screen, colors, reduceMotion,
                        { chooseBoard("tasks") }, { chooseBoard("projects") }, { chooseBoard("habits") })
                }
                Spacer(Modifier.width(20.dp))
                val addLabel = when {
                    projectOverview -> "Add project"
                    habitsMode -> "Add habit"
                    else -> "Add task"
                }
                AddBar(addLabel, aiming, colors, aimZones,
                    onAim = { aiming = it }, onPoint = { aimPoint.value = it },
                    onAdd = { addFromBoard() },
                    onPlace = { addFromBoard(it) },
                    modifier = Modifier.size(56.dp))
            }
        }

        AnimatedVisibility(
            visible = aiming && !archive,
            modifier = Modifier.zIndex(4f),
            enter = fadeIn(tween(if (reduceMotion) 0 else 220)),
            exit = fadeOut(tween(if (reduceMotion) 0 else 160)),
        ) {
            val travel = with(LocalDensity.current) { if (reduceMotion) 0 else 6.dp.roundToPx() }
            GroupAim(
                aiming, habitsMode, state.projects, aimHover, aimPoint, addBarHeight, colors, aimZones,
                Modifier.animateEnterExit(
                    enter = slideInVertically(tween(if (reduceMotion) 0 else 220, easing = TaskoMotion.Ease)) { travel },
                    exit = slideOutVertically(tween(if (reduceMotion) 0 else 160, easing = TaskoMotion.Ease)) { travel },
                ),
            )
        }
        AnimatedPage(upcoming, onClose = { upcoming = false }) {
            UpcomingPage(
                tasks = openTasks,
                deferred = state.rosterDeferred,
                day = day,
                colors = colors,
                onClose = { upcoming = false },
                onOpen = { task -> upcoming = false; model.openTask(task.id) },
                onToggle = { toggle(it) },
                onWontDo = { setAside(it) },
            )
        }
        AnimatedPage(progressOpen, onClose = { progressOpen = false }) {
            ProgressScreen(model, colors, onBack = { progressOpen = false },
                onHabit = { id -> progressOpen = false; model.showHabit(id) },
                onNavigate = { destination -> progressOpen = false; if (destination == "upcoming") upcoming = true else chooseBoard(destination) })
        }
        AnimatedPage(timeline, onClose = { timeline = false }) {
            TimelinePage(
                tasks = openTasks + state.rosterDeferred,
                day = day,
                colors = colors,
                onClose = { timeline = false },
                onOpen = { task -> timeline = false; model.openTask(task.id) },
            )
        }
        AnimatedPage(activityOpen, onClose = { activityOpen = false }) {
            ActivityPage(
                model = model,
                colors = colors,
                onClose = { activityOpen = false },
                onTask = { id -> activityOpen = false; model.openTask(id) },
                onHabit = { id -> activityOpen = false; model.showHabit(id) },
            )
        }
        AnimatedPage(searchOpen, onClose = { searchOpen = false }) {
            SearchPanel(
                active = searchOpen,
                query = searchQuery,
                onQuery = { searchQuery = it },
                hit = searchHit,
                searching = searching,
                showingSavedResults = showingSavedResults,
                colors = colors,
                onClose = { searchOpen = false },
                onTask = { task ->
                    searchOpen = false
                    if (task.dueOn != null) focus = task.dueOn
                    model.openTask(task.id)
                },
                onHabit = { habit ->
                    searchOpen = false
                    model.showHabit(habit.id)
                },
            )
        }
        SnackbarHost(
            snackbar,
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 108.dp, start = 16.dp, end = 16.dp),
        ) { data ->
            Snackbar(
                snackbarData = data,
                shape = RoundedCornerShape(14.dp),
                containerColor = colors.surface,
                contentColor = colors.ink,
                actionColor = colors.accent,
                dismissActionContentColor = colors.muted,
            )
        }
    }
        }
    }
    ProjectEditorSheet(model, colors, "task", null, creatingProject) { creatingProject = false }
    LaunchedEffect(state.sheet) { if (state.sheet == null) { placeOverride = false; placeMilestoneId = null } }
    BackHandler(enabled = projectsMode && openProjectId != null && state.sheet == null && !settings) {
        openProjectId = null
    }
    val editor = state.sheet?.takeIf { it == "compose" || it == "detail" }?.let { kind ->
        val task = (openTasks + doneTasks + state.rosterWontDo + state.rosterDeferred).find { it.id == state.editingTaskId }
        val habit = (habits + archived).find { it.id == state.editingHabitId }
        DayEditor(
            kind = kind,
            task = task,
            habit = if (state.editingTaskId != null) null else habit,
            preferredKind = if (habitsMode) "habit" else "task",
            date = focus,
            groupId = if (placeOverride) placeId?.takeIf { it != "inbox" } else if (projectsMode) openProjectId else group.takeUnless { it == "all" || it == "inbox" },
            milestoneId = if (placeOverride) placeMilestoneId else task?.milestone?.id,
        )
    }
    AnimatedSheet(editor, colors, model::closeSheet) { shown ->
        key(shown.kind, shown.task?.id, shown.habit?.id) {
            val habit = shown.habit
            if (shown.kind == "detail" && habit != null) {
                HabitDetail(model, habit, colors) { model.editShown() }
            } else {
                ComposerSheet(model, shown.task, habit, state.projects, shown.preferredKind, shown.date, shown.groupId, shown.milestoneId, colors, tone, onTone)
            }
        }
    }
    }
}

private data class DayEditor(
    val kind: String,
    val task: TaskItem?,
    val habit: HabitItem?,
    val preferredKind: String,
    val date: String,
    val groupId: String?,
    val milestoneId: String? = null,
)

@Composable
private fun DayCalendar(
    focus: String,
    today: String,
    accent: Color,
    onAccent: Color,
    colors: TaskoColors,
    openTasks: List<TaskItem>,
    doneTasks: List<TaskItem>,
    habits: List<HabitItem>,
    reduceMotion: Boolean,
    monthOpen: Boolean,
    onMonthOpen: () -> Unit,
    onMonthClose: () -> Unit,
    onFocus: (String) -> Unit,
) {
    var month by remember { mutableStateOf(focus.take(7)) }
    val priorities = remember(openTasks) {
        buildMap<String, Int> {
            for (task in openTasks) {
                val date = task.dueOn ?: continue
                put(date, maxOf(get(date) ?: 0, task.priority))
            }
        }
    }
    val finished = remember(doneTasks) { doneTasks.mapNotNull { it.dueOn }.toSet() }
    val view = LocalView.current
    fun marks(date: String) = CalendarMarks(
        task = date in priorities || date in finished,
        priority = priorities[date] ?: 0,
        late = date < today && date in priorities,
        habit = habits.any { occursOn(it.repeat, date) },
    )
    fun mixFor(date: String): List<Color> {
        val counts = LinkedHashMap<Color, Int>()
        for (task in openTasks + doneTasks) {
            if (task.dueOn != date) continue
            val tint = task.project?.color?.let(::parseHex) ?: colors.task
            counts[tint] = (counts[tint] ?: 0) + 1
        }
        if (counts.isEmpty() && habits.any { occursOn(it.repeat, date) }) return listOf(colors.habit)
        return counts.entries.sortedByDescending { it.value }.take(4).map { it.key }
    }
    val monthTitle = LocalDate.parse(focus).format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault()))
    LaunchedEffect(focus, monthOpen) {
        if (!monthOpen) month = focus.take(7)
    }
    BackHandler(enabled = monthOpen) { onMonthClose() }

    Column(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 1.dp)
            .calendarPull(
                monthOpen = monthOpen,
                bottomAnchored = false,
                onOpen = {
                    month = focus.take(7)
                    onMonthOpen()
                },
                onClose = onMonthClose,
            ),
    ) {
        if (!monthOpen) {
            Row(
                Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 2.dp, bottom = 2.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(role = Role.Button, onClickLabel = "Expand month") {
                        view.pulse()
                        month = focus.take(7)
                        onMonthOpen()
                    }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(monthTitle, color = colors.ink, fontFamily = Plex, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                Icon(DisclosureMark, null, tint = colors.muted, modifier = Modifier.size(17.dp))
            }
        }
        AnimatedContent(
            targetState = monthOpen,
            transitionSpec = {
                if (reduceMotion) fadeIn(snap()) togetherWith fadeOut(snap())
                else (expandVertically(TaskoMotion.surface(), expandFrom = Alignment.Top) + fadeIn(tween(180))) togetherWith
                    (shrinkVertically(TaskoMotion.control(), shrinkTowards = Alignment.Top) + fadeOut(tween(120)))
            },
            label = "cal-mode",
        ) { open ->
            if (open) {
                MonthPanel(
                    month = month,
                    focus = focus,
                    today = today,
                    accent = accent,
                    onAccent = onAccent,
                    colors = colors,
                    marks = ::marks,
                    reduce = reduceMotion,
                    onMonth = { month = it },
                    onPick = onFocus,
                )
            } else {
                WeekRail(focus, today, accent, onAccent, colors, ::marks, ::mixFor, onFocus)
            }
        }

    }
}

private data class CalendarMarks(val task: Boolean, val priority: Int, val late: Boolean, val habit: Boolean) {
    fun label(date: String): String = buildList {
        add(LocalDate.parse(date).format(DateTimeFormatter.ofLocalizedDate(java.time.format.FormatStyle.FULL)))
        val label = priorityLabel(priority)
        if (label != null) add("$label priority")
        else if (task && !late) add("tasks")
        if (late) add("overdue")
        if (habit) add("habits")
    }.joinToString(", ")
}

@Composable
private fun PriorityBars(level: Int, colors: TaskoColors, selectedInk: Color? = null) {
    val ink = selectedInk ?: when {
        level >= 3 -> colors.high
        level == 2 -> colors.today
        else -> colors.task
    }
    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        repeat(level.coerceIn(0, 3)) {
            Box(Modifier.size(4.dp, 3.dp).background(ink, RoundedCornerShape(1.dp)))
        }
    }
}

@Composable
private fun DateMarks(marks: CalendarMarks, colors: TaskoColors, dot: Dp, modifier: Modifier, selectedInk: Color? = null) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
        if (marks.priority > 0) PriorityBars(marks.priority, colors, selectedInk)
        else if (marks.task && !marks.late) Box(Modifier.size(dot).background(selectedInk ?: colors.muted, CircleShape))
        if (marks.late) Box(Modifier.size(dot).background(selectedInk ?: colors.high, CircleShape))
        if (marks.habit) Box(Modifier.size(dot).background(selectedInk ?: colors.habit, CircleShape))
    }
}

@Composable
private fun MonthPanel(
    month: String,
    focus: String,
    today: String,
    accent: Color,
    onAccent: Color,
    colors: TaskoColors,
    marks: (String) -> CalendarMarks,
    reduce: Boolean,
    onMonth: (String) -> Unit,
    onPick: (String) -> Unit,
) {
    val view = LocalView.current
    val cells = remember(month) { monthCells(month) }
    val title = remember(month) {
        LocalDate.parse("$month-01").format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault()))
    }
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                title,
                color = colors.ink,
                fontFamily = Plex,
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
                modifier = Modifier.weight(1f),
            )
            Text(
                "‹",
                color = colors.muted,
                fontFamily = Plex,
                fontWeight = FontWeight.Bold,
                fontSize = 22.sp,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable {
                        view.pulse()
                        onMonth(shiftMonth(month, -1))
                    }
                    .padding(horizontal = 12.dp, vertical = 4.dp),
            )
            Text(
                "›",
                color = colors.muted,
                fontFamily = Plex,
                fontWeight = FontWeight.Bold,
                fontSize = 22.sp,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable {
                        view.pulse()
                        onMonth(shiftMonth(month, 1))
                    }
                    .padding(horizontal = 12.dp, vertical = 4.dp),
            )
        }
        Row(Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
            listOf("M", "T", "W", "T", "F", "S", "S").forEach { label ->
                Text(
                    label,
                    color = colors.faint,
                    fontFamily = Plex,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        val rows = cells.chunked(7)
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            rows.forEach { week ->
                Row(Modifier.fillMaxWidth().height(44.dp)) {
                    week.forEach { date ->
                        Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                            if (date != null) {
                                val selected = date == focus
                                val isToday = date == today
                                val dateMarks = marks(date)
                                val fill by animateColorAsState(
                                    if (selected) accent else Color.Transparent,
                                    tween(if (reduce) 0 else 140),
                                    label = "mday",
                                )
                                Column(
                                    Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(fill)
                                        .semantics {
                                            contentDescription = dateMarks.label(date)
                                            this.selected = selected
                                        }
                                        .clickable(role = Role.Button) {
                                            view.pulse()
                                            onPick(date)
                                        },
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                ) {
                                    Text(
                                        LocalDate.parse(date).dayOfMonth.toString(),
                                        color = when {
                                            selected -> onAccent
                                            isToday -> colors.today
                                            else -> colors.ink
                                        },
                                        fontFamily = Plex,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.sp,
                                    )
                                    DateMarks(dateMarks, colors, 3.dp, Modifier.height(5.dp), if (selected) onAccent else null)
                                }
                            }
                        }
                    }
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            (1..3).forEach { level ->
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                    PriorityBars(level, colors)
                    Text(priorityLabel(level).orEmpty(), color = colors.muted, fontFamily = Plex, fontSize = 11.sp)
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
    marks: (String) -> CalendarMarks,
    mixFor: (String) -> List<Color>,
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
                val sameWeekday = start.plusDays(weekOffset(current))
                latestPick.value(sameWeekday.toString())
            }
        }
    }
    HorizontalPager(
        state = pager,
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp).height(56.dp),
        beyondViewportPageCount = 1,
    ) { page ->
        val start = anchor.plusWeeks(page.toLong())
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            repeat(7) { offset ->
                val date = start.plusDays(offset.toLong()).toString()
                WeekDay(
                    date = date,
                    selected = date == focus,
                    today = date == today,
                    marks = marks(date),
                    mix = mixFor(date),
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

@Composable
private fun RowScope.WeekDay(
    date: String,
    selected: Boolean,
    today: Boolean,
    marks: CalendarMarks,
    mix: List<Color>,
    accent: Color,
    onAccent: Color,
    colors: TaskoColors,
    reduce: Boolean,
    onPick: () -> Unit,
) {
    val view = LocalView.current
    val shape = RoundedCornerShape(16.dp)
    val fill by animateColorAsState(if (selected) accent else colors.surface, tween(if (reduce) 0 else 180), label = "day")
    val border by animateColorAsState(if (selected) accent else colors.line, tween(if (reduce) 0 else 180), label = "day border")
    val letter = if (selected) onAccent.copy(alpha = 0.85f) else colors.faint
    val number = if (selected) onAccent else if (today) colors.today else colors.ink
    Column(
        Modifier.weight(1f).height(52.dp).semantics {
            contentDescription = marks.label(date)
            this.selected = selected
        }.clip(shape).background(fill)
            .clickable(role = Role.Button) {
                view.pulse()
                onPick()
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(LocalDate.parse(date).dayOfMonth.toString(), color = number, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, lineHeight = 15.sp)
        DateMarks(marks, colors, 3.dp, Modifier.height(5.dp), if (selected) onAccent else null)
    }
}

@Composable
private fun DayMixBar(mix: List<Color>, selected: Boolean, colors: TaskoColors, modifier: Modifier = Modifier) {
    Box(modifier.clip(RoundedCornerShape(2.dp)).background(if (selected) colors.onAccent.copy(alpha = 0.25f) else colors.line)) {
        if (mix.isNotEmpty()) {
            Row(Modifier.fillMaxSize()) {
                mix.forEach { color ->
                    Box(Modifier.weight(1f).fillMaxSize().background(if (selected) lerp(color, colors.onAccent, 0.25f) else color))
                }
            }
        }
    }
}

private fun weekOffset(date: LocalDate): Long = (date.dayOfWeek.value - 1).toLong()

private fun weekStart(date: LocalDate): LocalDate = date.minusDays(weekOffset(date))

@Composable
private fun CardGroupTag(project: Project?, colors: TaskoColors, modifier: Modifier = Modifier) {
    val tint = project?.color?.let(::parseHex) ?: colors.muted
    val iconTint = lerp(tint, colors.ink, if (colors.ink.red > 0.5f) 0.45f else 0.25f)
    Row(modifier.widthIn(max = 138.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Icon(groupIcon(project?.icon).mark, null, tint = iconTint, modifier = Modifier.size(12.dp))
        Text(project?.name ?: "Inbox", color = colors.muted, fontFamily = Plex, fontWeight = FontWeight.Medium,
            fontSize = 11.sp, lineHeight = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun CardTiming(time: String?, priority: Int, colors: TaskoColors) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        if (priority > 0) {
            Icon(priorityMark(priority), "${priorityLabel(priority)} priority",
                tint = if (priority == 3) colors.high else colors.muted, modifier = Modifier.size(14.dp))
        }
        if (time != null) {
            Text(timeLabel(time), color = colors.muted, fontFamily = Plex, fontWeight = FontWeight.Medium,
                fontSize = 12.sp, lineHeight = 16.sp, maxLines = 1,
                modifier = Modifier.semantics { contentDescription = "Reminder ${timeLabel(time)}" })
        } else {
            Icon(InfinityMark, "Anytime", tint = colors.muted, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
private fun StrikeTitle(text: String, done: Boolean, color: Color) {
    val reduce = prefersReducedMotion()
    val strike by animateFloatAsState(
        if (done) 1f else 0f,
        if (reduce) snap() else mochySpring(false),
        label = "strike",
    )
    var measured by remember { mutableStateOf<TextLayoutResult?>(null) }
    Text(
        text,
        color = color,
        fontFamily = Plex,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        letterSpacing = (-0.1).sp,
        lineHeight = 20.sp,
        onTextLayout = { measured = it },
        modifier = Modifier.drawWithContent {
            drawContent()
            val layout = measured ?: return@drawWithContent
            if (strike <= 0.01f || layout.lineCount == 0) return@drawWithContent
            repeat(layout.lineCount) { line ->
                val top = layout.getLineTop(line)
                val bottom = layout.getLineBottom(line)
                val y = top + (bottom - top) * 0.56f
                val left = layout.getLineLeft(line)
                val right = layout.getLineRight(line)
                drawLine(color, Offset(left, y), Offset(left + (right - left) * strike, y), 2.dp.toPx(), StrokeCap.Round)
            }
        },
    )
}

private fun checklistShape(first: Boolean, last: Boolean) = RoundedCornerShape(
    topStart = if (first) 14.dp else 0.dp, topEnd = if (first) 14.dp else 0.dp,
    bottomStart = if (last) 14.dp else 0.dp, bottomEnd = if (last) 14.dp else 0.dp,
)

private fun Modifier.checklistRail(tone: Color, separator: Boolean, colors: TaskoColors): Modifier =
    drawWithContent {
        drawContent()
        if (separator) drawLine(colors.line, Offset(0f, size.height - 0.5.dp.toPx()),
            Offset(size.width, size.height - 0.5.dp.toPx()), 1.dp.toPx())
    }

private fun Modifier.groupPaper(colors: TaskoColors, nested: Boolean, raised: Boolean, late: Boolean = false, surface: Color = colors.card, rowShape: RoundedCornerShape? = null): Modifier {
    val shape = rowShape ?: RoundedCornerShape(if (nested) 18.dp else 20.dp)
    val fill = if (late) lerp(surface, colors.high, 0.08f) else surface
    val base = this.then(if (raised) Modifier.shadow(8.dp, shape) else Modifier)
        .clip(shape).background(fill)
    return base
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TaskCard(task: TaskItem, colors: TaskoColors, showGroup: Boolean, late: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier, gesture: Modifier = Modifier, raised: Boolean = false, nested: Boolean = false, animateEntry: Boolean = !nested, groupCaption: Boolean = false, onWontDo: (() -> Unit)? = null, onPostpone: (() -> Unit)? = null, rowShape: RoundedCornerShape? = null, rowSeparator: Boolean = false, onOpen: () -> Unit) {
    val reduce = prefersReducedMotion()
    val interactions = remember { MutableInteractionSource() }
    val pressed by interactions.collectIsPressedAsState()
    val cardSurface by animateColorAsState(
        if (pressed) lerp(colors.card, colors.accent, 0.055f) else colors.card,
        tween(if (reduce) 0 else TaskoMotion.Feedback, easing = TaskoMotion.Ease),
        label = "agenda surface",
    )
    val tone = if (late) colors.danger else task.project?.color?.let(::parseHex) ?: colors.task
    val controlTone = if (colors.ink.red > 0.5f) lerp(tone, Color.White, 0.35f) else tone
    val ink = onPaint(controlTone)
    Row(modifier.fillMaxWidth().then(gesture), verticalAlignment = Alignment.Top) {
        Box(Modifier.weight(1f)) {
            SwipeCard(task.checked, true, tone, onPaint(tone), colors, nested, gesturesEnabled = !raised, onComplete = onToggle, onOpen = onOpen, onWontDo = onWontDo, rowShape = rowShape) {
                Column(Modifier.fillMaxWidth().groupPaper(colors, nested, raised, late = late, surface = cardSurface, rowShape = rowShape)) {
                    Row(
                        Modifier.fillMaxWidth()
                            .clickable(interactionSource = interactions, indication = null, role = Role.Button,
                                onClickLabel = "Edit task", onClick = onOpen)
                            .heightIn(min = 56.dp).padding(start = 4.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        CheckBox(task.checked, controlTone, ink, waiting = task.doneWhen == "everyone" && task.checked && !task.done, segments = task.subtasks.map { it.checked }, progressLabel = "subtasks complete", label = if (task.checked) "Remove check" else "Complete task", onClick = onToggle)
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Box(Modifier.weight(1f)) { StrikeTitle(task.title, task.done, if (task.done) colors.muted else colors.ink) }
                                if (task.remindAt != null) Text(timeLabel(task.remindAt), color = colors.muted, fontFamily = Plex, fontSize = 11.sp)
                            }
                            if (late) Text("Overdue", color = colors.high, fontFamily = Plex, fontWeight = FontWeight.Medium, fontSize = 11.sp)
                            if (task.doneWhen == "everyone" && task.checked && !task.done) Text("Waiting for others", color = colors.muted, fontFamily = Plex, fontSize = 11.sp)
                        }
                    }
                    val hasFooter = !nested || task.remindAt != null || task.priority > 0 || task.subtasks.isNotEmpty() || task.partners.isNotEmpty() || task.assignee != null
                    if (hasFooter) {
                        Box(Modifier.fillMaxWidth().padding(horizontal = 14.dp).height(1.dp).background(colors.line.copy(alpha = 0.7f)))
                        FlowRow(
                            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (!nested) CardGroupTag(task.project, colors)
                            if (task.priority > 0) CardFooterItem(priorityMark(task.priority), priorityLabel(task.priority).orEmpty(), colors, tint = if (task.priority >= 3) colors.high else colors.muted)
                            if (task.subtasks.isNotEmpty()) {
                                val checkedCount = task.subtasks.count { it.checked }
                                Box(Modifier.semantics { contentDescription = "${checkedCount} of ${task.subtasks.size} subtasks complete" }) {
                                    CardFooterItem(TasksMark, "${checkedCount}/${task.subtasks.size} subtasks", colors)
                                }
                            }
                            if (task.assignee != null) CardFooterItem(PersonMark, task.assignee.name, colors)
                            TaskPartnerAvatars(task, colors)
                        }
                    }
                    if (onPostpone != null) {
                        Row(Modifier.padding(start = 16.dp, end = 12.dp, bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OverdueAction("Postpone", colors.danger, onClick = onPostpone)
                            if (onWontDo != null) OverdueAction("Won’t do", colors.muted, onClick = onWontDo)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CardFooterItem(icon: ImageVector, text: String, colors: TaskoColors, tint: Color = colors.muted) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(13.dp))
        Text(text, color = colors.muted, fontFamily = Plex, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun UpcomingPage(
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
    val start = LocalDate.parse(day)
    val days = (0 until 30).map { start.plusDays(it.toLong()).toString() }
    val later = open.filter { it.dueOn == null }.sortedWith(compareBy<TaskItem> { it.position }.thenBy { it.title.lowercase() })
    val deferredOpen = deferred.filter { !it.done && !it.wontDo }
    val total = open.count { it.dueOn != null && it.dueOn >= day && it.dueOn in days } + deferredOpen.size
    Column(Modifier.fillMaxSize().background(colors.bg).statusBarsPadding().navigationBarsPadding()) {
        ScreenHeading("Upcoming", if (total == 0) "Nothing scheduled" else "$total in the next 30 days", colors, "Close", onClose)
        LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (overdue.isNotEmpty()) {
                item(key = "up-overdue") { SectionMark("Overdue", colors.today) }
                items(overdue, key = { "up-late-${it.id}" }) { task ->
                    TaskCard(task, colors, true, late = true, onToggle = { onToggle(task) }, onWontDo = { onWontDo(task) }) { onOpen(task) }
                }
            }
            days.forEach { date ->
                val rows = open.filter { it.dueOn == date }.sortedWith(compareBy<TaskItem> { it.priority }.thenBy { it.title.lowercase() })
                val starting = deferredOpen.filter { it.startOn == date }.sortedWith(compareBy<TaskItem> { it.priority }.thenBy { it.title.lowercase() })
                val all = rows + starting
                if (all.isNotEmpty()) {
                    item(key = "up-head-$date") {
                        Row(Modifier.fillMaxWidth().padding(start = 4.dp, top = 10.dp, bottom = 0.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(dayName(date, day), color = colors.ink, fontFamily = Plex, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Spacer(Modifier.width(8.dp))
                            Text(all.size.toString(), color = colors.muted, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                        }
                    }
                    items(all, key = { "up-${it.id}" }) { task ->
                        TaskCard(task, colors, showGroup = true, late = false, onToggle = { onToggle(task) }, onWontDo = { onWontDo(task) }) { onOpen(task) }
                    }
                }
            }
            if (later.isNotEmpty()) {
                item(key = "up-anytime") { SectionMark("Anytime", colors.muted) }
                items(later, key = { "up-any-${it.id}" }) { task ->
                    TaskCard(task, colors, showGroup = true, late = false, onToggle = { onToggle(task) }, onWontDo = { onWontDo(task) }) { onOpen(task) }
                }
            }
            if (overdue.isEmpty() && total == 0 && later.isEmpty()) {
                item(key = "up-empty") {
                    Text("Nothing scheduled in the next 30 days.", color = colors.muted, fontFamily = Plex, fontSize = 14.sp, modifier = Modifier.padding(top = 24.dp, start = 4.dp))
                }
            }
        }
    }
}


@Composable
private fun ActivityPage(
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
            val fresh = if (older) next.filter { event -> rows.none { it.id == event.id } } else next
            rows = if (older) rows + fresh else fresh
            hasMore = fresh.isNotEmpty()
        }
        loading = false
    }
    LaunchedEffect(Unit) { load(false) }
    Column(Modifier.fillMaxSize().background(colors.bg).statusBarsPadding().navigationBarsPadding()) {
        ScreenHeading("Activity", if (loading) null else "${rows.size} recent", colors, "Close", onClose)
        if (loading) BoardStatus("Loading activity…", colors)
        if (failed) BoardStatus("Couldn’t load activity.", colors) { scope.launch { load(rows.isNotEmpty()) } }
        LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 24.dp)) {
            if (!loading && !failed && rows.isEmpty()) {
                item(key = "act-empty") {
                    Text("When you finish a task or leave a note, it shows up here.", color = colors.muted, fontFamily = Plex, fontSize = 14.sp, modifier = Modifier.padding(top = 24.dp, start = 4.dp))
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
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(Modifier.size(34.dp).clip(CircleShape).background(colors.sunken), contentAlignment = Alignment.Center) {
            Text(event.actor.name.take(1).uppercase(), color = colors.ink, fontFamily = Plex, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("${event.actor.name} $verb", color = colors.ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
            event.title?.takeIf { it.isNotBlank() }?.let {
                Text(it, color = colors.muted, fontFamily = Plex, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            event.body?.takeIf { it.isNotBlank() }?.let {
                Text(it, color = colors.ink, fontFamily = Plex, fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp))
            }
        }
        Text(relativeTime(event.createdAt), color = colors.faint, fontFamily = Plex, fontSize = 12.sp, modifier = Modifier.padding(start = 8.dp, top = 2.dp))
    }
}

@Composable
private fun ItemActivityStrip(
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
    LaunchedEffect(taskId, habitId) {
        rows = model.itemActivity(taskId, habitId)
    }
    Column(Modifier.fillMaxWidth().padding(top = 16.dp).paper(colors).padding(horizontal = 14.dp, vertical = 12.dp)) {
        Text("Activity", color = colors.ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
        if (rows.isEmpty()) {
            Text("No activity yet.", color = colors.muted, fontFamily = Plex, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
        } else {
            rows.take(6).forEach { event ->
                Text("${event.actor.name} ${activityVerb(event.kind)}${event.body?.let { ": $it" } ?: ""}", color = colors.muted, fontFamily = Plex, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
            }
        }
        BasicTextField(
            draft,
            { draft = it },
            textStyle = TextStyle(color = colors.ink, fontFamily = Plex, fontSize = 15.sp),
            cursorBrush = SolidColor(tone),
            modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
            decorationBox = { inner ->
                Box {
                    if (draft.isEmpty()) Text("Add a note", color = colors.faint, fontFamily = Plex, fontSize = 15.sp)
                    inner()
                }
            },
        )
        if (message.isNotBlank()) Text(message, color = colors.danger, fontFamily = Plex, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
        Text("Post", color = if (draft.isBlank()) colors.faint else tone, fontFamily = Plex, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp).clickable(enabled = draft.isNotBlank()) {
            scope.launch {
                val (event, error) = model.postActivityNote(draft, taskId, habitId)
                if (error != null) message = error
                else if (event != null) {
                    rows = listOf(event.copy(title = title)) + rows
                    draft = ""
                    message = ""
                }
            }
        }.padding(vertical = 6.dp))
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
private fun TimelinePage(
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
    val open = tasks.filter { !it.done && !it.wontDo && it.dueOn != null }
    val anytime = tasks.filter { !it.done && !it.wontDo && it.dueOn == null }.sortedWith(compareBy<TaskItem> { it.position }.thenBy { it.title.lowercase() })
    val rows = open.sortedWith(compareBy<TaskItem> { it.startOn ?: it.dueOn!! }.thenBy { it.dueOn }.thenBy { it.title.lowercase() })
    Column(Modifier.fillMaxSize().background(colors.bg).statusBarsPadding().navigationBarsPadding()) {
        ScreenHeading("Timeline", if (rows.isEmpty()) "Nothing dated" else "${rows.size} open", colors, "Close", onClose)
        if (rows.isEmpty() && anytime.isEmpty()) {
            Text("Give a task a start or due date to place it on the timeline.", color = colors.muted, fontFamily = Plex, fontSize = 14.sp, modifier = Modifier.padding(horizontal = 22.dp, vertical = 24.dp))
            return
        }
        val scroll = rememberScrollState()
        Column(Modifier.fillMaxSize().padding(bottom = 16.dp)) {
            Row(Modifier.horizontalScroll(scroll).padding(start = 140.dp, end = 16.dp, top = 8.dp)) {
                days.forEach { date ->
                    val iso = date.toString()
                    val label = if (date.dayOfMonth == 1 || date == start) date.month.name.take(3).lowercase().replaceFirstChar { it.titlecase() } else date.dayOfMonth.toString()
                    Text(
                        label,
                        color = if (iso == day) colors.task else colors.faint,
                        fontFamily = Plex,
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
                    val barEnd = LocalDate.parse(task.dueOn!!)
                    val from = ChronoUnit.DAYS.between(start, barStart).toInt().coerceIn(0, days.lastIndex)
                    val to = ChronoUnit.DAYS.between(start, barEnd).toInt().coerceIn(0, days.lastIndex)
                    val late = task.dueOn!! < day
                    val tint = if (late) colors.today else parseHex(task.project?.color ?: "#3A5BFF")
                    Row(
                        Modifier.fillMaxWidth().clickable { onOpen(task) }.padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(task.title, color = colors.ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.width(132.dp).padding(start = 8.dp, end = 8.dp))
                        Box(Modifier.horizontalScroll(scroll).height(28.dp)) {
                            Box(Modifier.width(dayWidth * days.size).fillMaxHeight()) {
                                Box(
                                    Modifier
                                        .padding(start = dayWidth * from)
                                        .width(dayWidth * (to - from + 1).coerceAtLeast(1))
                                        .fillMaxHeight()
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
                        Text(task.title, color = colors.muted, fontFamily = Plex, fontSize = 14.sp, modifier = Modifier.fillMaxWidth().clickable { onOpen(task) }.padding(horizontal = 16.dp, vertical = 10.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchPanel(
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
                textStyle = TextStyle(color = colors.ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 20.sp),
                cursorBrush = SolidColor(colors.accent),
                modifier = Modifier.weight(1f).focusRequester(focus).padding(vertical = 12.dp),
                decorationBox = { inner ->
                    Box {
                        if (query.isEmpty()) Text("Search tasks and habits", color = colors.faint, fontFamily = Plex, fontSize = 20.sp)
                        inner()
                    }
                },
            )
            TextButton(onClick = onClose) { Text("Close", color = colors.accent, fontFamily = Plex) }
        }
        if (query.trim().length >= 2 && !searching && showingSavedResults) {
            BoardStatus("Searching the saved list. Connect for all results.", colors)
        }
        when {
            query.trim().length < 2 -> Text("Type at least two letters.", color = colors.muted, fontFamily = Plex, fontSize = 14.sp, modifier = Modifier.padding(top = 20.dp))
            searching -> BoardStatus("Searching…", colors)
            results.tasks.isEmpty() && results.habits.isEmpty() -> Text("Nothing found.", color = colors.muted, fontFamily = Plex, fontSize = 14.sp, modifier = Modifier.padding(top = 20.dp))
            else -> LazyColumn(Modifier.fillMaxSize().padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                if (results.tasks.isNotEmpty()) {
                    item { SectionMark("Tasks", colors.muted) }
                    items(results.tasks, key = { "hit-${it.id}" }) { task ->
                        Row(
                            Modifier.fillMaxWidth().paper(colors, radius = 12.dp).clickable { onTask(task) }.padding(horizontal = 10.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(task.title, color = colors.ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                val meta = listOfNotNull(
                                    task.project?.name,
                                    task.dueOn?.let { dayName(it, Api.deviceToday()) },
                                    when {
                                        task.done -> "Done"
                                        task.wontDo -> "Won't do"
                                        else -> null
                                    },
                                )
                                if (meta.isNotEmpty()) Text(meta.joinToString("  ·  "), color = colors.muted, fontFamily = Plex, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
                if (results.habits.isNotEmpty()) {
                    item { SectionMark("Habits", colors.muted) }
                    items(results.habits, key = { "hit-${it.id}" }) { habit ->
                        Row(
                            Modifier.fillMaxWidth().paper(colors, radius = 12.dp).clickable { onHabit(habit) }.padding(horizontal = 10.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(habit.title, color = colors.ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                val meta = listOfNotNull(habit.project?.name, "${habit.streak} day streak", if (habit.archived) "Archived" else null)
                                Text(meta.joinToString("  ·  "), color = colors.muted, fontFamily = Plex, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun WontDoRow(task: TaskItem, colors: TaskoColors, onRestore: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(colors.surface).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(task.title, color = colors.muted, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, textDecoration = TextDecoration.LineThrough, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(10.dp))
        Text("Restore", color = colors.muted, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, modifier = Modifier.clickable(onClick = onRestore))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HabitCard(habit: HabitItem, colors: TaskoColors, canCheck: Boolean, showGroup: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier, gesture: Modifier = Modifier, raised: Boolean = false, nested: Boolean = false, onWontDo: (() -> Unit)? = null, rowShape: RoundedCornerShape? = null, rowSeparator: Boolean = false, onOpen: () -> Unit) {
    var expanded by remember(habit.id) { mutableStateOf(false) }
    BackHandler(enabled = expanded) { expanded = false }
    val reduce = prefersReducedMotion()
    val interactions = remember { MutableInteractionSource() }
    val pressed by interactions.collectIsPressedAsState()
    val cardSurface by animateColorAsState(
        when {
            expanded -> colors.surface
            pressed -> lerp(colors.card, colors.accent, 0.055f)
            else -> colors.card
        },
        tween(if (reduce) 0 else TaskoMotion.Feedback, easing = TaskoMotion.Ease),
        label = "agenda surface",
    )
    val progress = habit.sharedCompletion()
    val tone = habit.project?.color?.let(::parseHex) ?: colors.habit
    val controlTone = if (colors.ink.red > 0.5f) lerp(tone, Color.White, 0.35f) else tone
    val ink = onPaint(controlTone)
    Row(modifier.fillMaxWidth().then(gesture), verticalAlignment = Alignment.Top) {
        Box(Modifier.weight(1f)) {
            SwipeCard(habit.checked, canCheck, tone, onPaint(tone), colors, nested, gesturesEnabled = !raised, onComplete = onToggle, onOpen = onOpen, onWontDo = onWontDo, asideLabel = "Mute reminder", rowShape = rowShape) {
                Column(Modifier.fillMaxWidth().groupPaper(colors, nested, raised, surface = cardSurface, rowShape = rowShape)) {
                    Row(Modifier.fillMaxWidth().clickable(interactionSource = interactions, indication = null) { expanded = !expanded }
                        .heightIn(min = 56.dp).padding(start = if (canCheck) 4.dp else 12.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (canCheck) CheckBox(habit.checked, controlTone, ink, fraction = if (habit.dailyTarget > 1) habit.progressCount.toFloat() / habit.dailyTarget else null, celebrate = true, segments = if (progress.partners.isEmpty()) emptyList() else progress.checkIns, progressLabel = "people checked in", label = (if (habit.checked) "Remove check-in" else "Check in") + if (habit.dailyTarget > 1) ", ${habit.progressCount} of ${habit.dailyTarget} today" else "", waiting = habit.doneWhen == "everyone" && habit.checked && !habit.doneToday, onClick = onToggle)
                        Text(habit.title, color = colors.ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp, letterSpacing = (-0.1).sp, lineHeight = 20.sp, modifier = Modifier.weight(1f))
                        if (habit.remindAt != null) Text(timeLabel(habit.remindAt), color = colors.muted, fontFamily = Plex, fontSize = 11.sp)
                    }
                    Box(Modifier.fillMaxWidth().padding(horizontal = 14.dp).height(1.dp).background(colors.line.copy(alpha = 0.7f)))
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FlowRow(
                            Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (!nested) CardGroupTag(habit.project, colors)
                            if (habit.dailyTarget > 1) CardFooterItem(TasksMark, "${habit.progressCount}/${habit.dailyTarget} today", colors)
                            if (habit.priority > 0) CardFooterItem(priorityMark(habit.priority), priorityLabel(habit.priority).orEmpty(), colors, tint = if (habit.priority >= 3) colors.high else colors.muted)
                            if (habit.doneWhen == "everyone" && habit.checked && !habit.doneToday) CardFooterItem(PersonMark, "Waiting", colors)
                            if (canCheck && habit.partners.isNotEmpty()) HabitPartnerAvatars(habit, colors)
                        }
                        StreakPill(habit.streak, habit.best, habit.checked, colors)
                    }
                    AnimatedVisibility(visible = expanded,
                        enter = expandVertically(if (reduce) snap() else TaskoMotion.surface()) + fadeIn(if (reduce) snap() else tween(220)),
                        exit = shrinkVertically(if (reduce) snap() else TaskoMotion.control()) + fadeOut(if (reduce) snap() else tween(120))) {
                        InlineHabitDetails(habit, colors, onOpen = onOpen, onClose = { expanded = false })
                    }
                }
            }
        }
    }
}

@Composable
private fun StreakPill(streak: Int, best: Int, done: Boolean, colors: TaskoColors) {
    val reduce = prefersReducedMotion()
    val shine = remember { Animatable(1f) }
    val scale = remember { Animatable(1f) }
    var armed by remember { mutableStateOf(false) }
    val gold = streak > 0 && streak >= best
    LaunchedEffect(done, gold) {
        if (armed && done && gold && !reduce) {
            shine.snapTo(0f)
            scale.snapTo(0.96f)
            launch { scale.animateTo(1f, TaskoMotion.control()) }
            shine.animateTo(1f, tween(760, easing = TaskoMotion.Ease))
        }
        armed = true
    }
    val fill = Color.Transparent
    val ink = if (gold) { if (colors.ink.red < 0.5f) Color(0xFF8A5F16) else Color(0xFFEDC87C) } else colors.muted
    Box(
        Modifier.padding(start = 5.dp).semantics { contentDescription = "$streak day streak" + if (gold) ", personal best" else "" }.graphicsLayer {
            scaleX = scale.value
            scaleY = scale.value
        }
            .clip(RoundedCornerShape(10.dp))
            .background(fill),
    ) {
        Row(Modifier.padding(horizontal = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            Icon(StreakMark, null, tint = ink, modifier = Modifier.size(13.dp))
            AnimatedContent(targetState = streak, transitionSpec = {
                if (reduce) fadeIn(snap()) togetherWith fadeOut(snap())
                else (slideInVertically(tween(240, easing = TaskoMotion.Ease)) { it } + fadeIn(tween(180))) togetherWith (slideOutVertically(tween(180)) { -it } + fadeOut(tween(120)))
            }, label = "streak-count") { value ->
                Text(value.toString(), color = ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, lineHeight = 16.sp, letterSpacing = (-0.2).sp, modifier = Modifier.widthIn(min = 9.dp).clearAndSetSemantics {}, textAlign = TextAlign.Center)
            }
        }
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
private fun CardStatus(icon: ImageVector, label: String, tint: Color) {
    Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(12.dp))
        Text(label, color = tint, fontFamily = Plex, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun CardReminder(time: String, summary: String, colors: TaskoColors, modifier: Modifier = Modifier) {
    Row(
        modifier.clearAndSetSemantics { contentDescription = "Reminder $summary" },
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(BellMark, null, tint = colors.muted, modifier = Modifier.size(13.dp))
        Text(time, color = colors.muted, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun MetaChip(text: String, colors: TaskoColors, modifier: Modifier = Modifier, dot: Color? = null, tint: Color = colors.muted, fill: Color = colors.sunken, maxLines: Int = 1) {
    Row(
        modifier.clip(RoundedCornerShape(6.dp)).background(fill).padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (dot != null) {
            Box(Modifier.size(6.dp).clip(CircleShape).background(dot))
            Spacer(Modifier.width(5.dp))
        }
        Text(text, color = tint, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, maxLines = maxLines, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
internal fun CheckBox(
    done: Boolean,
    fill: Color,
    onFill: Color,
    label: String,
    celebrate: Boolean = true,
    enabled: Boolean = true,
    waiting: Boolean = false,
    segments: List<Boolean> = emptyList(),
    progressLabel: String = "",
    fraction: Float? = null,
    onClick: () -> Unit,
) {
    val reduce = prefersReducedMotion()
    val view = LocalView.current
    val bg by animateColorAsState(if (waiting) fill.copy(alpha = 0.25f) else if (done) fill else Color.Transparent, tween(if (reduce) 0 else 180), label = "check")
    val line by animateColorAsState(if (done) fill else lerp(fill, onFill, 0.13f).copy(alpha = 0.85f), tween(if (reduce) 0 else 180), label = "check-line")
    val pop by animateFloatAsState(
        targetValue = if (done) 1f else 0f,
        animationSpec = when {
            reduce -> snap()
            done && celebrate -> mochyPop(false)
            else -> tween(140)
        },
        label = "check-pop",
    )
    val ring = remember { Animatable(1f) }
    var armed by remember { mutableStateOf(false) }
    LaunchedEffect(done) {
        if (armed && done && !reduce && celebrate) {
            ring.snapTo(0f)
            ring.animateTo(1f, tween(560, easing = TaskoMotion.Ease))
        }
        armed = true
    }
    Box(
        Modifier.size(48.dp).clip(CircleShape)
            .semantics {
                contentDescription = label
                if (segments.isNotEmpty()) {
                    val checkState = if (done) "Checked" else "Unchecked"
                    stateDescription = "$checkState, ${segments.count { it }} of ${segments.size} $progressLabel"
                }
            }
            .toggleable(value = done, enabled = enabled, role = Role.Checkbox) {
                view.pulse(if (done) HapticFeedbackConstants.CONTEXT_CLICK else HapticFeedbackConstants.CONFIRM)
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        if (segments.isNotEmpty()) {
            Canvas(Modifier.size(32.dp)) {
                val stroke = 2.dp.toPx()
                val inset = stroke / 2
                val bounds = Size(size.width - stroke, size.height - stroke)
                val segment = 360f / segments.size
                val gap = if (segments.size == 1) 0f else minOf(8f, segment / 3)
                segments.forEachIndexed { index, checked ->
                    drawArc(
                        color = if (checked) fill else fill.copy(alpha = 0.25f),
                        startAngle = -90f + index * segment + gap / 2,
                        sweepAngle = segment - gap,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = bounds,
                        style = Stroke(stroke),
                    )
                }
            }
        }
        Box(
            Modifier.size(22.dp).graphicsLayer {
                val spread = 0.85f + ring.value * 1.25f
                scaleX = spread
                scaleY = spread
                alpha = (1f - ring.value) * 0.5f
            }.border(1.5.dp, fill, CircleShape),
        )
        Box(
            Modifier.size(22.dp).background(bg, CircleShape).border(1.5.dp, line, CircleShape)
                .clearAndSetSemantics {},
            contentAlignment = Alignment.Center,
        ) {
            if (fraction != null && fraction > 0f && fraction < 1f) {
                Canvas(Modifier.matchParentSize()) { drawArc(fill, -90f, 360f * fraction, useCenter = true) }
            }
            if (waiting) {
                Box(Modifier.size(10.dp, 2.dp).background(fill, RoundedCornerShape(1.dp)))
            } else if (done && pop > 0.01f) {
                Text(
                    "✓",
                    color = if (waiting) fill else onFill,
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
    var counts by remember(habit.id) { mutableStateOf(emptyMap<String, Int>()) }
    var confirmDelete by remember(habit.id) { mutableStateOf(false) }
    var message by remember(habit.id) { mutableStateOf("") }
    var sharingMessage by remember(habit.id) { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    LaunchedEffect(habit.id, habit.total, habit.checked, habit.countToday, habit.repeat) { counts = runCatching { model.habitCounts(habit.id) }.getOrDefault(emptyMap()) }
    val marked = counts.filterValues { it >= habit.dailyTarget }.keys
    val created = if (habit.createdAt > 0) Instant.ofEpochMilli(habit.createdAt).atZone(ZoneId.systemDefault()).toLocalDate().toString() else day
    Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 22.dp, vertical = 8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            HabitIconBadge(habit.icon, colors.habit, Modifier.padding(end = 10.dp))
            Text(habit.title, color = colors.ink, fontFamily = Display, fontWeight = FontWeight.SemiBold, fontSize = 32.sp, letterSpacing = (-0.4).sp, lineHeight = 36.sp, modifier = Modifier.weight(1f))
            if (habit.mine) Text("Edit", color = colors.habit, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, modifier = Modifier.padding(start = 12.dp).clickable(onClick = onEdit).padding(vertical = 8.dp))
        }
        val rhythm = repeatLabel(habit.repeat)
        if (rhythm != "Every day") Text(rhythm, color = colors.muted, fontFamily = Plex, modifier = Modifier.padding(top = 4.dp))
        remindLabel(habit.remindAt, habit.remindEarly)?.let { Text(it, color = colors.muted, fontFamily = Plex, modifier = Modifier.padding(top = 4.dp)) }
        SharedCompletionPanel(
            habit.sharedCompletion(),
            colors.habit,
            colors,
            initiallyExpanded = true,
            groupName = habit.project?.name,
            habitPhotos = true,
            onRemove = if (habit.mine) { person ->
                scope.launch { sharingMessage = model.unshareHabit(habit.id, person.id).orEmpty() }
            } else null,
        )
        if (sharingMessage.isNotBlank()) Text(sharingMessage, color = colors.danger, fontFamily = Plex, modifier = Modifier.padding(top = 6.dp))
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(colors.sunken).padding(vertical = 14.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            Stat("Your streak", habit.streak, colors)
            Stat("Total", habit.total, colors)
            Stat("Best", habit.best, colors)
        }
        if (habit.partners.isNotEmpty()) {
            val leaders = (listOf(Triple("", "You", habit.streak)) + habit.partners.map { Triple(it.id, it.name, it.streak) })
                .sortedWith(compareByDescending<Triple<String, String, Int>> { it.third }.thenBy { if (it.first.isEmpty()) "" else it.second.lowercase() })
            Column(Modifier.padding(top = 16.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(colors.sunken).padding(14.dp)) {
                Text("Streak leaderboard", color = colors.ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                leaders.forEach { person ->
                    val rank = leaders.indexOfFirst { it.third == person.third } + 1
                    val tint = if (person.first.isEmpty()) colors.habit else colors.ink
                    Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("$rank", color = colors.muted, fontFamily = Plex, fontSize = 13.sp, modifier = Modifier.width(28.dp))
                        Text(person.second, color = tint, fontFamily = Plex, fontSize = 14.sp, modifier = Modifier.weight(1f))
                        Text("${person.third} ${if (person.third == 1) "day" else "days"}", color = tint, fontFamily = Plex, fontSize = 13.sp)
                    }
                }
            }
        }
        val label = LocalDate.parse("$month-01").month.name.lowercase().replaceFirstChar { it.titlecase() } + " " + month.take(4)
        Column(Modifier.padding(top = 16.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(colors.sunken).flick { month = shiftMonth(month, it) }.padding(horizontal = 10.dp, vertical = 12.dp)) {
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
                                    (counts[date] ?: 0) > 0 -> colors.habit.copy(alpha = 0.35f)
                                    missed -> colors.high.copy(alpha = 0.18f)
                                    else -> Color.Transparent
                                }, tween(180), label = "cell")
                                Box(Modifier.weight(1f).height(40.dp).padding(3.dp).clip(RoundedCornerShape(12.dp)).background(fill).clickable(enabled = date != null && date <= day) {
                                    if (date != null) {
                                        val before = counts
                                        val count = if ((counts[date] ?: 0) >= habit.dailyTarget) 0 else (counts[date] ?: 0) + 1
                                        counts = counts + (date to count)
                                        scope.launch {
                                            if (model.toggleHabitOn(habit.id, date, count) != null) counts = before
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
        ItemActivityStrip(model, null, habit.id, habit.title, colors, colors.habit)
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
    if (!habit.mine) return
    Spacer(Modifier.height(16.dp))
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(colors.sunken).padding(14.dp)) {
    Text("Sharing", color = colors.ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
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
        Text(value.toString(), color = colors.habit, fontFamily = Display, fontWeight = FontWeight.SemiBold, fontSize = 32.sp)
        Text(label, color = colors.muted, fontFamily = Plex, fontSize = 13.sp)
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ComposerSheet(
    model: TaskoModel,
    task: TaskItem?,
    habit: HabitItem?,
    projects: List<Project>,
    prefer: String,
    anchor: String,
    defaultProjectId: String?,
    defaultMilestoneId: String?,
    colors: TaskoColors,
    accent: Color,
    onAccent: Color,
) {
    val day = Api.deviceToday()
    var text by remember(task?.id, habit?.id) { mutableStateOf(task?.title ?: habit?.title ?: model.state.draft.orEmpty()) }
    var startOn by remember(task?.id) { mutableStateOf(task?.startOn) }
    var heldDate by remember(task?.id, habit?.id) { mutableStateOf(false) }
    var holdDate by remember(task?.id, habit?.id) { mutableStateOf<String?>(null) }
    var heldRepeat by remember(task?.id, habit?.id) { mutableStateOf(false) }
    var holdRepeat by remember(task?.id, habit?.id) { mutableStateOf<String?>(null) }
    var heldPriority by remember(task?.id, habit?.id) { mutableStateOf(false) }
    var holdPriority by remember(task?.id, habit?.id) { mutableStateOf(0) }
    var heldGroup by remember(task?.id, habit?.id) { mutableStateOf(false) }
    var holdGroup by remember(task?.id, habit?.id) { mutableStateOf<String?>(null) }
    var heldMilestone by remember(task?.id, habit?.id) { mutableStateOf(false) }
    var holdMilestone by remember(task?.id, habit?.id) { mutableStateOf<String?>(null) }
    var heldNotes by remember(task?.id, habit?.id) { mutableStateOf(false) }
    var holdNotes by remember(task?.id, habit?.id) { mutableStateOf(task?.notes ?: habit?.notes ?: "") }
    var heldRemind by remember(task?.id, habit?.id) { mutableStateOf(false) }
    var holdRemind by remember(task?.id, habit?.id) { mutableStateOf<String?>(null) }
    var holdEarly by remember(task?.id, habit?.id) { mutableStateOf<Int?>(null) }
    var panel by remember { mutableStateOf<String?>(null) }
    var details by remember(task?.id, habit?.id) { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var pickingDate by remember { mutableStateOf(false) }
    var pickingTime by remember { mutableStateOf(false) }
    var gapCount by remember(task?.id, habit?.id) { mutableIntStateOf(intervalOf(task?.repeat ?: habit?.repeat)?.count ?: 2) }
    var assigneeEdited by remember { mutableStateOf(false) }
    var assignee by remember(task?.id) { mutableStateOf(task?.assignee) }
    var doneWhen by remember(task?.id, habit?.id) { mutableStateOf(task?.doneWhen ?: habit?.doneWhen ?: "anyone") }
    var selectedHabitIcon by remember(habit?.id) { mutableStateOf(habit?.icon) }
    var habitIconChanged by remember(habit?.id) { mutableStateOf(false) }
    var steps by remember(task?.id) {
        mutableStateOf(task?.subtasks.orEmpty().map { StepLine(it.id, it.id, it.title) })
    }
    var draftStepId by remember { mutableStateOf(UUID.randomUUID().toString()) }
    var stepDraft by remember(task?.id) { mutableStateOf("") }
    var stepFocus by remember(task?.id) { mutableStateOf<String?>(null) }
    var people by remember(task?.id) { mutableStateOf(listOf<Partner>()) }
    val scope = rememberCoroutineScope()
    val view = LocalView.current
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
        task != null -> task.dueOn ?: if (draft.heardRemind) day else null
        kind == "task" && draft.heardRemind -> day
        habit != null -> null
        kind == "task" -> null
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
    val projectMilestones = model.state.milestones.filter { it.projectId == projectId }.sortedBy { it.position }
    val savedMilestone = task?.milestone?.id ?: defaultMilestoneId
    val milestoneId = when {
        kind != "task" || projectId == null -> null
        heldMilestone -> holdMilestone?.takeIf { id -> projectMilestones.any { it.id == id } }
        projectMilestones.any { it.id == savedMilestone } -> savedMilestone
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
    val tone = if (kind == "habit") colors.habit else colors.task
    val onTone = if (kind == "habit") colors.onAccent else colors.onTask
    val fresh = task == null && habit == null
    val titleFocus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    FocusSheetInput(titleFocus, fresh && panel == null)
    // Keep an existing subtask while its name is temporarily empty during a rename.
    val existingStepNames = task?.subtasks.orEmpty().associate { it.id to it.title }
    val namedSteps = steps.mapNotNull { line ->
        val name = line.title.trim().ifBlank { existingStepNames[line.key].orEmpty() }
        if (name.isEmpty()) null else line.key to name
    } +
        if (stepDraft.isNotBlank()) listOf(draftStepId to stepDraft.trim()) else emptyList()
    val stepPairs = namedSteps.map { (id, name) -> (if (fresh) null else id) to name }
    val whenValue = when (dueOn) {
        null -> "No date"
        day -> "Today"
        addDays(day, 1) -> "Tomorrow"
        else -> postponeWhen(dueOn)
    }
    val repeatValue = if (schedule == null) "Once" else repeatLabel(schedule)
    val priorityTint = when (priority) {
        3 -> colors.high
        2 -> colors.today
        1 -> colors.task
        else -> colors.faint
    }
    val groupName = allowed.find { it.id == projectId }?.name ?: "Inbox"
    LaunchedEffect(kind, projectId) {
        val groupId = projectId
        if (groupId.isNullOrBlank()) {
            people = emptyList()
            if (kind == "task") assignee = null
        } else {
            val loaded = model.people(groupId)
            people = loaded
            if (kind == "task" && loaded.isNotEmpty() && loaded.none { it.id == assignee?.id }) assignee = null
        }
    }
    val taskFields: @Composable () -> Unit = {
        if (panel == "notes") NoteEditor(notes, { next ->
            heldNotes = true
            holdNotes = next
        }, colors, tone, onTone, rich = kind == "task")
    }
    val itemId = task?.id ?: habit?.id
    if (itemId != null) {
        // Only explicit property edits belong here. Parsed title tokens stay in the draft until Save.
        val fields = buildMap<String, Any?> {
            if (heldPriority) put("priority", holdPriority)
            if (heldNotes) put("notes", if (kind == "task") storedNote(holdNotes) else holdNotes.ifBlank { null })
            if (heldRepeat) put("repeat", if (kind == "habit") holdRepeat ?: "daily" else holdRepeat)
            if (heldGroup) put("projectId", allowed.find { it.id == holdGroup })
            if (heldRemind) {
                put("remindAt", holdRemind)
                put("remindEarly", holdEarly)
            }
            put("doneWhen", doneWhen)
            if (task != null) {
                if (heldMilestone) put("milestoneId", projectMilestones.find { it.id == holdMilestone })
                if (heldDate) put("dueOn", holdDate ?: if ((if (heldRemind) holdRemind else task.remindAt) != null) day else null)
                put("startOn", startOn)
                if (heldGroup || assigneeEdited) put("assigneeId", assignee)
            } else if (habitIconChanged) put("icon", selectedHabitIcon)
        }
        val saved = remember(itemId) { EditorSnapshot(fields, namedSteps) }
        DisposableEffect(itemId, fields, namedSteps) {
            if (model.state.sheet == "compose" && (fields != saved.fields || namedSteps != saved.steps || saved.pending)) {
                saved.pending = true
                model.debounceEditorChanges {
                    val changed = fields.filter { (key, value) -> key !in saved.fields || saved.fields[key] != value }
                    model.patchEditorFields(itemId, habit != null, changed)
                    if (task != null && namedSteps != saved.steps) {
                        val before = saved.steps.toMap()
                        val after = namedSteps.toMap()
                        for (id in before.keys - after.keys) model.removeSubtask(itemId, id)
                        for ((id, name) in namedSteps) {
                            if (id !in before) model.addSubtask(itemId, id, name)
                            else if (before[id] != name) model.renameSubtask(itemId, id, name)
                        }
                        model.reorderSubtasks(itemId, namedSteps.map { it.first })
                    }
                    saved.fields = fields
                    saved.steps = namedSteps
                    saved.pending = false
                }
            }
            onDispose { }
        }
    }
    var saving by remember { mutableStateOf(false) }
    val options = listOf(
        CaptureOption(if (kind == "habit") "repeat" else "when", if (kind == "habit") "Repeat" else "Due date",
            if (kind == "habit") repeatValue else whenValue, CalendarMark),
        CaptureOption("group", if (kind == "habit") "Group" else "Project", groupName, groupIcon(allowed.find { it.id == projectId }?.icon).mark),
        CaptureOption("priority", "Priority", priorityLabel(priority) ?: "None", priorityMark(priority)),
        CaptureOption("remind", "Reminder", remindLabel(remindAt, remindEarly) ?: "Off", BellMark),
        CaptureOption("notes", "Note", if (notes.isBlank()) "Add note" else "Note added", NotesMark),
    ) + if (kind == "task") {
        listOf(
            CaptureOption("repeat", "Repeat", repeatValue, RepeatMark),
            CaptureOption("start", "Start date", startOn?.let(::postponeWhen) ?: "Now", CalendarMark),
        ) + if (projectId != null) listOf(CaptureOption("milestone", "Milestone", projectMilestones.find { it.id == milestoneId }?.name ?: "Project only", ProjectsMark)) else emptyList()
    } else listOf(CaptureOption("icon", "Icon", habitIcon(selectedHabitIcon).label, habitIcon(selectedHabitIcon).mark))
    val sharedOptions = (if (kind == "task" && people.size > 1) listOf(
        CaptureOption("assign", "Assign", assignee?.name ?: "Anyone", PersonMark),
    ) else emptyList()) + if (people.size > 1) listOf(
        CaptureOption("doneWhen", "Done when", when (doneWhen) {
            "everyone" -> "Everyone"
            "each" -> "Each of us"
            else -> "Anyone"
        }, PersonMark),
    ) else emptyList()
    val orderedOptions = if (fresh && defaultMilestoneId != null) {
        options.sortedBy { when (it.id) {
            "milestone" -> 0
            "group" -> 1
            else -> 2
        } }
    } else options
    val captureOptions = orderedOptions + sharedOptions

    fun openChoice(id: String) {
        panel = id
        details = true
        keyboard?.hide()
    }
    fun closeChoice() {
        panel = null
        details = false
    }

    val title = draft.title
    val canSave = title.isNotBlank() && !saving
    val save: () -> Unit = {
        model.flushEditorChanges()
        saving = true
        view.pulse(HapticFeedbackConstants.CONFIRM)
        scope.launch {
            val error = if (kind == "habit") model.saveHabit(title, projectId, null, habit?.category?.id, null, categoryColors.first(), priority, notes.ifBlank { null }, schedule ?: "daily", remindAt, remindEarly, doneWhen = doneWhen, icon = selectedHabitIcon, setIcon = habitIconChanged)
            else model.saveTask(title, projectId, null, task?.category?.id, null, categoryColors.first(), if (remindAt != null && dueOn == null) day else dueOn, priority, storedNote(notes), repeat, remindAt, remindEarly, assignee, stepPairs, startOn = if (kind == "task") startOn else null, doneWhen = doneWhen, milestoneId = milestoneId)
            message = error.orEmpty()
            saving = false
        }
    }

    val choosing = panel != null
    BackHandler(enabled = choosing) { closeChoice() }
    Column(
        Modifier.fillMaxSize().background(colors.bg)
            .statusBarsPadding().navigationBarsPadding().imePadding(),
    ) {
        val heading = when {
            choosing -> captureOptions.find { it.id == panel }?.title ?: "New $kind"
            fresh -> "New $kind"
            else -> "Edit $kind"
        }
        CaptureHeader(heading, colors, model::closeSheet, if (choosing) { ::closeChoice } else null, if (!choosing && canSave) {
            { scope.launch { keyboard?.hide() }; save() }
        } else null)
        if (!choosing) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
                SentenceField(text, draft, colors, tone, if (kind == "habit") "Habit name" else "Task name",
                    if (fresh) titleFocus else null) { text = it }
                CapturePreview(draft, kind, day, colors, tone)
            }
        }
        Column(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 20.dp).verticalScroll(rememberScrollState())) {
            if (!choosing) {
                if (kind == "task") {
                    SubtaskEditor(steps, { steps = it }, draftStepId, { draftStepId = UUID.randomUUID().toString() }, stepDraft, { stepDraft = it }, stepFocus, { stepFocus = it },
                        task, colors, onToggle = { id -> scope.launch { message = model.toggleTask(id).orEmpty() } },
                        onReorder = { steps = it }, onCommit = { it },
                        onRemove = { line -> steps = steps.filterNot { it.key == line.key } })
                }
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    captureOptions.forEach { option ->
                        PropertyChip(option.icon, option.value, when (option.id) {
                            "when" -> dueOn != null
                            "repeat" -> schedule != null
                            "group" -> projectId != null
                            "milestone" -> milestoneId != null
                            "priority" -> priority != 0
                            "remind" -> remindAt != null
                            "notes" -> notes.isNotBlank()
                            "start" -> startOn != null
                            "icon" -> selectedHabitIcon != null
                            "assign" -> assignee != null
                            "doneWhen" -> doneWhen != "anyone"
                            else -> false
                        }, tone, colors) {
                            openChoice(option.id)
                        }
                    }
                }
                if (task != null) SharedCompletionPanel(task.sharedCompletion(), colors.task, colors)
                if (task != null || habit != null) {
                    ItemActivityStrip(model, task?.id, habit?.id, task?.title ?: habit?.title, colors, tone)
                }
            }
        CaptureReveal(details && panel != null) {
        androidx.compose.runtime.CompositionLocalProvider(LocalCaptureChoice provides panel) {
        val panelShape = RoundedCornerShape(20.dp)
        Column(Modifier.padding(top = 10.dp).fillMaxWidth().clip(panelShape).background(colors.card).padding(vertical = 6.dp)) {
            if (kind == "task") {
                DetailRow(CalendarMark, "When", whenValue, colors.today, panel == "when", colors) { panel = if (panel == "when") null else "when" }
                Reveal(panel == "when") {
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
                        .background(colors.sunken).padding(horizontal = 12.dp, vertical = 14.dp)) {
                        val options = listOf("Today" to day, "Tomorrow" to addDays(day, 1),
                            "Next week" to addDays(day, 7), "No date" to null)
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            options.chunked(2).forEach { row ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    row.forEach { (label, date) ->
                                        val chosen = schedule == null && dueOn == date
                                        ChoiceTile(label, date?.let { LocalDate.parse(it).format(DateTimeFormatter.ofPattern("dd MMM", Locale.getDefault())) }
                                            ?: "Anytime", chosen, colors, Modifier.weight(1f)) {
                                            heldDate = true
                                            heldRepeat = true
                                            holdDate = date
                                            holdRepeat = null
                                            drop(setOf("date", "repeat"))
                                            if (fresh) closeChoice()
                                        }
                                    }
                                }
                            }
                        }
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { pickingDate = true }.padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Other date", color = colors.ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, modifier = Modifier.weight(1f))
                            Text(if (dueOn == null) "Pick" else postponeWhen(dueOn), color = tone, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                        }
                    }
                }
                }
            DetailRow(GroupMark, if (kind == "habit") "Group" else "Project", groupName, colors.ink, panel == "group", colors) { panel = if (panel == "group") null else "group" }
            Reveal(panel == "group") {
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
                    .background(colors.sunken).padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ChoiceTile("Inbox", if (kind == "habit") "No group" else "No project", projectId == null, colors, Modifier.fillMaxWidth(), actionIcon = GroupMark) {
                        heldGroup = true
                        holdGroup = null
                        heldMilestone = true
                        holdMilestone = null
                        drop(setOf("group"))
                        if (fresh) closeChoice()
                    }
                    allowed.forEach { project ->
                        ChoiceTile(project.name, null, projectId == project.id, colors, Modifier.fillMaxWidth(),
                            actionIcon = groupIcon(project.icon).mark, iconTint = lerp(parseHex(project.color), colors.ink, 0.35f)) {
                            heldGroup = true
                            holdGroup = project.id
                            if (project.id != projectId) {
                                heldMilestone = true
                                holdMilestone = null
                            }
                            drop(setOf("group"))
                            if (fresh) closeChoice()
                        }
                    }
                }
            }
            if (kind == "task" && projectId != null) {
                DetailRow(ProjectsMark, "Milestone", projectMilestones.find { it.id == milestoneId }?.name ?: "Project only", colors.ink, panel == "milestone", colors) { panel = if (panel == "milestone") null else "milestone" }
                Reveal(panel == "milestone") {
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
                        .background(colors.sunken).padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        ChoiceTile("Project only", "Not on a milestone", milestoneId == null, colors, Modifier.fillMaxWidth(), actionIcon = ProjectsMark) {
                            heldMilestone = true
                            holdMilestone = null
                            if (fresh) closeChoice()
                        }
                        projectMilestones.forEach { item ->
                            ChoiceTile(item.name, item.dueOn, milestoneId == item.id, colors, Modifier.fillMaxWidth(), actionIcon = ProjectsMark) {
                                heldMilestone = true
                                holdMilestone = item.id
                                if (fresh) closeChoice()
                            }
                        }
                    }
                }
            }
            if (kind == "habit") {
                val icon = habitIcon(selectedHabitIcon)
                DetailRow(icon.mark, "Icon", icon.label, tone, panel == "icon", colors) { panel = if (panel == "icon") null else "icon" }
                Reveal(panel == "icon") {
                    HabitIconPicker(selectedHabitIcon, tone, colors) {
                        selectedHabitIcon = it
                        habitIconChanged = true
                        panel = null
                    }
                }
                }
            Reveal(kind == "habit" || details) {
                DetailRow(RepeatMark, "Repeat", repeatValue, tone, panel == "repeat", colors) { panel = if (panel == "repeat") null else "repeat" }
                Reveal(panel == "repeat") {
                    val gap = intervalOf(schedule)
                    val shownCount = gap?.count ?: gapCount
                    fun applyGap(count: Int, unit: String) {
                        val start = gap?.anchor ?: dueOn ?: anchor
                        val rule = intervalRule(count, unit, start) ?: return
                        heldRepeat = true
                        holdRepeat = rule
                        gapCount = count
                        drop(setOf("repeat"))
                    }
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(colors.sunken).padding(horizontal = 12.dp, vertical = 10.dp)) {
                        ChipRow(
                            if (kind == "habit") listOf("Every day", "Twice a day", "Weekdays", "Every month") else listOf("Every day", "Weekdays", "Every month", "Once"),
                            when (schedule) {
                                "daily:2" -> "Twice a day"
                                "daily" -> "Every day"
                                "weekdays" -> "Weekdays"
                                else -> if (schedule?.startsWith("monthly:") == true) "Every month" else if (schedule == null) "Once" else ""
                            },
                            tone,
                            onTone,
                            colors,
                        ) { label ->
                            heldRepeat = true
                            when (label) {
                                "Twice a day" -> { holdRepeat = "daily:2"; heldDate = true; holdDate = null }
                                "Every day" -> { holdRepeat = "daily"; if (kind == "habit") { heldDate = true; holdDate = null } }
                                "Weekdays" -> { holdRepeat = "weekdays"; if (kind == "habit") { heldDate = true; holdDate = null } }
                                "Every month" -> holdRepeat = "monthly:${(dueOn ?: anchor).takeLast(2).toInt()}"
                                else -> holdRepeat = null
                            }
                            drop(setOf("repeat"))
                        }
                        Text("On these days", color = colors.muted, fontFamily = Plex, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp, bottom = 6.dp))
                        Row(Modifier.fillMaxWidth()) {
                            listOf(1 to "M", 2 to "T", 3 to "W", 4 to "T", 5 to "F", 6 to "S", 0 to "S").forEach { (index, letter) ->
                                val on = schedule != null && !schedule.startsWith("monthly:") && !schedule.startsWith("every:") && daysOf(schedule).contains(index)
                                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                    Box(Modifier.size(36.dp).clip(CircleShape).background(if (on) tone else colors.surface).clickable {
                                        view.pulse()
                                        val base = if (schedule != null && !schedule.startsWith("monthly:") && !schedule.startsWith("every:")) daysOf(schedule) else emptyList()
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
                        Text("Every so often", color = colors.muted, fontFamily = Plex, fontSize = 13.sp, modifier = Modifier.padding(top = 12.dp, bottom = 6.dp))
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("Every", color = colors.ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                            Spacer(Modifier.weight(1f))
                            listOf(-1 to "−", 1 to "+").forEach { (delta, mark) ->
                                if (delta > 0) {
                                    Text(shownCount.toString(), color = colors.ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, textAlign = TextAlign.Center, modifier = Modifier.width(36.dp))
                                }
                                Box(Modifier.size(36.dp).clip(CircleShape).background(colors.surface).clickable {
                                    view.pulse()
                                    val count = (shownCount + delta).coerceIn(1, 99)
                                    if (gap != null) applyGap(count, gap.unit) else gapCount = count
                                }, contentAlignment = Alignment.Center) {
                                    Text(mark, color = colors.ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
                                }
                            }
                        }
                        ChipRow(listOf("Days", "Weeks", "Months", "Years"), when (gap?.unit) {
                            "day" -> "Days"
                            "week" -> "Weeks"
                            "month" -> "Months"
                            "year" -> "Years"
                            else -> ""
                        }, tone, onTone, colors) { label ->
                            val unit = when (label) {
                                "Days" -> "day"
                                "Weeks" -> "week"
                                "Months" -> "month"
                                else -> "year"
                            }
                            applyGap(shownCount, unit)
                        }
                        if (gap != null) {
                            Row(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { pickingDate = true }.padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("Starts", color = colors.ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, modifier = Modifier.weight(1f))
                                Text(postponeWhen(gap.anchor), color = tone, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                            }
                        }
                    }
                }
                }
        }
            taskFields()
            Column(Modifier.padding(top = if (fresh) 0.dp else 10.dp).fillMaxWidth()) {
                    if (kind == "task") {
                        val startChoice = when (val start = startOn) {
                            null -> "Now"
                            else -> if (start <= day) "Now" else postponeWhen(start)
                        }
                                    DetailRow(CalendarMark, "Start", startChoice, tone, panel == "start", colors) { panel = if (panel == "start") null else "start" }
                        Reveal(panel == "start") {
                            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(colors.sunken).padding(horizontal = 12.dp, vertical = 10.dp)) {
                                ChipRow(listOf("Now", "Tomorrow", "Next week", "In a month"), when (val start = startOn) {
                                    null -> "Now"
                                    else -> when {
                                        start <= day -> "Now"
                                        start == addDays(day, 1) -> "Tomorrow"
                                        start == addDays(day, 7) -> "Next week"
                                        start == addDays(day, 30) -> "In a month"
                                        else -> ""
                                    }
                                }, tone, onTone, colors) { label ->
                                    startOn = when (label) {
                                        "Tomorrow" -> addDays(day, 1)
                                        "Next week" -> addDays(day, 7)
                                        "In a month" -> addDays(day, 30)
                                        else -> null
                                    }
                                }
                                Text("A start date keeps the task out of the day list until then. The due date stays the deadline.", color = colors.muted, fontFamily = Plex, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
                            }
                        }
                                }
            DetailRow(priorityMark(priority), "Priority", priorityLabel(priority) ?: "None", priorityTint, panel == "priority", colors) { panel = if (panel == "priority") null else "priority" }
            Reveal(panel == "priority") {
                val choices = listOf(0 to "None", 1 to "Low", 2 to "Medium", 3 to "High")
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
                    .background(colors.sunken).padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    choices.chunked(2).forEach { pair ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            pair.forEach { (level, label) ->
                                ChoiceTile(label, null, priority == level, colors, Modifier.weight(1f),
                                    actionIcon = priorityMark(level), iconTint = if (level == 3) colors.high else colors.ink) {
                                    heldPriority = true
                                    holdPriority = level
                                    drop(setOf("priority"))
                                    if (fresh) closeChoice()
                                }
                            }
                        }
                    }
                }
            }
            if (kind == "task" && people.size > 1) {
                    DetailRow(PersonMark, "Assign", assignee?.name ?: "Anyone", tone, panel == "assign", colors) { panel = if (panel == "assign") null else "assign" }
                Reveal(panel == "assign") {
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(colors.sunken).padding(horizontal = 8.dp, vertical = 6.dp)) {
                        PickRow("Anyone", assignee == null, colors.muted, colors) { assigneeEdited = true; assignee = null }
                        people.forEach { person ->
                            PickRow(person.name, assignee?.id == person.id, tone, colors) { assigneeEdited = true; assignee = person }
                        }
                    }
                }
            }
            if (people.size > 1 || habit?.partners?.isNotEmpty() == true || task?.partners?.isNotEmpty() == true) {
                    DetailRow(PersonMark, "Done when", when (doneWhen) {
                    "everyone" -> "Everyone"
                    "each" -> "Each of us"
                    else -> "Anyone"
                }, tone, panel == "doneWhen", colors) { panel = if (panel == "doneWhen") null else "doneWhen" }
                Reveal(panel == "doneWhen") {
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(colors.sunken).padding(horizontal = 12.dp, vertical = 10.dp)) {
                        ChipRow(listOf("Anyone", "Everyone", "Each of us"), when (doneWhen) {
                            "everyone" -> "Everyone"
                            "each" -> "Each of us"
                            else -> "Anyone"
                        }, tone, onTone, colors) { label ->
                            doneWhen = when (label) {
                                "Everyone" -> "everyone"
                                "Each of us" -> "each"
                                else -> "anyone"
                            }
                            panel = null
                        }
                        Text(
                            when (doneWhen) {
                                "everyone" -> "Counts done only when every partner has checked."
                                "each" -> "Each person marks themselves. You can see each other."
                                else -> "The first partner to check finishes it for everyone."
                            },
                            color = colors.muted,
                            fontFamily = Plex,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
                        )
                    }
                }
            }
            DetailRow(BellMark, "Remind", remindLabel(remindAt, remindEarly) ?: "Off", tone, panel == "remind", colors) { panel = if (panel == "remind") null else "remind" }
            Reveal(panel == "remind") {
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
                    .background(colors.sunken).padding(horizontal = 8.dp, vertical = 6.dp)) {
                    ChoiceTile(remindAt?.let { app.tasko.data.clockLabel(it) } ?: "Set time",
                        "Reminder on this phone", remindAt != null, colors, Modifier.fillMaxWidth(),
                        actionIcon = BellMark) { pickingTime = true }
                    Spacer(Modifier.height(8.dp))
                    ChipRow(listOf("Off") + REMIND_EARLY.map { earlyLabel(it) }, if (remindAt == null) "Off" else earlyLabel(remindEarly ?: 0), tone, onTone, colors) { label ->
                        if (label == "Off") {
                            heldRemind = true
                            holdRemind = null
                            holdEarly = null
                        } else {
                            val early = REMIND_EARLY.first { earlyLabel(it) == label }
                            heldRemind = true
                            holdEarly = early
                            holdRemind = remindAt ?: "09:00"
                            if (kind == "task" && dueOn == null) { heldDate = true; holdDate = day }
                        }
                        drop(setOf("remind"))
                    }
                    Text("Rings on this phone, even when Tasko is closed.", color = colors.muted, fontFamily = Plex, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp))
                }
            }
            }
        }
        }
        if (message.isNotBlank()) Text(message, color = colors.danger, fontFamily = Plex, modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 10.dp).semantics { liveRegion = LiveRegionMode.Polite })
        }
        if (!choosing) {
            Text(if (saving) "Saving…" else if (fresh) "Add $kind" else "Save changes", color = if (canSave) PrimaryGradientInk else colors.muted,
                fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp).fillMaxWidth().heightIn(min = 54.dp).clip(CircleShape)
                    .background(if (canSave) colors.primaryBrush() else SolidColor(colors.sunken)).clickable(enabled = canSave, role = Role.Button, onClick = save)
                    .padding(vertical = 16.dp))
        }
        if (!choosing && (task != null || habit != null)) {
            Text("Delete", color = colors.danger, fontFamily = Plex, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth().clickable {
                view.pulse(HapticFeedbackConstants.REJECT)
                scope.launch {
                    val error = if (task != null) model.deleteTask(task.id) else model.deleteHabit(habit!!.id)
                    if (error == null) model.closeSheet() else message = error
                }
            }.padding(vertical = 12.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
        Spacer(Modifier.height(10.dp))
    }
    if (pickingDate) {
        val initialIso = intervalOf(repeat)?.anchor ?: dueOn ?: anchor
        val initial = LocalDate.parse(initialIso).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val picker = rememberDatePickerState(initialSelectedDateMillis = initial)
        DatePickerDialog(onDismissRequest = { pickingDate = false }, confirmButton = {
            TextButton(onClick = {
                picker.selectedDateMillis?.let {
                    val picked = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toString()
                    heldDate = true
                    holdDate = picked
                    val gap = intervalOf(repeat)
                    if (gap != null) {
                        heldRepeat = true
                        holdRepeat = intervalRule(gap.count, gap.unit, picked)
                        drop(setOf("date", "repeat"))
                    } else if (repeat?.startsWith("monthly:") == true) {
                        heldRepeat = true
                        holdRepeat = "monthly:${picked.takeLast(2).toInt()}"
                        drop(setOf("date", "repeat"))
                    } else drop(setOf("date"))
                }
                pickingDate = false
                if (fresh && panel == "when") closeChoice()
            }) { Text("Set") }
        }) {
            DatePicker(picker, colors = DatePickerDefaults.colors(selectedDayContainerColor = tone, todayDateBorderColor = tone, todayContentColor = tone))
        }
    }
    if (pickingTime) {
        val initial = remindAt?.split(":") ?: listOf("9", "0")
        val picker = rememberTimePickerState(initial.getOrNull(0)?.toIntOrNull() ?: 9, initial.getOrNull(1)?.toIntOrNull() ?: 0)
        AlertDialog(onDismissRequest = { pickingTime = false }, containerColor = colors.surface, confirmButton = {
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

private class EditorSnapshot(
    var fields: Map<String, Any?>,
    var steps: List<Pair<String, String>>,
    var pending: Boolean = false,
)

private data class StepLine(val key: String, val id: String?, val title: String)

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SubtaskEditor(
    steps: List<StepLine>,
    onSteps: (List<StepLine>) -> Unit,
    draftId: String,
    advanceDraftId: () -> Unit,
    draft: String,
    onDraft: (String) -> Unit,
    focus: String?,
    onFocus: (String?) -> Unit,
    task: TaskItem?,
    colors: TaskoColors,
    onToggle: (String) -> Unit,
    onReorder: (List<StepLine>) -> Unit,
    onCommit: (StepLine) -> StepLine,
    onRemove: (StepLine) -> Unit,
) {
    val view = LocalView.current
    val checkedIds = task?.subtasks.orEmpty().filter { it.checked }.map { it.id }.toSet()
    val tone = task?.project?.color?.let(::parseHex) ?: colors.task
    if (steps.isNotEmpty()) {
        ReorderableColumn(
            list = steps,
            onSettle = { from, to ->
                if (from == to) return@ReorderableColumn
                val next = steps.toMutableList().apply { add(to, removeAt(from)) }
                onReorder(next)
            },
            onMove = { view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK) },
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
        ) { index, line, dragging ->
            key(line.key) {
                ReorderableItem {
                    StepRow(
                        if (line.id == null && task?.subtasks?.any { it.id == line.key } == true) line.copy(id = line.key) else line,
                        dragging,
                        Modifier.longPressDraggableHandle(
                            enabled = steps.size > 1,
                            onDragStarted = { view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS) },
                            onDragStopped = {},
                        ),
                        focus,
                        onFocus,
                        done = line.id in checkedIds,
                        fill = tone,
                        modifier = Modifier.semantics {
                            customActions = buildList {
                                listOf(-1 to "Move subtask up", 1 to "Move subtask down").forEach { (offset, label) ->
                                    if (index + offset in steps.indices) {
                                        add(CustomAccessibilityAction(label) {
                                            val next = steps.toMutableList().apply { add(index + offset, removeAt(index)) }
                                            onReorder(next)
                                            true
                                        })
                                    }
                                }
                            }
                        },
                        colors,
                        onToggle,
                        { updated -> onSteps(steps.map { if (it.key == line.key) updated else it }) },
                        { created, title ->
                            val index = steps.indexOfFirst { it.key == line.key }
                            val next = steps.toMutableList()
                            next[index] = onCommit(line.copy(title = title))
                            next.add(index + 1, created)
                            onSteps(next)
                            onFocus(created.key)
                        },
                        onRemove,
                    )
                }
            }
        }
    }
    fun addStep(title: String) {
        if (title.isBlank()) return
        onSteps(steps + onCommit(StepLine(draftId, null, title.trim())))
        advanceDraftId()
    }
    val draftShape = RoundedCornerShape(12.dp)
    Row(
        Modifier.fillMaxWidth().padding(top = 4.dp)
            .clip(draftShape)
            .heightIn(min = 48.dp).padding(start = 12.dp, end = 10.dp, top = 5.dp, bottom = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(Modifier.size(22.dp), contentAlignment = Alignment.Center) {
            Icon(AddStepMark, null, tint = tone, modifier = Modifier.size(14.dp))
        }
        StepField(draft, null, colors, Modifier.weight(1f), "Add a subtask", onSubmit = {
            addStep(draft)
            onDraft("")
        }) { next ->
            val breakAt = next.indexOf('\n')
            if (breakAt < 0) {
                onDraft(next)
            } else {
                val head = next.substring(0, breakAt).trim()
                val tail = next.substring(breakAt + 1).replace("\n", "").trimStart()
                addStep(head)
                onDraft(tail)
            }
        }
    }
}

@Composable
private fun StepRow(
    line: StepLine,
    dragging: Boolean,
    drag: Modifier,
    focus: String?,
    onFocus: (String?) -> Unit,
    done: Boolean,
    fill: Color,
    modifier: Modifier,
    colors: TaskoColors,
    onToggle: (String) -> Unit,
    onEdit: (StepLine) -> Unit,
    onSplit: (StepLine, String) -> Unit,
    onRemove: (StepLine) -> Unit,
) {
    val requester = remember(line.key) { FocusRequester() }
    LaunchedEffect(focus) {
        if (focus == line.key) {
            try {
                requester.requestFocus()
            } catch (_: IllegalStateException) {
            }
            onFocus(null)
        }
    }
    Row(
        modifier.fillMaxWidth()
            .background(if (dragging) colors.sunken else Color.Transparent, RoundedCornerShape(8.dp))
            .drawWithContent {
                drawContent()
                drawLine(colors.line, Offset(48.dp.toPx(), size.height), Offset(size.width, size.height), 1.dp.toPx())
            }
            .heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (line.id != null) {
            CheckBox(done, fill, onPaint(fill), label = "Complete subtask") { onToggle(line.id) }
        } else {
            Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.size(22.dp).border(1.dp, fill.copy(alpha = 0.45f), CircleShape))
            }
        }
        StepField(line.title, requester, colors, Modifier.weight(1f), "Subtask", done = done) { next ->
            val breakAt = next.indexOf('\n')
            if (breakAt < 0) onEdit(line.copy(title = next))
            else {
                val head = next.substring(0, breakAt).trimEnd()
                val tail = next.substring(breakAt + 1).replace("\n", "").trimStart()
                if (head.isBlank() && tail.isBlank()) onEdit(line.copy(title = ""))
                else onSplit(StepLine(UUID.randomUUID().toString(), null, tail), head)
            }
        }
        Box(Modifier.size(32.dp, 48.dp).then(drag), contentAlignment = Alignment.Center) {
            Icon(GripMark, "Reorder", tint = colors.faint, modifier = Modifier.size(14.dp))
        }
        if (line.title.isNotBlank() || line.id != null) {
            Box(
                Modifier.size(40.dp, 48.dp).clip(RoundedCornerShape(8.dp)).clickable(role = Role.Button) { onRemove(line) },
                contentAlignment = Alignment.Center,
            ) {
                Icon(CloseMark, "Remove subtask", tint = colors.faint, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun StepField(
    value: String,
    requester: FocusRequester?,
    colors: TaskoColors,
    modifier: Modifier = Modifier,
    placeholder: String,
    done: Boolean = false,
    onSubmit: (() -> Unit)? = null,
    onChange: (String) -> Unit,
) {
    BasicTextField(
        value,
        onChange,
        textStyle = TextStyle(
            color = if (done) colors.muted else colors.ink,
            textDecoration = if (done) TextDecoration.LineThrough else null,
            fontFamily = Plex,
            fontSize = 16.sp,
            lineHeight = 22.sp,
        ),
        cursorBrush = SolidColor(colors.ink),
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Sentences,
            imeAction = if (onSubmit == null) ImeAction.Default else ImeAction.Done,
        ),
        keyboardActions = KeyboardActions(onDone = { onSubmit?.invoke() }),
        maxLines = 6,
        modifier = modifier.fillMaxWidth().padding(top = 2.dp).then(if (requester != null) Modifier.focusRequester(requester) else Modifier),
        decorationBox = { inner ->
            Box {
                if (value.isEmpty()) Text(placeholder, color = colors.faint, fontFamily = Plex, fontSize = 16.sp, lineHeight = 22.sp)
                inner()
            }
        },
    )
}

@Composable
private fun DetailRow(icon: ImageVector, label: String, value: String, tint: Color, open: Boolean, colors: TaskoColors, onClick: () -> Unit) {
    val choice = LocalCaptureChoice.current
    if (choice != null) return
    val view = LocalView.current
    val reduce = prefersReducedMotion()
    val fill by animateColorAsState(if (open) colors.sunken else Color.Transparent, tween(if (reduce) 0 else 160), label = "chooser background")
    Row(
        Modifier.fillMaxWidth().background(fill).semantics { stateDescription = if (open) "Expanded" else "Collapsed" }.clickable {
            view.pulse()
            onClick()
        }.padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Text(label, color = colors.ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, modifier = Modifier.weight(1f))
        Text(value, color = if (open) tint else colors.muted, fontFamily = Plex, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 12.dp).widthIn(max = 132.dp))
        DisclosureArrow(open, colors, Modifier.padding(start = 4.dp))
    }
}

internal val LocalCaptureChoice = androidx.compose.runtime.staticCompositionLocalOf<String?> { null }

@Composable
private fun PickRow(label: String, selected: Boolean, tint: Color, colors: TaskoColors, onClick: () -> Unit) {
    val view = LocalView.current
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(if (selected) tint.copy(alpha = 0.12f) else Color.Transparent).clickable {
            view.pulse()
            onClick()
        }.padding(horizontal = 8.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(tint))
        Spacer(Modifier.width(12.dp))
        Text(label, color = colors.ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, modifier = Modifier.weight(1f))
        if (selected) Text("✓", color = tint, fontFamily = Plex, fontWeight = FontWeight.Bold, fontSize = 16.sp)
    }
}

@Composable
private fun FormIcon(icon: ImageVector, label: String, active: Boolean, tint: Color, colors: TaskoColors, onClick: () -> Unit) {
    Box(
        Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).background(if (active) tint.copy(alpha = 0.16f) else colors.sunken).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, label, tint = if (active) tint else colors.muted, modifier = Modifier.size(22.dp))
    }
}

private data class CaptureOption(val id: String, val title: String, val value: String, val icon: ImageVector)

@Composable
internal fun CaptureHeading(label: String, colors: TaskoColors, onBack: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        if (onBack != null) {
            IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                Icon(DisclosureMark, "Back", tint = colors.ink, modifier = Modifier.size(20.dp).graphicsLayer { rotationZ = 90f })
            }
        } else Spacer(Modifier.size(48.dp))
        Text(label, color = colors.ink, fontFamily = Display, fontSize = 19.sp,
            fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f).semantics { heading() })
        Spacer(Modifier.size(48.dp))
    }
}

@Composable
internal fun CaptureHeader(label: String, colors: TaskoColors, onClose: () -> Unit, onBack: (() -> Unit)?, onDone: (() -> Unit)?) {
    val view = LocalView.current
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(44.dp).clip(CircleShape).background(colors.card)
            .clickable(role = Role.Button, onClickLabel = if (onBack != null) "Back" else "Close") {
                view.pulse()
                (onBack ?: onClose)()
            }, contentAlignment = Alignment.Center) {
            Icon(if (onBack != null) DisclosureMark else CloseMark, if (onBack != null) "Back" else "Close", tint = colors.ink,
                modifier = Modifier.size(19.dp).graphicsLayer { if (onBack != null) rotationZ = 90f })
        }
        Text(label, color = colors.ink, fontFamily = Display, fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f).semantics { heading() })
        Text("Done", color = if (onDone != null) colors.accent else colors.faint, fontFamily = Plex,
            fontWeight = FontWeight.SemiBold, fontSize = 14.sp,
            modifier = Modifier.heightIn(min = 44.dp).clip(CircleShape)
                .clickable(enabled = onDone != null, role = Role.Button, onClick = { view.pulse(); onDone?.invoke() })
                .padding(horizontal = 14.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CapturePreview(draft: Draft, kind: String, day: String, colors: TaskoColors, tone: Color) {
    val heard = draft.heardDate || draft.heardRemind || draft.heardPriority || draft.heardRepeat || draft.heardGroup || draft.heardNotes
    val habitHint = draft.kind == "habit" && kind == "task"
    if (!heard && !habitHint) return
    Column(Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 4.dp)) {
        Text("CAPTURED FROM YOUR WORDS", color = colors.muted, fontFamily = Plex, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.1.sp)
        Spacer(Modifier.height(8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (draft.heardDate && draft.dueOn != null) PreviewChip(CalendarMark, if (draft.dueOn == day) "Today" else postponeWhen(draft.dueOn), colors, tone)
            if (draft.heardRemind && draft.remindAt != null) PreviewChip(BellMark, timeLabel(draft.remindAt), colors, tone)
            if (draft.heardPriority && draft.priority > 0) PreviewChip(priorityMark(draft.priority), "${priorityLabel(draft.priority)} priority", colors, tone)
            if (draft.heardRepeat && draft.repeat != null) PreviewChip(RepeatMark, repeatLabel(draft.repeat), colors, tone)
            if (draft.heardGroup && draft.group != null) PreviewChip(GroupMark, draft.group!!, colors, tone)
            if (draft.heardNotes && draft.notes.isNotBlank()) PreviewChip(NotesMark, if (draft.notes.length > 28) draft.notes.take(27) + "…" else draft.notes, colors, tone)
            if (habitHint) PreviewChip(HabitsMark, "Habit", colors, tone)
        }
    }
}

@Composable
private fun PreviewChip(icon: ImageVector, label: String, colors: TaskoColors, tint: Color) {
    Row(
        Modifier.clip(CircleShape).background(tint.copy(alpha = 0.12f)).padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(13.dp))
        Text(label, color = tint, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
internal fun PropertyChip(icon: ImageVector, label: String, active: Boolean, tint: Color, colors: TaskoColors, onClick: () -> Unit) {
    val view = LocalView.current
    val shape = RoundedCornerShape(16.dp)
    Row(
        Modifier.heightIn(min = 44.dp).clip(shape).background(if (active) tint.copy(alpha = 0.12f) else colors.card)
            
            .clickable(role = Role.Button) {
                view.pulse()
                onClick()
            }
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(icon, null, tint = if (active) tint else colors.muted, modifier = Modifier.size(15.dp))
        Text(label, color = if (active) colors.ink else colors.muted, fontFamily = Plex, fontWeight = FontWeight.Medium, fontSize = 13.sp, maxLines = 1)
    }
}

@Composable
internal fun SentenceField(text: String, draft: Draft?, colors: TaskoColors, accent: Color, placeholder: String, focus: FocusRequester? = null, modifier: Modifier = Modifier, compact: Boolean = false, onChange: (String) -> Unit) {
    val highlights = VisualTransformation { input ->
        val styled = AnnotatedString.Builder(input)
        if (input.text == text) draft?.marks?.forEach { mark ->
            if (mark.start in 0 until input.length && mark.end > mark.start) {
                styled.addStyle(SpanStyle(color = accent, background = accent.copy(alpha = 0.12f)), mark.start, mark.end.coerceAtMost(input.length))
            }
        }
        TransformedText(styled.toAnnotatedString(), OffsetMapping.Identity)
    }
    val size = if (compact) 16.sp else 25.sp
    val fieldStyle = TextStyle(color = colors.ink, fontFamily = Display, fontWeight = if (compact) FontWeight.Medium else FontWeight.SemiBold, fontSize = size, lineHeight = if (compact) 22.sp else 32.sp)
    BasicTextField(text, onChange, textStyle = fieldStyle, visualTransformation = highlights, cursorBrush = SolidColor(accent),
        modifier = modifier.fillMaxWidth().padding(top = if (compact) 0.dp else 10.dp, bottom = if (compact) 0.dp else 2.dp)
            .then(if (compact) Modifier.clip(RoundedCornerShape(28.dp)).background(colors.card).heightIn(min = 48.dp).padding(horizontal = 12.dp, vertical = 8.dp)
                else Modifier.clip(RoundedCornerShape(14.dp)).background(Color.Transparent).heightIn(min = 56.dp).padding(vertical = 4.dp))
            .then(if (focus != null) Modifier.focusRequester(focus) else Modifier),
        maxLines = if (compact) 4 else Int.MAX_VALUE,
        decorationBox = { inner ->
            Box(contentAlignment = Alignment.CenterStart) {
                if (text.isEmpty()) Text(placeholder, style = fieldStyle.copy(color = colors.faint))
                inner()
            }
        })
}

@Composable
private fun ChoiceTile(
    label: String, caption: String?, selected: Boolean, colors: TaskoColors,
    modifier: Modifier = Modifier, actionIcon: ImageVector = AddStepMark, iconTint: Color? = null, onClick: () -> Unit,
) {
    val view = LocalView.current
    val shape = RoundedCornerShape(18.dp)
    Row(modifier.clip(shape)
        .then(if (selected) Modifier.background(colors.actionBrush()) else Modifier.background(colors.surface))
        .semantics { this.selected = selected }
        .clickable(role = Role.Button) { view.pulse(); onClick() }
        .heightIn(min = 68.dp).padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Column(Modifier.weight(1f)) {
            Text(label, color = colors.ink, fontFamily = Display, fontWeight = FontWeight.SemiBold,
                fontSize = 18.sp, lineHeight = 22.sp)
            if (caption != null) Text(caption, color = colors.muted, fontFamily = Plex, fontSize = 12.sp, lineHeight = 16.sp)
        }
        Box(Modifier.size(32.dp).clip(CircleShape).background(if (selected) colors.ink else colors.sunken),
            contentAlignment = Alignment.Center) {
            Icon(if (selected && actionIcon != BellMark) SelectedMark else actionIcon, null,
                tint = if (selected) colors.bg else iconTint ?: colors.ink, modifier = Modifier.size(17.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChipRow(labels: List<String>, selected: String, accent: Color, onAccent: Color, colors: TaskoColors, onPick: (String) -> Unit) {
    val capture = LocalCaptureChoice.current != null
    FlowRow(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        labels.forEach { label ->
            val on = label == selected
            val idle = if (capture) colors.surface else colors.sunken
            val bg by animateColorAsState(if (on) accent else idle, tween(160), label = "chip")
            val fg by animateColorAsState(if (on && !capture) onAccent else colors.ink, tween(160), label = "chip-ink")
            val view = LocalView.current
            val shape = if (capture) CircleShape else RoundedCornerShape(8.dp)
            Box(
                Modifier.clip(shape)
                    .then(if (capture && on) Modifier.background(colors.actionBrush()) else Modifier.background(bg))
                    .semantics { this.selected = on }
                    .clickable(role = Role.Button) {
                        view.pulse()
                        onPick(label)
                    }
                    .heightIn(min = if (capture) 48.dp else 36.dp)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(label, color = fg, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            }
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
    active: Boolean,
    onBack: () -> Unit,
    onCompleted: () -> Unit,
    onArchived: () -> Unit,
) {
    val context = LocalContext.current
    var message by remember { mutableStateOf("") }
    var pending by remember { mutableStateOf<Project?>(null) }
    var destination by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("Settings") }
    val scope = rememberCoroutineScope()
    fun back() {
        if (destination == "Settings") onBack() else {
            destination = "Settings"
            message = ""
        }
    }
    BackHandler(enabled = active && pending == null) { back() }
    val reduce = prefersReducedMotion()
    AnimatedContent(
        targetState = destination,
        transitionSpec = {
            if (reduce) fadeIn(snap()) togetherWith fadeOut(snap())
            else TaskoMotion.pageChange(targetState != "Settings")
        },
        label = "settings sections",
    ) { section ->
        when (section) {
            "Projects", "Habit groups" -> GroupsPage(model, colors, message,
                only = if (section == "Projects") "task" else "habit", onBack = ::back, onDelete = { pending = it })
            "Statistics" -> StatsPage(model, colors, onBack = ::back)
            else -> Column(Modifier.fillMaxSize().background(colors.bg).edgeBack(active, ::back)
                .statusBarsPadding().navigationBarsPadding().imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
                ScreenHeading(section, null, colors, "Back", ::back, horizontalPadding = 0.dp)
                if (section == "Settings") {
                    SettingsCard("Personal", colors) {
                        PreferenceRow("Profile and account", displayName, colors) { destination = "Profile and account" }
                        PreferenceRow("Appearance", when (themeMode) { "dark" -> "Dark"; "light" -> "Light"; else -> "System default" }, colors) { destination = "Appearance" }
                        PreferenceRow("Swipe actions", null, colors) { destination = "Swipe actions" }
                        PreferenceRow("Notifications and reminders", null, colors) { destination = "Notifications and reminders" }
                    }
                    SettingsCard("Workspace", colors) {
                        PreferenceRow("Projects", null, colors) { destination = "Projects" }
                        PreferenceRow("Habit groups", null, colors) { destination = "Habit groups" }
                        PreferenceRow("Completed tasks", null, colors, onClick = onCompleted)
                        PreferenceRow("Archived habits", null, colors, onClick = onArchived)
                        PreferenceRow("Statistics", null, colors) { destination = "Statistics" }
                    }
                    SettingsCard("Connection", colors) {
                        PreferenceRow("Server", Prefs.baseUrl(context), colors) { destination = "Server" }
                    }
                }
                if (section == "Appearance") SettingsCard("Theme", colors) {
                    val choices = mapOf("system" to "System", "light" to "Light", "dark" to "Dark")
                    ChipRow(choices.values.toList(), choices[themeMode] ?: "System", colors.ink, colors.bg, colors) { label ->
                        onTheme(choices.entries.first { it.value == label }.key)
                    }
                }
                if (section == "Profile and account") SettingsCard("Display name", colors) {
                    var name by androidx.compose.runtime.saveable.rememberSaveable(displayName) { mutableStateOf(displayName) }
                    Field(name, { name = it }, "Your name", colors)
                    TextButton(enabled = name.isNotBlank() && name.trim() != displayName, onClick = {
                        val next = name.trim().replace(Regex("\\s+"), " ")
                        if (next.isNotBlank()) { Prefs.setName(context, next); onNamed(next) }
                    }) { Text("Save name") }
                }
                if (section == "Profile and account") SettingsCard("Account", colors) {
                    AccountPanel(colors, displayName) { next ->
                        onNamed(next)
                        scope.launch { model.load() }
                    }
                }
                if (section == "Swipe actions") SettingsCard("Task and habit gestures", colors) {
                    Text("Swipe right", color = colors.muted, fontFamily = Plex, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp))
                    ChipRow(Prefs.SWIPE_ACTIONS.map { Prefs.swipeLabel(it) }, Prefs.swipeLabel(model.state.swipeStart), colors.ink, colors.bg, colors) { label ->
                        model.setSwipe(start = Prefs.SWIPE_ACTIONS.first { Prefs.swipeLabel(it) == label })
                    }
                    Text("Swipe left", color = colors.muted, fontFamily = Plex, fontSize = 13.sp, modifier = Modifier.padding(top = 10.dp))
                    ChipRow(Prefs.SWIPE_ACTIONS.map { Prefs.swipeLabel(it) }, Prefs.swipeLabel(model.state.swipeEnd), colors.ink, colors.bg, colors) { label ->
                        model.setSwipe(end = Prefs.SWIPE_ACTIONS.first { Prefs.swipeLabel(it) == label })
                    }
                    Text("Won't do mutes a habit's reminder for the selected day.", color = colors.faint, fontFamily = Plex, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
                }
                if (section == "Notifications and reminders") SettingsCard("Reminders", colors) { ReminderSettings(colors) }
                if (section == "Server") SettingsCard("Server connection", colors) {
                    var server by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(Prefs.baseUrl(context)) }
                    var revision by remember { mutableIntStateOf(0) }
                    var saving by remember { mutableStateOf(false) }
                    var link by remember { mutableStateOf<Boolean?>(null) }
                    LaunchedEffect(revision) {
                        link = null
                        val address = Prefs.baseUrl(context)
                        link = withContext(Dispatchers.IO) { Api.reachable(address) }
                    }
                    val tone = when (link) {
                        true -> colors.habit
                        false -> colors.danger
                        null -> colors.faint
                    }
                    val label = when (link) {
                        true -> "Connected"
                        false -> "Not connected"
                        null -> "Checking"
                    }
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).clickable(role = Role.Button, onClickLabel = "Check connection") { revision++ }.heightIn(min = 48.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.width(4.dp).height(14.dp).clip(RoundedCornerShape(2.dp)).background(tone))
                        Spacer(Modifier.width(8.dp))
                        Text(label, color = if (link == null) colors.muted else tone, fontFamily = Plex, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                    Field(server, { server = it }, "Server URL", colors, androidx.compose.ui.text.input.KeyboardType.Uri)
                    TextButton(enabled = !saving && server.isNotBlank(), onClick = {
                        saving = true
                        scope.launch {
                            try {
                                message = model.saveServer(server).orEmpty()
                                revision++
                            } finally { saving = false }
                        }
                    }) { Text(if (saving) "Saving…" else "Save server") }
                    if (message.isNotBlank()) Text(message, color = colors.danger, fontFamily = Plex, modifier = Modifier.padding(top = 8.dp))
                }
                Spacer(Modifier.height(28.dp))
            }
        }
    }
    val target = pending
    if (target != null) {
        AlertDialog(
            onDismissRequest = { pending = null },
            containerColor = colors.surface,
            title = { Text("Delete ${target.name}?", color = colors.ink, fontFamily = Plex) },
            text = { Text("Move open items to Inbox, or delete them with the ${if (target.kind == "habit") "group" else "project"}.", color = colors.muted, fontFamily = Plex) },
            confirmButton = { TextButton(onClick = { pending = null; scope.launch { message = model.deleteGroup(target.id, "none").orEmpty() } }) { Text("Move to Inbox") } },
            dismissButton = {
                TextButton(onClick = { pending = null; scope.launch { message = model.deleteGroup(target.id, if (target.kind == "habit") "habits" else "tasks").orEmpty() } }) { Text("Delete them", color = colors.danger) }
            },
        )
    }
}


@Composable
private fun AddBar(
    label: String,
    aiming: Boolean,
    colors: TaskoColors,
    zones: Map<String, Rect>,
    onAim: (Boolean) -> Unit,
    onPoint: (Offset) -> Unit,
    onAdd: () -> Unit,
    onPlace: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val reduce = prefersReducedMotion()
    val view = LocalView.current
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        if (pressed || aiming) 0.96f else 1f,
        if (reduce) snap() else mochySpring(false),
        label = "add-press",
    )
    val latestAdd = rememberUpdatedState(onAdd)
    val latestAim = rememberUpdatedState(onAim)
    val latestPoint = rememberUpdatedState(onPoint)
    val latestPlace = rememberUpdatedState(onPlace)
    val latestZones = rememberUpdatedState(zones)
    val addOnTone = PrimaryGradientInk
    var coordinates by remember { mutableStateOf<androidx.compose.ui.layout.LayoutCoordinates?>(null) }
    val latestCoordinates = rememberUpdatedState(coordinates)
    Box(modifier.size(56.dp), contentAlignment = Alignment.Center) {
        Row(
            Modifier
            .semantics { role = Role.Button; contentDescription = label; onClick(label = label) { latestAdd.value(); true } }
            .onGloballyPositioned { coordinates = it }
            .pointerInput(label) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    try {
                        val released = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                            var tap = false
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (change.isConsumed || (change.position - down.position).getDistance() >= viewConfiguration.touchSlop) break
                                if (!change.pressed) {
                                    tap = true
                                    break
                                }
                            }
                            tap
                        }
                        if (released != null) {
                            if (released) {
                                view.pulse(HapticFeedbackConstants.CONFIRM)
                                latestAdd.value()
                            }
                            return@awaitEachGesture
                        }
                        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                        latestCoordinates.value?.localToRoot(down.position)?.let { latestPoint.value(it) }
                        latestAim.value(true)
                        try {
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                val root = latestCoordinates.value?.localToRoot(change.position)
                                if (root != null) latestPoint.value(root)
                                if (!change.pressed) {
                                    val chosen = root?.let { point ->
                                        latestZones.value.entries.firstOrNull { it.value.contains(point) }?.key
                                    }
                                    if (chosen != null) latestPlace.value(chosen)
                                    break
                                }
                                change.consume()
                            }
                        } finally {
                            latestAim.value(false)
                        }
                    } finally {
                        pressed = false
                    }
                }
            }
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .size(56.dp)
            .clip(CircleShape)
            .background(colors.primaryBrush())
            .padding(horizontal = 8.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(AddStepMark, null, tint = addOnTone, modifier = Modifier.size(25.dp))
        }
    }
}

@Composable
private fun GroupAim(
    open: Boolean,
    habitsMode: Boolean,
    projects: List<Project>,
    hover: String?,
    finger: State<Offset>,
    barHeight: Dp,
    colors: TaskoColors,
    zones: MutableMap<String, Rect>,
    panelMotion: Modifier,
) {
    val kind = if (habitsMode) "habit" else "task"
    val accent = if (habitsMode) colors.habit else colors.task
    val groups = projects.filter { it.kind == kind }.sortedBy { it.position }
    val destinations = groups.map { Triple(it.id, it.name, it.color) } + listOf(Triple("inbox", "Inbox", null))
    val scroll = rememberScrollState()
    val density = LocalDensity.current
    val view = LocalView.current
    var listBounds by remember { mutableStateOf<Rect?>(null) }
    LaunchedEffect(open, hover) {
        if (open && hover != null) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
    }
    LaunchedEffect(open, scroll, density) {
        if (!open) return@LaunchedEffect
        val edge = with(density) { 40.dp.toPx() }
        val step = with(density) { 12.dp.toPx() }
        while (true) {
            val bounds = listBounds
            val position = finger.value
            if (bounds != null && scroll.maxValue > 0 && bounds.contains(position)) {
                val delta = when {
                    position.y < bounds.top + edge && scroll.canScrollBackward -> -step
                    position.y > bounds.bottom - edge && scroll.canScrollForward -> step
                    else -> 0f
                }
                if (delta != 0f) scroll.scroll { scrollBy(delta) }
            }
            delay(16)
        }
    }
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().padding(bottom = barHeight).background(Color.Black.copy(alpha = 0.46f)))
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .padding(start = 16.dp, end = 16.dp, bottom = barHeight + 8.dp)
                .then(panelMotion)
                .widthIn(max = 360.dp)
                .fillMaxWidth()
                .heightIn(max = 280.dp)
                .paper(colors, raised = true, radius = 18.dp)
                .padding(8.dp),
        ) {
            Text(
                "Slide to a group and release",
                color = colors.muted,
                fontFamily = Plex,
                fontSize = 13.sp,
                modifier = Modifier.padding(start = 10.dp, top = 8.dp, bottom = 10.dp),
            )
            Column(
                Modifier.onGloballyPositioned { listBounds = it.boundsInRoot() }.verticalScroll(scroll),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                destinations.forEach { (id, name, color) ->
                    key(id) {
                        AimRow(id, name, color, groups.find { it.id == id }?.icon, hover == id, accent, colors, zones)
                    }
                }
            }
        }
    }
}

@Composable
private fun AimRow(
    id: String,
    name: String,
    color: String?,
    icon: String?,
    selected: Boolean,
    accent: Color,
    colors: TaskoColors,
    zones: MutableMap<String, Rect>,
    modifier: Modifier = Modifier,
) {
    val reduce = prefersReducedMotion()
    val fill by animateColorAsState(if (selected) accent.copy(alpha = 0.22f) else colors.surface, tween(if (reduce) 0 else 120), label = "group highlight")
    val textColor by animateColorAsState(if (selected) accent else colors.ink, tween(if (reduce) 0 else 120), label = "group label")
    val scale by animateFloatAsState(if (selected || reduce) 1f else 0.97f, tween(if (reduce) 0 else 140, easing = TaskoMotion.Ease), label = "group selection")
    DisposableEffect(id) { onDispose { zones.remove(id) } }
    Row(
        modifier
            .fillMaxWidth()
            .height(48.dp)
            .onGloballyPositioned { zones[id] = it.boundsInRoot() }
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(RoundedCornerShape(14.dp))
            .background(fill)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(30.dp).background(colors.sunken, RoundedCornerShape(9.dp)), contentAlignment = Alignment.Center) {
            Icon(groupIcon(icon).mark, null, tint = color?.let(::parseHex) ?: colors.muted, modifier = Modifier.size(17.dp))
        }
        Spacer(Modifier.width(7.dp))
        Text(name, color = textColor, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        if (selected) Text("+", color = accent, fontFamily = Plex, fontSize = 18.sp, modifier = Modifier.padding(start = 4.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun OverdueStrip(
    tasks: List<TaskItem>,
    today: String,
    colors: TaskoColors,
    onDone: (TaskItem) -> Unit,
    onPostpone: (TaskItem, String) -> Unit,
    onWont: (TaskItem) -> Unit,
    onOpen: (TaskItem) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    var postponing by remember { mutableStateOf<TaskItem?>(null) }
    var picking by remember { mutableStateOf(false) }
    val choices = listOf(
        "Tomorrow" to addDays(today, 1),
        "In 3 days" to addDays(today, 3),
        "Next week" to addDays(today, 7),
        "Next month" to LocalDate.parse(today).plusMonths(1).toString(),
    )
    val overdueShape = RoundedCornerShape(18.dp)
    val reduceMotion = prefersReducedMotion()
    val chevron by animateFloatAsState(if (expanded) 180f else 0f,
        tween(if (reduceMotion) 0 else TaskoMotion.Change, easing = TaskoMotion.Ease), label = "overdue disclosure")
    Column(
        Modifier.fillMaxWidth()
            .clip(overdueShape)
            .background(lerp(colors.card, colors.danger, 0.075f))
            .padding(4.dp),
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 40.dp)
                .semantics { stateDescription = if (expanded) "Expanded" else "Collapsed" }
                .clickable(role = Role.Button, onClick = { expanded = !expanded })
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(LateMark, null, tint = colors.danger, modifier = Modifier.size(18.dp))
            Text("Overdue", color = colors.danger, fontFamily = Plex, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f).padding(start = 8.dp))
            Text(tasks.size.toString(), color = colors.danger, fontFamily = Plex, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(end = 12.dp))
            Icon(DisclosureMark, null, tint = colors.danger, modifier = Modifier.size(18.dp).graphicsLayer { rotationZ = chevron })
        }
        Reveal(expanded) {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)), verticalArrangement = Arrangement.spacedBy(0.dp)) {
                tasks.forEach { task ->
                    key(task.id) {
                        TaskCard(task, colors, showGroup = true, late = false, nested = true,
                            onToggle = { onDone(task) },
                            onWontDo = { onWont(task) },
                            onPostpone = { postponing = task },
                            onOpen = { onOpen(task) })
                    }
                }
            }
        }
    }
    val task = postponing
    if (task != null && !picking) {
        Dialog(onDismissRequest = { postponing = null }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            val view = LocalView.current
            Column(Modifier.padding(horizontal = 22.dp).fillMaxWidth().paper(colors).padding(horizontal = 20.dp, vertical = 18.dp)) {
                Text("Postpone till", color = colors.ink, fontFamily = Display, fontWeight = FontWeight.SemiBold, fontSize = 28.sp, letterSpacing = (-0.4).sp)
                Text(task.title, color = colors.muted, fontFamily = Plex, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp, bottom = 8.dp))
                choices.forEach { (label, due) ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable {
                            view.pulse(HapticFeedbackConstants.CONFIRM)
                            postponing = null
                            onPostpone(task, due)
                        }.padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(label, color = colors.ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, modifier = Modifier.weight(1f))
                        Text(postponeWhen(due), color = colors.muted, fontFamily = Plex, fontSize = 14.sp)
                    }
                }
                Text("Pick a date", color = colors.task, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable { picking = true }.padding(vertical = 12.dp))
                Text("Cancel", color = colors.muted, fontFamily = Plex, fontWeight = FontWeight.SemiBold, modifier = Modifier.fillMaxWidth().clickable { postponing = null }.padding(top = 4.dp, bottom = 2.dp), textAlign = TextAlign.Center)
            }
        }
    }
    if (task != null && picking) {
        val initial = LocalDate.parse(addDays(today, 1)).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val picker = rememberDatePickerState(initialSelectedDateMillis = initial)
        DatePickerDialog(onDismissRequest = { picking = false }, confirmButton = {
            TextButton(onClick = {
                val due = picker.selectedDateMillis?.let { Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toString() }
                picking = false
                if (due != null && due >= today) {
                    postponing = null
                    onPostpone(task, due)
                }
            }) { Text("Set") }
        }, dismissButton = { TextButton(onClick = { picking = false }) { Text("Back") } }) { DatePicker(picker) }
    }
}

@Composable
private fun OverdueAction(label: String, color: Color, kind: Int = HapticFeedbackConstants.CONTEXT_CLICK, onClick: () -> Unit) {
    val view = LocalView.current
    Box(modifier = Modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(10.dp)).background(color.copy(alpha = if (label == "Won’t do") 0f else 0.10f)).clickable(role = Role.Button) {
        view.pulse(kind)
        onClick()
    }.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
        Text(label, color = color, fontFamily = Plex, fontWeight = FontWeight.Medium, fontSize = 12.sp)
    }
}

private data class MeterBand(val id: String, val name: String, val color: String?, val done: Int, val total: Int)

private fun <T> meterBandsFor(
    items: List<T>,
    projects: List<Project>,
    habit: Boolean,
    of: (T) -> Pair<Project?, Boolean>,
): List<MeterBand> {
    if (items.isEmpty()) return emptyList()
    val known = projects.filter { if (habit) it.kind == "habit" else it.kind != "habit" }.sortedBy { it.position }
    val buckets = linkedMapOf<String, MutableList<Boolean>>()
    val names = mutableMapOf<String, String>()
    val tones = mutableMapOf<String, String?>()
    for (item in items) {
        val (project, done) = of(item)
        val id = project?.id ?: "inbox"
        buckets.getOrPut(id) { mutableListOf() }.add(done)
        names[id] = project?.name ?: "Inbox"
        tones[id] = project?.color
    }
    val order = buildList {
        if ("inbox" in buckets) add("inbox")
        for (project in known) if (project.id in buckets) add(project.id)
        for (id in buckets.keys) if (id !in this) add(id)
    }
    return order.map { id ->
        val marks = buckets.getValue(id)
        MeterBand(id, names.getValue(id), tones[id], marks.count { it }, marks.size)
    }
}

@Composable
private fun DayCanvasHeading(
    focus: String, today: String, title: String?, colors: TaskoColors, reduceMotion: Boolean,
    modifier: Modifier = Modifier, onToday: () -> Unit,
) {
    if (title != null) {
        Text(title, color = colors.ink, fontFamily = Display, fontSize = 26.sp, lineHeight = 30.sp,
            fontWeight = FontWeight.SemiBold, modifier = modifier.padding(vertical = 8.dp).semantics { heading() })
        return
    }
    val date = LocalDate.parse(focus)
    AnimatedContent(targetState = date, modifier = modifier, transitionSpec = {
        if (reduceMotion) fadeIn(snap()) togetherWith fadeOut(snap())
        else {
            val direction = if (targetState > initialState) 1 else -1
            (fadeIn(tween(240)) + slideInVertically(tween(300, easing = TaskoMotion.Ease)) { direction * it / 4 }) togetherWith
                (fadeOut(tween(150)) + slideOutVertically(tween(220)) { -direction * it / 4 })
        }
    }, label = "day canvas heading") { selected ->
        Column(Modifier.then(if (selected.toString() != today) Modifier.heightIn(min = 48.dp)
            .clickable(onClickLabel = "Back to today", onClick = onToday) else Modifier)) {
            Text(selected.format(DateTimeFormatter.ofPattern("EEEE", Locale.getDefault())),
                color = colors.ink, fontFamily = Display, fontSize = 30.sp, lineHeight = 34.sp,
                fontWeight = FontWeight.SemiBold, letterSpacing = (-0.8).sp,
                modifier = Modifier.semantics { heading() })
            val dateLabel = selected.format(DateTimeFormatter.ofPattern(
                if (selected.year == LocalDate.parse(today).year) "d MMMM" else "d MMM yyyy", Locale.getDefault()))
            if (selected.toString() == today) {
                Text("$dateLabel · Today", color = colors.muted, fontFamily = Plex, fontSize = 13.sp, lineHeight = 17.sp)
            } else {
                Text(dateLabel, color = colors.muted, fontFamily = Plex, fontSize = 13.sp, lineHeight = 17.sp)
            }

        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HeaderProgress(bands: List<MeterBand>, projects: List<Project>, colors: TaskoColors, tone: Color, reduce: Boolean) {
    val done = bands.sumOf { it.done }
    val total = bands.sumOf { it.total }
    val shape = RoundedCornerShape(20.dp)
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp)
            .semantics { contentDescription = "Progress, $done of $total complete" },
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "PROGRESS", color = colors.muted, fontFamily = Plex, fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold, letterSpacing = 1.2.sp, modifier = Modifier.weight(1f),
            )
            Text("$done / $total", color = colors.ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp)
        }
        Spacer(Modifier.height(10.dp))
        BoxWithConstraints(Modifier.fillMaxWidth().height(8.dp)) {
            val gap = minOf(3.dp, maxWidth / (bands.size.coerceAtLeast(1) * 4f))
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                bands.forEach { band ->
                    key(band.id) {
                        HeaderProgressBand(
                            band, colors, band.color?.let(::parseHex) ?: tone, reduce,
                            Modifier.weight(band.total.toFloat()).fillMaxHeight(),
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            bands.forEach { band ->
                val tint = band.color?.let(::parseHex) ?: tone
                val icon = if (band.id == "inbox") GroupMark else projects.find { it.id == band.id }?.let { groupIcon(it.icon).mark } ?: GroupMark
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(Modifier.size(28.dp).clip(RoundedCornerShape(8.dp)).background(tint.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
                        Icon(icon, band.name, tint = tint, modifier = Modifier.size(15.dp))
                    }
                    Text("${band.done}/${band.total}", color = colors.ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable
private fun HeaderProgressBand(
    band: MeterBand, colors: TaskoColors, tint: Color, reduce: Boolean, modifier: Modifier = Modifier,
) {
    val fraction by animateFloatAsState(
        if (band.total == 0) 0f else (band.done.toFloat() / band.total).coerceIn(0f, 1f),
        tween(if (reduce) 0 else 350, easing = TaskoMotion.Ease),
        label = "Group progress",
    )
    val track = lerp(colors.sunken, tint, if (colors.ink.red > 0.5f) 0.26f else 0.18f)
    Box(
        modifier
            .clip(RoundedCornerShape(4.dp))
            .background(track),
    ) {
        if (fraction > 0f) {
            Box(
                Modifier.fillMaxWidth(fraction).fillMaxHeight()
                    .clip(RoundedCornerShape(4.dp))
                    .background(tint)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BoardToolbar(
    colors: TaskoColors, habitsMode: Boolean, reduceMotion: Boolean,
    completed: Boolean,
    archive: Boolean, focus: String, day: String, summary: String, showMeter: Boolean,
    group: String, menu: Boolean, projects: List<Project>,
    openTasks: List<TaskItem>, doneTasks: List<TaskItem>, habits: List<HabitItem>,
    archived: List<HabitItem>, onMenu: () -> Unit, onDismissMenu: () -> Unit,
    onGroup: (String) -> Unit, groupTasks: Boolean, onGroupTasks: () -> Unit,
    showAnytime: Boolean, onAnytime: () -> Unit,
    onTasks: () -> Unit, onHabits: () -> Unit,
) {
    val accent = colors.accent
    val groupName = when (group) {
        "all" -> "All"
        "inbox" -> "Inbox"
        else -> projects.find { it.id == group }?.name ?: "All"
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
        Row(
            Modifier.fillMaxWidth().padding(top = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (!completed && !archive) {
                Box(Modifier.widthIn(max = 160.dp)) {
                    Row(
                        Modifier.heightIn(min = 36.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.card)
                            
                            .clickable(role = Role.Button, onClickLabel = if (habitsMode) "Filter groups" else "Filter projects", onClick = onMenu)
                            .padding(horizontal = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(GroupMark, null, tint = colors.muted, modifier = Modifier.size(15.dp))
                        Text(groupName, color = colors.ink, fontFamily = Plex, fontWeight = FontWeight.Medium,
                            fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                        DisclosureArrow(menu, colors)
                    }
                    AnimatedMenu(menu, alignEnd = false, onDismiss = onDismissMenu) {
                        Box(Modifier.heightIn(max = 400.dp).verticalScroll(rememberScrollState())) {
                            GroupMenu(projects, habitsMode, group, accent, colors, archive, completed, focus, day,
                                openTasks, doneTasks, habits, archived) { id -> onGroup(id); onDismissMenu() }
                        }
                    }
                }
            }
            Spacer(Modifier.weight(1f))
            if (!habitsMode && !completed && !archive) {
                BoardToggle(InfinityMark, "Show anytime tasks", showAnytime, colors, reduceMotion, onAnytime)
            }
            if (!archive) {
                BoardToggle(GroupTasksMark, if (habitsMode) "Group by group" else "Group by project", groupTasks, colors, reduceMotion, onGroupTasks)
            }
        }

    }
}

@Composable
private fun DayPillTabs(habitsMode: Boolean, colors: TaskoColors, reduce: Boolean, onTasks: () -> Unit, onHabits: () -> Unit) {
    val view = LocalView.current
    Box(Modifier.clip(CircleShape).background(colors.sunken).padding(3.dp)) {
        Row {
            listOf("Tasks" to !habitsMode, "Habits" to habitsMode).forEach { (label, active) ->
                val fill by animateColorAsState(if (active) colors.accent else Color.Transparent, tween(if (reduce) 0 else 180), label = "pill fill")
                val ink by animateColorAsState(if (active) colors.onAccent else colors.muted, tween(if (reduce) 0 else 180), label = "pill ink")
                Box(
                    Modifier.heightIn(min = 40.dp).widthIn(min = 72.dp).clip(CircleShape).background(fill)
                        .semantics { selected = active; role = Role.Tab }
                        .clickable(role = Role.Tab) {
                            view.pulse()
                            if (label == "Tasks") onTasks() else onHabits()
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(label, color = ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1)
                }
            }
        }
    }
}


@Composable
private fun BoardToggle(
    icon: ImageVector, label: String, active: Boolean, colors: TaskoColors, reduce: Boolean, onClick: () -> Unit,
) {
    val view = LocalView.current
    val fill by animateColorAsState(if (active) colors.accent.copy(alpha = 0.14f) else colors.sunken.copy(alpha = 0.55f),
        tween(if (reduce) 0 else TaskoMotion.Feedback), label = "filter surface")
    val tint by animateColorAsState(if (active) colors.accent else colors.muted,
        tween(if (reduce) 0 else TaskoMotion.Feedback), label = "filter icon")
    Box(Modifier.size(48.dp).clip(CircleShape)
        .semantics { selected = active }
        .clickable(role = Role.Button, onClick = { view.pulse(); onClick() }),
        contentAlignment = Alignment.Center) {
        Box(Modifier.size(40.dp).background(fill, CircleShape), contentAlignment = Alignment.Center) {
            Icon(icon, label, tint = tint, modifier = Modifier.size(19.dp))
        }
    }
}

@Composable
private fun RowScope.BoardDestination(
    label: String,
    icon: ImageVector?,
    active: Boolean?,
    colors: TaskoColors,
    onClick: () -> Unit,
    selectedColor: Color = colors.accent,
) {
    val reduce = prefersReducedMotion()
    val selectedInk = if (selectedColor == colors.task) colors.onTask else colors.onAccent
    val tint by animateColorAsState(if (active == true) selectedInk else colors.muted, tween(if (reduce) 0 else 180), label = "destination text")
    val iconOffset by animateDpAsState(if (active == true) (-7).dp else 0.dp, tween(if (reduce) 0 else 220, easing = TaskoMotion.Ease), label = "destination icon position")
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressedFill by animateColorAsState(
        when {
            active == true -> selectedColor.copy(alpha = if (pressed) 0.34f else 0.24f)
            pressed -> selectedColor.copy(alpha = 0.12f)
            else -> Color.Transparent
        }, tween(if (reduce) 0 else 130), label = "destination press fill",
    )
    val pressScale by animateFloatAsState(if (pressed) 0.93f else 1f, tween(if (reduce) 0 else 110), label = "destination press scale")
    val view = LocalView.current
    Box(
        Modifier
            .weight(1f)
            .height(54.dp)
            .clip(RoundedCornerShape(12.dp))
            .semantics {
                contentDescription = label
                if (active != null) selected = active
            }
            .clickable(interactionSource = interactionSource, indication = null, role = Role.Button) {
                if (active != true) view.pulse()
                onClick()
            }
    ) {
        if (icon != null) Box(
            Modifier.align(Alignment.Center).offset(y = iconOffset).graphicsLayer { scaleX = pressScale; scaleY = pressScale }
                .size(34.dp, 30.dp).background(pressedFill, RoundedCornerShape(11.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, tint = tint, modifier = Modifier.size(19.dp))
        }
        androidx.compose.animation.AnimatedVisibility(
            visible = active == true,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 2.dp),
            enter = fadeIn(tween(if (reduce) 0 else 180)) + slideInVertically(tween(if (reduce) 0 else 220, easing = TaskoMotion.Ease)) { it / 2 },
            exit = fadeOut(tween(if (reduce) 0 else 100)) + slideOutVertically(tween(if (reduce) 0 else 140, easing = TaskoMotion.Ease)) { it / 2 },
        ) {
            Text(label, color = tint, fontFamily = Plex, fontWeight = FontWeight.SemiBold,
                fontSize = 11.sp, lineHeight = 13.sp, textAlign = TextAlign.Center)
        }
    }
}

internal data class StackBand<T>(val id: String, val name: String, val color: String?, val items: List<T>, val icon: String? = null)

internal fun <T> stackBands(items: List<T>, projects: List<Project>, habit: Boolean, projectOf: (T) -> Project?): List<StackBand<T>> {
    val known = projects.filter { if (habit) it.kind == "habit" else it.kind != "habit" }.sortedBy { it.position }
    val buckets = linkedMapOf<String, MutableList<T>>()
    for (item in items) buckets.getOrPut(projectOf(item)?.id ?: "inbox") { mutableListOf() }.add(item)
    val used = mutableSetOf<String>()
    val out = mutableListOf<StackBand<T>>()
    fun take(id: String, name: String, color: String?) {
        val list = buckets[id] ?: return
        used += id
        out += StackBand(id, name, color, list, known.firstOrNull { it.id == id }?.icon)
    }
    take("inbox", "Inbox", null)
    for (project in known) take(project.id, project.name, project.color)
    for ((id, list) in buckets) {
        if (id in used) continue
        val project = list.firstNotNullOfOrNull(projectOf)
        out += StackBand(id, project?.name ?: "Inbox", project?.color, list, project?.icon)
    }
    return out
}

@Composable
private fun GroupShell(name: String, color: String?, count: Int, colors: TaskoColors, modifier: Modifier = Modifier, icon: String? = null, checked: Int = 0, content: @Composable () -> Unit) {
    val tint = color?.let(::parseHex)
    val shade = lerp(colors.sunken, tint ?: colors.sunken, if (colors.ink.red > 0.5f) 0.10f else 0.14f)
    Column(modifier.fillMaxWidth().padding(bottom = 10.dp).clip(RoundedCornerShape(20.dp)).background(shade).padding(6.dp)) {
        GroupHeading(name, color, count, colors, icon = icon, checked = checked)
        Column(Modifier.fillMaxWidth()) { content() }
    }
}

@Composable
private fun GroupHeading(name: String, color: String?, count: Int, colors: TaskoColors, modifier: Modifier = Modifier, icon: String? = null, checked: Int = 0) {
    val dot = color?.let(::parseHex) ?: colors.faint
    Row(
        modifier.fillMaxWidth().padding(start = 6.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Box(Modifier.size(28.dp).clip(RoundedCornerShape(9.dp)).background(dot.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                Icon(groupIcon(icon).mark, null, tint = dot, modifier = Modifier.size(15.dp))
            }
        } else {
            Box(Modifier.size(8.dp).clip(CircleShape).background(dot))
        }
        Spacer(Modifier.width(9.dp))
        Text(name, color = colors.ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        Text("$checked / $count", color = colors.muted, fontFamily = Plex, fontSize = 12.sp)
    }
}

@Composable
private fun LazyItemScope.BoardTask(
    task: TaskItem,
    colors: TaskoColors,
    dragState: ReorderableLazyListState,
    canDrag: Boolean,
    grouped: Boolean = false,
    firstInGroup: Boolean = false,
    lastInGroup: Boolean = false,
    groupCaption: Boolean,
    reduceMotion: Boolean,
    onDragStopped: () -> Unit,
    onToggle: () -> Unit,
    onWontDo: (() -> Unit)?,
    onOpen: () -> Unit,
) {
    val view = LocalView.current
    ReorderableItem(
        state = dragState,
        key = task.id,
        enabled = canDrag,
        animateItemModifier = settle(reduceMotion),
    ) { dragging ->
        val frame = if (grouped) Modifier
            .padding(start = 4.dp, end = 4.dp, bottom = 6.dp)
        else Modifier.padding(bottom = 8.dp)
        Column(frame.fillMaxWidth()) {
            TaskCard(
                task, colors, showGroup = false, groupCaption = groupCaption, late = false, onToggle = onToggle,
                gesture = Modifier.longPressDraggableHandle(
                    enabled = canDrag,
                    onDragStarted = { view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS) },
                    onDragStopped = onDragStopped,
                ),
                raised = dragging, nested = grouped, animateEntry = false,
                rowShape = null,
                rowSeparator = false,
                onWontDo = onWontDo, onOpen = onOpen,
            )
        }
    }
}

@Composable
internal fun HabitBand(
    band: StackBand<HabitItem>,
    colors: TaskoColors,
    canCheck: Boolean,
    canDrag: Boolean,
    onToggle: (HabitItem) -> Unit,
    onReorder: (List<String>) -> Unit,
    modifier: Modifier = Modifier,
    onWontDo: ((HabitItem) -> Unit)? = null,
    onOpen: (HabitItem) -> Unit,
) {
    GroupShell(band.name, band.color, band.items.size, colors, modifier, band.icon, band.items.count { it.checked }) {
        HabitReorder(
            band.items,
            colors,
            canCheck,
            canDrag && band.items.size > 1,
            nested = true,
            spaced = false,
            onToggle = onToggle,
            onReorder = onReorder,
            onWontDo = onWontDo,
            onOpen = onOpen,
        )
    }
}

@Composable
private fun GroupedTaskRows(
    tasks: List<TaskItem>,
    colors: TaskoColors,
    canDrag: Boolean,
    onReorder: (List<String>) -> Unit,
    onToggle: (TaskItem) -> Unit,
    onWontDo: (TaskItem) -> Unit,
    onOpen: (TaskItem) -> Unit,
) {
    var rows by remember { mutableStateOf(tasks) }
    LaunchedEffect(tasks) { rows = tasks }
    val view = LocalView.current
    ReorderableColumn(
        list = rows,
        onSettle = { from, to ->
            if (from != to) {
                val next = rows.toMutableList().apply { add(to, removeAt(from)) }
                rows = next
                onReorder(next.filterNot { it.done }.map { it.id })
            }
        },
        onMove = { view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK) },
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 0.dp),
    ) { _, task, isDragging ->
        key(task.id) {
            ReorderableItem {
                TaskCard(task, colors, showGroup = false, late = false,
                    onToggle = { onToggle(task) },
                    modifier = Modifier.zIndex(if (isDragging) 1f else 0f),
                    gesture = Modifier.longPressDraggableHandle(
                        enabled = canDrag && !task.done && rows.count { !it.done } > 1,
                        onDragStarted = { view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS) },
                        onDragStopped = {},
                    ),
                    raised = isDragging, nested = true, animateEntry = false,
                    rowShape = null, rowSeparator = false,
                    onWontDo = if (task.done) null else { { onWontDo(task) } },
                    onOpen = { onOpen(task) })
            }
        }
    }
}

@Composable
internal fun HabitReorder(
    habits: List<HabitItem>,
    colors: TaskoColors,
    canCheck: Boolean,
    canDrag: Boolean,
    nested: Boolean,
    spaced: Boolean,
    showGroup: Boolean = false,
    onToggle: (HabitItem) -> Unit,
    onReorder: (List<String>) -> Unit,
    onWontDo: ((HabitItem) -> Unit)? = null,
    onOpen: (HabitItem) -> Unit,
) {
    var rows by remember { mutableStateOf(habits) }
    LaunchedEffect(habits) { rows = habits }
    val view = LocalView.current
    val rule = colors.line
    ReorderableColumn(
        list = rows,
        onSettle = { from, to ->
            if (from == to) return@ReorderableColumn
            val next = rows.toMutableList().apply { add(to, removeAt(from)) }
            rows = next
            onReorder(next.map { it.id })
        },
        onMove = { view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK) },
        verticalArrangement = Arrangement.spacedBy(if (nested) 6.dp else 8.dp),
        modifier = Modifier.fillMaxWidth().then(if (nested) Modifier.padding(horizontal = 4.dp) else Modifier),
    ) { index, habit, isDragging ->
        key(habit.id) {
            ReorderableItem {
                HabitCard(
                    habit,
                    colors,
                    canCheck,
                    showGroup,
                    { onToggle(habit) },
                    modifier = Modifier.zIndex(if (isDragging) 1f else 0f),
                    gesture = Modifier.longPressDraggableHandle(
                        enabled = canDrag,
                        onDragStarted = { view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS) },
                        onDragStopped = {},
                    ),
                    raised = isDragging,
                    nested = nested,
                    rowShape = null,
                    rowSeparator = false,
                    onWontDo = onWontDo?.let { fn -> { fn(habit) } },
                ) { onOpen(habit) }
            }
        }
    }
}

@Composable
internal fun ScreenHeading(
    title: String,
    caption: String?,
    colors: TaskoColors,
    action: String,
    onAction: () -> Unit,
    horizontalPadding: Dp = 16.dp,
) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = horizontalPadding, vertical = 9.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = colors.ink, fontFamily = Display, fontSize = 30.sp, lineHeight = 34.sp,
                fontWeight = FontWeight.SemiBold, modifier = Modifier.semantics { heading() })
            if (caption != null) Text(caption, color = colors.muted, fontFamily = Plex, fontSize = 13.sp)
        }
        TextButton(onClick = onAction, modifier = Modifier.clip(CircleShape).background(colors.sunken)) {
            Text(action, color = colors.ink, fontFamily = Plex, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
internal fun BoardAccordion(
    label: String,
    count: Int,
    expanded: Boolean,
    colors: TaskoColors,
    leadingIcon: ImageVector,
    tone: Color,
    onToggle: () -> Unit,
    content: @Composable () -> Unit,
) {
    val reduce = prefersReducedMotion()
    val rotation by animateFloatAsState(
        if (expanded) 180f else 0f,
        tween(if (reduce) 0 else 200, easing = TaskoMotion.Ease),
        label = "accordion chevron",
    )
    val shape = RoundedCornerShape(16.dp)
    Column(Modifier.fillMaxWidth().padding(top = 8.dp).clip(shape).background(colors.surface)) {
        Row(
            Modifier.fillMaxWidth().semantics {
                heading()
                stateDescription = if (expanded) "Expanded" else "Collapsed"
            }.clickable(role = Role.Button, onClick = onToggle).heightIn(min = 58.dp).padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(Modifier.size(34.dp).clip(RoundedCornerShape(11.dp)).background(tone.copy(alpha = 0.15f)), contentAlignment = Alignment.Center) {
                Icon(leadingIcon, null, tint = tone, modifier = Modifier.size(17.dp))
            }
            Text(label, color = colors.ink, fontFamily = Display, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Box(Modifier.clip(CircleShape).background(colors.sunken).padding(horizontal = 9.dp, vertical = 4.dp)) {
                RollingCount(count, colors.muted, TextStyle(fontFamily = Plex, fontSize = 11.sp), !prefersReducedMotion())
            }
            Spacer(Modifier.weight(1f))
            Icon(DisclosureMark, null, tint = colors.muted, modifier = Modifier.size(18.dp).graphicsLayer { rotationZ = rotation })
        }
        AnimatedVisibility(
            visible = expanded,
            enter = if (reduce) fadeIn(snap()) else expandVertically(tween(240, easing = TaskoMotion.Ease)) + fadeIn(tween(180)),
            exit = if (reduce) fadeOut(snap()) else shrinkVertically(tween(200, easing = TaskoMotion.Ease)) + fadeOut(tween(120)),
        ) {
            Column {
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 8.dp).padding(bottom = 8.dp)
                        .clip(RoundedCornerShape(12.dp)).background(colors.sunken).padding(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) { content() }
            }
        }
    }
}

@Composable
private fun BoardHeading(
    label: String,
    count: Int,
    colors: TaskoColors,
    animateCount: Boolean = false,
    expanded: Boolean = true,
    onToggle: (() -> Unit)? = null,
) {
    val modifier = if (onToggle == null) {
        Modifier.padding(start = 4.dp, end = 4.dp, top = 12.dp, bottom = 6.dp)
    } else {
        val shape = RoundedCornerShape(12.dp)
        Modifier.padding(top = 5.dp).clip(shape).background(colors.sunken)
            .semantics { stateDescription = if (expanded) "Expanded" else "Collapsed" }
            .clickable(role = Role.Button, onClick = onToggle)
            .heightIn(min = 44.dp).padding(horizontal = 12.dp)
    }
    Row(
        Modifier.fillMaxWidth().then(modifier).semantics { heading() },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(label.uppercase(), color = colors.muted, fontFamily = Plex, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.2.sp)
        RollingCount(count, colors.muted, TextStyle(fontFamily = Plex, fontSize = 12.sp, fontWeight = FontWeight.Medium, fontFeatureSettings = "tnum"), animateCount && !prefersReducedMotion())
        if (onToggle != null) {
            Spacer(Modifier.weight(1f))
            Icon(DisclosureMark, null, tint = colors.muted, modifier = Modifier.size(16.dp).graphicsLayer {
                rotationZ = if (expanded) 180f else 0f
            })
        }
    }
}

@Composable
private fun RollingCount(
    count: Int,
    color: Color,
    style: TextStyle,
    animate: Boolean,
    modifier: Modifier = Modifier,
    format: (Int) -> String = { it.toString() },
) {
    if (!animate) {
        Text(format(count), color = color, style = style, modifier = modifier)
        return
    }
    AnimatedContent(
        targetState = count,
        modifier = modifier.clipToBounds().clearAndSetSemantics { contentDescription = format(count) },
        transitionSpec = {
            val direction = if (targetState > initialState) 1 else -1
            (slideInVertically(tween(260, easing = TaskoMotion.Ease)) { it * direction } + fadeIn(tween(220))) togetherWith
                (slideOutVertically(tween(260, easing = TaskoMotion.Ease)) { -it * direction } + fadeOut(tween(180)))
        },
        label = "count",
    ) { value ->
        Text(format(value), color = color, style = style)
    }
}

@Composable
private fun BoardStatus(message: String, colors: TaskoColors, onRetry: (() -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 2.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(message, color = colors.muted, fontFamily = Plex, fontSize = 12.sp,
            modifier = Modifier.weight(1f).padding(vertical = 10.dp))
        if (onRetry != null) TextButton(onClick = onRetry) { Text("Retry", color = colors.accent, fontFamily = Plex) }
    }
}

@Composable
internal fun SectionMark(label: String, color: Color) {
    Text(label, color = color, fontFamily = Plex, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.padding(start = 4.dp, top = 10.dp, bottom = 2.dp))
}

@Composable
private fun OverflowMenu(
    colors: TaskoColors,
    archive: Boolean,
    showBrowse: Boolean,
    onCalendar: () -> Unit,
    onProgress: () -> Unit,
    onUpcoming: () -> Unit,
    onTimeline: () -> Unit,
    onActivity: () -> Unit,
    onArchive: () -> Unit,
    onSettings: () -> Unit,
) {
    val view = LocalView.current
    Column(Modifier.width(200.dp).paper(colors).padding(vertical = 6.dp)) {
        if (showBrowse) {
            OverflowItem("Calendar", colors) { view.pulse(); onCalendar() }
            OverflowItem("Upcoming", colors) { view.pulse(); onUpcoming() }
            OverflowItem("Timeline", colors) {
                view.pulse()
                onTimeline()
            }
            OverflowItem("Activity", colors) {
                view.pulse()
                onActivity()
            }
        }
        OverflowItem("Progress", colors) { view.pulse(); onProgress() }
        OverflowItem(if (archive) "Active habits" else "Archived", colors) {
            view.pulse()
            onArchive()
        }
        OverflowItem("Settings", colors) {
            view.pulse()
            onSettings()
        }
    }
}

@Composable
private fun OverflowItem(label: String, colors: TaskoColors, onClick: () -> Unit) {
    Text(
        label,
        color = colors.ink,
        fontFamily = Plex,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    )
}

@Composable
internal fun GroupMenu(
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
    val options = listOf("all" to if (habitsMode) "All groups" else "All projects", "inbox" to "Inbox") + projects.filter { it.kind == kind }.sortedBy { it.position }.map { it.id to it.name }
    Column(Modifier.width(240.dp).paper(colors).padding(vertical = 6.dp)) {
        options.forEach { (id, name) ->
            val count = countFor(id, habitsMode, archive, completed, focus, day, openTasks, doneTasks, habits, archived)
            val project = projects.find { it.id == id }
            val view = LocalView.current
            Row(Modifier.fillMaxWidth().clickable {
                view.pulse()
                onPick(id)
            }.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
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
private fun StatsPage(model: TaskoModel, colors: TaskoColors, onBack: () -> Unit) {
    ProgressScreen(model, colors, onBack, onHabit = { model.showHabit(it) }, onNavigate = { model.setScreen(if (it == "habits") "habits" else "tasks"); onBack() })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReminderSettings(colors: TaskoColors) {
    val context = LocalContext.current
    var shorter by remember { mutableStateOf(Prefs.postponeFirst(context)) }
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
    Text("Postpone rings again later. Won't do sets a task aside or mutes a habit's reminder for that day.", color = colors.muted, fontFamily = Plex, fontSize = 14.sp, modifier = Modifier.padding(top = 6.dp))
    Text(Prefs.postponeAction(shorter), color = colors.ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 14.dp))
    ChipRow(labels, Prefs.postponeLabel(shorter), colors.ink, colors.bg, colors) { label ->
        val minutes = Prefs.minutesForLabel(label) ?: return@ChipRow
        shorter = minutes
        Prefs.setPostponeFirst(context, minutes)
    }
    var agenda by remember { mutableStateOf(Prefs.agendaEnabled(context)) }
    var agendaTime by remember { mutableStateOf(Prefs.agendaTime(context)) }
    var pickingAgenda by remember { mutableStateOf(false) }
    Box(Modifier.padding(top = 16.dp).fillMaxWidth().height(1.dp).background(colors.line))
    Row(
        Modifier.fillMaxWidth().padding(top = 12.dp).clickable {
            agenda = !agenda
            Prefs.setAgendaEnabled(context, agenda)
            ReminderScheduler.armAgenda(context)
        },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("Morning agenda", color = colors.ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold)
            Text(
                if (agenda) "One summary at $agendaTime, every day." else "Off",
                color = colors.muted,
                fontFamily = Plex,
                fontSize = 13.sp,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        Text(if (agenda) "On" else "Off", color = if (agenda) colors.habit else colors.muted, fontFamily = Plex, fontWeight = FontWeight.SemiBold)
    }
    if (agenda) {
        Text("Change time", color = colors.ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp).clickable { pickingAgenda = true })
    }
    if (pickingAgenda) {
        val state = rememberTimePickerState(
            initialHour = agendaTime.substringBefore(":").toIntOrNull() ?: 7,
            initialMinute = agendaTime.substringAfter(":").toIntOrNull() ?: 30,
            is24Hour = true,
        )
        AlertDialog(
            onDismissRequest = { pickingAgenda = false },
            containerColor = colors.surface,
            confirmButton = {
                TextButton(onClick = {
                    val next = "%02d:%02d".format(state.hour, state.minute)
                    agendaTime = next
                    Prefs.setAgendaTime(context, next)
                    ReminderScheduler.armAgenda(context)
                    pickingAgenda = false
                }) { Text("Set") }
            },
            dismissButton = { TextButton(onClick = { pickingAgenda = false }) { Text("Cancel") } },
            text = { TimePicker(state) },
        )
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
internal fun SectionLabel(title: String, colors: TaskoColors, modifier: Modifier = Modifier) {
    Text(title, color = colors.muted, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, modifier = modifier.padding(top = 22.dp, bottom = 8.dp))
}

@Composable
internal fun PreferenceRow(title: String, summary: String?, colors: TaskoColors, leading: (@Composable () -> Unit)? = null, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick)
        .heightIn(min = 52.dp).padding(horizontal = 4.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        if (leading != null) {
            leading()
            Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, color = colors.ink, fontFamily = Plex, fontSize = 16.sp)
            if (!summary.isNullOrBlank()) Text(summary, color = colors.muted, fontFamily = Plex, fontSize = 13.sp)
        }
        Text("›", color = colors.muted, fontSize = 20.sp, modifier = Modifier.clearAndSetSemantics {})
    }
}

@Composable
internal fun SettingsCard(title: String, colors: TaskoColors, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, color = colors.muted, fontFamily = Display, fontWeight = FontWeight.SemiBold, fontSize = 13.sp,
            modifier = Modifier.padding(horizontal = 3.dp).semantics { heading() })
        Column(Modifier.fillMaxWidth().paper(colors, radius = 14.dp).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            content()
        }
    }
}

@Composable
internal fun Modifier.paper(colors: TaskoColors, raised: Boolean = false, radius: Dp = 22.dp): Modifier {
    val light = colors.ink.red < 0.5f
    val shape = RoundedCornerShape(radius)
    fun Modifier.fill(): Modifier {
        val base = clip(shape).background(colors.card)
        return base
    }
    if (!raised) return fill()
    val ambient = if (light) Color(0x140C1222) else Color(0x80000000)
    val spot = if (light) Color(0x1A0C1222) else Color(0x99000000)
    return shadow(if (light) 10.dp else 8.dp, shape, ambientColor = ambient, spotColor = spot).fill()
}

internal fun parseHex(hex: String): Color = runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(Color.Gray)

internal fun onPaint(fill: Color): Color =
    if (0.299f * fill.red + 0.587f * fill.green + 0.114f * fill.blue > 0.62f) Color(0xFF10141C) else Color.White

private fun postponeWhen(iso: String): String =
    LocalDate.parse(iso).format(DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault()))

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

private fun glyph(name: String, path: String): ImageVector = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
    addPath(PathParser().parsePathString(path).toNodes(), fill = SolidColor(Color.Black))
}.build()

internal val InfinityMark = glyph("Anytime", "M18.6,6.62c-1.44,0 -2.8,0.56 -3.77,1.53L12,10.66 10.48,12h0.01L7.8,14.39c-0.64,0.64 -1.49,0.99 -2.4,0.99 -1.87,0 -3.39,-1.51 -3.39,-3.38S3.53,8.62 5.4,8.62c0.91,0 1.76,0.35 2.44,1.03l1.13,1 1.51,-1.34L9.22,8.2C8.2,7.18 6.84,6.62 5.4,6.62 2.42,6.62 0,9.04 0,12s2.42,5.38 5.4,5.38c1.44,0 2.8,-0.56 3.77,-1.53l2.83,-2.5 0.01,0.01L13.52,12h-0.01l2.69,-2.39c0.64,-0.64 1.49,-0.99 2.4,-0.99 1.87,0 3.39,1.51 3.39,3.38s-1.52,3.38 -3.39,3.38c-0.9,0 -1.76,-0.35 -2.44,-1.03l-1.14,-1.01 -1.51,1.34 1.27,1.12c1.02,1.01 2.37,1.57 3.82,1.57 2.98,0 5.4,-2.41 5.4,-5.38s-2.42,-5.37 -5.4,-5.37z")
internal val CalendarMark = glyph("When", "M19,4h-1V2h-2v2H8V2H6v2H5C3.89,4 3.01,4.9 3.01,6L3,20c0,1.1 0.89,2 2,2h14c1.1,0 2,-0.9 2,-2V6C21,4.9 20.1,4 19,4zM19,20H5V10h14V20zM7,12h2v2H7zM11,12h2v2h-2zM15,12h2v2h-2z")
private val NotesMark = glyph("Notes", "M4,3h16v2H4z M4,5h2v16H4z M18,5h2v16h-2z M6,19h12v2H6z M8,8h8v2H8z M8,12h8v2H8z M8,16h5v1H8z")
private val RepeatMark = glyph("Repeat", "M17.65,6.35C16.2,4.9 14.21,4 12,4c-4.42,0 -7.99,3.58 -7.99,8s3.57,8 7.99,8c3.73,0 6.84,-2.55 7.73,-6h-2.08c-0.82,2.33 -3.04,4 -5.65,4 -3.31,0 -6,-2.69 -6,-6s2.69,-6 6,-6c1.66,0 3.14,0.69 4.22,1.78L13,11h7V4l-2.35,2.35z")
private val FlagMark = glyph("Priority", "M14.4,6L14,4H5v17h2v-7h5.6l0.4,2h7V6z")
private val LowPriorityMark = glyph("Low priority", "M5 3h2v2l13 4.5L7 14v7H5z")
private val MediumPriorityMark = glyph("Medium priority", "M5 3h2v2h13v9H7v7H5z")
private val HighPriorityMark = glyph("High priority", "M5 3h2v2h15l-5 5 5 5H7v6H5z")

private fun priorityMark(priority: Int): ImageVector = when (priority) {
    1 -> LowPriorityMark
    2 -> MediumPriorityMark
    3 -> HighPriorityMark
    else -> FlagMark
}
private val PersonMark = glyph("Assign", "M12,12c2.21,0 4,-1.79 4,-4s-1.79,-4 -4,-4 -4,1.79 -4,4 1.79,4 4,4zM12,14c-2.67,0 -8,1.34 -8,4v2h16v-2c0,-2.66 -5.33,-4 -8,-4z")
internal val GroupMark = glyph("Group", "M10,4H4c-1.1,0 -1.99,0.9 -1.99,2L2,18c0,1.1 0.9,2 2,2h16c1.1,0 2,-0.9 2,-2V8c0,-1.1 -0.9,-2 -2,-2h-8l-2,-2z")
private val LateMark = glyph("Late", "M11,3h2v12h-2z M11,18h2v3h-2z")
private val BellMark = glyph("Remind", "M12,22c1.1,0 2,-0.9 2,-2h-4c0,1.1 0.9,2 2,2zM18,16v-5c0,-3.07 -1.63,-5.64 -4.5,-6.32V4c0,-0.83 -0.67,-1.5 -1.5,-1.5s-1.5,0.67 -1.5,1.5v0.68C7.64,5.36 6,7.92 6,11v5l-2,2v1h16v-1l-2,-2z")
internal val GripMark = glyph("Reorder", "M11,18c0,1.1 -0.9,2 -2,2s-2,-0.9 -2,-2 0.9,-2 2,-2 2,0.9 2,2zM9,10c-1.1,0 -2,0.9 -2,2s0.9,2 2,2 2,-0.9 2,-2 -0.9,-2 -2,-2zM9,4c-1.1,0 -2,0.9 -2,2s0.9,2 2,2 2,-0.9 2,-2 -0.9,-2 -2,-2zM15,8c1.1,0 2,-0.9 2,-2s-0.9,-2 -2,-2 -2,0.9 -2,2 0.9,2 2,2zM15,10c-1.1,0 -2,0.9 -2,2s0.9,2 2,2 2,-0.9 2,-2 -0.9,-2 -2,-2zM15,16c-1.1,0 -2,0.9 -2,2s0.9,2 2,2 2,-0.9 2,-2 -0.9,-2 -2,-2z")
internal val CloseMark = glyph("Remove", "M19,6.41L17.59,5 12,10.59 6.41,5 5,6.41 10.59,12 5,17.59 6.41,19 12,13.41 17.59,19 19,17.59 13.41,12z")
internal val AddStepMark = glyph("Add subtask", "M11,5h2v6h6v2h-6v6h-2v-6H5v-2h6z")
private val SelectedMark = glyph("Selected", "M9,16.2L4.8,12l-1.4,1.4L9,19 21,7l-1.4,-1.4Z")
private val DisclosureMark = glyph("Disclosure", "M5,8l7,7 7,-7 1.5,1.5L12,18 3.5,9.5z")

private val Look: ImageVector = ImageVector.Builder("Look", 24.dp, 24.dp, 24f, 24f).apply {
    addPath(
        PathParser().parsePathString("M15.5,14h-0.79l-0.28,-0.27C15.41,12.59 16,11.11 16,9.5C16,5.91 13.09,3 9.5,3S3,5.91 3,9.5S5.91,16 9.5,16c1.61,0 3.09,-0.59 4.23,-1.57l0.27,0.28v0.79l5,4.99L20.49,19L15.5,14zM9.5,14C7.01,14 5,11.99 5,9.5S7.01,5 9.5,5S14,7.01 14,9.5S11.99,14 9.5,14z").toNodes(),
        fill = SolidColor(Color.Black),
    )
}.build()

internal val MoreMark = glyph("More", "M12,8c1.1,0 2,-0.9 2,-2s-0.9,-2 -2,-2 -2,0.9 -2,2 0.9,2 2,2zM12,10c-1.1,0 -2,0.9 -2,2s0.9,2 2,2 2,-0.9 2,-2 -0.9,-2 -2,-2zM12,16c-1.1,0 -2,0.9 -2,2s0.9,2 2,2 2,-0.9 2,-2 -0.9,-2 -2,-2z")
internal val TasksMark = glyph("Tasks", "M19,3H5C3.9,3 3,3.9 3,5v14c0,1.1 0.9,2 2,2h14c1.1,0 2,-0.9 2,-2V5C21,3.9 20.1,3 19,3zM10.71,16.29L7.41,13l1.41,-1.41 1.89,1.88 4.47,-4.47L16.59,10.4l-5.88,5.89z")
private val GroupTasksMark = glyph("Group by project", "M3,4h4v4H3z M9,5h12v2H9z M3,10h4v4H3z M9,11h12v2H9z M3,16h4v4H3z M9,17h12v2H9z")
internal val HabitsMark = glyph("Habits", "M17.65,6.35C16.2,4.9 14.21,4 12,4c-4.42,0 -7.99,3.58 -7.99,8s3.57,8 7.99,8c3.73,0 6.84,-2.55 7.73,-6h-2.08c-0.82,2.33 -3.04,4 -5.65,4 -3.31,0 -6,-2.69 -6,-6s2.69,-6 6,-6c1.66,0 3.14,0.69 4.22,1.78L13,11h7V4l-2.35,2.35z")
internal val ProjectsMark = glyph("Projects", "M4,6h16v2H4V6zm0,5h10v2H4v-2zm0,5h16v2H4v-2zm13.5,-6.5L19,12l-1.5,2.5L16,12l1.5,-2.5z")

@Composable
internal fun prefersReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember {
        android.provider.Settings.Global.getFloat(context.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
}

private fun LazyItemScope.settle(reduce: Boolean): Modifier {
    if (reduce) return Modifier
    return Modifier.animateItem(
        fadeInSpec = tween(220, easing = TaskoMotion.Ease),
        placementSpec = TaskoMotion.surface(),
        fadeOutSpec = tween(140),
    )
}

internal val ProgressMark = glyph("Progress", "M3,13h3v8H3z M10,3h3v18h-3z M17,8h3v13h-3z")
internal val SettingsMark = glyph("Settings", "M19.14,12.94c0.04,-0.31 0.06,-0.63 0.06,-0.94s-0.02,-0.63 -0.07,-0.94l2.03,-1.58 -1.92,-3.32 -2.39,0.96c-0.5,-0.38 -1.04,-0.7 -1.63,-0.94L14.86,3h-3.84l-0.36,2.54c-0.59,0.24 -1.13,0.56 -1.63,0.94l-2.39,-0.96 -1.92,3.32 2.03,1.58c-0.05,0.31 -0.08,0.64 -0.08,0.98s0.02,0.63 0.07,0.94l-2.03,1.58 1.92,3.32 2.39,-0.96c0.5,0.38 1.04,0.7 1.63,0.94L11.02,20h3.84l0.36,-2.54c0.59,-0.24 1.13,-0.56 1.63,-0.94l2.39,0.96 1.92,-3.32 -2.02,-1.22zM12.94,15.5a3.5,3.5 0,1 1,0,-7a3.5,3.5 0,0 1,0,7z")

private val StreakMark = glyph("Streak", "M13 3C14 8 9 9 9 13C9 15 10 16 12 16C11 13 15 12 15 9C18 12 20 15 19 18C18 21 15 22 12 22C9 22 5 19 5 15C5 10 9 6 13 3Z")

private val SplitPrevious = glyph("PreviousWeek", "M15 5L8 12L15 19")
private val SplitNext = glyph("NextWeek", "M9 5L16 12L9 19")
