package app.tasko.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.tasko.data.Api
import app.tasko.data.HabitItem
import app.tasko.data.TaskItem
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

internal val LocalInlineModel = staticCompositionLocalOf<TaskoModel?> { null }

internal fun timeLabel(time: String): String = runCatching { LocalTime.parse(time).format(DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault())) }.getOrDefault(time)

@Composable
internal fun InlineTaskDetails(task: TaskItem, colors: TaskoColors, onOpen: () -> Unit, onClose: () -> Unit) {
    val model = LocalInlineModel.current
    val scope = rememberCoroutineScope()
    var pending by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxWidth().padding(start = 13.dp, end = 13.dp, bottom = 10.dp)) {
        Text(task.project?.name ?: "Inbox", color = colors.muted, fontFamily = Plex, fontSize = 11.sp, modifier = Modifier.padding(top = 8.dp, bottom = 8.dp))
        if (!task.notes.isNullOrBlank()) Text(task.notes, color = colors.muted, fontFamily = Plex, fontSize = 12.sp, lineHeight = 18.sp)
        if (task.subtasks.isNotEmpty()) {
            val count = task.subtasks.count { it.checked }
            androidx.compose.material3.LinearProgressIndicator(progress = { count.toFloat() / task.subtasks.size }, color = colors.accent, trackColor = colors.line, modifier = Modifier.fillMaxWidth().height(3.dp).semantics { contentDescription = "$count of ${task.subtasks.size} subtasks complete" })
            task.subtasks.forEach { step ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = step.checked, enabled = pending == null && model != null, onCheckedChange = {
                        pending = step.id; message = null
                        scope.launch { try { message = model?.toggleTask(step.id) } finally { pending = null } }
                    }, colors = CheckboxDefaults.colors(checkedColor = colors.accent, uncheckedColor = colors.muted))
                    Text(step.title, color = colors.ink, fontFamily = Plex, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.weight(1f))
                }
            }
        }
        if (message != null) Text(message!!, color = colors.danger, fontFamily = Plex, fontSize = 11.sp)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onClick = onOpen) { Text("Task details", color = colors.accent, fontFamily = Plex, fontSize = 11.sp) }
            TextButton(onClick = onClose) { Text("Close", color = colors.muted, fontFamily = Plex, fontSize = 11.sp) }
        }
    }
}

@Composable
internal fun InlineHabitDetails(habit: HabitItem, colors: TaskoColors, onOpen: () -> Unit, onClose: () -> Unit) {
    val model = LocalInlineModel.current
    var days by remember(habit.id) { mutableStateOf<List<String>?>(null) }
    var error by remember(habit.id) { mutableStateOf(false) }
    var retry by remember { mutableIntStateOf(0) }
    LaunchedEffect(habit.id, habit.total, habit.checked, retry) {
        error = false
        try { days = model?.habitMarks(habit.id); if (days == null) error = true }
        catch (exception: Exception) { if (exception is CancellationException) throw exception; error = true }
    }
    val today = LocalDate.parse(Api.deviceToday())
    val start = today.minusDays((today.dayOfWeek.value - 1).toLong())
    Column(Modifier.fillMaxWidth().padding(horizontal = 13.dp, vertical = 8.dp)) {
        Text("${habit.project?.name ?: "Inbox"} · Your check-ins", color = colors.muted, fontFamily = Plex, fontSize = 11.sp)
        if (habit.doneWhen == "everyone" && habit.checked && !habit.doneToday) Text("You've checked in. Waiting for the rest of the group.", color = colors.muted, fontFamily = Plex, fontSize = 12.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 8.dp))
        if (error) Row(verticalAlignment = Alignment.CenterVertically) {
            Text("History unavailable offline.", color = colors.muted, fontFamily = Plex, fontSize = 11.sp, modifier = Modifier.weight(1f))
            TextButton(onClick = { retry++ }) { Text("Retry", color = colors.accent) }
        } else if (days == null) Text("Loading your history…", color = colors.muted, fontSize = 11.sp, modifier = Modifier.padding(vertical = 12.dp))
        else Row(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            (0..6).forEach { index ->
                val date = start.plusDays(index.toLong()); val checked = date.toString() in days.orEmpty()
                Column(Modifier.weight(1f).semantics { contentDescription = "$date, " + if (checked) "checked in" else if (date > today) "upcoming" else "no check-in" }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(date.dayOfWeek.getDisplayName(java.time.format.TextStyle.NARROW, Locale.getDefault()), color = colors.muted, fontSize = 9.sp, lineHeight = 12.sp)
                    Box(Modifier.size(24.dp).background(if (checked) colors.accent.copy(alpha = 0.18f) else Color.Transparent, RoundedCornerShape(7.dp)).border(1.dp, if (date == today) colors.accent else colors.line, RoundedCornerShape(7.dp)), contentAlignment = Alignment.Center) {
                        if (checked) androidx.compose.material3.Icon(TasksMark, null, tint = colors.accent, modifier = Modifier.size(13.dp))
                    }
                }
            }
        }
        Text("${habit.streak} day streak · best ${habit.best}", color = colors.muted, fontFamily = Plex, fontSize = 11.sp)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onClick = onOpen) { Text("History & details", color = colors.accent, fontFamily = Plex, fontSize = 11.sp) }
            TextButton(onClick = onClose) { Text("Close", color = colors.muted, fontFamily = Plex, fontSize = 11.sp) }
        }
    }
}

