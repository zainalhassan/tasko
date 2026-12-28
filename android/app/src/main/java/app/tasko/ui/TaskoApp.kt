package app.tasko.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.*

import android.app.Activity
import android.app.Application
import app.tasko.MainActivity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.tasko.data.AccountImage
import app.tasko.data.Api
import app.tasko.data.Category
import app.tasko.remind.ReminderScheduler
import app.tasko.data.HabitItem
import app.tasko.data.Prefs
import app.tasko.data.Project
import app.tasko.data.TaskItem
import app.tasko.data.categoryColors
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskoApp() {
    val context = LocalContext.current
    val activity = context as? MainActivity
    val model: TaskoModel = viewModel(
        factory = ViewModelProvider.AndroidViewModelFactory.getInstance(context.applicationContext as Application),
    )
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, model) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) model.load()
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(lifecycle, model) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                delay(10_000)
                model.retrySync()
            }
        }
    }
    LaunchedEffect(lifecycle, model) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { model.watchBoardUpdates() }
    }
    DisposableEffect(context, model) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                Handler(Looper.getMainLooper()).post { model.load() }
            }
        }
        ContextCompat.registerReceiver(context, receiver, IntentFilter(ReminderScheduler.RELOAD), ContextCompat.RECEIVER_NOT_EXPORTED)
        onDispose { context.unregisterReceiver(receiver) }
    }
    var themeMode by remember { mutableStateOf(Prefs.theme(context)) }
    var displayName by remember { mutableStateOf(Prefs.name(context)) }
    LaunchedEffect(activity?.composeRequest, displayName, model.state.needsServer) {
        val kind = activity?.composeRequest ?: return@LaunchedEffect
        if (model.state.needsServer || displayName.isBlank()) return@LaunchedEffect
        activity.composeRequest = null
        model.setScreen(if (kind == "habit") "habits" else "tasks")
        model.openNew()
    }
    LaunchedEffect(activity?.sharedText, displayName, model.state.needsServer) {
        val text = activity?.sharedText ?: return@LaunchedEffect
        if (model.state.needsServer || displayName.isBlank()) return@LaunchedEffect
        activity.sharedText = null
        model.setScreen("tasks")
        model.openNew(text)
    }
    val dark = usesDarkTheme(themeMode, androidx.compose.foundation.isSystemInDarkTheme())
    val colors = if (dark) DarkColors else LightColors
    val scheme = (if (dark) darkColorScheme() else lightColorScheme()).copy(
        primary = colors.accent,
        onPrimary = colors.onAccent,
        background = colors.bg,
        onBackground = colors.ink,
        surface = colors.surface,
        onSurface = colors.ink,
        primaryContainer = colors.sunken,
        onPrimaryContainer = colors.accent,
        secondaryContainer = colors.sunken,
        onSecondaryContainer = colors.accent,
        secondary = colors.accent,
        onSecondary = colors.onAccent,
        surfaceVariant = colors.sunken,
        onSurfaceVariant = colors.muted,
        outline = colors.line,
        error = colors.danger,
        onError = colors.onAccent,
    )
    val view = LocalView.current
    SideEffect {
        if (!model.state.needsServer && displayName.isNotBlank()) return@SideEffect
        val window = (view.context as? Activity)?.window ?: return@SideEffect
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
    }
    MaterialTheme(colorScheme = scheme, typography = TaskoTypography) {
        Surface(modifier = Modifier.fillMaxSize(), color = colors.bg) {
            val swipeScope = rememberCoroutineScope()
            CompositionLocalProvider(
                LocalInlineModel provides model,
                LocalSwipes provides SwipeConfig(model.state.swipeStart, model.state.swipeEnd) { id ->
                    swipeScope.launch { model.setTaskWontDo(id, true) }
                },
            ) {
                when {
                    model.state.needsServer -> ServerScreen(model, colors)
                    displayName.isBlank() -> Onboarding(model, colors) { displayName = it }
                    else -> DayHome(
                        model, colors, displayName, themeMode,
                        onTheme = {
                            Prefs.setTheme(context, it)
                            themeMode = it
                        },
                        onNamed = { displayName = it },
                    )
                }
            }
        }
    }
}

@Composable
private fun ServerScreen(model: TaskoModel, colors: TaskoColors) {
    val context = LocalContext.current
    var value by remember { mutableStateOf(Prefs.baseUrl(context)) }
    var connecting by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text("Connect to Tasko", color = colors.ink, style = TaskoTypography.headlineLarge, modifier = Modifier.semantics { heading() })
        Spacer(Modifier.height(12.dp))
        Text("Enter the server address on your network.", color = colors.muted, fontFamily = TaskoFont, fontSize = 16.sp)
        Spacer(Modifier.height(20.dp))
        Field(value, { value = it }, "http://192.168.1.10:8787", colors, KeyboardType.Uri)
        if (message.isNotBlank()) {
            Spacer(Modifier.height(12.dp))
            Text(message, color = colors.danger, fontFamily = TaskoFont)
        }
        Spacer(Modifier.height(16.dp))
        PrimaryButton(if (connecting) "Connecting…" else "Connect", colors, enabled = !connecting && value.isNotBlank()) {
            connecting = true
            scope.launch {
                message = model.saveServer(value).orEmpty()
                connecting = false
            }
        }
    }
}

