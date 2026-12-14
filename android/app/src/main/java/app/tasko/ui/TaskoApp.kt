package app.tasko.ui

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
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.TextButton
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
    var mochyLayout by remember { mutableStateOf(Prefs.mochyLayout(context)) }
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
    val systemDark = androidx.compose.foundation.isSystemInDarkTheme()
    val dark = when (themeMode) {
        "light" -> false
        "dark" -> true
        else -> systemDark
    }
    val colors = when {
        mochyLayout -> app.tasko.ui.mochy.MochyDarkColors
        dark -> DarkColors
        else -> LightColors
    }
    val darkChrome = dark || mochyLayout
    val scheme = if (darkChrome) {
        darkColorScheme(
            primary = colors.accent,
            onPrimary = colors.onAccent,
            background = colors.bg,
            onBackground = colors.ink,
            surface = colors.surface,
            onSurface = colors.ink,
            surfaceVariant = colors.sunken,
            onSurfaceVariant = colors.muted,
            outline = colors.line,
            error = colors.danger,
            onError = colors.onAccent,
        )
    } else {
        lightColorScheme(
            primary = colors.accent,
            onPrimary = colors.onAccent,
            background = colors.bg,
            onBackground = colors.ink,
            surface = colors.surface,
            onSurface = colors.ink,
            surfaceVariant = colors.sunken,
            onSurfaceVariant = colors.muted,
            outline = colors.line,
            error = colors.danger,
            onError = colors.onAccent,
        )
    }
    val view = LocalView.current
    SideEffect {
        val window = (view.context as? Activity)?.window ?: return@SideEffect
        WindowCompat.getInsetsController(window, view).apply {
            // Light bars = dark (black) icons; dark chrome needs light (white) icons.
            isAppearanceLightStatusBars = !darkChrome
            isAppearanceLightNavigationBars = !darkChrome
        }
    }
    MaterialTheme(colorScheme = scheme) {
        Surface(modifier = Modifier.fillMaxSize(), color = colors.bg) {
            val swipeScope = rememberCoroutineScope()
            CompositionLocalProvider(
                LocalSwipes provides SwipeConfig(model.state.swipeStart, model.state.swipeEnd) { id ->
                    swipeScope.launch { model.setTaskWontDo(id, true) }
                },
            ) {
                when {
                    model.state.needsServer -> ServerScreen(model, colors)
                    displayName.isBlank() -> Onboarding(model, colors, themeMode, { themeMode = it }, { displayName = it })
                    mochyLayout -> app.tasko.ui.mochy.MochyDayHome(
                        model,
                        colors,
                        displayName,
                        themeMode,
                        { themeMode = it },
                        { displayName = it },
                        { mochyLayout = it },
                    )
                    else -> DayHome(
                        model,
                        colors,
                        displayName,
                        themeMode,
                        { themeMode = it },
                        { displayName = it },
                        mochyLayout = false,
                        onLayout = { mochyLayout = it },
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
    var message by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text("Tasko", color = colors.ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 28.sp)
        Spacer(Modifier.height(12.dp))
        Text("Enter the server address on your network.", color = colors.ink, fontFamily = Plex, fontSize = 18.sp)
        Spacer(Modifier.height(20.dp))
        Field(value, { value = it }, "http://192.168.1.10:8787", colors, KeyboardType.Uri)
        if (message.isNotBlank()) {
            Spacer(Modifier.height(12.dp))
            Text(message, color = colors.danger, fontFamily = Plex)
        }
        Spacer(Modifier.height(16.dp))
        PrimaryButton("Continue", colors) {
            scope.launch { message = model.saveServer(value).orEmpty() }
        }
    }
}

@Composable
private fun Onboarding(
    model: TaskoModel,
    colors: TaskoColors,
    themeMode: String,
    onTheme: (String) -> Unit,
    onNamed: (String) -> Unit,
) {
    val context = LocalContext.current
    var step by remember { mutableStateOf(0) }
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
    Column(
        modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding().padding(24.dp),
    ) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
        Spacer(Modifier.height(36.dp))
        Text("TASKO", color = colors.accent, fontFamily = Plex, fontWeight = FontWeight.Bold, fontSize = 13.sp, letterSpacing = 1.sp)
        Spacer(Modifier.height(10.dp))
        when (step) {
            0 -> {
                Text("Plan the day. Finish it.", color = colors.ink, fontFamily = Plex, fontWeight = FontWeight.Bold, fontSize = 36.sp, lineHeight = 40.sp)
                Spacer(Modifier.height(12.dp))
                Text("Tasks and habits, with the day in front of you.", color = colors.muted, fontFamily = Plex, fontSize = 17.sp)
                Spacer(Modifier.height(22.dp))
                ThemeSwitch(themeMode, colors) {
                    Prefs.setTheme(context, it)
                    onTheme(it)
                }
            }
            1 -> {
                Text("What should we call you?", color = colors.ink, fontFamily = Plex, fontWeight = FontWeight.Bold, fontSize = 36.sp, lineHeight = 40.sp)
                Spacer(Modifier.height(12.dp))
                Text("This is how your day says hello.", color = colors.muted, fontFamily = Plex, fontSize = 17.sp)
                Spacer(Modifier.height(22.dp))
                Field(name, { name = it }, "Your name", colors)
            }
            2 -> {
                Text(if (making) "Create an account" else "An account, or just you?", color = colors.ink, fontFamily = Plex, fontWeight = FontWeight.Bold, fontSize = 36.sp, lineHeight = 40.sp)
                Spacer(Modifier.height(12.dp))
                Text(
                    if (making) "Collaboration needs this account. Skip if you want Tasko only on this phone." else "Skip and Tasko stays on this phone. An account is what collaboration needs.",
                    color = colors.muted,
                    fontFamily = Plex,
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
                Text("Where should things live?", color = colors.ink, fontFamily = Plex, fontWeight = FontWeight.Bold, fontSize = 36.sp, lineHeight = 40.sp)
                Spacer(Modifier.height(12.dp))
                Text("Inbox holds anything you have not filed. Add groups if you want them.", color = colors.muted, fontFamily = Plex, fontSize = 17.sp)
                Spacer(Modifier.height(16.dp))
                SpacePick("Work", "The job", work, colors) { work = !work }
                SpacePick("Personal", "The rest of life", personal, colors) { personal = !personal }
            }
        }
        }
        if (step == 2) {
            Text(
                "Skip",
                color = colors.muted,
                fontFamily = Plex,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.fillMaxWidth().clickable { message = ""; step = 3 }.padding(vertical = 8.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
        if (message.isNotBlank()) Text(message, color = colors.danger, fontFamily = Plex)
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
                step > 2 -> "Start"
                else -> "Continue"
            },
            colors,
        ) {
            if (!canContinue) return@PrimaryButton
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
private fun SpacePick(title: String, blurb: String, selected: Boolean, colors: TaskoColors, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp)
            .heightIn(min = 72.dp)
            .clip(RoundedCornerShape(18.dp))
            .border(1.dp, if (selected) colors.accent else colors.line, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = colors.ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold)
            Text(blurb, color = colors.muted, fontFamily = Plex, fontSize = 13.sp)
        }
        Box(
            Modifier.size(22.dp).clip(CircleShape).background(if (selected) colors.accent else Color.Transparent).border(1.5.dp, if (selected) colors.accent else colors.line, CircleShape),
        )
    }
}

@Composable
internal fun ThemeSwitch(themeMode: String, colors: TaskoColors, onChange: (String) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        listOf("light" to "Light", "dark" to "Dark", "system" to "System").forEach { (value, label) ->
            val selected = themeMode == value
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
                    .clip(CircleShape)
                    .background(if (selected) colors.accent else Color.Transparent)
                    .border(1.dp, if (selected) colors.accent else colors.line, CircleShape)
                    .clickable { onChange(value) },
                contentAlignment = Alignment.Center,
            ) {
                Text(label, color = if (selected) colors.onAccent else colors.ink, fontFamily = Plex, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
internal fun LayoutSwitch(mochy: Boolean, colors: TaskoColors, onChange: (Boolean) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        listOf(false to "Classic", true to "Mochy").forEach { (value, label) ->
            val selected = mochy == value
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
                    .clip(CircleShape)
                    .background(if (selected) colors.accent else Color.Transparent)
                    .border(1.dp, if (selected) colors.accent else colors.line, CircleShape)
                    .clickable { onChange(value) },
                contentAlignment = Alignment.Center,
            ) {
                Text(label, color = if (selected) colors.onAccent else colors.ink, fontFamily = Plex, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Home(
    model: TaskoModel,
    colors: TaskoColors,
    displayName: String,
    themeMode: String,
    onTheme: (String) -> Unit,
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
                Text(displayName.trim().take(1).uppercase(), color = colors.accent, fontFamily = Plex, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(12.dp))
            Text(
                displayName,
                color = colors.ink,
                fontFamily = Plex,
                fontWeight = FontWeight.SemiBold,
                fontSize = 16.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).clickable { model.openAccount() }.padding(vertical = 14.dp),
            )
            Text("▾", color = colors.muted, fontFamily = Plex, modifier = Modifier.clickable { model.openAccount() })
            Spacer(Modifier.width(8.dp))
            Text(
                "Tasks",
                color = if (state.screen == "tasks") colors.task else colors.muted,
                fontFamily = Plex,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                modifier = Modifier.clickable { model.setScreen("tasks") }.padding(8.dp),
            )
            Text(
                "Habits",
                color = if (state.screen == "habits") colors.habit else colors.muted,
                fontFamily = Plex,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                modifier = Modifier.clickable { model.setScreen("habits") }.padding(8.dp),
            )
            Text(
                "Today",
                color = if (state.screen == "tasks" && state.lens == "today") colors.today else colors.muted,
                fontFamily = Plex,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                modifier = Modifier.clickable { model.setLens(if (state.lens == "today") "open" else "today") }.padding(8.dp),
            )
            Text(
                if (overdue.isEmpty()) "○" else overdue.size.toString(),
                color = if (state.lens == "overdue" || overdue.isNotEmpty()) colors.high else colors.ink,
                fontFamily = Plex,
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
                Text("+", color = if (state.screen == "habits") colors.onAccent else colors.onTask, fontSize = 30.sp, fontFamily = Plex)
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
                "manage" -> ManageEditor(model, state.projects, state.categories, colors)
                "account" -> AccountSheet(model, colors, displayName, themeMode, onTheme, onNamed)
            }
        }
    }
}

@Composable
private fun AccountSheet(
    model: TaskoModel,
    colors: TaskoColors,
    displayName: String,
    themeMode: String,
    onTheme: (String) -> Unit,
    onNamed: (String) -> Unit,
) {
    val context = LocalContext.current
    var draft by remember { mutableStateOf(displayName) }
    Column(Modifier.navigationBarsPadding().imePadding().padding(horizontal = 20.dp, vertical = 8.dp)) {
        Text(displayName, color = colors.ink, fontFamily = Plex, fontWeight = FontWeight.Bold, fontSize = 22.sp)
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
        SectionLabel("Appearance", colors)
        ThemeSwitch(themeMode, colors) {
            Prefs.setTheme(context, it)
            onTheme(it)
        }
        Spacer(Modifier.height(12.dp))
        Text("Tasks", color = if (model.state.screen == "tasks" && model.state.lens == "open") colors.task else colors.ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold, modifier = Modifier.fillMaxWidth().clickable { model.setLens("open"); model.closeSheet() }.padding(vertical = 14.dp))
        Text("Habits", color = if (model.state.screen == "habits") colors.habit else colors.ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold, modifier = Modifier.fillMaxWidth().clickable { model.setScreen("habits"); model.closeSheet() }.padding(vertical = 14.dp))
        Text("Completed", color = colors.ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold, modifier = Modifier.fillMaxWidth().clickable { model.setLens("done"); model.closeSheet() }.padding(vertical = 14.dp))
        Text("Spaces and categories", color = colors.ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold, modifier = Modifier.fillMaxWidth().clickable { model.openManage() }.padding(vertical = 14.dp))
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
                Text(title, color = colors.muted, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, modifier = Modifier.weight(1f))
                Text(date, color = colors.muted, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, modifier = Modifier.clip(CircleShape).background(colors.ink.copy(alpha = 0.08f)).padding(horizontal = 10.dp, vertical = 6.dp))
            }
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text("$percent%", color = colors.ink, fontFamily = Plex, fontWeight = FontWeight.Bold, fontSize = 60.sp, modifier = Modifier.weight(1f))
                Text(fraction, color = colors.accent, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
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
        Text(name, color = if (selected) colors.ink else colors.muted, fontFamily = Plex, fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold, fontSize = 18.sp)
        Spacer(Modifier.width(8.dp))
        Box(Modifier.clip(CircleShape).background(colors.line).padding(horizontal = 6.dp, vertical = 2.dp)) {
            Text(count.toString(), color = if (selected) colors.ink else colors.muted, fontFamily = Plex, fontWeight = FontWeight.Bold, fontSize = 12.sp)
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
        Check(task.done, colors.task, colors.onTask, onToggle)
        Column(Modifier.weight(1f).clickable(onClick = onOpen).padding(vertical = 10.dp)) {
            Text(
                task.title,
                color = if (task.done) colors.muted else colors.ink,
                fontFamily = Plex,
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
        Check(habit.doneToday, colors.habit, colors.onAccent, onToggle)
        Column(Modifier.weight(1f).clickable(onClick = onOpen).padding(vertical = 10.dp)) {
            Text(
                habit.title,
                color = if (habit.doneToday) colors.muted else colors.ink,
                fontFamily = Plex,
                fontWeight = if (habit.doneToday) FontWeight.Normal else FontWeight.SemiBold,
                textDecoration = if (habit.doneToday) TextDecoration.LineThrough else null,
            )
            Text(
                "${habit.streak} ${if (habit.streak == 1) "day" else "days"} · ${habit.total} total",
                color = colors.habit,
                fontFamily = Plex,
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
        if (due != null) Text(due, color = colors.muted, fontFamily = Plex, fontSize = 14.sp)
        if (color != null && category != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Dot(color)
                Spacer(Modifier.width(6.dp))
                Text(category, color = colors.muted, fontFamily = Plex, fontSize = 14.sp)
            }
        }
        if (project != null) Text(project, color = colors.muted, fontFamily = Plex, fontSize = 14.sp)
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
        Text(label, color = if (selected) colors.onAccent else colors.ink, fontFamily = Plex, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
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
        Text(sentence, color = colors.ink, fontFamily = Plex, fontSize = 20.sp)
        Spacer(Modifier.height(16.dp))
        PrimaryButton(action, colors, onClick)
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
                Text(letter.trim().take(1).uppercase().ifBlank { "+" }, color = colors.ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 22.sp)
            }
        }
        Column(Modifier.padding(start = 14.dp)) {
            Text("Profile photo", color = colors.ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold)
            Text("Optional", color = colors.muted, fontFamily = Plex, fontSize = 13.sp)
            if (photo != null) {
                Text("Remove", color = colors.muted, fontFamily = Plex, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable { onChange(null) }.padding(top = 4.dp))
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
        Text("Signed in as ${profile.displayName ?: profile.username}.", color = colors.ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold)
        Text("@${profile.username} · ${profile.email}", color = colors.muted, fontFamily = Plex, fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp))
        Text("Sharing a list is not available yet. Your account is ready for it.", color = colors.muted, fontFamily = Plex, fontSize = 14.sp, modifier = Modifier.padding(top = 6.dp, bottom = 12.dp))
        AvatarPick(colors, avatar, profile.displayName ?: profile.username) { avatar = it; avatarChanged = true }
        Spacer(Modifier.height(10.dp))
        Field(displayName, { displayName = it }, "Display name, optional", colors)
        if (message.isNotBlank()) Text(message, color = colors.danger, fontFamily = Plex, modifier = Modifier.padding(top = 8.dp))
        Text(if (busy) "Saving…" else "Save profile", color = colors.ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable {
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
        Text("Sign out", color = colors.danger, fontFamily = Plex, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable {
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
        Text("Without an account, Tasko stays on this phone. Collaboration needs an account.", color = colors.muted, fontFamily = Plex, fontSize = 14.sp)
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("create" to "Create", "signin" to "Sign in").forEach { (value, label) ->
                val on = mode == value
                Text(label, color = if (on) colors.onAccent else colors.ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold, modifier = Modifier.clip(CircleShape).background(if (on) colors.ink else Color.Transparent).border(1.dp, if (on) colors.ink else colors.line, CircleShape).clickable { mode = value; message = "" }.padding(horizontal = 14.dp, vertical = 8.dp))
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
        if (message.isNotBlank()) Text(message, color = colors.danger, fontFamily = Plex, modifier = Modifier.padding(top = 8.dp))
        Text(if (busy) "Saving…" else if (mode == "create") "Create account" else "Sign in", color = colors.ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable {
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
        Text("Couldn't load this account.", color = colors.muted, fontFamily = Plex)
        Text("Sign out", color = colors.danger, fontFamily = Plex, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable {
            Prefs.clearAccount(context)
            token = ""
        }.padding(top = 8.dp))
    }
}

@Composable
internal fun PrimaryButton(text: String, colors: TaskoColors, onClick: () -> Unit) {
    Box(
        modifier = Modifier.fillMaxWidth().height(56.dp).clip(CircleShape).background(colors.accent).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = colors.onAccent, fontFamily = Plex, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
internal fun Field(value: String, onChange: (String) -> Unit, placeholder: String, colors: TaskoColors, keyboard: KeyboardType = KeyboardType.Text, secret: Boolean = false) {
    BasicTextField(
        value = value,
        onValueChange = onChange,
        singleLine = true,
        textStyle = TextStyle(color = colors.ink, fontFamily = Plex, fontSize = 18.sp),
        cursorBrush = SolidColor(colors.accent),
        visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(keyboardType = if (secret) KeyboardType.Password else keyboard, imeAction = ImeAction.Done),
        modifier = Modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(12.dp)).background(colors.bg).border(1.dp, colors.line, RoundedCornerShape(12.dp)).padding(horizontal = 14.dp),
        decorationBox = { inner ->
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.CenterStart) {
                if (value.isEmpty()) Text(placeholder, color = colors.muted, fontFamily = Plex, fontSize = 18.sp)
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
        Text(if (task == null) "New task" else "Edit task", color = colors.ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 22.sp)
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
        if (message.isNotBlank()) Text(message, color = colors.danger, fontFamily = Plex, modifier = Modifier.padding(vertical = 8.dp))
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
                Text("Delete", color = colors.danger, fontFamily = Plex, fontWeight = FontWeight.SemiBold)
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
        Text(if (habit == null) "New habit" else "Edit habit", color = colors.ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 22.sp)
        Spacer(Modifier.height(16.dp))
        Field(title, { title = it }, "What do you want to do?", colors)
        SectionLabel("Project", colors)
        Choice("Inbox", projectId == null, colors) { projectId = null }
        projects.filter { it.kind == "habit" }.sortedBy { it.position }.forEach { project ->
            Choice(project.name, projectId == project.id, colors, project.color) { projectId = project.id }
        }
        CategoryPicker(categories, categoryId, newCategory, categoryName, color, colors, { newCategory = false; categoryId = it }, { newCategory = true }, { categoryName = it }, { color = it })
        if (message.isNotBlank()) Text(message, color = colors.danger, fontFamily = Plex, modifier = Modifier.padding(vertical = 8.dp))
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
                Text("Delete", color = colors.danger, fontFamily = Plex, fontWeight = FontWeight.SemiBold)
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
private fun ManageEditor(model: TaskoModel, projects: List<Project>, categories: List<Category>, colors: TaskoColors) {
    val context = LocalContext.current
    var server by remember { mutableStateOf(Prefs.baseUrl(context)) }
    var projectName by remember { mutableStateOf("") }
    var habitGroupName by remember { mutableStateOf("") }
    var categoryName by remember { mutableStateOf("") }
    var color by remember { mutableStateOf(categoryColors.first()) }
    var message by remember { mutableStateOf("") }
    var pending by remember { mutableStateOf<Project?>(null) }
    val scope = rememberCoroutineScope()
    val openIn: (String) -> Int = { id -> model.state.rosterOpen.count { it.project?.id == id } }
    Column(Modifier.heightIn(max = 640.dp).verticalScroll(rememberScrollState()).imePadding().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 8.dp)) {
        Text("Groups", color = colors.ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 22.sp)
        Spacer(Modifier.height(8.dp))
        Text("Reorder, rename, and recolor groups here. Inbox and All stay put.", color = colors.muted, fontFamily = Plex)
        SectionLabel("Server", colors)
        Field(server, { server = it }, "http://192.168.1.10:8787", colors, KeyboardType.Uri)
        Spacer(Modifier.height(8.dp))
        PrimaryButton("Save server", colors) { scope.launch { message = model.saveServer(server).orEmpty() } }
        SectionLabel("Task groups", colors)
        val taskGroups = projects.filter { it.kind != "habit" }.sortedBy { it.position }
        taskGroups.forEachIndexed { index, project ->
            GroupLine(project, index, taskGroups.size, colors, model, { message = it }, {
                if (openIn(project.id) > 0) pending = project
                else scope.launch { message = model.deleteGroup(project.id, "none").orEmpty() }
            })
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { Field(projectName, { projectName = it }, "New task group", colors) }
            Spacer(Modifier.width(8.dp))
            Text("Add", color = colors.onAccent, fontFamily = Plex, fontWeight = FontWeight.SemiBold, modifier = Modifier.clip(CircleShape).background(colors.accent).clickable {
                scope.launch {
                    message = model.addProject(projectName, "task").orEmpty()
                    if (message.isBlank()) projectName = ""
                }
            }.padding(horizontal = 16.dp, vertical = 14.dp))
        }
        SectionLabel("Habit groups", colors)
        val habitGroups = projects.filter { it.kind == "habit" }.sortedBy { it.position }
        habitGroups.forEachIndexed { index, project ->
            GroupLine(project, index, habitGroups.size, colors, model, { message = it }, {
                val owned = model.state.rosterHabits.count { it.project?.id == project.id }
                if (owned > 0) pending = project
                else scope.launch { message = model.deleteGroup(project.id, "none").orEmpty() }
            })
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { Field(habitGroupName, { habitGroupName = it }, "New habit group", colors) }
            Spacer(Modifier.width(8.dp))
            Text("Add", color = colors.onAccent, fontFamily = Plex, fontWeight = FontWeight.SemiBold, modifier = Modifier.clip(CircleShape).background(colors.accent).clickable {
                scope.launch {
                    message = model.addProject(habitGroupName, "habit").orEmpty()
                    if (message.isBlank()) habitGroupName = ""
                }
            }.padding(horizontal = 16.dp, vertical = 14.dp))
        }
        SectionLabel("Categories", colors)
        categories.forEach { category ->
            Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
                Dot(category.color)
                Spacer(Modifier.width(8.dp))
                Text(category.name, color = colors.ink, fontFamily = Plex, modifier = Modifier.weight(1f))
                Text("Delete", color = colors.danger, fontFamily = Plex, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable { scope.launch { message = model.deleteCategory(category.id).orEmpty() } }.padding(8.dp))
            }
        }
        Field(categoryName, { categoryName = it }, "New category", colors)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            categoryColors.forEach { swatch ->
                Box(
                    Modifier.size(44.dp).clip(CircleShape).border(2.dp, if (color == swatch) colors.ink else Color.Transparent, CircleShape).clickable { color = swatch },
                    contentAlignment = Alignment.Center,
                ) { Dot(swatch) }
            }
        }
        Spacer(Modifier.height(12.dp))
        PrimaryButton("Add category", colors) {
            scope.launch {
                message = model.addCategory(categoryName, color).orEmpty()
                if (message.isBlank()) categoryName = ""
            }
        }
        if (message.isNotBlank()) Text(message, color = colors.danger, fontFamily = Plex, modifier = Modifier.padding(top = 8.dp))
        Spacer(Modifier.height(12.dp))
    }
    val target = pending
    if (target != null) {
        val habitGroup = target.kind == "habit"
        val open = if (habitGroup) model.state.rosterHabits.count { it.project?.id == target.id } else openIn(target.id)
        val noun = if (habitGroup) if (open == 1) "habit" else "habits" else if (open == 1) "task" else "tasks"
        AlertDialog(
            onDismissRequest = { pending = null },
            containerColor = colors.surface,
            title = { Text("Delete ${target.name}?", color = colors.ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold) },
            text = { Text("$open ${if (habitGroup) "" else "open "}$noun. Move them to Inbox, or delete them with the group.", color = colors.muted, fontFamily = Plex) },
            confirmButton = {
                TextButton(onClick = {
                    pending = null
                    scope.launch { message = model.deleteGroup(target.id, "none").orEmpty() }
                }) { Text("Move to Inbox", color = colors.ink, fontFamily = Plex) }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        pending = null
                        scope.launch { message = model.deleteGroup(target.id, if (habitGroup) "habits" else "tasks").orEmpty() }
                    }) { Text(if (habitGroup) "Delete habits" else "Delete tasks", color = colors.danger, fontFamily = Plex) }
                    TextButton(onClick = { pending = null }) { Text("Cancel", color = colors.muted, fontFamily = Plex) }
                }
            },
        )
    }
}

@Composable
private fun GroupLine(
    project: Project,
    index: Int,
    total: Int,
    colors: TaskoColors,
    model: TaskoModel,
    onMessage: (String) -> Unit,
    onDelete: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var name by remember(project.id, project.name) { mutableStateOf(project.name) }
    var painting by remember(project.id) { mutableStateOf(false) }
    val fill = runCatching { Color(android.graphics.Color.parseColor(project.color)) }.getOrDefault(colors.muted)
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(22.dp).clip(CircleShape).background(fill).clickable { painting = !painting })
            Spacer(Modifier.width(10.dp))
            Box(Modifier.weight(1f)) { Field(name, { name = it }, "Name", colors) }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(top = 4.dp)) {
            if (name.trim() != project.name && name.isNotBlank()) {
                Text("Save", color = colors.accent, fontFamily = Plex, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable {
                    scope.launch { onMessage(model.renameProject(project.id, name.trim()).orEmpty()) }
                }.padding(vertical = 8.dp))
            }
            Text("Up", color = if (index == 0) colors.muted else colors.ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable(enabled = index > 0) {
                scope.launch { onMessage(model.orderProjects(project.kind, moved(model, project, -1)).orEmpty()) }
            }.padding(vertical = 8.dp))
            Text("Down", color = if (index == total - 1) colors.muted else colors.ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable(enabled = index < total - 1) {
                scope.launch { onMessage(model.orderProjects(project.kind, moved(model, project, 1)).orEmpty()) }
            }.padding(vertical = 8.dp))
            Text("Delete", color = colors.danger, fontFamily = Plex, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable(onClick = onDelete).padding(vertical = 8.dp))
        }
        if (painting) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
                categoryColors.forEach { swatch ->
                    Box(
                        Modifier.size(32.dp).clip(CircleShape).border(2.dp, if (project.color.equals(swatch, true)) colors.ink else Color.Transparent, CircleShape).clickable {
                            painting = false
                            scope.launch { onMessage(model.recolorProject(project.id, swatch).orEmpty()) }
                        },
                        contentAlignment = Alignment.Center,
                    ) { Dot(swatch) }
                }
            }
        }
    }
}

private fun moved(model: TaskoModel, project: Project, delta: Int): List<String> {
    val ids = model.state.projects.filter { it.kind == project.kind }.sortedBy { it.position }.map { it.id }.toMutableList()
    val from = ids.indexOf(project.id)
    val to = from + delta
    if (from < 0 || to < 0 || to >= ids.size) return ids
    val item = ids.removeAt(from)
    ids.add(to, item)
    return ids
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DueField(dueOn: String?, colors: TaskoColors, onChange: (String?) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Text(
        if (dueOn == null) "Add a date" else dueLabel(dueOn),
        color = colors.accent,
        fontFamily = Plex,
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
    Text(text, color = colors.muted, fontFamily = Plex, fontSize = 14.sp, modifier = Modifier.padding(top = 16.dp, bottom = 4.dp))
}

private fun dueLabel(dueOn: String): String {
    val today = LocalDate.now()
    val date = runCatching { LocalDate.parse(dueOn) }.getOrNull() ?: return dueOn
    if (date == today) return "Today"
    return date.format(DateTimeFormatter.ofPattern("d MMM"))
}
