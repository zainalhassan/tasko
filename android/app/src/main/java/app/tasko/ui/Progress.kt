package app.tasko.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.tasko.data.StatsPayload
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ProgressScreen(model: TaskoModel, colors: TaskoColors, onBack: () -> Unit, onHabit: (String) -> Unit, onNavigate: (String) -> Unit) {
    var period by remember { mutableStateOf("week") }
    var data by remember { mutableStateOf<StatsPayload?>(null) }
    var loading by remember { mutableStateOf(true) }
    var retry by remember { mutableIntStateOf(0) }
    var selectedNote by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(period, retry) { loading = true; selectedNote = null; data = model.stats(period); loading = false }
    val payload = data
    Column(Modifier.fillMaxSize().background(colors.bg).statusBarsPadding().edgeBack(onBack = onBack)) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onBack) { Text("Back", color = colors.accent, fontFamily = Plex) }
                Spacer(Modifier.weight(1f)); Icon(ProgressMark, null, tint = colors.muted, modifier = Modifier.size(21.dp))
            }
            Text("Your progress", color = colors.ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 27.sp, letterSpacing = (-0.5).sp)
            Text("Small steps. A week of progress.", color = colors.muted, fontFamily = Plex, fontSize = 13.sp, modifier = Modifier.padding(top = 5.dp, bottom = 16.dp))
            Row(Modifier.fillMaxWidth().background(colors.sunken, RoundedCornerShape(10.dp)).padding(3.dp)) {
                listOf("week" to "This week", "month" to "30 days", "all" to "All time").forEach { (id, label) ->
                    TextButton(onClick = { period = id }, modifier = Modifier.weight(1f).heightIn(min = 48.dp).background(if (period == id) colors.surface else Color.Transparent, RoundedCornerShape(8.dp)).semantics { selected = period == id }) {
                        Text(label, color = if (period == id) colors.accent else colors.muted, fontFamily = Plex, fontSize = 12.sp)
                    }
                }
            }
            Spacer(Modifier.height(18.dp))
            when {
                loading -> Column(verticalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.semantics { contentDescription = "Loading progress"; liveRegion = LiveRegionMode.Polite }) {
                    repeat(2) { Box(Modifier.fillMaxWidth().height(170.dp).background(colors.sunken, RoundedCornerShape(12.dp))) }
                }
                payload == null -> Column(Modifier.paper(colors).padding(18.dp)) {
                    Text("Couldn't load your progress. Your tasks and habits are safe.", color = colors.muted, fontFamily = Plex)
                    TextButton(onClick = { retry++ }) { Text("Retry") }
                }
                period == "all" && payload.period != "all" -> Text("All-time progress needs the updated Tasko server. Recent history is available under This week and 30 days.", color = colors.muted, fontFamily = Plex)
                else -> {
                    val today = LocalDate.parse(payload.today)
                    val monday = today.minusDays((today.dayOfWeek.value - 1).toLong())
                    val since = when (period) { "week" -> monday; "month" -> today.minusDays(29); else -> payload.days.firstOrNull()?.day?.let(LocalDate::parse) ?: today }
                    val habitCounts = payload.habits.flatMap { it.days }.filter { it <= payload.today }.groupingBy { it }.eachCount()
                    val taskCounts = payload.days.associate { it.day to it.count }
                    val tasks = payload.days.filter { it.day >= since.toString() && it.day <= payload.today }.sumOf { it.count }
                    val habits = habitCounts.filter { it.key >= since.toString() }.values.sum()
                    val buckets = if (period == "all") payload.days.groupBy { it.day.take(7) }.entries.toList().takeLast(12).map { (month, days) ->
                        ProgressBucket(month, LocalDate.parse("$month-01").format(DateTimeFormatter.ofPattern("MMM", Locale.getDefault())), days.sumOf { it.count }, days.sumOf { habitCounts[it.day] ?: 0 }, false)
                    } else (0 until if (period == "week") 7 else 30).map { index ->
                        val date = since.plusDays(index.toLong())
                        ProgressBucket(date.toString(), if (period == "week") date.dayOfWeek.name.take(1) else if (index % 5 == 0 || index == 29) date.dayOfMonth.toString() else "", taskCounts[date.toString()] ?: 0, habitCounts[date.toString()] ?: 0, date > today)
                    }
                    if (payload.period.isBlank()) Text("Update your server for the latest personal progress calculations.", color = colors.muted, fontFamily = Plex, fontSize = 12.sp, modifier = Modifier.padding(bottom = 12.dp))
                    ProgressPanel(colors) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(if (period == "week") "Your week" else if (period == "month") "Last 30 days" else "Your activity", color = colors.ink, fontFamily = Plex, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            Text("${tasks + habits} actions", color = colors.muted, fontFamily = Plex, fontSize = 10.sp)
                        }
                        Row(Modifier.fillMaxWidth().padding(top = 20.dp, bottom = 18.dp), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                            ProgressTotal("Tasks", tasks, "checked off", colors, Modifier.weight(1f))
                            ProgressTotal("Habits", habits, "personal check-ins", colors, Modifier.weight(1f))
                        }
                        val max = buckets.maxOfOrNull { it.tasks + it.habits }?.coerceAtLeast(1) ?: 1
                        Row(Modifier.fillMaxWidth().height(136.dp), horizontalArrangement = Arrangement.spacedBy(if (buckets.size > 12) 2.dp else 7.dp), verticalAlignment = Alignment.Bottom) {
                            buckets.forEach { bucket ->
                                Column(Modifier.weight(1f).height(136.dp).semantics { contentDescription = "${bucket.key}: ${bucket.tasks} task check-offs, ${bucket.habits} habit check-ins" }
                                    .clickable(enabled = !bucket.future, role = Role.Button) { selectedNote = "${bucket.key}: ${bucket.tasks} task check-offs · ${bucket.habits} habit check-ins" }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                                    Column(Modifier.height(108.dp).fillMaxWidth(), verticalArrangement = Arrangement.Bottom, horizontalAlignment = Alignment.CenterHorizontally) {
                                        if (bucket.tasks > 0) Box(Modifier.widthIn(max = 27.dp).fillMaxWidth().height((bucket.tasks * 100f / max).dp).background(colors.accent, RoundedCornerShape(3.dp)))
                                        if (bucket.tasks > 0 && bucket.habits > 0) Spacer(Modifier.height(2.dp))
                                        if (bucket.habits > 0) Box(Modifier.widthIn(max = 27.dp).fillMaxWidth().height((bucket.habits * 100f / max).dp).background(colors.accent.copy(alpha = 0.4f), RoundedCornerShape(3.dp)))
                                        if (bucket.tasks + bucket.habits == 0) Box(Modifier.fillMaxWidth().height(2.dp).background(colors.line))
                                    }
                                    Text(bucket.label, color = if (bucket.future) colors.faint else colors.muted, fontFamily = Plex, fontSize = 10.sp, modifier = Modifier.padding(top = 8.dp))
                                }
                            }
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.padding(top = 14.dp)) {
                            ProgressKey("Tasks checked off", colors.accent, colors)
                            ProgressKey("Habit check-ins", colors.accent.copy(alpha = 0.4f), colors)
                        }
                        Text(selectedNote ?: if (tasks + habits == 0) "Every check-in is a start. Your activity will appear here." else if (period == "all") "Chart shows up to the last 12 months; totals include all available history." else "Select a day to explore your activity.", color = colors.muted, fontFamily = Plex, fontSize = 11.sp, modifier = Modifier.padding(top = 12.dp).semantics { liveRegion = LiveRegionMode.Polite })
                    }
                    Spacer(Modifier.height(16.dp))
                    val best = payload.habits.filter { it.streak > 0 && !it.archived }.sortedWith(compareBy<app.tasko.data.HabitStats> { it.best + 1 - it.streak }.thenByDescending { it.streak }).firstOrNull()
                    val light = colors.ink.red < 0.5f
                    val goldInk = if (light) Color(0xFF70521E) else Color(0xFFF3D69A)
                    val goldLine = if (light) Color(0xFFE5C98D) else Color(0xFF75603C)
                    Column(Modifier.fillMaxWidth().background(if (light) Color(0xFFFFF9E9) else Color(0xFF30291C), RoundedCornerShape(12.dp)).border(1.dp, goldLine, RoundedCornerShape(12.dp)).padding(17.dp)) {
                        val remaining = best?.let { (it.best + 1 - it.streak).coerceAtLeast(1) } ?: 0
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Icon(habitIcon("sun").mark, null, tint = goldInk, modifier = Modifier.size(25.dp))
                            Column(Modifier.weight(1f)) {
                                Text(if (best == null) "Your next streak starts here" else if (remaining == 1) "One check-in from a new best" else "$remaining check-ins from a new best", color = goldInk, fontFamily = Plex, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                                Text(best?.title ?: "Check in on your next scheduled habit to begin.", color = goldInk, fontFamily = Plex, fontSize = 12.sp, modifier = Modifier.padding(top = 5.dp))
                            }
                        }
                        if (best != null) {
                            val slots = (best.best + 1).coerceAtMost(9)
                            Row(Modifier.fillMaxWidth().padding(top = 20.dp).semantics { contentDescription = "${best.streak} consecutive scheduled check-ins; personal best ${best.best}" }, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                repeat(slots) { index ->
                                    val checked = index < (best.streak.toFloat() / (best.best + 1) * slots).toInt()
                                    Box(Modifier.weight(1f).height(30.dp).background(if (checked) goldLine else Color.Transparent, RoundedCornerShape(5.dp)).border(1.dp, goldLine, RoundedCornerShape(5.dp)), contentAlignment = Alignment.Center) {
                                        if (checked) Icon(TasksMark, null, tint = goldInk, modifier = Modifier.size(14.dp))
                                        else if (index == slots - 1) Text("${best.best + 1}", color = goldInk, fontFamily = Plex, fontSize = 11.sp)
                                    }
                                }
                            }
                            Text("${best.streak} consecutive check-ins · Personal best: ${best.best}", color = goldInk, fontFamily = Plex, fontSize = 11.sp, modifier = Modifier.padding(top = 12.dp))
                        }
                        TextButton(onClick = { if (best != null) onHabit(best.id) else onNavigate("habits") }, modifier = Modifier.heightIn(min = 48.dp)) { Text(if (best == null) "Go to Habits" else "Open habit", color = goldInk) }
                    }
                    Spacer(Modifier.height(16.dp))
                    ProgressPanel(colors) {
                        Row(Modifier.fillMaxWidth()) {
                            Text("Habit activity", color = colors.ink, fontFamily = Plex, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            Text("Last 12 weeks", color = colors.muted, fontFamily = Plex, fontSize = 11.sp)
                        }
                        val start = monday.minusWeeks(11)
                        val maxHeat = habitCounts.values.maxOrNull()?.coerceAtLeast(1) ?: 1
                        Row(Modifier.fillMaxWidth().padding(top = 18.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            repeat(12) { week ->
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    repeat(7) { offset ->
                                        val date = start.plusDays((week * 7 + offset).toLong())
                                        val count = habitCounts[date.toString()] ?: 0
                                        Box(Modifier.fillMaxWidth().aspectRatio(1f).background(if (count == 0 || date > today) colors.sunken else colors.accent.copy(alpha = 0.25f + 0.75f * count / maxHeat), RoundedCornerShape(3.dp)).semantics { contentDescription = "$date: $count habit check-ins" })
                                    }
                                }
                            }
                        }
                        Text("Your own check-ins. Unscheduled days aren't treated as missed goals.", color = colors.muted, fontFamily = Plex, fontSize = 11.sp, modifier = Modifier.padding(top = 13.dp))
                    }
                    Text("Keep the rhythm", color = colors.ink, fontFamily = Plex, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 24.dp))
                    Text("Return to today's routines whenever you're ready. Shared group completion stays separate from your personal check-ins.", color = colors.muted, fontFamily = Plex, fontSize = 12.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 6.dp))
                    TextButton(onClick = { onNavigate("habits") }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Open habits", color = colors.accent) }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
        NavigationBar(containerColor = colors.surface, tonalElevation = 0.dp, windowInsets = WindowInsets(0, 0, 0, 0), modifier = Modifier.navigationBarsPadding()) {
            listOf(Triple("tasks", "Tasks", TasksMark), Triple("habits", "Habits", HabitsMark), Triple("upcoming", "Upcoming", CalendarMark), Triple("progress", "Progress", ProgressMark)).forEach { (id, label, icon) ->
                NavigationBarItem(selected = id == "progress", onClick = { if (id != "progress") onNavigate(id) }, icon = { Icon(icon, label, modifier = Modifier.size(21.dp)) }, label = { Text(label, fontSize = 11.sp, fontFamily = Plex) })
            }
        }
    }
}

private data class ProgressBucket(val key: String, val label: String, val tasks: Int, val habits: Int, val future: Boolean)

@Composable
private fun ProgressPanel(colors: TaskoColors, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().paper(colors, radius = 12.dp).padding(17.dp), content = content)
}
@Composable
private fun ProgressTotal(label: String, count: Int, caption: String, colors: TaskoColors, modifier: Modifier) {
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Icon(if (label == "Tasks") TasksMark else HabitsMark, null, tint = colors.muted, modifier = Modifier.size(15.dp))
            Text(label, color = colors.muted, fontFamily = Plex, fontSize = 12.sp)
        }
        Text(count.toString(), color = colors.ink, fontFamily = Plex, fontSize = 32.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 6.dp))
        Text(caption, color = colors.muted, fontFamily = Plex, fontSize = 11.sp)
    }
}
@Composable
private fun ProgressKey(label: String, fill: Color, colors: TaskoColors) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(Modifier.size(6.dp).background(fill, RoundedCornerShape(2.dp)))
        Text(label, color = colors.muted, fontFamily = Plex, fontSize = 10.sp)
    }
}