@Composable
private fun Onboarding(
    model: TaskoModel,
    colors: TaskoColors,
    onNamed: (String) -> Unit,
) {
    val context = LocalContext.current
    var step by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    var name by remember { mutableStateOf("") }
    var making by remember { mutableStateOf(false) }
    var username by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var displayName by remember { mutableStateOf("") }
    var avatar by remember { mutableStateOf<String?>(null) }
    var work by remember { mutableStateOf(true) }
    var personal by remember { mutableStateOf(true) }
    var message by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val reduce = prefersReducedMotion()
    var registered by remember { mutableStateOf(false) }
    fun previous() {
        if (busy || registered) return
        message = ""
        if (making && step == 2) making = false else step = (step - 1).coerceAtLeast(0)
    }
    BackHandler(enabled = step > 0 && !registered) { previous() }
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding().padding(horizontal = 24.dp, vertical = 12.dp)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
            if (step > 0 && !registered) TextButton(onClick = ::previous, enabled = !busy) { Text("‹  Back") }
            else Text("Tasko", color = colors.accent, style = TaskoTypography.titleMedium)
            Spacer(Modifier.weight(1f))
            Text("${step + 1} of 4", color = colors.muted, style = TaskoTypography.bodySmall,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            repeat(4) { index ->
                Box(Modifier.weight(1f).height(4.dp).background(if (index <= step) colors.accent else colors.line, CircleShape))
            }
        }
        AnimatedContent(step, modifier = Modifier.weight(1f), transitionSpec = {
            if (reduce) EnterTransition.None togetherWith ExitTransition.None else TaskoMotion.pageChange(targetState > initialState)
        }, label = "Setup step") { page ->
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 28.dp)) {
                when (page) {
                    0 -> WelcomeCheck(colors)
                    1 -> {
                        Text("What’s your name?", color = colors.ink, style = TaskoTypography.headlineLarge, modifier = Modifier.semantics { heading() })
                        Spacer(Modifier.height(12.dp))
                        Text("You can change this name in Settings.", color = colors.muted, fontFamily = TaskoFont, fontSize = 17.sp)
                        Spacer(Modifier.height(22.dp))
                        Field(name, { name = it }, "Your name", colors)
                    }
                    2 -> {
                        Text(if (making) "Create an account" else "Work together?", color = colors.ink, style = TaskoTypography.headlineLarge, modifier = Modifier.semantics { heading() })
                        Spacer(Modifier.height(12.dp))
                        Text(
                            if (making) "Use this account to share projects and habits." else "Create an account to share projects and habits. You can also set one up later in Settings.",
                            color = colors.muted,
                            fontFamily = TaskoFont,
                            fontSize = 17.sp,
                        )
                        if (making) {
                            Spacer(Modifier.height(22.dp))
                            Field(username, { username = it }, "Username", colors)
                            Spacer(Modifier.height(10.dp))
                            Field(email, { email = it }, "Email", colors, KeyboardType.Email)
                            Spacer(Modifier.height(10.dp))
                            Field(password, { password = it }, "Password", colors, secret = true)
                            Spacer(Modifier.height(10.dp))
                            Field(confirm, { confirm = it }, "Repeat password", colors, secret = true)
                            Spacer(Modifier.height(10.dp))
                            Field(displayName, { displayName = it }, "Display name, optional", colors)
                            Spacer(Modifier.height(14.dp))
                            AvatarPick(colors, avatar, displayName.ifBlank { username }) { avatar = it }
                        }
                    }
                    else -> {
                        Text("Choose your projects", color = colors.ink, style = TaskoTypography.headlineLarge, modifier = Modifier.semantics { heading() })
                        Spacer(Modifier.height(12.dp))
                        Text("Start with these projects or leave both unchecked to use just your Inbox.", color = colors.muted, fontFamily = TaskoFont, fontSize = 17.sp)
                        Spacer(Modifier.height(16.dp))
                        SpacePick("Work", "Deadlines and follow-ups", work, colors) { work = !work }
                        SpacePick("Personal", "Errands and plans", personal, colors) { personal = !personal }
                    }
                }
            }
        }
        if (step == 2) {
            TextButton(onClick = {
                message = ""
                making = false
                password = ""
                confirm = ""
                step = 3
            }, enabled = !busy,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Continue without an account") }
        }
        if (message.isNotBlank()) Text(message, color = colors.danger, fontFamily = TaskoFont,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        Spacer(Modifier.height(12.dp))
        val canContinue = when (step) {
            1 -> name.isNotBlank()
            2 -> !busy
            3 -> !busy
            else -> true
        }
        PrimaryButton(
            when {
                busy && step > 2 -> "Starting…"
                busy -> "Creating…"
                step == 2 -> "Create account"
                step > 2 -> "Open Today"
                else -> "Continue"
            },
            colors, enabled = canContinue,
        ) {
            when (step) {
                0 -> step = 1
                1 -> step = 2
                2 -> if (!making) {
                    making = true
                    if (displayName.isBlank()) displayName = name
                } else accountProblem(username, email, password, confirm)?.let { message = it } ?: scope.launch {
                    busy = true
                    val saved = runCatching {
                        withContext(Dispatchers.IO) {
                            Api.register(Prefs.baseUrl(context), username.trim(), email.trim(), password, displayName.trim().ifBlank { null }, avatar)
                        }
                    }
                    busy = false
                    saved.onSuccess {
                        Prefs.setAccountToken(context, it.token)
                        Prefs.setName(context, it.name)
                        name = it.name
                        registered = true
                        password = ""
                        confirm = ""
                        message = ""
                        step = 3
                    }.onFailure { message = it.message ?: "Can't reach Tasko." }
                }
                else -> scope.launch {
                    busy = true
                    val picked = listOf("Work" to work, "Personal" to personal).filter { it.second }.map { it.first }
                    message = model.ensureSpaces(picked).orEmpty()
                    busy = false
                    if (message.isBlank()) {
                        val next = name.trim().replace(Regex("\\s+"), " ")
                        Prefs.setName(context, next)
                        onNamed(next)
                    }
                }
            }
        }
    }
}

