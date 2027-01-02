package app.tasko.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.animation.core.snap
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.text.input.KeyboardType
import app.tasko.core.reminderLabel
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.Velocity
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.tasko.core.ACTS
import app.tasko.core.ACT_IDS
import app.tasko.core.DAYS
import app.tasko.core.MONTHS
import app.tasko.core.PALETTE
import app.tasko.core.PRIO
import app.tasko.core.PRIO_KEYS
import app.tasko.core.Store
import app.tasko.core.firstOfMonth
import app.tasko.core.addMonths
import app.tasko.core.grid
import app.tasko.core.pad
import app.tasko.core.relDay
import app.tasko.core.relHead
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** Lets a row reach the sheet edges even though the sheet has 20dp side padding. */
fun Modifier.bleed(by: Dp): Modifier = layout { m, c ->
    val extra = by.roundToPx() * 2
    val p = m.measure(c.copy(minWidth = c.minWidth + extra, maxWidth = c.maxWidth + extra))
    layout(p.width - extra, p.height) { p.place(-extra / 2, 0) }
}

@Composable
fun SheetLayer(store: Store, accent: Color) {
    val open = store.sheetOpen
    val density = LocalDensity.current.density
    var height by remember { mutableFloatStateOf(1f) }
    var drag by remember(open) { mutableFloatStateOf(0f) }
    var releasedAtBottom by remember { mutableStateOf(false) }
    val y by animateFloatAsState(
        targetValue = if (open) drag / height else 1.05f,
        animationSpec = if (drag > 0f || (!open && releasedAtBottom)) snap() else M.smooth(),
        label = "sheetY",
    )
    if (!open && (releasedAtBottom || y >= 1f)) return

    LaunchedEffect(open) { if (open) releasedAtBottom = false }

    fun pull(delta: Float): Float {
        val previous = drag
        drag = (drag + delta).coerceIn(0f, height)
        return drag - previous
    }

    fun settle(velocity: Float) {
        if (drag == 0f) return
        val farEnough = drag >= minOf(height * 0.3f, 120f * density)
        if (velocity > 900f * density || (farEnough && velocity > -900f * density)) {
            // Once only the footer remains, release its hit area with the gesture.
            releasedAtBottom = height - drag <= 96f * density
            store.closeSheet()
        } else {
            drag = 0f
        }
    }

    // Let the body scroll to the top before pulling the sheet down.
    val scroll = remember(open, density) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (!open || drag == 0f || source != NestedScrollSource.UserInput) return Offset.Zero
                return Offset(0f, pull(available.y))
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (!open || source != NestedScrollSource.UserInput || available.y <= 0f) return Offset.Zero
                return Offset(0f, pull(available.y))
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (drag == 0f) return Velocity.Zero
                settle(available.y)
                return Velocity(0f, available.y)
            }
        }
    }
    Box(Modifier.fillMaxSize()) {
        // A disabled clickable still intercepts taps. Release the background as soon as dismissal starts.
        val dismiss = if (open) {
            Modifier.tap { store.closeSheet() }.semantics { contentDescription = "Close" }
        } else Modifier
        Box(
            Modifier.fillMaxSize().graphicsLayer { alpha = (1f - y).coerceIn(0f, 1f) }
                .background(Color(0x610E0E18)).then(dismiss),
        )
        // The sheet never rises above the status bar, and sits on top of the keyboard.
        Box(Modifier.fillMaxSize().statusBarsPadding().padding(top = 24.dp).imePadding(), contentAlignment = Alignment.BottomCenter) {
        Column(
            Modifier.fillMaxWidth()
                .onSizeChanged { height = it.height.coerceAtLeast(1).toFloat() }
                .graphicsLayer { translationY = size.height * y }
                .nestedScroll(scroll)
                .draggable(
                    state = rememberDraggableState { pull(it) },
                    orientation = Orientation.Vertical,
                    enabled = open,
                    onDragStopped = { settle(it) },
                )
                .shadow(40.dp, RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp), ambientColor = Color(0x24000000), spotColor = Color(0x24000000))
                .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .background(C.White)
                .tap { }
                .padding(top = 10.dp),
        ) {
            Handle()
            when (store.sheetMode) {
                "cat" -> CatSheet(store, accent)
                "swipe" -> SwipeSheet(store, accent)
                else -> AnimatedContent(
                    targetState = store.picker != null,
                    transitionSpec = {
                        val dir = if (targetState) 1 else -1
                        (slideInHorizontally(M.smooth()) { (40 * dir * it / it.coerceAtLeast(1)) * 3 } + fadeIn(tween(300))) togetherWith fadeOut(tween(120))
                    },
                    label = "addView",
                ) { pick -> Column { if (pick) PickerView(store, accent) else AddView(store, accent) } }
            }
        }
    }
    }
}