@Composable
internal fun LayeredTaskoMark() {
    Box(Modifier.size(35.dp).shadow(3.dp, RoundedCornerShape(11.dp)).clip(RoundedCornerShape(11.dp)).background(Brush.linearGradient(listOf(Color(0xFF5689FF), Color(0xFF2254D5)))), contentAlignment = Alignment.Center) {
        Box(Modifier.size(21.dp, 20.dp).offset(y = (-2).dp).background(Color.White.copy(alpha = 0.5f), RoundedCornerShape(6.dp)))
        Box(Modifier.size(23.dp, 21.dp).offset(y = 2.dp).shadow(2.dp, RoundedCornerShape(6.dp)).background(Brush.linearGradient(listOf(Color.White, Color(0xFFDCE7FF))), RoundedCornerShape(6.dp)), contentAlignment = Alignment.Center) { androidx.compose.foundation.Canvas(Modifier.size(15.dp)) { val ink = Color(0xFF255FD9); drawLine(ink, androidx.compose.ui.geometry.Offset(size.width * .18f, size.height * .5f), androidx.compose.ui.geometry.Offset(size.width * .42f, size.height * .74f), 2.2.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round); drawLine(ink, androidx.compose.ui.geometry.Offset(size.width * .42f, size.height * .74f), androidx.compose.ui.geometry.Offset(size.width * .84f, size.height * .25f), 2.2.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round) } }
    }
}

@Composable
internal fun StructuredModeSwitch(habits: Boolean, colors: TaskoColors, reduce: Boolean, onTasks: () -> Unit, onHabits: () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).clip(RoundedCornerShape(14.dp)).background(colors.sunken).padding(4.dp)) {
        val half = maxWidth / 2
        val offset by animateDpAsState(if (habits) half else 0.dp, tween(if (reduce) 0 else 320, easing = FastOutSlowInEasing), label = "work mode pill")
        Box(Modifier.offset(x = offset).width(half).height(40.dp).clip(RoundedCornerShape(11.dp)).background(colors.surface))
        Row(Modifier.fillMaxWidth()) {
            listOf(Triple("Tasks", TasksMark, !habits), Triple("Habits", HabitsMark, habits)).forEach { (label, icon, active) ->
                Row(Modifier.weight(1f).height(40.dp).clip(RoundedCornerShape(11.dp)).semantics { selected = active }.clickable(role = Role.Tab, onClick = if (label == "Tasks") onTasks else onHabits), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    val ink = if (active) colors.accent else colors.muted
                    Icon(icon, null, tint = ink, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(7.dp))
                    Text(label, color = ink, fontFamily = Plex, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp)
                }
            }
        }
    }
}