@Composable
internal fun WelcomeCheck(colors: TaskoColors) {
    var done by remember { mutableStateOf(false) }
    Text("Welcome to Tasko", color = colors.ink, style = TaskoTypography.headlineLarge, modifier = Modifier.semantics { heading() })
    Spacer(Modifier.height(12.dp))
    Text("Plan your day and build lasting habits.", color = colors.muted, style = TaskoTypography.bodyLarge)
    Spacer(Modifier.height(32.dp))
    Text("Tap the circle to finish a task", color = colors.muted, style = TaskoTypography.bodySmall)
    Row(Modifier.padding(top = 8.dp).fillMaxWidth().paper(colors).padding(horizontal = 8.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically) {
        CheckBox(done, colors.complete, onPaint(colors.complete), "Try completing a task") { done = !done }
        Text("Take a moment to plan", color = if (done) colors.muted else colors.ink,
            style = TaskoTypography.titleMedium, textDecoration = if (done) TextDecoration.LineThrough else null)
    }
    Reveal(done) {
        Text("Nicely done. Tap again to undo.", color = colors.complete, style = TaskoTypography.bodyMedium,
            modifier = Modifier.padding(top = 12.dp).semantics { liveRegion = LiveRegionMode.Polite })
    }
}

@Composable
private fun SpacePick(title: String, blurb: String, selected: Boolean, colors: TaskoColors, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp)
            .heightIn(min = 72.dp)
            .clip(RoundedCornerShape(18.dp))
            .border(1.dp, if (selected) colors.accent else colors.line, RoundedCornerShape(18.dp))
            .toggleable(selected, role = Role.Checkbox) { onClick() }
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = colors.ink, fontFamily = TaskoFont, fontWeight = FontWeight.SemiBold)
            Text(blurb, color = colors.muted, fontFamily = TaskoFont, fontSize = 13.sp)
        }
        Box(
            Modifier.size(24.dp).clip(CircleShape).background(if (selected) colors.accent else Color.Transparent).border(1.5.dp, if (selected) colors.accent else colors.muted, CircleShape),
            contentAlignment = Alignment.Center,
        ) { if (selected) Text("✓", color = colors.onAccent, fontWeight = FontWeight.Bold, fontSize = 14.sp) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Home(
    model: TaskoModel,
    colors: TaskoColors,
    displayName: String,
    onNamed: (String) -> Unit,
) {
    val state = model.state
    val scope = rememberCoroutineScope()
    val day = LocalDate.now().toString()
    val spaces = state.projects.filter { it.kind == if (state.screen == "habits") "habit" else "task" }.sortedBy { it.position }
    val todayOpen = state.rosterOpen.count { it.dueOn == day }
    val todayDone = state.rosterDoneToday.size
    val todayTotal = todayOpen + todayDone
    val taskPct = if (todayTotal == 0) 0 else (todayDone * 100) / todayTotal
    val habitDone = state.rosterHabits.count { it.doneToday }
    val habitPct = if (state.rosterHabits.isEmpty()) 0 else (habitDone * 100) / state.rosterHabits.size
    val overdue = state.rosterOpen.filter { it.dueOn != null && it.dueOn < day }
    fun inGroup(projectId: String?): Boolean = when (state.projectId) {
        null, "all" -> true
        "inbox" -> projectId == null
        else -> projectId == state.projectId
    }
    val tasks = when (state.lens) {
        "done" -> state.rosterDone.filter { inGroup(it.project?.id) }
        "overdue" -> overdue.filter { inGroup(it.project?.id) }
        "today" -> (state.rosterOpen.filter { it.dueOn == day } + state.rosterDoneToday).filter { inGroup(it.project?.id) }.distinctBy { it.id }
        else -> (state.rosterOpen + state.rosterDoneToday).filter { inGroup(it.project?.id) }.distinctBy { it.id }
    }.sortedWith(compareBy<TaskItem> { taskRank(it, day) }.thenBy { it.dueOn ?: "9999" }.thenBy { it.title.lowercase() })
    val habitItems = state.rosterHabits.filter { inGroup(it.project?.id) }
    val showingEmpty = if (state.screen == "habits") habitItems.isEmpty() else tasks.isEmpty()
    Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier.size(42.dp).clip(CircleShape).background(colors.accent.copy(alpha = 0.18f)).border(1.dp, colors.accent.copy(alpha = 0.5f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(displayName.trim().take(1).uppercase(), color = colors.accent, fontFamily = TaskoFont, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(12.dp))
            Text(
                displayName,
                color = colors.ink,
                fontFamily = TaskoFont,
                fontWeight = FontWeight.SemiBold,
                fontSize = 16.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).clickable { model.openAccount() }.padding(vertical = 14.dp),
            )
            Text("▾", color = colors.muted, fontFamily = TaskoFont, modifier = Modifier.clickable { model.openAccount() })
            Spacer(Modifier.width(8.dp))
            Text(
                "Tasks",
                color = if (state.screen == "tasks") colors.task else colors.muted,
                fontFamily = TaskoFont,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                modifier = Modifier.clickable { model.setScreen("tasks") }.padding(8.dp),
            )
            Text(
                "Habits",
                color = if (state.screen == "habits") colors.habit else colors.muted,
                fontFamily = TaskoFont,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                modifier = Modifier.clickable { model.setScreen("habits") }.padding(8.dp),
            )
            Text(
                "Today",
                color = if (state.screen == "tasks" && state.lens == "today") colors.today else colors.muted,
                fontFamily = TaskoFont,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                modifier = Modifier.clickable { model.setLens(if (state.lens == "today") "open" else "today") }.padding(8.dp),
            )
            Text(
                if (overdue.isEmpty()) "○" else overdue.size.toString(),
                color = if (state.lens == "overdue" || overdue.isNotEmpty()) colors.high else colors.ink,
                fontFamily = TaskoFont,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clickable { model.setLens(if (state.lens == "overdue") "open" else "overdue") }.padding(8.dp),
            )
        }
        val tone = if (state.screen == "habits") colors else colors.copy(accent = colors.task, onAccent = colors.onTask)
        DayCard(
            title = if (state.screen == "habits") "Habits today" else "Your day progression",
            percent = if (state.screen == "habits") habitPct else taskPct,
            fraction = if (state.screen == "habits") {
                if (state.rosterHabits.isEmpty()) "No habits" else "$habitDone/${state.rosterHabits.size} Habits"
            } else if (todayTotal == 0) "Nothing due" else "$todayDone/$todayTotal Tasks",
            colors = tone,
        )
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            listOf("all" to "All", "inbox" to "Inbox").forEach { (id, label) ->
                val count = groupCount(state, id)
                SpaceTab(label, count, (state.projectId ?: "all") == id, tone) { model.selectSpace(id) }
            }
            spaces.forEach { project ->
                SpaceTab(project.name, groupCount(state, project.id), state.projectId == project.id, tone) { model.selectSpace(project.id) }
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when {
                state.error != null && showingEmpty -> Empty("Can't reach Tasko.", "Retry", colors) { model.load() }
                state.loading && showingEmpty && state.rosterOpen.isEmpty() && state.rosterHabits.isEmpty() -> Unit
                showingEmpty && state.screen == "habits" -> Empty(if (state.projectId == "inbox") "Inbox has no habits." else "No habits yet.", "Add a habit", colors) { model.openNew() }
                showingEmpty && state.lens == "today" -> Empty("Nothing due today.", "Show everything", colors) { model.setLens("open") }
                showingEmpty && state.lens == "overdue" -> Empty("Nothing overdue.", "Show everything", colors) { model.setLens("open") }
                showingEmpty && state.lens == "done" -> Empty("Nothing finished.", "Show open", colors) { model.setLens("open") }
                showingEmpty -> Empty(if (state.projectId == "inbox") "Inbox is clear." else "Nothing open.", "Add a task", colors) { model.openNew() }
                state.screen == "tasks" -> LazyColumn(Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
                    items(tasks, key = { it.id }) { task ->
                        TaskRow(task, colors, state.lens == "overdue", { scope.launch { model.toggleTask(task.id) } }, { model.openTask(task.id) })
                    }
                }
                else -> LazyColumn(Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
                    items(habitItems, key = { it.id }) { habit ->
                        HabitRow(habit, colors, { scope.launch { model.toggleHabit(habit.id) } }, { model.openHabit(habit.id) })
                    }
                }
            }
        }
        Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 12.dp), contentAlignment = Alignment.Center) {
            Box(
                modifier = Modifier.size(64.dp).clip(CircleShape).background(if (state.screen == "habits") colors.habit else colors.task).clickable { model.openNew() },
                contentAlignment = Alignment.Center,
            ) {
                Text("+", color = if (state.screen == "habits") colors.onAccent else colors.onTask, fontSize = 30.sp, fontFamily = TaskoFont)
            }
        }
    }
    if (state.sheet != null) {
        val ordered = state.projects.sortedBy { if (it.id == state.projectId) 0 else 1 }
        ModalBottomSheet(
            onDismissRequest = { model.closeSheet() },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = colors.surface,
        ) {
            when (state.sheet) {
                "task" -> TaskEditor(model, (state.rosterOpen + state.rosterDone).find { it.id == state.editingTaskId }, ordered, state.categories, colors)
                "habit" -> HabitEditor(model, state.rosterHabits.find { it.id == state.editingHabitId }, ordered, state.categories, colors)
                "manage" -> ManageEditor(model, colors)
                "account" -> AccountSheet(model, colors, displayName, onNamed)
            }
        }
    }
}

