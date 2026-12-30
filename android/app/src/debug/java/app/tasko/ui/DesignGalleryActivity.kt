package app.tasko.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.tasko.data.Project
import app.tasko.data.MilestoneRef
import app.tasko.data.HabitItem
import app.tasko.data.TaskItem
import java.time.LocalDate
import kotlinx.coroutines.delay

/** Fixture state is isolated from accounts, storage, reminders and sync. */
class DesignGalleryActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { Gallery(this) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Gallery(activity: ComponentActivity) {
    var dark by remember { mutableStateOf(false) }
    var large by remember { mutableStateOf(false) }
    var reduced by remember { mutableStateOf(false) }
    var slow by remember { mutableStateOf(false) }
    var replay by remember { mutableIntStateOf(0) }
    var sheet by remember { mutableStateOf<Int?>(null) }
    val day = remember { LocalDate.now().toString() }
    val tasks = remember {
        mutableStateListOf("Pick up fresh bread", "Review the project timeline", "Book a train to York")
    }
    val checks = remember { mutableStateListOf(false, false, true) }
    var count by remember { mutableIntStateOf(1) }
    val colors = if (dark) DarkColors else LightColors
    SideEffect {
        val window = activity.window
        androidx.core.view.WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
    }
    val density = LocalDensity.current
    val reduce = reduced || prefersReducedMotion()
    val scheme = if (dark) darkColorScheme() else lightColorScheme()
    MaterialTheme(colorScheme = scheme.copy(primary = colors.accent, onPrimary = colors.onAccent,
        surface = colors.surface, onSurface = colors.ink), typography = TaskoTypography) {
        CompositionLocalProvider(
            LocalDensity provides Density(density.density, if (large) 1.6f else density.fontScale),
            LocalMotionOverride provides reduce,
            LocalCheckSpeed provides if (slow) 3 else 1,
        ) {
            Surface(color = colors.bg, contentColor = colors.ink) {
                Column(Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState())
                    .padding(vertical = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    val inset = Modifier.padding(horizontal = TaskoSize.gutter)
                    DayCanvasHeading(day, day, null, colors, reduce, inset) {}
                    var picked by remember { mutableStateOf(6) }
                    Row(inset.fillMaxWidth().height((56 * LocalDensity.current.fontScale).dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        listOf(0f, 0f, 1f, 2f, 3f, 4f, checks.count { it }.toFloat()).forEachIndexed { index, amount ->
                            val total = when (index) { 0 -> 0; 6 -> 3; else -> 4 }
                            WeekDay(LocalDate.parse(day).minusDays(6L - index).toString(), picked == index, index == 6,
                                DateProgress(total, amount, index == 2), colors.accent, colors.onAccent, colors, reduce) { picked = index }
                        }
                    }
                    val schedule = listOf("07:00", "08:30", "10:00", "12:30", "14:30", "16:00", "19:00", null)
                        .mapIndexed { i, time -> AgendaEntry(day, task = TaskItem("agenda-$i",
                            if (i == 4) "Review project plans" else "Activity ${i + 1}", day, done = i < 3,
                            project = null, category = null, remindAt = time)) }
                    Box(inset) { DayStrip(schedule, 840, agendaSummary(schedule, 840), colors, true, {}) {} }
                    HeaderProgress(listOf(MeterBand("inbox", "Inbox", null, checks.count { it }, tasks.size)),
                        emptyList(), colors, colors.task, reduce)
                    Column(inset, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        tasks.forEachIndexed { i, title ->
                            val task = TaskItem("sample-$i", title, day, done = checks[i],
                                project = when (i) {
                                    1 -> Project("studio", "Studio", color = "#B3562F")
                                    2 -> Project("home", "Home", color = "#FFFFCB")
                                    else -> null
                                },
                                milestone = if (i == 1) MilestoneRef("review", "Design review") else null,
                                remindAt = if (i == 1) "14:30" else null,
                                category = null, priority = if (i == 1) 2 else 0)
                            TaskCard(task, colors, true, false, onToggle = { checks[i] = !checks[i] },
                                onPostpone = { sheet = i }, onWontDo = { sheet = i }, onOpen = { sheet = i })
                        }
                    }
                    Text("Daily habits", inset, style = TaskoTypography.titleMedium)
                    HabitCard(HabitItem("walk", "Take a walk", count == 2, project = null, category = null,
                        streak = 6, repeat = "daily:2", countToday = count), colors, true, false,
                        onToggle = { count = (count + 1) % 3 }, modifier = inset, onWontDo = {}, onOpen = { count = 0 })
                    var tab by remember { mutableStateOf("tasks") }
                    Box(inset) {
                        StructuredModeSwitch(tab, colors, reduce, app.tasko.data.Prefs.NAV_ITEMS, { tab = "tasks" }, { tab = "projects" }, { tab = "habits" }, { tab = "day" })
                    }
                    var dayFilter by remember { mutableStateOf("All") }
                    Box(inset) {
                        DayFilterTabs(listOf("All", "Tasks", "Habits"), dayFilter, colors, reduce) { dayFilter = it }
                    }
                    HorizontalDivider(inset, color = colors.line)
                    Text("Design gallery", inset, style = TaskoTypography.titleMedium)
                    FlowRow(inset, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(dark, { dark = !dark }, { Text("Dark") })
                        FilterChip(large, { large = !large }, { Text("Large type") })
                        FilterChip(reduced, { reduced = !reduced }, { Text("Reduce motion") })
                        FilterChip(slow, { slow = !slow }, { Text("Slow check") })
                    }
                    Row(inset, verticalAlignment = Alignment.CenterVertically) {
                        CheckBox(true, colors.task, colors.onTask, "Waiting for others", waiting = true, enabled = false) {}
                        CheckBox(false, colors.task, colors.onTask, "Subtasks", segments = listOf(true, false, true),
                            progressLabel = "subtasks complete", enabled = false) {}
                        val input = remember { CompletionInput() }
                        var sample by remember { mutableStateOf(false) }
                        LaunchedEffect(replay) {
                            if (replay > 0) {
                                sample = false
                                delay(if (slow) 650 else 250)
                                input.mark()
                                sample = true
                            }
                        }
                        CheckBox(sample, colors.complete, onPaint(colors.complete), "Sample", input = input) { sample = !sample }
                        TextButton({ replay++ }) { Text("Replay") }
                    }
                    Column(inset) {
                        Text("Project icons", style = TaskoTypography.titleMedium)
                        ProjectFace.entries.forEach { face ->
                            Text(face.name, style = TaskoTypography.bodySmall, color = colors.muted)
                            GroupHeading("Studio", "#BA542B", 2, colors, icon = "work", face = face)
                            GroupHeading("Home", "#16815C", 3, colors, icon = "home", checked = 1, face = face)
                        }
                        WelcomeCheck(colors)
                    }
                    Text("Tap a title to edit. Swipe a row to try its actions. Changes stay in this preview.",
                        inset, color = colors.muted, style = TaskoTypography.bodyMedium)
                }
            }
            AnimatedSheet(sheet, colors, { sheet = null }) { index ->
                var draft by remember(index) { mutableStateOf(tasks[index]) }
                Column(Modifier.padding(20.dp).imePadding(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text("Edit task", style = TaskoTypography.headlineMedium, color = colors.ink)
                    Field(draft, { draft = it }, "Task title", colors)
                    PrimaryButton("Save changes", colors) {
                        if (draft.isNotBlank()) {
                            tasks[index] = draft.trim()
                            sheet = null
                        }
                    }
                }
            }
        }
    }
}