/** Scrollable body plus a footer pinned to the bottom of the sheet. */
@Composable
private fun SheetBody(footer: @Composable () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Column {
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) { content() }
        Box(
            Modifier.fillMaxWidth().background(Brush.verticalGradient(0f to C.White.copy(alpha = 0f), 0.2f to C.White))
                .padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 24.dp).navigationBarsPadding(),
        ) { footer() }
    }
}

@Composable
private fun FieldLabel(text: String, count: String = "", top: Dp = 16.dp) =
    SectionLabel(text, count, modifier = Modifier.padding(top = top, bottom = 8.dp))

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddView(store: Store, accent: Color) {
    val (e, parsed) = store.effDraft()
    val d = store.draft
    val isTask = e.type == "task"
    val editing = d.editId != null
    val action = if (editing) "Save changes" else if (isTask) "Add task" else "Add habit"
    SheetBody({ PrimaryButton(action, accent, enabled = e.title.isNotBlank() && d.subs.none { it.isBlank() }) { store.submit() } }) {
        if (editing) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                T(if (isTask) "Edit task" else "Edit habit", ts(19f, 800), Modifier.weight(1f))
                T("Cancel", ts(15f, 700, C.AccentText), Modifier.tap { store.closeSheet() }.padding(10.dp))
            }
        } else BoxWithConstraints(Modifier.fillMaxWidth().height(44.dp).clip(RoundedCornerShape(14.dp)).background(C.Chip).padding(4.dp)) {
            val half = maxWidth / 2
            val x by animateDpAsState(if (isTask) 0.dp else half, M.bouncy(), label = "type")
            Box(Modifier.offset(x = x).width(half).height(36.dp).shadow(2.dp, RoundedCornerShape(11.dp)).background(C.White, RoundedCornerShape(11.dp)))
            Row(Modifier.fillMaxSize()) {
                listOf(Triple("Task", P.TASK_TYPE, true), Triple("Habit", P.REPEAT, false)).forEach { (label, icon, task) ->
                    Row(
                        Modifier.weight(1f).height(36.dp).tap(role = Role.Tab) { if (task) store.setManual(listOf("repeat")) { it.copy(type = "task") } else store.setManual(emptyList()) { it.copy(type = "habit") } },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    ) {
                        Ic(icon, 18.dp, C.Ink, stroke = 2.2f)
                        T(label, ts(14f, 750))
                    }
                }
            }
        }
        // title
        Box(Modifier.fillMaxWidth().padding(top = 14.dp)) {
            if (d.title.isEmpty()) T(if (isTask) "What needs doing?" else "What do you want to keep doing?", ts(22f, 750, C.Faint), Modifier.padding(vertical = 10.dp, horizontal = 2.dp))
            BasicTextField(
                d.title, { v -> store.draft = store.draft.copy(title = v) },
                Modifier.fillMaxWidth().padding(vertical = 10.dp, horizontal = 2.dp).semantics { contentDescription = "Title" },
                textStyle = ts(22f, 750), singleLine = true, cursorBrush = SolidColor(accent),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { store.submit() }),
            )
        }
        Box(Modifier.fillMaxWidth().height(2.dp).background(C.Underline))
        // smart chips
        // While editing, the row only appears once something typed is picked up.
        if (!editing || parsed.toks.isNotEmpty()) FlowRow(Modifier.fillMaxWidth().heightIn(min = 32.dp).padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            parsed.toks.forEach { t ->
                val c = if (t.kind == "cat") store.data.cats.firstOrNull { it.id == t.cat } else null
                val pr = if (t.kind == "prio") PRIO[t.prio] else null
                val label = when (t.kind) {
                    "date" -> relHead(t.date!!, store.today) + (t.time?.let { ", $it" } ?: "")
                    "time" -> t.time!!
                    "prio" -> pr!!.label + " priority"
                    "cat" -> c!!.name
                    "loc" -> t.loc!!
                    else -> t.label ?: ""
                }
                val icon = when (t.kind) { "date" -> P.CAL; "time" -> P.CLOCK; "prio" -> P.FLAG; "cat" -> P.cat(c!!.icon); "loc" -> P.PIN; else -> P.REPEAT }
                val bg = pr?.let { if (DarkMode) Color(it.color).a(0x33) else Color(it.bg) } ?: c?.let { hex(it.color).a(0x1F) } ?: C.AccentTint
                val fg = pr?.let { Color(it.color) } ?: c?.let { hex(it.color) } ?: C.Accent
                val s = popScale(t.kind + t.raw, 380)
                Row(
                    Modifier.graphicsLayer { scaleX = s; scaleY = s }.height(32.dp).clip(RoundedCornerShape(10.dp)).background(bg).padding(start = 9.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Ic(icon, 14.dp, fg, stroke = 2.3f)
                    T(label, ts(13f, 750, fg))
                    Box(
                        Modifier.size(24.dp).tap { store.draft = store.draft.copy(keep = store.draft.keep + (t.kind + ":" + t.raw.lowercase())) }
                            .semantics { contentDescription = "Keep \u201c${t.raw}\u201d in the title" },
                        contentAlignment = Alignment.Center,
                    ) { Ic(P.CLOSE, 12.dp, fg, stroke = 3f) }
                }
            }
            if (parsed.toks.isEmpty() && !editing) T(
                if (d.title.isNotBlank()) "Tip: add a day, a time, @place or \u201chigh\u201d" else if (isTask) "Try \u201cGo shopping today @asda 4pm high\u201d" else "Try \u201cDrink water 8x a day\u201d",
                ts(12.5f, 600, C.Muted2, lineHeight = 17f), Modifier.padding(top = 7.dp),
            )
        }
        // category
        FieldLabel("Category", top = 14.dp)
        Row(Modifier.bleed(20.dp).horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val noneSel = store.data.cats.none { it.id == e.cat }
            val nBg by animateColorAsState(if (noneSel) C.Ink else C.White, tween(200), label = "nb")
            val nFg by animateColorAsState(if (noneSel) C.White else C.Ink, tween(200), label = "nf")
            Box(
                Modifier.height(40.dp).press(role = Role.RadioButton) { store.setManual(listOf("cat")) { it.copy(cat = "") } }.clip(RoundedCornerShape(12.dp)).background(nBg)
                    .border(1.5.dp, if (noneSel) C.Ink else C.Border2, RoundedCornerShape(12.dp)).padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center,
            ) { T("None", ts(13.5f, 700, nFg)) }
            store.data.cats.forEach { c ->
                val sel = e.cat == c.id
                val col = hex(c.color)
                val bg by animateColorAsState(if (sel) col.a(0x1F) else C.White, tween(200), label = "cc")
                val bd by animateColorAsState(if (sel) col else C.Border2, tween(200), label = "cb")
                Row(
                    Modifier.height(40.dp).press { store.setManual(listOf("cat")) { it.copy(cat = c.id) } }.clip(RoundedCornerShape(12.dp)).background(bg)
                        .border(1.5.dp, bd, RoundedCornerShape(12.dp)).padding(start = 9.dp, end = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Ic(P.cat(c.icon), 18.dp, col)
                    T(c.name, ts(13.5f, 700), maxLines = 1)
                }
            }
            Row(
                Modifier.height(40.dp).press(label = "New category") { store.newCatFromAdd() }.clip(RoundedCornerShape(12.dp)).background(accent.a(0x1F)).padding(start = 9.dp, end = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Ic(P.PLUS, 18.dp, accent, stroke = 2.6f)
                T("New", ts(13.5f, 800, C.AccentText))
            }
        }
        if (isTask) PrioritySlider(store, e.prio) else {
            FieldLabel("Goal")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.height(40.dp).clip(RoundedCornerShape(12.dp)).background(C.Chip), verticalAlignment = Alignment.CenterVertically) {
                    IconBox(P.MINUS, 40.dp, Color.Transparent, iconSize = 18.dp, stroke = 2.6f, radius = 12.dp, label = "Fewer") {
                        store.setManual(listOf("repeat")) { it.copy(type = "habit", target = maxOf(1, e.target - 1), period = e.period) }; store.rollFlip++
                    }
                    Box(Modifier.width(22.dp), contentAlignment = Alignment.Center) { RollText("${e.target}", ts(16f, 800)) }
                    IconBox(P.PLUS, 40.dp, Color.Transparent, iconSize = 18.dp, stroke = 2.6f, radius = 12.dp, label = "More") {
                        store.setManual(listOf("repeat")) { it.copy(type = "habit", target = minOf(20, e.target + 1), period = e.period) }; store.rollFlip++
                    }
                }
                Box(Modifier.height(40.dp), contentAlignment = Alignment.Center) { T("times a", ts(14f, 650, C.Muted)) }
                listOf("day" to "Day", "week" to "Week", "month" to "Month").forEach { (id, l) ->
                    ChoiceChip(l, e.period == id) { store.setManual(listOf("repeat")) { it.copy(type = "habit", target = e.target, period = id) } }
                }
            }
        }
        if (editing && !isTask && store.habit(d.editId!!)?.period != e.period) {
            T("Check-ins will be grouped by the new schedule. Older totals without dates use the start of their original period.",
                ts(13f, 600, C.Muted, lineHeight = 18f), Modifier.padding(top = 8.dp))
        }
        // date & time / reminder
        FieldLabel(if (isTask) "Date & time" else "Habit time")
        Row(verticalAlignment = Alignment.CenterVertically) {
            val noDate = isTask && e.whenIdx < 0
            val text = if (noDate) "No date" else if (isTask) relHead(store.draftDate(e), store.today) + (e.time?.let { ", $it" } ?: " · Anytime") else e.time ?: "Set a time"
            Row(
                Modifier.weight(1f).height(52.dp).press { store.openPicker(isTask) }.clip(RoundedCornerShape(14.dp)).background(C.Chip).padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Ic(if (isTask) P.CAL else P.CLOCK, 20.dp, C.Body2, stroke = 2.2f)
                T(text, ts(15f, 750, if ((isTask && !noDate) || (!isTask && e.time != null)) C.Ink else C.Muted), Modifier.weight(1f))
                Ic(P.NEXT, 18.dp, C.Muted, stroke = 2.2f)
            }
            // The × clears the date and time entirely, so a task can have neither.
            val clearable = if (isTask) !noDate else e.time != null
            // The button's width (and the gap before it) animates, so the field grows into the
            // space as it leaves and shrinks back when it returns.
            androidx.compose.animation.AnimatedVisibility(
                clearable,
                enter = androidx.compose.animation.expandHorizontally(androidx.compose.animation.core.spring(dampingRatio = 1f, stiffness = 420f, visibilityThreshold = androidx.compose.ui.unit.IntSize(1, 1)), expandFrom = Alignment.Start) +
                    androidx.compose.animation.fadeIn(tween(180, delayMillis = 60)) +
                    androidx.compose.animation.scaleIn(M.bouncy(), initialScale = 0.6f),
                exit = androidx.compose.animation.shrinkHorizontally(androidx.compose.animation.core.spring(dampingRatio = 1f, stiffness = 420f, visibilityThreshold = androidx.compose.ui.unit.IntSize(1, 1)), shrinkTowards = Alignment.End) +
                    androidx.compose.animation.fadeOut(tween(120)) +
                    androidx.compose.animation.scaleOut(tween(160), targetScale = 0.6f),
            ) {
                Box(Modifier.padding(start = 8.dp)) { IconBox(P.CLOSE, 52.dp, C.Chip, iconSize = 18.dp, stroke = 2.4f, label = if (isTask) "Clear date and time" else "Remove reminder") {
                    store.buzz(app.tasko.core.Buzz.Off)
                    if (isTask) store.setManual(listOf("date", "time")) { it.copy(whenIdx = -1, date = null, time = null) } else store.setManual(listOf("time")) { it.copy(time = null) }
                } }
            }
        }
        if (e.time != null) {
            ReminderChoices(e.reminderMinutes, accent) { store.draft = store.draft.copy(reminderMinutes = it) }
        }
        if (editing && isTask) {
            FieldLabel("Location")
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(C.Field).padding(14.dp)) {
                if (e.loc.isNullOrEmpty()) T("Add a location", ts(15f, 600, C.Muted))
                BasicTextField(
                    e.loc.orEmpty(), { v -> store.setManual(listOf("loc")) { it.copy(loc = v) } },
                    Modifier.fillMaxWidth().semantics { contentDescription = "Location" },
                    textStyle = ts(15f, 650), cursorBrush = SolidColor(accent), singleLine = true,
                )
            }
        }
        // subtasks / steps
        FieldLabel(if (isTask) "Subtasks" else "Steps", if (d.subs.isNotEmpty()) "${d.subs.size}" else "")
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(C.Field)) {
            d.subs.forEachIndexed { i, s ->
                Row(Modifier.fillMaxWidth().heightIn(min = 46.dp).padding(start = 14.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.size(16.dp).border(2.dp, C.Faint, if (isTask) CircleShape else RoundedCornerShape(5.dp)))
                    if (editing) BasicTextField(
                        s, { value ->
                            val current = store.draft
                            store.draft = current.copy(subs = current.subs.mapIndexed { index, text -> if (index == i) value else text })
                        },
                        Modifier.weight(1f).semantics { contentDescription = if (isTask) "Subtask ${i + 1}" else "Step ${i + 1}" },
                        textStyle = ts(14.5f, 650), cursorBrush = SolidColor(accent), singleLine = true,
                    ) else T(s, ts(14.5f, 650), Modifier.weight(1f), maxLines = 1)
                    IconBox(P.CLOSE, 40.dp, Color.Transparent, C.Muted, 15.dp, 2.6f, 12.dp, "Remove $s") { store.draft = store.draft.copy(
                            subs = store.draft.subs.filterIndexed { j, _ -> j != i },
                            originalRows = store.draft.originalRows.filterIndexed { j, _ -> j != i },
                        ) }
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(C.Track))
            }
            AddRow(d.subNew, if (isTask) "Add a subtask" else "Add a step", accent, { store.draft = store.draft.copy(subNew = it) }, { store.addDraftSub() }, Modifier.padding(start = 12.dp, end = 4.dp).heightIn(min = 46.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReminderChoices(selected: List<Int>, accent: Color, onChange: (List<Int>) -> Unit) {
    val presets = listOf(0, 30, 60)
    var custom by remember { mutableStateOf(false) }
    var minutes by remember { mutableStateOf("") }
    FieldLabel("Reminders", if (selected.isEmpty()) "Off" else selected.size.toString())
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        (presets + selected).distinct().sorted().forEach { offset ->
            ChoiceChip(reminderLabel(offset), offset in selected, height = 36.dp) {
                onChange(if (offset in selected) selected - offset else (selected + offset).sorted())
            }
        }
        ChoiceChip("+ Custom", custom, height = 36.dp) { custom = !custom }
    }
    if (custom) {
        val value = minutes.toIntOrNull()
        val valid = value != null && value in 1..1439
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.width(76.dp).clip(RoundedCornerShape(12.dp)).background(C.Field).padding(12.dp)) {
                if (minutes.isEmpty()) T("15", ts(15f, 600, C.Muted))
                BasicTextField(
                    minutes, { if (it.length <= 4 && it.all(Char::isDigit)) minutes = it },
                    Modifier.fillMaxWidth().semantics { contentDescription = "Minutes before" },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    textStyle = ts(15f, 700), cursorBrush = SolidColor(accent), singleLine = true,
                )
            }
            T("minutes before", ts(14f, 600, C.Body2), Modifier.weight(1f))
            T("Add", ts(15f, 750, if (valid) C.AccentText else C.Muted2),
                Modifier.tap(enabled = valid) {
                    onChange((selected + requireNotNull(value)).distinct().sorted())
                    custom = false
                    minutes = ""
                }.padding(12.dp))
        }
        if (minutes.isNotEmpty() && !valid) T("Enter 1 to 1,439 minutes.", ts(13f, 600, C.RedText))
    }
}