@Composable
private fun AccountSheet(
    model: TaskoModel,
    colors: TaskoColors,
    displayName: String,
    onNamed: (String) -> Unit,
) {
    val context = LocalContext.current
    var draft by remember { mutableStateOf(displayName) }
    Column(Modifier.navigationBarsPadding().imePadding().padding(horizontal = 20.dp, vertical = 8.dp)) {
        Text(displayName, color = colors.ink, fontFamily = TaskoFont, fontWeight = FontWeight.Bold, fontSize = 22.sp)
        SectionLabel("Your name", colors)
        Field(draft, { draft = it }, "Your name", colors)
        Spacer(Modifier.height(8.dp))
        PrimaryButton("Save name", colors) {
            val next = draft.trim().replace(Regex("\\s+"), " ")
            if (next.isNotBlank()) {
                Prefs.setName(context, next)
                onNamed(next)
            }
        }
        Spacer(Modifier.height(12.dp))
        Text("Tasks", color = if (model.state.screen == "tasks" && model.state.lens == "open") colors.task else colors.ink, fontFamily = TaskoFont, fontWeight = FontWeight.SemiBold, modifier = Modifier.fillMaxWidth().clickable { model.setLens("open"); model.closeSheet() }.padding(vertical = 14.dp))
        Text("Habits", color = if (model.state.screen == "habits") colors.habit else colors.ink, fontFamily = TaskoFont, fontWeight = FontWeight.SemiBold, modifier = Modifier.fillMaxWidth().clickable { model.setScreen("habits"); model.closeSheet() }.padding(vertical = 14.dp))
        Text("Completed", color = colors.ink, fontFamily = TaskoFont, fontWeight = FontWeight.SemiBold, modifier = Modifier.fillMaxWidth().clickable { model.setLens("done"); model.closeSheet() }.padding(vertical = 14.dp))
        Text("Spaces and categories", color = colors.ink, fontFamily = TaskoFont, fontWeight = FontWeight.SemiBold, modifier = Modifier.fillMaxWidth().clickable { model.openManage() }.padding(vertical = 14.dp))
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun DayCard(title: String, percent: Int, fraction: String, colors: TaskoColors) {
    val date = LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, MMM d", Locale.US))
    Box(
        modifier = Modifier
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(Brush.verticalGradient(listOf(colors.accent.copy(alpha = 0.16f), colors.bg)))
            .border(1.dp, colors.accent.copy(alpha = 0.45f), RoundedCornerShape(26.dp))
            .padding(18.dp),
    ) {
        Canvas(Modifier.matchParentSize()) {
            val step = 18.dp.toPx()
            val paint = colors.accent.copy(alpha = 0.12f)
            var x = 0f
            while (x < size.width) {
                drawLine(paint, Offset(x, 0f), Offset(x, size.height * 0.8f), strokeWidth = 1f)
                x += step
            }
            var y = 0f
            while (y < size.height) {
                drawLine(paint, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                y += step
            }
        }
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, color = colors.muted, fontFamily = TaskoFont, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, modifier = Modifier.weight(1f))
                Text(date, color = colors.muted, fontFamily = TaskoFont, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, modifier = Modifier.clip(CircleShape).background(colors.ink.copy(alpha = 0.08f)).padding(horizontal = 10.dp, vertical = 6.dp))
            }
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text("$percent%", color = colors.ink, fontFamily = TaskoFont, fontWeight = FontWeight.Bold, fontSize = 60.sp, modifier = Modifier.weight(1f))
                Text(fraction, color = colors.accent, fontFamily = TaskoFont, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            }
            Spacer(Modifier.height(14.dp))
            Box(Modifier.fillMaxWidth().height(10.dp).clip(CircleShape).background(colors.line)) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(percent / 100f).clip(CircleShape).background(colors.accent))
            }
        }
    }
}

