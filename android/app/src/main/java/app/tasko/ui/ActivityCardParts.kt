package app.tasko.ui

import androidx.compose.animation.core.*
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.zIndex
import sh.calvin.reorderable.ReorderableColumn
import sh.calvin.reorderable.ReorderableItem
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import java.util.UUID
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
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
import app.tasko.data.Prefs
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
    val typingHost = LocalInlineTyping.current
    var rows by remember(task.id) { mutableStateOf(task.subtasks) }
    LaunchedEffect(task.subtasks) { rows = task.subtasks }
    val view = LocalView.current
    Column(Modifier.fillMaxWidth().padding(start = 13.dp, end = 13.dp, bottom = 10.dp)) {
        if (!task.notes.isNullOrBlank()) Text(task.notes, color = colors.muted, fontFamily = TaskoFont, fontSize = 12.sp, lineHeight = 18.sp)
        if (task.subtasks.isNotEmpty()) {
            val count = task.subtasks.count { it.checked }
            androidx.compose.material3.LinearProgressIndicator(progress = { count.toFloat() / task.subtasks.size }, color = tone, trackColor = tone.copy(alpha = 0.18f), modifier = Modifier.fillMaxWidth().height(3.dp).semantics { contentDescription = "$count of ${task.subtasks.size} subtasks complete" })
            ReorderableColumn(
                list = rows,
                onSettle = { from, to ->
                    if (from != to) {
                        rows = rows.toMutableList().apply { add(to, removeAt(from)) }
                        model?.reorderSubtasks(task.id, rows.map { it.id })
                    }
                },
                onMove = { view.pulse(android.view.HapticFeedbackConstants.CLOCK_TICK) },
                modifier = Modifier.fillMaxWidth(),
            ) { index, step, dragging ->
                key(step.id) {
                    ReorderableItem {
                    SubtaskSwipeDelete(colors, enabled = model != null && pending == null && !dragging,
                        modifier = Modifier.zIndex(if (dragging) 1f else 0f),
                        onDelete = {
                            if (editing == step.id) editing = null
                            rows = rows.filterNot { it.id == step.id }
                            model?.removeSubtask(task.id, step.id)
                        }) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        CheckBox(step.checked, tone, onPaint(tone), label = step.title, enabled = pending == null && model != null) {
                            pending = step.id
                            scope.launch { try { message = model?.toggleTask(step.id) } finally { pending = null } }
                        }
                        Text(step.title, color = androidx.compose.ui.graphics.lerp(tone, colors.ink, 0.45f), fontFamily = TaskoFont, fontSize = 13.sp,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                .clickable(enabled = model != null && pending == null, role = Role.Button, onClickLabel = "Edit ${step.title}") {
                                    if (typingHost != null) typingHost(InlineTypingSession(task.title, "Subtask name", "Save", step.title, {}, { title ->
                                        model?.renameSubtask(task.id, step.id, title)
                                        true
                                    })) else { name = step.title; editing = step.id }
                                }.semantics {
                                    customActions = buildList {
                                        listOf(-1 to "Move up", 1 to "Move down").forEach { (offset, label) ->
                                            if (model != null && index + offset in rows.indices) add(CustomAccessibilityAction(label) {
                                                val ids = rows.map { it.id }.toMutableList()
                                                ids.add(index + offset, ids.removeAt(index))
                                                model.reorderSubtasks(task.id, ids)
                                                true
                                            })
                                        }
                                        if (model != null) add(CustomAccessibilityAction("Delete subtask") { model.removeSubtask(task.id, step.id); true })
                                    }
                                }.padding(vertical = 14.dp))
                        Box(Modifier.size(48.dp).longPressDraggableHandle(
                            enabled = model != null && pending == null && rows.size > 1,
                            onDragStarted = { view.pulse(android.view.HapticFeedbackConstants.LONG_PRESS) },
                            onDragStopped = { view.pulse(android.view.HapticFeedbackConstants.CONFIRM) },
                        ).semantics { contentDescription = "Hold to reorder ${step.title}" }, contentAlignment = Alignment.Center) {
                            Icon(GripMark, null, tint = colors.muted, modifier = Modifier.size(18.dp))
                        }
                    }
                    }
                    }
                    if (editing == step.id) SubtaskEntry(name, { name = it }, "Subtask name", "Save", task.title, colors, tone) { title ->
                        model?.renameSubtask(task.id, step.id, title)
                        editing = null
                        true
                    }
                }
            }
        }
        if (model != null) SubtaskEntry(draft, { draft = it }, "Add a subtask", "Add", task.title, colors, tone) { title ->
            if (model.addSubtask(task.id, UUID.randomUUID().toString(), title)) {
                draft = ""
                message = null
                true
            } else { message = "Couldn't add this subtask. Try again."; false }
        }
        if (message != null) Text(message!!, color = colors.danger, fontFamily = TaskoFont, fontSize = 11.sp)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onClick = onOpen) { Text("Task details", color = colors.accent, fontFamily = TaskoFont, fontSize = 11.sp) }
            TextButton(onClick = onClose) { Text("Close", color = colors.muted, fontFamily = TaskoFont, fontSize = 11.sp) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SubtaskSwipeDelete(colors: TaskoColors, enabled: Boolean, modifier: Modifier = Modifier, onDelete: () -> Unit, content: @Composable () -> Unit) {
    val state = rememberSwipeToDismissBoxState(positionalThreshold = { width -> width * 0.5f })
    val delete by rememberUpdatedState(onDelete)
    val view = LocalView.current
    LaunchedEffect(state.targetValue) {
        if (state.targetValue != SwipeToDismissBoxValue.Settled) {
            view.pulse(android.view.HapticFeedbackConstants.CLOCK_TICK)
        }
    }
    LaunchedEffect(state.currentValue) {
        if (state.currentValue == SwipeToDismissBoxValue.EndToStart) {
            view.pulse(android.view.HapticFeedbackConstants.CONFIRM)
            delete()
        }
    }
    SwipeToDismissBox(state = state, modifier = modifier,
        enableDismissFromStartToEnd = false, enableDismissFromEndToStart = enabled, gesturesEnabled = enabled,
        backgroundContent = {
            if (state.targetValue != SwipeToDismissBoxValue.Settled || state.dismissDirection != SwipeToDismissBoxValue.Settled) {
                Box(Modifier.fillMaxSize().clip(RoundedCornerShape(24.dp)).background(colors.danger.copy(alpha = 0.15f)).padding(horizontal = 16.dp), contentAlignment = Alignment.CenterEnd) {
                    Text("Delete", color = colors.danger, fontFamily = TaskoFont, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }) {
        Box(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(colors.card, lerp(colors.card, colors.bg, 0.35f))))) { content() }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SubtaskEntry(value: String, onChange: (String) -> Unit, label: String, action: String, parentTitle: String, colors: TaskoColors, tone: Color, submit: (String) -> Boolean) {
    val host = LocalInlineTyping.current
    val latestSubmit = rememberUpdatedState(submit)
    val latestChange = rememberUpdatedState(onChange)
    if (host != null) {
        val shape = RoundedCornerShape(14.dp)
        val ink = androidx.compose.ui.graphics.lerp(tone, colors.ink, 0.35f)
        Row(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 4.dp).heightIn(min = 60.dp)
            .clip(shape).background(Brush.horizontalGradient(listOf(
                androidx.compose.ui.graphics.lerp(colors.card, tone, 0.12f),
                androidx.compose.ui.graphics.lerp(colors.card, tone, 0.03f),
            ))).clip(shape)
            .clickable(role = Role.Button, onClickLabel = label) {
                host(InlineTypingSession(parentTitle, label, action, value,
                    { latestChange.value(it) }, { latestSubmit.value(it) }))
            }.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(36.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.size(28.dp).offset(x = 3.dp, y = 3.dp).background(tone.copy(alpha = 0.20f), RoundedCornerShape(9.dp)))
                Box(Modifier.size(28.dp).offset(x = (-2).dp, y = (-2).dp).background(ink, RoundedCornerShape(9.dp)), contentAlignment = Alignment.Center) {
                    Icon(AddStepMark, null, tint = onPaint(ink), modifier = Modifier.size(17.dp))
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(if (action == "Save") "Edit subtask" else if (value.isNotBlank()) "Continue subtask" else "Add subtask", color = ink, fontFamily = TaskoFont, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                if (value.isNotBlank()) Text(value, color = colors.muted, fontFamily = TaskoFont, fontSize = 11.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            }
            androidx.compose.foundation.Canvas(Modifier.size(18.dp)) {
                val stroke = 1.7.dp.toPx()
                drawLine(ink, androidx.compose.ui.geometry.Offset(size.width * 0.2f, size.height * 0.5f), androidx.compose.ui.geometry.Offset(size.width * 0.8f, size.height * 0.5f), stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round)
                drawLine(ink, androidx.compose.ui.geometry.Offset(size.width * 0.55f, size.height * 0.25f), androidx.compose.ui.geometry.Offset(size.width * 0.8f, size.height * 0.5f), stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round)
                drawLine(ink, androidx.compose.ui.geometry.Offset(size.width * 0.55f, size.height * 0.75f), androidx.compose.ui.geometry.Offset(size.width * 0.8f, size.height * 0.5f), stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round)
            }
        }
        return
    }
    val requester = remember { BringIntoViewRequester() }
    var focused by remember { mutableStateOf(false) }
    val keyboardHeight = WindowInsets.ime.getBottom(LocalDensity.current)
    LaunchedEffect(focused, keyboardHeight, value) {
        if (focused) {
            androidx.compose.runtime.withFrameNanos { }
            requester.bringIntoView()
        }
    }
    fun save() {
        if (value.isNotBlank()) submit(value.trim())
    }
    Row(Modifier.fillMaxWidth().bringIntoViewRequester(requester).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        BasicTextField(value, { if (it.length <= 200) onChange(it) }, singleLine = true,
            modifier = Modifier.weight(1f).onFocusChanged { focused = it.isFocused }.semantics { contentDescription = label },
            textStyle = TextStyle(color = colors.ink, fontFamily = TaskoFont, fontSize = 14.sp),
            cursorBrush = SolidColor(tone),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { save() }),
            decorationBox = { inner ->
                Box(Modifier.fillMaxWidth().background(colors.sunken, RoundedCornerShape(8.dp)).padding(12.dp)) {
                    if (value.isEmpty()) Text(label, color = colors.muted, fontFamily = TaskoFont, fontSize = 14.sp)
                    inner()
                }
            })
        TextButton(enabled = value.isNotBlank(), onClick = { save() }) { Text(action, color = if (value.isBlank()) colors.muted else tone) }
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
        Text("Your check-ins", color = colors.muted, fontFamily = TaskoFont, fontSize = 11.sp)
        if (habit.doneWhen == "everyone" && habit.checked && !habit.doneToday) Text("You've checked in. Waiting for the rest of the group.", color = colors.muted, fontFamily = TaskoFont, fontSize = 12.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 8.dp))
        if (error) Row(verticalAlignment = Alignment.CenterVertically) {
            Text("History unavailable offline.", color = colors.muted, fontFamily = TaskoFont, fontSize = 11.sp, modifier = Modifier.weight(1f))
            TextButton(onClick = { retry++ }) { Text("Retry", color = colors.accent) }
        } else if (days == null) Text("Loading your history…", color = colors.muted, fontSize = 11.sp, modifier = Modifier.padding(vertical = 12.dp))
        else Row(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            (0..6).forEach { index ->
                val date = start.plusDays(index.toLong()); val checked = date.toString() in days.orEmpty()
                val scheduled = app.tasko.data.occursOn(habit.repeat, date.toString())
                val status = if (checked) "checked in" else if (!scheduled) "unscheduled" else if (date > today) "upcoming" else if (date < today) "missed" else "due today"
                Column(Modifier.weight(1f).semantics { contentDescription = "$date, $status" }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(date.dayOfWeek.getDisplayName(java.time.format.TextStyle.NARROW, Locale.getDefault()), color = colors.muted, fontSize = 9.sp, lineHeight = 12.sp)
                    Box(Modifier.size(30.dp).background(if (checked) colors.accent.copy(alpha = 0.18f) else if (scheduled && date < today) colors.high.copy(alpha = 0.12f) else colors.sunken, RoundedCornerShape(8.dp)).border(1.dp, if (date == today) colors.accent else if (!scheduled) Color.Transparent else colors.line, RoundedCornerShape(8.dp)), contentAlignment = Alignment.Center) {
                        if (checked) androidx.compose.material3.Icon(TasksMark, null, tint = colors.accent, modifier = Modifier.size(13.dp))
                    }
                }
            }
        }
        Text("${habit.streak} day streak · best ${habit.best}", color = colors.muted, fontFamily = TaskoFont, fontSize = 11.sp)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onClick = onOpen) { Text("History & details", color = colors.accent, fontFamily = TaskoFont, fontSize = 11.sp) }
            TextButton(onClick = onClose) { Text("Close", color = colors.muted, fontFamily = TaskoFont, fontSize = 11.sp) }
        }
    }
}

@Composable
internal fun StructuredModeSwitch(screen: String, colors: TaskoColors, reduce: Boolean, order: List<String> = app.tasko.data.Prefs.NAV_ITEMS, onTasks: () -> Unit, onProjects: () -> Unit, onHabits: () -> Unit, onDay: () -> Unit = {}) {
    val largeText = LocalDensity.current.fontScale > 1.4f
    val tabHeight = if (largeText) 58.dp else 48.dp
    val shape = CircleShape
    val items = order.map { id ->
        id to when (id) {
            "projects" -> "Projects"
            "habits" -> "Habits"
            "day" -> "Day"
            else -> "Tasks"
        }
    }
    BoxWithConstraints(Modifier.fillMaxWidth().clip(shape).background(colors.sunken).padding(4.dp)) {
        val unit = maxWidth / (items.size + .35f)
        val index = items.indexOfFirst { it.first == screen }.coerceAtLeast(0)
        val left by animateDpAsState(unit * index, if (reduce) snap() else TaskoMotion.surface(), label = "Dock selection")
        Box(Modifier.offset(x = left).width(unit * 1.35f).height(tabHeight).background(Brush.horizontalGradient(listOf(colors.surface, lerp(colors.surface, colors.accent, 0.08f))), CircleShape))
        Row(Modifier.fillMaxWidth()) {
            items.forEach { (id, label) ->
                val active = screen == id
                Row(
                    Modifier.weight(if (active) 1.35f else 1f).height(tabHeight).clip(CircleShape)
                        .semantics { selected = active }
                        .clickable(
                            interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                            indication = null, role = Role.Tab,
                            onClick = when (id) {
                                "projects" -> onProjects
                                "day" -> onDay
                                "habits" -> onHabits
                                else -> onTasks
                            },
                        ),
                    horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
                ) {
                    val ink by animateColorAsState(
                        if (active) colors.accent else colors.muted,
                        tween(if (reduce) 0 else TaskoMotion.Change, easing = TaskoMotion.Ease), label = "mode text",
                    )
                    Icon(
                        when (id) {
                            "projects" -> ProjectsMark
                            "day" -> CalendarMark
                            "habits" -> HabitsMark
                            else -> TasksMark
                        },
                        label, tint = ink, modifier = Modifier.size(18.dp),
                    )
                    if (active && !largeText && unit * 1.35f >= (if (id == "projects") 86.dp else 69.dp)) {
                        Spacer(Modifier.width(7.dp))
                        Text(label, color = ink, fontFamily = TaskoFont, fontWeight = FontWeight.Medium, fontSize = 13.sp, lineHeight = 16.sp)
                    }
                }
            }
        }
    }
}