@Composable
private fun PrioritySlider(store: Store, prio: String?) {
    val idx = PRIO_KEYS.indexOf(prio).coerceAtLeast(0)
    val col = if (idx > 0) Color(PRIO.getValue(PRIO_KEYS[idx]!!).color) else C.Faint
    val names = listOf("None", "Low", "Medium", "High")
    Row(Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 4.dp), verticalAlignment = Alignment.Bottom) {
        SectionLabel("Priority", modifier = Modifier.weight(1f))
        val tc by animateColorAsState(if (idx > 0) col else C.Muted, tween(200), label = "pt")
        RollText(names[idx], ts(14f, 800, tc), animate = store.prioFlip > 0)
    }
    val density = LocalDensity.current.density
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val W = maxWidth.value
        val step = (W - 32f) / 3f
        val drag = store.prioDrag
        val cx = drag ?: (16f + idx * step)
        // One animated position drives both the dot and the line, so the line always ends at the dot.
        // (At None the line sits hidden under the dot.)
        val thumb by animateFloatAsState(cx, if (drag != null) androidx.compose.animation.core.spring(stiffness = 1800f) else M.bouncy(), label = "thumb")
        val fill = thumb
        val fillCol by animateColorAsState(col, tween(220), label = "fc")
        val sc by animateFloatAsState(if (drag != null) 1.12f else 1f, M.bouncy(), label = "ts")
        val ring by animateDpAsState(if (drag != null) 8.dp else 0.dp, tween(200), label = "ring")
        Column {
            Box(
                Modifier.fillMaxWidth().height(48.dp).semantics { contentDescription = "Priority: ${names[idx]}" }
                    .pointerInput(W) {
                        awaitEachGesture {
                            val down = awaitFirstDown()
                            fun at(px: Float): Float = (px / density).coerceIn(16f, W - 16f)
                            fun apply(x: Float) {
                                store.prioDrag = x
                                val i = ((x - 16f) / step).roundToInt()
                                if (PRIO_KEYS[i] != store.effDraft().first.prio) store.setPrio(i)
                            }
                            apply(at(down.position.x))
                            while (true) {
                                val ev = awaitPointerEvent()
                                val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                                if (!ch.pressed) break
                                ch.consume()
                                apply(at(ch.position.x))
                            }
                            store.prioDrag = null
                        }
                    },
            ) {
                Box(Modifier.padding(top = 19.dp).fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp)).background(C.Track))
                Box(Modifier.padding(top = 19.dp).width(fill.dp).height(10.dp).clip(RoundedCornerShape(5.dp)).background(fillCol))
                (0..3).forEach { i ->
                    if (i > 0) Box(Modifier.offset(x = (16f + i * step - 3f).dp, y = 21.dp).size(6.dp).clip(CircleShape).background(if (i <= idx) C.OnColor else C.Faint))
                }
                Box(
                    Modifier.offset(x = (thumb - 16f).dp, y = 8.dp).size(32.dp).graphicsLayer { scaleX = sc; scaleY = sc }
                        .shadow(4.dp, CircleShape).clip(CircleShape).background(C.White).border(ring, fillCol.copy(alpha = 0.18f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) { Ic(P.FLAG, 15.dp, fillCol, stroke = 2.6f) }
            }
            Box(Modifier.fillMaxWidth().height(18.dp)) {
                names.forEachIndexed { i, l ->
                    val x = 16f + i * step
                    val align = when (i) { 0 -> Modifier.offset(x = (x - 16f).dp); 3 -> Modifier.align(Alignment.TopEnd); else -> Modifier.offset(x = (x - 24f).dp).width(48.dp) }
                    T(l, ts(12f, if (i == idx) 800 else 650, if (i == idx) (if (i > 0) col else C.Ink) else C.Muted2).copy(textAlign = TextAlign.Center), align.tap { store.setPrio(i) })
                }
            }
        }
    }
}