@Composable
private fun SpaceTab(name: String, count: Int, selected: Boolean, colors: TaskoColors, onClick: () -> Unit) {
    Row(
        modifier = Modifier.heightIn(min = 48.dp).clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(name, color = if (selected) colors.ink else colors.muted, fontFamily = TaskoFont, fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold, fontSize = 18.sp)
        Spacer(Modifier.width(8.dp))
        Box(Modifier.clip(CircleShape).background(colors.line).padding(horizontal = 6.dp, vertical = 2.dp)) {
            Text(count.toString(), color = if (selected) colors.ink else colors.muted, fontFamily = TaskoFont, fontWeight = FontWeight.Bold, fontSize = 12.sp)
        }
    }
}

private fun groupCount(state: UiState, id: String): Int {
    fun match(projectId: String?) = when (id) {
        "all" -> true
        "inbox" -> projectId == null
        else -> projectId == id
    }
    return if (state.screen == "habits") {
        state.rosterHabits.count { !it.doneToday && match(it.project?.id) }
    } else {
        (state.rosterOpen + state.rosterDoneToday).filter { match(it.project?.id) }.distinctBy { it.id }.size
    }
}

private fun taskRank(task: TaskItem, day: String): Int {
    if (task.done) return 4
    val due = task.dueOn ?: return 3
    return when {
        due < day -> 0
        due == day -> 1
        else -> 2
    }
}

@Composable
private fun TaskRow(task: TaskItem, colors: TaskoColors, showProject: Boolean, onToggle: () -> Unit, onOpen: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp)) {
        Check(task.checked, colors.task, colors.onTask, onToggle)
        Column(Modifier.weight(1f).clickable(onClick = onOpen).padding(vertical = 10.dp)) {
            Text(
                task.title,
                color = if (task.done) colors.muted else colors.ink,
                fontFamily = TaskoFont,
                fontWeight = if (task.done) FontWeight.Normal else FontWeight.SemiBold,
                textDecoration = if (task.done) TextDecoration.LineThrough else null,
            )
            Meta(task.category?.color, task.category?.name, if (showProject) task.project?.name else null, task.dueOn?.let { dueLabel(it) }, colors)
        }
    }
    Box(Modifier.fillMaxWidth().height(1.dp).background(colors.line))
}

@Composable
private fun HabitRow(habit: HabitItem, colors: TaskoColors, onToggle: () -> Unit, onOpen: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp)) {
        CheckBox(habit.checked, colors.habit, colors.onAccent, label = "${habit.progressCount} of ${habit.dailyTarget} check-ins", fraction = if (habit.dailyTarget > 1) habit.progressCount.toFloat() / habit.dailyTarget else null, onClick = onToggle)
        Column(Modifier.weight(1f).clickable(onClick = onOpen).padding(vertical = 10.dp)) {
            Text(
                habit.title,
                color = if (habit.doneToday) colors.muted else colors.ink,
                fontFamily = TaskoFont,
                fontWeight = if (habit.doneToday) FontWeight.Normal else FontWeight.SemiBold,
                textDecoration = if (habit.doneToday) TextDecoration.LineThrough else null,
            )
            Text(
                "${habit.streak} ${if (habit.streak == 1) "day" else "days"} · ${habit.total} total",
                color = colors.habit,
                fontFamily = TaskoFont,
                fontSize = 14.sp,
                modifier = Modifier.padding(top = 2.dp),
            )
            Meta(habit.category?.color, habit.category?.name, habit.project?.name ?: "No project", null, colors)
        }
    }
    Box(Modifier.fillMaxWidth().height(1.dp).background(colors.line))
}

@Composable
private fun Meta(color: String?, category: String?, project: String?, due: String?, colors: TaskoColors) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 2.dp)) {
        if (due != null) Text(due, color = colors.muted, fontFamily = TaskoFont, fontSize = 14.sp)
        if (color != null && category != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Dot(color)
                Spacer(Modifier.width(6.dp))
                Text(category, color = colors.muted, fontFamily = TaskoFont, fontSize = 14.sp)
            }
        }
        if (project != null) Text(project, color = colors.muted, fontFamily = TaskoFont, fontSize = 14.sp)
    }
}

