package app.tasko.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import java.util.UUID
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
internal fun InlineTaskDetails(task: TaskItem, colors: TaskoColors, tone: Color, onOpen: () -> Unit, onClose: () -> Unit) {
    val model = LocalInlineModel.current
    val scope = rememberCoroutineScope()
    var pending by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var draft by rememberSaveable(task.id) { mutableStateOf("") }
    var editing by rememberSaveable(task.id) { mutableStateOf<String?>(null) }
    var name by rememberSaveable(task.id) { mutableStateOf("") }
    var menu by remember { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxWidth().padding(start = 13.dp, end = 13.dp, bottom = 10.dp)) {
        if (!task.notes.isNullOrBlank()) Text(task.notes, color = colors.muted, fontFamily = Plex, fontSize = 12.sp, lineHeight = 18.sp)
        if (task.subtasks.isNotEmpty()) {
            val count = task.subtasks.count { it.checked }
            androidx.compose.material3.LinearProgressIndicator(progress = { count.toFloat() / task.subtasks.size }, color = tone, trackColor = tone.copy(alpha = 0.18f), modifier = Modifier.fillMaxWidth().height(3.dp).semantics { contentDescription = "$count of ${task.subtasks.size} subtasks complete" })
            task.subtasks.forEachIndexed { index, step ->
                key(step.id) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        CheckBox(step.checked, tone, onPaint(tone), label = step.title, enabled = pending == null && model != null) {
                            pending = step.id
                            scope.launch { try { message = model?.toggleTask(step.id) } finally { pending = null } }
                        }
                        Text(step.title, color = androidx.compose.ui.graphics.lerp(tone, colors.ink, 0.45f), fontFamily = Plex, fontSize = 13.sp, modifier = Modifier.weight(1f))
                        Box {
                            IconButton(enabled = model != null && pending == null, onClick = { menu = step.id }) {
                                Icon(MoreMark, "Options for ${step.title}", tint = colors.muted, modifier = Modifier.size(16.dp))
                            }
                            DropdownMenu(expanded = menu == step.id, onDismissRequest = { menu = null }) {
                                DropdownMenuItem(text = { Text("Rename") }, onClick = { name = step.title; editing = step.id; menu = null })
                                listOf(-1 to "Move up", 1 to "Move down").forEach { (offset, label) ->
                                    DropdownMenuItem(text = { Text(label) }, enabled = index + offset in task.subtasks.indices, onClick = {
                                        val ids = task.subtasks.map { it.id }.toMutableList()
                                        ids.add(index + offset, ids.removeAt(index))
                                        model?.reorderSubtasks(task.id, ids)
                                        menu = null
                                    })
                                }
                                DropdownMenuItem(text = { Text("Remove") }, onClick = { model?.removeSubtask(task.id, step.id); menu = null })
                            }
                        }
                    }
                    if (editing == step.id) SubtaskEntry(name, { name = it }, "Subtask name", "Save", colors, tone) {
                        model?.renameSubtask(task.id, step.id, name.trim())
                        editing = null
                    }
                }
            }
        }
        if (model != null) SubtaskEntry(draft, { draft = it }, "Add a subtask", "Add", colors, tone) {
            if (model.addSubtask(task.id, UUID.randomUUID().toString(), draft.trim())) {
                draft = ""
                message = null
            } else message = "Couldn't add this subtask. Try again."
        }
        if (message != null) Text(message!!, color = colors.danger, fontFamily = Plex, fontSize = 11.sp)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onClick = onOpen) { Text("Task details", color = colors.accent, fontFamily = Plex, fontSize = 11.sp) }
            TextButton(onClick = onClose) { Text("Close", color = colors.muted, fontFamily = Plex, fontSize = 11.sp) }
        }
    }
}

@Composable
private fun SubtaskEntry(value: String, onChange: (String) -> Unit, label: String, action: String, colors: TaskoColors, tone: Color, submit: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        BasicTextField(value, { if (it.length <= 200) onChange(it) }, singleLine = true,
            modifier = Modifier.weight(1f).semantics { contentDescription = label },
            textStyle = TextStyle(color = colors.ink, fontFamily = Plex, fontSize = 14.sp),
            cursorBrush = SolidColor(tone), keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { if (value.isNotBlank()) submit() }),
            decorationBox = { inner ->
                Box(Modifier.fillMaxWidth().background(colors.sunken, RoundedCornerShape(8.dp)).padding(10.dp)) {
                    if (value.isEmpty()) Text(label, color = colors.muted, fontFamily = Plex, fontSize = 14.sp)
                    inner()
                }
            })
        TextButton(enabled = value.isNotBlank(), onClick = submit) { Text(action, color = if (value.isBlank()) colors.muted else androidx.compose.ui.graphics.lerp(tone, colors.ink, 0.35f)) }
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
        Text("Your check-ins", color = colors.muted, fontFamily = Plex, fontSize = 11.sp)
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
    BoxWithConstraints(Modifier.width(122.dp).clip(RoundedCornerShape(14.dp)).background(colors.sunken).padding(4.dp)) {
        val half = maxWidth / 2
        val offset by animateDpAsState(if (habits) half else 0.dp, tween(if (reduce) 0 else 320, easing = FastOutSlowInEasing), label = "work mode pill")
        Box(Modifier.offset(x = offset).width(half).height(34.dp).clip(RoundedCornerShape(11.dp)).background(colors.surface))
        Row(Modifier.fillMaxWidth()) {
            listOf("Tasks" to !habits, "Habits" to habits).forEach { (label, active) ->
                Row(Modifier.weight(1f).height(34.dp).clip(RoundedCornerShape(11.dp)).semantics { selected = active }.clickable(interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null, role = Role.Tab, onClick = if (label == "Tasks") onTasks else onHabits), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    val ink = if (active) colors.accent else colors.muted
                    Text(label, color = ink, fontFamily = Plex, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp)
                }
            }
        }
    }
}