@Composable
private fun PickerView(store: Store, accent: Color) {
    val p = store.picker ?: return
    val T = store.today
    val time = pad(p.h) + ":" + pad(p.m * 5)
    val dayText = relDay(p.date, T).split(" · ").first()
    SheetBody({
        PrimaryButton(if (p.cal) "Set $dayText" + (if (p.hasTime) ", $time" else "") else if (p.hasTime) "Remind me at $time" else "No reminder", accent) { store.pickDone() }
    }) {
        Row(Modifier.padding(bottom = 6.dp).offset(x = (-10).dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IconBox(P.BACK, 44.dp, Color.Transparent, label = "Back") { store.pickBack() }
            T(if (p.cal) "Date & time" else "Reminder time", ts(19f, 800))
        }
        if (p.cal) {
            val monthNow = firstOfMonth(T)
            val canPrev = p.month > monthNow
            Row(Modifier.padding(start = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                T(MONTHS[p.month.monthNumber - 1] + " " + p.month.year, ts(15f, 750), Modifier.weight(1f))
                Box(Modifier.graphicsLayer { alpha = if (canPrev) 1f else 0.35f }) {
                    IconBox(P.BACK, 40.dp, Color.Transparent, iconSize = 20.dp, stroke = 2.2f, radius = 12.dp, label = "Previous month") {
                        if (canPrev) store.picker = p.copy(month = p.month.addMonths(-1), flip = p.flip + 1, dir = -1)
                    }
                }
                IconBox(P.NEXT, 40.dp, Color.Transparent, iconSize = 20.dp, stroke = 2.2f, radius = 12.dp, label = "Next month") {
                    store.picker = p.copy(month = p.month.addMonths(1), flip = p.flip + 1, dir = 1)
                }
            }
            val dow = if (store.data.weekStart == 1) listOf("M", "T", "W", "T", "F", "S", "S") else listOf("S", "M", "T", "W", "T", "F", "S")
            Row(Modifier.fillMaxWidth().padding(bottom = 2.dp)) { dow.forEach { T(it, ts(11f, 750, C.Muted2, lineHeight = 16f).copy(textAlign = TextAlign.Center), Modifier.weight(1f)) } }
            AnimatedContent(
                targetState = p.month,
                transitionSpec = { (slideInHorizontally(M.smooth()) { (if (p.dir >= 0) 28 else -28) * it / 390 } + fadeIn(tween(300))) togetherWith fadeOut(tween(100)) },
                label = "month",
            ) { month ->
                val g = grid(month, store.data.weekStart)
                Column {
                    g.cells.chunked(7).forEach { week ->
                        Row(Modifier.fillMaxWidth()) {
                            week.forEach { d ->
                                val k = d.toString()
                                val out = d.monthNumber != g.month
                                val past = d < T
                                val sel = k == p.date
                                val today = d == T
                                val bg by animateColorAsState(if (sel) accent else Color.Transparent, tween(200), label = "pb")
                                val s = popScale(if (sel) k else null, 420)
                                Box(
                                    Modifier.weight(1f).height(42.dp).graphicsLayer { alpha = if (past) 0.3f else if (out) 0.45f else 1f }
                                        .tap(enabled = !past) { store.picker = p.copy(date = k).let { if (out) it.copy(month = firstOfMonth(d), flip = p.flip + 1, dir = if (d > p.month) 1 else -1) else it } }
                                        .semantics { contentDescription = DAYS[(d.dayOfWeek.ordinal + 1) % 7] + " " + d.dayOfMonth + " " + MONTHS[d.monthNumber - 1] },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Box(
                                        Modifier.size(36.dp).graphicsLayer { scaleX = s; scaleY = s }.clip(CircleShape).background(bg)
                                            .let { if (today && !sel) it.border(1.5.dp, accent, CircleShape) else it },
                                        contentAlignment = Alignment.Center,
                                    ) { T("${d.dayOfMonth}", ts(14f, if (sel || today) 800 else 600, if (sel) C.OnColor else if (today) C.AccentText else C.Ink)) }
                                }
                            }
                        }
                    }
                }
            }
            Box(Modifier.padding(top = 10.dp).fillMaxWidth().height(1.dp).background(C.Line))
        }
        Row(
            Modifier.fillMaxWidth().padding(top = if (p.cal) 0.dp else 10.dp).tap(role = Role.Switch) { store.picker = p.copy(hasTime = !p.hasTime) }.padding(vertical = 10.dp, horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                T(if (p.cal) "Set a time" else "Remind me", ts(15f, 750))
                T(if (p.hasTime) time else if (p.cal) "Anytime that day" else "Off", ts(13f, 600, C.Muted))
            }
            Toggle(p.hasTime, accent)
        }
        val boxH by animateDpAsState(if (p.hasTime) 180.dp else 0.dp, M.smooth(), label = "wheelH")
        val boxA by animateFloatAsState(if (p.hasTime) 1f else 0f, tween(260), label = "wheelA")
        Box(Modifier.fillMaxWidth().height(boxH).graphicsLayer { alpha = boxA; clip = true }) {
            Box(Modifier.align(Alignment.TopCenter).padding(top = 70.dp).size(220.dp, 40.dp).clip(RoundedCornerShape(12.dp)).background(C.Chip))
            Row(Modifier.align(Alignment.TopCenter).height(180.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Wheel(24, p.h, { pad(it) }, "Hour") { store.picker = store.picker?.copy(h = it) }
                T(":", ts(24f, 800), Modifier.offset(y = (-3).dp))
                Wheel(12, p.m, { pad(it * 5) }, "Minute") { store.picker = store.picker?.copy(m = it) }
            }
        }
    }
}

@Composable
private fun Wheel(n: Int, sel: Int, fmt: (Int) -> String, label: String, onPick: (Int) -> Unit) {
    val state = rememberLazyListState(initialFirstVisibleItemIndex = sel)
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val half = with(density) { 20.dp.toPx() }
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    LaunchedEffect(state) {
        var first = true
        snapshotFlow { state.firstVisibleItemIndex + if (state.firstVisibleItemScrollOffset > half) 1 else 0 }
            .distinctUntilChanged()
            .collect {
                if (!first) haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.SegmentFrequentTick)
                first = false
                onPick(it.coerceIn(0, n - 1))
            }
    }
    LazyColumn(
        Modifier.width(76.dp).height(180.dp).semantics { contentDescription = label },
        state = state,
        contentPadding = PaddingValues(vertical = 70.dp),
        flingBehavior = rememberSnapFlingBehavior(state),
    ) {
        items(n) { i ->
            val d = kotlin.math.abs(i - sel)
            Box(Modifier.fillMaxWidth().height(40.dp).tap { scope.launch { state.animateScrollToItem(i) } }, contentAlignment = Alignment.Center) {
                T(fmt(i), ts(if (d == 0) 22f else 18f, if (d == 0) 800 else 600, if (d == 0) C.Ink else if (d == 1) C.Muted else C.Faint, tabular = true))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SwipeSheet(store: Store, accent: Color) {
    SheetBody({ PrimaryButton("Done", accent, height = 52.dp) { store.closeSheet() } }) {
        T("Swipe actions", ts(21f, 800, lineHeight = 28f, letterSpacing = -0.01f))
        T("Swipe a card part way to show both actions. Swipe all the way to run the first one.", ts(13.5f, 600, C.Muted, lineHeight = 19f), Modifier.padding(top = 2.dp))
        listOf(Triple("right", "Swipe right", P.ARROW_R), Triple("left", "Swipe left", P.ARROW_L)).forEach { (side, label, arrow) ->
            val cfg = if (side == "right") store.data.swipe.right else store.data.swipe.left
            Row(Modifier.padding(top = 18.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Ic(arrow, 16.dp, C.Muted, stroke = 2.4f)
                T(label.uppercase(), Label)
            }
            Row(Modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(14.dp)).background(C.Chip), horizontalArrangement = if (side == "right") Arrangement.Start else Arrangement.End) {
                (if (side == "left") cfg.reversed() else cfg).forEach { a ->
                    val A = ACTS.getValue(a)
                    Column(Modifier.width(80.dp).height(48.dp).background(Color(A.bg)), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically)) {
                        Ic(A.taskIcon, 17.dp, C.OnColor, stroke = 2.3f)
                        T(A.task, ts(11f, 800, C.OnColor), maxLines = 1)
                    }
                }
            }
            listOf("Full swipe", "Second action").forEachIndexed { slot, lab ->
                T(lab, ts(12.5f, 700, C.Muted), Modifier.padding(top = 10.dp, bottom = 6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ACT_IDS.forEach { a ->
                        val sel = cfg[slot] == a
                        val A = ACTS.getValue(a)
                        Row(
                            Modifier.height(36.dp).press(role = Role.RadioButton) { store.setSwipe(side, slot, a) }.clip(RoundedCornerShape(11.dp))
                                .background(if (sel) C.Bg else C.White).border(1.5.dp, if (sel) C.Ink else C.Border2, RoundedCornerShape(11.dp)).padding(start = 9.dp, end = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(Modifier.size(8.dp).clip(CircleShape).background(Color(A.bg)))
                            T(A.task, ts(13f, 750))
                        }
                    }
                }
            }
        }
        Box(Modifier.height(8.dp))
    }
}

@Composable
private fun CatSheet(store: Store, accent: Color) {
    val c = store.catDraft
    val col = hex(c.color)
    SheetBody({ PrimaryButton("Create category", accent, enabled = c.name.isNotBlank()) { store.saveCat() } }) {
        if (store.catReturn) Row(Modifier.padding(bottom = 6.dp).offset(x = (-10).dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IconBox(P.BACK, 44.dp, Color.Transparent, label = "Back") { store.backFromCat() }
            T("New category", ts(19f, 800))
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            val tint by animateColorAsState(col.a(0x1F), tween(250), label = "ct")
            Box(Modifier.size(56.dp).clip(RoundedCornerShape(17.dp)).background(tint), contentAlignment = Alignment.Center) {
                AnimatedContent(c.icon, transitionSpec = { (slideInHorizontally { 0 } + scaleIn(M.bouncy(), 0.6f) + fadeIn()) togetherWith fadeOut(tween(0)) }, label = "ci") {
                    Ic(P.cat(it), 28.dp, col)
                }
            }
            Column(Modifier.weight(1f)) {
                Box {
                    if (c.name.isEmpty()) T("Category name", ts(22f, 750, C.Faint), Modifier.padding(vertical = 10.dp, horizontal = 2.dp))
                    BasicTextField(
                        c.name, { store.catDraft = store.catDraft.copy(name = it) }, Modifier.fillMaxWidth().padding(vertical = 10.dp, horizontal = 2.dp),
                        textStyle = ts(22f, 750), singleLine = true, cursorBrush = SolidColor(accent),
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { store.saveCat() }),
                    )
                }
                Box(Modifier.fillMaxWidth().height(2.dp).background(C.Underline))
            }
        }
        FieldLabel("Inside")
        Row(Modifier.bleed(20.dp).horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            (listOf<app.tasko.core.Cat?>(null) + store.data.cats.filter { it.parent == null }).forEach { p ->
                ChoiceChip(p?.name ?: "Top level", c.parent == p?.id) { store.catDraft = if (p != null) store.catDraft.copy(parent = p.id, color = p.color) else store.catDraft.copy(parent = null) }
            }
        }
        FieldLabel("Colour", top = 16.dp)
        PALETTE.chunked(6).forEach { rowColors ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                rowColors.forEach { (hexc, name) ->
                    val sel = c.color == hexc
                    val s by animateFloatAsState(if (sel) 1.1f else 1f, M.bouncy(), label = "sw")
                    Box(Modifier.weight(1f).height(44.dp).tap(role = Role.RadioButton) { store.catDraft = store.catDraft.copy(color = hexc) }.semantics { contentDescription = name }, contentAlignment = Alignment.Center) {
                        Box(
                            Modifier.size(30.dp).graphicsLayer { scaleX = s; scaleY = s }
                                .let { if (sel) it.border(2.dp, hex(hexc), CircleShape).padding(5.dp) else it }
                                .clip(CircleShape).background(hex(hexc)),
                        )
                    }
                }
            }
        }
        FieldLabel("Icon", top = 12.dp)
        P.CI.keys.toList().chunked(8).forEach { icons ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                icons.forEach { k ->
                    val sel = c.icon == k
                    Box(
                        Modifier.weight(1f).height(42.dp).press(role = Role.RadioButton, label = k) { store.catDraft = store.catDraft.copy(icon = k, pop = c.pop + 1) }
                            .clip(RoundedCornerShape(12.dp)).background(if (sel) col.a(0x1F) else Color.Transparent),
                        contentAlignment = Alignment.Center,
                    ) { Ic(P.cat(k), 21.dp, if (sel) col else C.Muted) }
                }
            }
        }
        Box(Modifier.height(4.dp))
    }
}