@Composable
private fun Check(done: Boolean, fill: Color, onFill: Color, onClick: () -> Unit) {
    Box(Modifier.size(48.dp).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(if (done) fill else Color.Transparent)
                .border(2.dp, fill, RoundedCornerShape(6.dp)),
            contentAlignment = Alignment.Center,
        ) {
            if (done) Text("✓", color = onFill, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun Choice(label: String, selected: Boolean, colors: TaskoColors, dot: String? = null, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(12.dp)).background(if (selected) colors.accent else Color.Transparent).clickable(onClick = onClick).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (dot != null) {
            Dot(if (selected) "#F4FFFA" else dot)
            Spacer(Modifier.width(8.dp))
        }
        Text(label, color = if (selected) colors.onAccent else colors.ink, fontFamily = TaskoFont, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
    }
}

@Composable
internal fun Dot(hex: String) {
    val color = runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(Color.Gray)
    Box(Modifier.width(4.dp).height(14.dp).clip(RoundedCornerShape(2.dp)).background(color))
}

@Composable
private fun Empty(sentence: String, action: String, colors: TaskoColors, onClick: () -> Unit) {
    Column(Modifier.padding(horizontal = 20.dp, vertical = 48.dp)) {
        Text(sentence, color = colors.ink, fontFamily = TaskoFont, fontSize = 20.sp)
        Spacer(Modifier.height(16.dp))
        PrimaryButton(action, colors, onClick = onClick)
    }
}

private fun accountProblem(username: String, email: String, password: String, confirm: String): String? = when {
    !username.trim().matches(Regex("^[A-Za-z0-9_]{3,20}$")) -> "Username needs 3 to 20 letters, numbers, or underscores."
    !email.trim().matches(Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) -> "Email is required."
    password.length < 8 -> "Use at least 8 characters."
    password != confirm -> "Passwords do not match."
    else -> null
}

@Composable
internal fun AvatarPick(colors: TaskoColors, photo: String?, letter: String, onChange: (String?) -> Unit) {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) AccountImage.jpeg(context, uri)?.let { onChange("data:image/jpeg;base64,$it") }
    }
    val bitmap = remember(photo) { AccountImage.bitmap(photo) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(64.dp).clip(CircleShape).background(colors.sunken).clickable {
                launcher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            contentAlignment = Alignment.Center,
        ) {
            if (bitmap != null) {
                Image(bitmap.asImageBitmap(), contentDescription = "Profile photo", modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            } else {
                Text(letter.trim().take(1).uppercase().ifBlank { "+" }, color = colors.ink, fontFamily = TaskoFont, fontWeight = FontWeight.SemiBold, fontSize = 22.sp)
            }
        }
        Column(Modifier.padding(start = 14.dp)) {
            Text("Profile photo", color = colors.ink, fontFamily = TaskoFont, fontWeight = FontWeight.SemiBold)
            Text("Optional", color = colors.muted, fontFamily = TaskoFont, fontSize = 13.sp)
            if (photo != null) {
                Text("Remove", color = colors.muted, fontFamily = TaskoFont, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable { onChange(null) }.padding(top = 4.dp))
            }
        }
    }
}

@Composable
internal fun AccountPanel(colors: TaskoColors, name: String, onNamed: (String) -> Unit) {
    val context = LocalContext.current
    var token by remember { mutableStateOf(Prefs.accountToken(context)) }
    var mode by remember { mutableStateOf("create") }
    var username by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var displayName by remember { mutableStateOf(name) }
    var avatar by remember { mutableStateOf<String?>(null) }
    var avatarChanged by remember { mutableStateOf(false) }
    var signedIn by remember { mutableStateOf<app.tasko.data.AccountSession?>(null) }
    var message by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    androidx.compose.runtime.LaunchedEffect(token) {
        if (token.isBlank()) {
            signedIn = null
        } else {
            runCatching {
                withContext(Dispatchers.IO) { Api.current(Prefs.baseUrl(context), token) }
            }.onSuccess {
                signedIn = it
                displayName = it.displayName.orEmpty()
                avatar = it.avatar
                avatarChanged = false
                onNamed(it.name)
            }
        }
    }
    val profile = signedIn
    if (token.isNotBlank() && profile != null) {
        Text("Signed in as ${profile.displayName ?: profile.username}.", color = colors.ink, fontFamily = TaskoFont, fontWeight = FontWeight.SemiBold)
        Text("@${profile.username} · ${profile.email}", color = colors.muted, fontFamily = TaskoFont, fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp))
        Text("Sharing a list is not available yet. Your account is ready for it.", color = colors.muted, fontFamily = TaskoFont, fontSize = 14.sp, modifier = Modifier.padding(top = 6.dp, bottom = 12.dp))
        AvatarPick(colors, avatar, profile.displayName ?: profile.username) { avatar = it; avatarChanged = true }
        Spacer(Modifier.height(10.dp))
        Field(displayName, { displayName = it }, "Display name, optional", colors)
        if (message.isNotBlank()) Text(message, color = colors.danger, fontFamily = TaskoFont, modifier = Modifier.padding(top = 8.dp))
        Text(if (busy) "Saving…" else "Save profile", color = colors.ink, fontFamily = TaskoFont, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable {
            if (busy) return@clickable
            scope.launch {
                busy = true
                val saved = runCatching {
                    withContext(Dispatchers.IO) {
                        Api.updateAccount(Prefs.baseUrl(context), token, displayName.trim().ifBlank { null }, avatar, avatarChanged)
                    }
                }
                busy = false
                saved.onSuccess {
                    signedIn = it
                    avatar = it.avatar
                    avatarChanged = false
                    Prefs.setName(context, it.name)
                    onNamed(it.name)
                    message = ""
                }.onFailure { message = it.message ?: "Can't reach Tasko." }
            }
        }.padding(top = 12.dp))
        Text("Sign out", color = colors.danger, fontFamily = TaskoFont, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable {
            scope.launch {
                runCatching {
                    withContext(Dispatchers.IO) { Api.signOut(Prefs.baseUrl(context), token) }
                }
                Prefs.clearAccount(context)
                token = ""
                signedIn = null
                password = ""
            }
        }.padding(top = 8.dp))
    } else if (token.isBlank()) {
        Text("Without an account, Tasko stays on this phone. Collaboration needs an account.", color = colors.muted, fontFamily = TaskoFont, fontSize = 14.sp)
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("create" to "Create", "signin" to "Sign in").forEach { (value, label) ->
                val on = mode == value
                Text(label, color = if (on) colors.onAccent else colors.ink, fontFamily = TaskoFont, fontWeight = FontWeight.SemiBold, modifier = Modifier.clip(CircleShape).background(if (on) colors.ink else Color.Transparent).border(1.dp, if (on) colors.ink else colors.line, CircleShape).clickable { mode = value; message = "" }.padding(horizontal = 14.dp, vertical = 8.dp))
            }
        }
        Spacer(Modifier.height(12.dp))
        Field(username, { username = it }, if (mode == "create") "Username" else "Username or email", colors)
        if (mode == "create") {
            Spacer(Modifier.height(10.dp))
            Field(email, { email = it }, "Email", colors, KeyboardType.Email)
        }
        Spacer(Modifier.height(10.dp))
        Field(password, { password = it }, "Password", colors, secret = true)
        if (mode == "create") {
            Spacer(Modifier.height(10.dp))
            Field(confirm, { confirm = it }, "Repeat password", colors, secret = true)
            Spacer(Modifier.height(10.dp))
            Field(displayName, { displayName = it }, "Display name, optional", colors)
            Spacer(Modifier.height(14.dp))
            AvatarPick(colors, avatar, displayName.ifBlank { username }) { avatar = it }
        }
        if (message.isNotBlank()) Text(message, color = colors.danger, fontFamily = TaskoFont, modifier = Modifier.padding(top = 8.dp))
        Text(if (busy) "Saving…" else if (mode == "create") "Create account" else "Sign in", color = colors.ink, fontFamily = TaskoFont, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable {
            if (busy) return@clickable
            if (mode == "create") {
                accountProblem(username, email, password, confirm)?.let { message = it; return@clickable }
            } else if (username.isBlank() || password.isBlank()) {
                message = "Username and password are required."
                return@clickable
            }
            scope.launch {
                busy = true
                val saved = runCatching {
                    withContext(Dispatchers.IO) {
                        if (mode == "create") Api.register(Prefs.baseUrl(context), username.trim(), email.trim(), password, displayName.trim().ifBlank { null }, avatar)
                        else Api.login(Prefs.baseUrl(context), username.trim(), password)
                    }
                }
                busy = false
                saved.onSuccess {
                    Prefs.setAccountToken(context, it.token)
                    Prefs.setName(context, it.name)
                    token = it.token
                    signedIn = it
                    password = ""
                    confirm = ""
                    message = ""
                    onNamed(it.name)
                }.onFailure { message = it.message ?: "Can't reach Tasko." }
            }
        }.padding(top = 12.dp))
    } else {
        Text("Couldn't load this account.", color = colors.muted, fontFamily = TaskoFont)
        Text("Sign out", color = colors.danger, fontFamily = TaskoFont, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable {
            Prefs.clearAccount(context)
            token = ""
        }.padding(top = 8.dp))
    }
}

@Composable
internal fun PrimaryButton(text: String, colors: TaskoColors, enabled: Boolean = true, onClick: () -> Unit) {
    val view = androidx.compose.ui.platform.LocalView.current
    Box(
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(CircleShape).background(if (enabled) colors.accent else colors.sunken).clickable(enabled = enabled, role = Role.Button, onClick = {
            view.pulse(android.view.HapticFeedbackConstants.CONFIRM)
            onClick()
        }),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = if (enabled) colors.onAccent else colors.muted, fontFamily = TaskoFont, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(12.dp))
    }
}

@Composable
internal fun Field(value: String, onChange: (String) -> Unit, placeholder: String, colors: TaskoColors, keyboard: KeyboardType = KeyboardType.Text, secret: Boolean = false) {
    BasicTextField(
        value = value,
        onValueChange = onChange,
        singleLine = true,
        textStyle = TextStyle(color = colors.ink, fontFamily = TaskoFont, fontSize = 18.sp),
        cursorBrush = SolidColor(colors.accent),
        visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(keyboardType = if (secret) KeyboardType.Password else keyboard, imeAction = ImeAction.Done),
        modifier = Modifier.fillMaxWidth().semantics { contentDescription = placeholder }.heightIn(min = 56.dp).clip(RoundedCornerShape(20.dp)).background(colors.sunken).padding(horizontal = 14.dp),
        decorationBox = { inner ->
            Box(Modifier.fillMaxWidth().heightIn(min = 56.dp), contentAlignment = Alignment.CenterStart) {
                if (value.isEmpty()) Text(placeholder, color = colors.muted, fontFamily = TaskoFont, fontSize = 18.sp)
                inner()
            }
        },
    )
}

@Composable
private fun TaskEditor(model: TaskoModel, task: TaskItem?, projects: List<Project>, categories: List<Category>, colors: TaskoColors) {
    var title by remember(task?.id) { mutableStateOf(task?.title ?: "") }
    var projectId by remember(task?.id) { mutableStateOf(task?.project?.id) }
    var categoryId by remember(task?.id) { mutableStateOf(task?.category?.id) }
    var newCategory by remember(task?.id) { mutableStateOf(false) }
    var categoryName by remember(task?.id) { mutableStateOf("") }
    var color by remember(task?.id) { mutableStateOf(categoryColors.first()) }
    var dueOn by remember(task?.id) { mutableStateOf(task?.dueOn) }
    var message by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    Column(Modifier.heightIn(max = 640.dp).verticalScroll(rememberScrollState()).imePadding().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 8.dp)) {
        Text(if (task == null) "New task" else "Edit task", color = colors.ink, fontFamily = TaskoFont, fontWeight = FontWeight.SemiBold, fontSize = 22.sp)
        Spacer(Modifier.height(16.dp))
        Field(title, { title = it }, "What do you want to do?", colors)
        SectionLabel("Group", colors)
        Choice("Inbox", projectId == null, colors) { projectId = null }
        projects.filter { it.kind != "habit" }.sortedBy { it.position }.forEach { project ->
            Choice(project.name, projectId == project.id, colors, project.color) { projectId = project.id }
        }
        CategoryPicker(categories, categoryId, newCategory, categoryName, color, colors, { newCategory = false; categoryId = it }, { newCategory = true }, { categoryName = it }, { color = it })
        SectionLabel("Due", colors)
        DueField(dueOn, colors) { dueOn = it }
        if (message.isNotBlank()) Text(message, color = colors.danger, fontFamily = TaskoFont, modifier = Modifier.padding(vertical = 8.dp))
        Spacer(Modifier.height(12.dp))
        PrimaryButton(if (task == null) "Add" else "Save", colors) {
            scope.launch {
                message = model.saveTask(
                    title,
                    projectId,
                    null,
                    if (newCategory) null else categoryId,
                    if (newCategory) categoryName else null,
                    color,
                    dueOn,
                ).orEmpty()
            }
        }
        if (task != null) {
            TextButton(onClick = { scope.launch { if (model.deleteTask(task.id) == null) model.closeSheet() } }) {
                Text("Delete", color = colors.danger, fontFamily = TaskoFont, fontWeight = FontWeight.SemiBold)
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun HabitEditor(model: TaskoModel, habit: HabitItem?, projects: List<Project>, categories: List<Category>, colors: TaskoColors) {
    var title by remember(habit?.id) { mutableStateOf(habit?.title ?: "") }
    var projectId by remember(habit?.id) { mutableStateOf(habit?.project?.id) }
    var categoryId by remember(habit?.id) { mutableStateOf(habit?.category?.id) }
    var newCategory by remember(habit?.id) { mutableStateOf(false) }
    var categoryName by remember(habit?.id) { mutableStateOf("") }
    var color by remember(habit?.id) { mutableStateOf(categoryColors.first()) }
    var message by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    Column(Modifier.heightIn(max = 640.dp).verticalScroll(rememberScrollState()).imePadding().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 8.dp)) {
        Text(if (habit == null) "New habit" else "Edit habit", color = colors.ink, fontFamily = TaskoFont, fontWeight = FontWeight.SemiBold, fontSize = 22.sp)
        Spacer(Modifier.height(16.dp))
        Field(title, { title = it }, "What do you want to do?", colors)
        SectionLabel("Project", colors)
        Choice("Inbox", projectId == null, colors) { projectId = null }
        projects.filter { it.kind == "habit" }.sortedBy { it.position }.forEach { project ->
            Choice(project.name, projectId == project.id, colors, project.color) { projectId = project.id }
        }
        CategoryPicker(categories, categoryId, newCategory, categoryName, color, colors, { newCategory = false; categoryId = it }, { newCategory = true }, { categoryName = it }, { color = it })
        if (message.isNotBlank()) Text(message, color = colors.danger, fontFamily = TaskoFont, modifier = Modifier.padding(vertical = 8.dp))
        Spacer(Modifier.height(12.dp))
        PrimaryButton(if (habit == null) "Add" else "Save", colors) {
            scope.launch {
                message = model.saveHabit(
                    title,
                    projectId,
                    null,
                    if (newCategory) null else categoryId,
                    if (newCategory) categoryName else null,
                    color,
                ).orEmpty()
            }
        }
        if (habit != null) {
            TextButton(onClick = { scope.launch { if (model.deleteHabit(habit.id) == null) model.closeSheet() } }) {
                Text("Delete", color = colors.danger, fontFamily = TaskoFont, fontWeight = FontWeight.SemiBold)
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun CategoryPicker(
    categories: List<Category>,
    categoryId: String?,
    creating: Boolean,
    name: String,
    color: String,
    colors: TaskoColors,
    onSelect: (String?) -> Unit,
    onCreate: () -> Unit,
    onName: (String) -> Unit,
    onColor: (String) -> Unit,
) {
    SectionLabel("Category", colors)
    Choice("None", !creating && categoryId == null, colors) { onSelect(null) }
    categories.forEach { category ->
        Choice(category.name, !creating && categoryId == category.id, colors, category.color) { onSelect(category.id) }
    }
    Choice("New category", creating, colors) { onCreate() }
    if (creating) {
        Spacer(Modifier.height(8.dp))
        Field(name, onName, "Category name", colors)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            categoryColors.forEach { swatch ->
                Box(
                    Modifier.size(44.dp).clip(CircleShape).border(2.dp, if (color == swatch) colors.ink else Color.Transparent, CircleShape).clickable { onColor(swatch) },
                    contentAlignment = Alignment.Center,
                ) {
                    Dot(swatch)
                }
            }
        }
    }
}

@Composable
private fun ManageEditor(model: TaskoModel, colors: TaskoColors) {
    var pending by remember { mutableStateOf<Project?>(null) }
    var message by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    GroupsPage(model, colors, message, onBack = { model.closeSheet() }, onDelete = { pending = it })
    pending?.let { project ->
        AlertDialog(
            onDismissRequest = { pending = null },
            title = { Text("Delete ${project.name}?") },
            text = { Text("Move its items to Inbox, or delete them with the ${if (project.kind == "habit") "group" else "project"}.") },
            confirmButton = { TextButton(onClick = { pending = null; scope.launch { message = model.deleteGroup(project.id, "none").orEmpty() } }) { Text("Move to Inbox") } },
            dismissButton = {
                Column {
                    TextButton(onClick = { pending = null; scope.launch { message = model.deleteGroup(project.id, if (project.kind == "habit") "habits" else "tasks").orEmpty() } }) { Text("Delete items", color = colors.danger) }
                    TextButton(onClick = { pending = null }) { Text("Cancel") }
                }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DueField(dueOn: String?, colors: TaskoColors, onChange: (String?) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Text(
        if (dueOn == null) "Add a date" else dueLabel(dueOn),
        color = colors.accent,
        fontFamily = TaskoFont,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.clickable { open = true }.padding(vertical = 12.dp),
    )
    if (open) {
        val picker = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { open = false },
            confirmButton = {
                TextButton(onClick = {
                    onChange(picker.selectedDateMillis?.let { Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toString() })
                    open = false
                }) { Text("Done") }
            },
            dismissButton = { TextButton(onClick = { onChange(null); open = false }) { Text("Clear") } },
        ) { DatePicker(state = picker) }
    }
}

@Composable
internal fun SectionLabel(text: String, colors: TaskoColors) {
    Text(text, color = colors.muted, fontFamily = TaskoFont, fontSize = 14.sp, modifier = Modifier.padding(top = 16.dp, bottom = 4.dp))
}

private fun dueLabel(dueOn: String): String {
    val today = LocalDate.now()
    val date = runCatching { LocalDate.parse(dueOn) }.getOrNull() ?: return dueOn
    if (date == today) return "Today"
    return date.format(DateTimeFormatter.ofPattern("d MMM"))
}
