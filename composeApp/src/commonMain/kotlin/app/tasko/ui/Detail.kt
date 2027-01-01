package app.tasko.ui

import app.tasko.core.reminderTimes
import androidx.compose.foundation.layout.ime
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.focus.focusRequester
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalViewConfiguration
import kotlin.math.abs
import kotlin.math.sign
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import app.tasko.core.Habit
import app.tasko.core.MONTHS
import app.tasko.core.PRIO
import app.tasko.core.Store
import app.tasko.core.reminderSummary
import app.tasko.core.Task
import app.tasko.core.addDays
import app.tasko.core.day
import app.tasko.core.dayDiff
import app.tasko.core.relDay
import app.tasko.core.relTail
import app.tasko.core.weekStartOf
import kotlin.math.min
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** Detail view that grows out of the tapped card and shrinks back into it. */
@Composable
fun DetailLayer(store: Store, accent: Color) {
    val d = store.detail ?: return
    val prog = remember(d.kind + d.id) { Animatable(0f) }
    val content = remember(d.kind + d.id) { Animatable(0f) }
    LaunchedEffect(store.detailOpen, d.kind + d.id) {
        if (store.detailOpen) {
            kotlinx.coroutines.coroutineScope {
                launch { prog.animateTo(1f, M.smooth()) }
                launch { kotlinx.coroutines.delay(70); content.animateTo(1f, tween(240)) }
            }
        } else {
            kotlinx.coroutines.coroutineScope {
                launch { content.animateTo(0f, tween(220)) }
                launch { prog.animateTo(0f, M.smooth()) }
            }
        }
    }
    val dens = LocalDensity.current
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val W = maxWidth
        val H = maxHeight
        val r = d.rect
        val p = prog.value
        val x = with(dens) { r.left.toDp() } * (1 - p)
        val y = with(dens) { r.top.toDp() } * (1 - p)
        val w = lerp(with(dens) { r.width.toDp() }.value, W.value, p).dp
        val h = lerp(with(dens) { r.height.toDp() }.value, H.value, p).dp
        val radius = lerp(16f, 0f, p).dp
        // Near the card's own size, fade the morph so it blends with the real card underneath
        // instead of showing an empty white box.
        val blend = (p / 0.5f).coerceIn(0f, 1f)
        Box(
            Modifier.offset(x, y).requiredSize(w, h).graphicsLayer { alpha = blend }
                .shadow(24.dp, RoundedCornerShape(radius), ambientColor = Color(0x73141428), spotColor = Color(0x73141428))
                .clip(RoundedCornerShape(radius))
                .background(lerp(C.White, C.Bg, p)),
        ) {
            Column(
                Modifier.align(Alignment.TopStart).requiredSize(W, H).graphicsLayer { alpha = content.value }
                    .statusBarsPadding(),
            ) {
                if (d.kind == "task") store.task(d.id)?.let { TaskDetail(store, it, accent) }
                else store.habit(d.id)?.let { HabitDetail(store, it, accent) }
            }
            // Until the view has opened (and while it closes), swallow touches: otherwise a quick
            // second tap on the card lands on a subtask that is still invisible and ticks it.
            val ready = store.detailOpen && p > 0.92f && content.value > 0.6f
            if (!ready) Box(
                Modifier.matchParentSize().pointerInput(Unit) {
                    awaitPointerEventScope { while (true) awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial).changes.forEach { it.consume() } }
                },
            )
        }
    }
}

@Composable
private fun TopBar(store: Store, content: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        IconBox(P.BACK, label = "Back") { store.closeDetail() }
        Box(Modifier.weight(1f))
        content()
    }
}

@Composable
private fun PillButton(icon: String, label: String, onClick: () -> Unit) {
    Row(
        Modifier.height(44.dp).press { onClick() }.clip(RoundedCornerShape(14.dp)).background(C.White).padding(start = 12.dp, end = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Ic(icon, 18.dp, C.Ink, stroke = 2.2f)
        T(label, ts(14f, 750))
    }
}

@Composable
private fun CatPath(store: Store, catId: String, tintAlpha: Int) {
    val c = store.cat(catId)
    if (c.id.isEmpty()) return
    val par = c.parent?.let { store.cat(it) }
    val color = hex(c.color)
    Row(
        Modifier.padding(top = 10.dp).height(30.dp).clip(RoundedCornerShape(10.dp)).background(color.a(tintAlpha)).padding(start = 8.dp, end = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Ic(P.cat(c.icon), 16.dp, color, stroke = 2.2f)
        T(if (par != null) par.name + " › " + c.name else c.name, ts(13f, 750), maxLines = 1)
    }
}

/** One line of the info card. With [badges], the value is shown as a row of time chips instead. */
private class InfoRow(val icon: String, val label: String, val value: String, val color: Color = C.Ink, val badges: List<String>? = null)

@Composable
private fun InfoCard(rows: List<InfoRow>) {
    Column(Modifier.fillMaxWidth().card()) {
        rows.forEachIndexed { i, r ->
            if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(C.Line))
            Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Ic(r.icon, 20.dp, C.Muted)
                T(r.label, ts(14.5f, 650, C.Body2), Modifier.weight(1f))
                if (!r.badges.isNullOrEmpty()) androidx.compose.foundation.layout.FlowRow(
                    Modifier.weight(1.8f, fill = false).padding(vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) { r.badges.forEach { ReminderBadge(it) } }
                else T(r.value, ts(14.5f, 750, r.color, lineHeight = 20f).copy(textAlign = TextAlign.End), Modifier.weight(1.8f, fill = false).padding(vertical = 14.dp))
            }
        }
    }
}

/** A reminder's exact time, styled like the time chips on cards (the row's bell labels them). */
@Composable
private fun ReminderBadge(time: String) {
    Row(
        Modifier.height(30.dp).clip(RoundedCornerShape(9.dp)).background(C.Chip).padding(horizontal = 10.dp)
            .semantics { contentDescription = "Reminder at $time" },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        T(time, ts(13f, 750, C.Body2, lineHeight = 16f, tabular = true), maxLines = 1)
    }
}

@Composable
private fun DetailLabel(text: String, count: String) {
    SectionLabel(text, count, modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 22.dp, bottom = 8.dp))
}

@Composable
private fun CheckList(store: Store, items: List<Pair<String, Boolean>>, color: Color, popPrefix: String, placeholder: String, onToggle: (Int) -> Unit, onDelete: (Int) -> Unit, onRename: (Int, String) -> Unit, onAdd: () -> Unit) {
    // Which row is being renamed (tap its text); tapping the circle ticks it.
    var editing by remember(popPrefix) { mutableStateOf<Int?>(null) }
    Column(Modifier.fillMaxWidth().card()) {
        items.forEachIndexed { i, (title, done) ->
            key(popPrefix, i) {
                SwipeCheckRow(done, color, { onToggle(i) }, { onDelete(i) }, showLine = i > 0) {
                    Box(
                        Modifier.offset(x = (-12).dp).size(44.dp).tap(role = Role.Checkbox) { onToggle(i) }
                            .semantics { contentDescription = if (done) "Mark \u201c$title\u201d not done" else "Complete \u201c$title\u201d" },
                        contentAlignment = Alignment.Center,
                    ) { CheckCircle(done, color, 20.dp, 2.dp, 12.dp, if (done && store.subPop == popPrefix + i) popPrefix + i else null) }
                    Box(Modifier.weight(1f).offset(x = (-24).dp)) {
                        if (editing == i) RenameField(title, color, Modifier.fillMaxWidth().padding(vertical = 14.dp)) { v ->
                            editing = null
                            if (v.isNotBlank() && v.trim() != title) onRename(i, v.trim())
                        } else T(
                            title, ts(14.5f, 650, if (done) C.Muted2 else C.Ink, lineHeight = 20f, decoration = if (done) TextDecoration.LineThrough else null),
                            Modifier.fillMaxWidth().tap { editing = i }.padding(vertical = 14.dp).semantics { contentDescription = "Rename \u201c$title\u201d" },
                        )
                    }
                }
            }
        }
        if (items.isNotEmpty()) Box(Modifier.fillMaxWidth().height(1.dp).background(C.Line))
        AddRow(store.newSub, placeholder, color, { store.newSub = it }, onAdd, Modifier.padding(start = 16.dp, end = 8.dp).heightIn(min = 50.dp))
    }
}

/**
 * A checklist row you can swipe: right completes (or un-completes), left deletes.
 * Past 35% of the width (or a quick flick) the action runs when you let go.
 */
@Composable
private fun SwipeCheckRow(done: Boolean, color: Color, onToggle: () -> Unit, onDelete: () -> Unit, showLine: Boolean, content: @Composable RowScope.() -> Unit) {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current.density
    val slop = LocalViewConfiguration.current.touchSlop
    val haptic = LocalHapticFeedback.current
    val x = remember { Animatable(0f) }
    val collapse = remember { Animatable(1f) }
    var widthPx by remember { mutableStateOf(1f) }
    val armed = abs(x.value) > widthPx * 0.35f
    val right = x.value > 0
    val layer by animateColorAsState(
        if (!armed) C.Track else if (right) (if (done) C.Muted2 else color) else C.Red,
        tween(160), label = "subLayer",
    )
    LaunchedEffect(armed) { if (armed) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
    Column(
        Modifier.fillMaxWidth()
            .layout { m, c ->
                val p = m.measure(c)
                val h = (p.height * collapse.value).toInt()
                layout(p.width, h) { p.place(0, 0) }
            }
            .clipToBounds()
            .onSizeChanged { widthPx = it.width.toFloat().coerceAtLeast(1f) },
    ) {
        if (showLine) Box(Modifier.fillMaxWidth().height(1.dp).background(C.Line))
        Box(Modifier.fillMaxWidth()) {
            if (x.value != 0f) Row(
                Modifier.matchParentSize().background(layer).padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = if (right) Arrangement.Start else Arrangement.End,
            ) {
                val s by animateFloatAsState(if (armed) 1.15f else 0.9f, M.bouncy(), label = "subIcon")
                Row(Modifier.graphicsLayer { scaleX = s; scaleY = s }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val fg = if (armed) C.OnColor else C.Muted
                    Ic(if (right) (if (done) P.UNDO else P.CHECK) else P.TRASH, 18.dp, fg, stroke = 2.4f)
                    T(if (right) (if (done) "Not done" else "Done") else "Delete", ts(13f, 800, fg))
                }
            }
            Row(
                Modifier.fillMaxWidth().graphicsLayer { translationX = x.value }.background(C.White)
                    .pointerInput(done) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            var tx = 0f; var ty = 0f; var axis = false
                            val vt = VelocityTracker()
                            vt.addPosition(down.uptimeMillis, down.position)
                            while (true) {
                                val ev = awaitPointerEvent()
                                val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                                if (!ch.pressed) break
                                val d = ch.positionChange()
                                tx += d.x; ty += d.y
                                vt.addPosition(ch.uptimeMillis, ch.position)
                                if (!axis) {
                                    if (abs(tx) < slop && abs(ty) < slop) continue
                                    if (abs(ty) > abs(tx)) return@awaitEachGesture
                                    axis = true
                                }
                                ch.consume()
                                scope.launch { x.snapTo(tx) }
                            }
                            if (!axis) return@awaitEachGesture
                            val v = vt.calculateVelocity().x / density / 1000f
                            val cur = x.value
                            val fling = abs(v) > 1.0f && sign(v) == sign(cur) && abs(cur) > 48f * density
                            val go = abs(cur) > widthPx * 0.35f || fling
                            scope.launch {
                                when {
                                    go && cur > 0 -> { onToggle(); x.animateTo(0f, M.bouncy()) }
                                    go && cur < 0 -> {
                                        x.animateTo(-widthPx, M.snappy())
                                        collapse.animateTo(0f, M.smooth())
                                        onDelete()
                                        // This slot now shows the next row: put it back in place.
                                        x.snapTo(0f); collapse.snapTo(1f)
                                    }
                                    else -> x.animateTo(0f, M.smooth())
                                }
                            }
                        }
                    }
                    .heightIn(min = 50.dp).padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                content = content,
            )
        }
    }
}

/** Renames a checklist item in place. Enter or leaving the field saves; an empty name is ignored. */
@Composable
private fun RenameField(initial: String, color: Color, modifier: Modifier, onDone: (String) -> Unit) {
    var v by remember { mutableStateOf(androidx.compose.ui.text.input.TextFieldValue(initial, androidx.compose.ui.text.TextRange(initial.length))) }
    val fr = remember { androidx.compose.ui.focus.FocusRequester() }
    var focused by remember { mutableStateOf(false) }
    var finished by remember { mutableStateOf(false) }
    fun finish() { if (!finished) { finished = true; onDone(v.text) } }
    LaunchedEffect(Unit) { fr.requestFocus() }
    androidx.compose.foundation.text.BasicTextField(
        v, { v = it },
        modifier.focusRequester(fr).onFocusChanged { if (focused && !it.isFocused) finish(); focused = it.isFocused },
        textStyle = ts(14.5f, 650, lineHeight = 20f), cursorBrush = androidx.compose.ui.graphics.SolidColor(color), singleLine = true,
        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Done, capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.Sentences),
        keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { finish() }),
    )
}

/** "+ Add a subtask" input row: type and press Enter (or Add). */
@Composable
fun AddRow(value: String, placeholder: String, color: Color, onChange: (String) -> Unit, onAdd: () -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Ic(P.PLUS, 20.dp, color, stroke = 2.4f)
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (value.isEmpty()) T(placeholder, ts(14.5f, 650, C.Faint))
            BasicTextField(
                value, onChange, Modifier.fillMaxWidth().padding(vertical = 12.dp),
                textStyle = ts(14.5f, 650), singleLine = true, cursorBrush = SolidColor(color),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { onAdd() }),
            )
        }
        if (value.isNotBlank()) Box(Modifier.height(34.dp).press { onAdd() }.clip(RoundedCornerShape(10.dp)).background(color).padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
            T("Add", ts(13f, 800, C.OnColor))
        }
    }
}

@Composable
private fun Footer(content: @Composable () -> Unit) {
    // While typing (keyboard up), the list already lifts above the keyboard; the footer would
    // only leave an empty band between them, so it steps aside until the keyboard closes.
    val imeOpen = androidx.compose.foundation.layout.WindowInsets.ime.getBottom(LocalDensity.current) > 0
    if (imeOpen) return
    Column(Modifier.fillMaxWidth().background(C.Bg)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(C.Line))
        Box(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp).navigationBarsPadding()) { content() }
    }
}

@Composable
private fun androidx.compose.foundation.layout.ColumnScope.TaskDetail(store: Store, t: Task, accent: Color) {
    val T = store.today
    val c = store.cat(t.cat)
    val color = hex(c.color)
    val done = t.done
    val od = !done && t.date.isNotEmpty() && t.date < T.toString()
    val nd = (if (t.date.isEmpty() || day(t.date) < T) T else day(t.date)).addDays(1)
    TopBar(store) {
        IconBox(P.EDIT, label = "Edit task") { store.editTask(t) }
        PillButton(P.POSTPONE, if (dayDiff(nd, T) == 1) "Tomorrow" else "Next day") { store.postponeFromDetail(t) }
        Box(Modifier.size(44.dp).press(label = "Delete task") { store.deleteFromDetail(t) }.clip(RoundedCornerShape(14.dp)).background(C.White), contentAlignment = Alignment.Center) {
            Ic(P.TRASH, 20.dp, C.RedText, stroke = 2.2f)
        }
    }
    Column(Modifier.weight(1f).imePadding().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 24.dp)) {
        Row(Modifier.padding(horizontal = 4.dp), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.offset((-8).dp, (-7).dp).size(44.dp).press(label = if (done) "Mark not done" else "Mark complete") { store.toggleTask(t.id, true) }, contentAlignment = Alignment.Center) {
                TaskCheck(t, color, if (done && store.active == t.id) "d" + t.id else null, large = true)
            }
            Column(Modifier.weight(1f)) {
                T(t.title, ts(24f, 800, if (done) C.Muted2 else C.Ink, lineHeight = 30f, letterSpacing = -0.02f, decoration = if (done) TextDecoration.LineThrough else null))
                CatPath(store, t.cat, 0x1F)
            }
        }
        Box(Modifier.height(20.dp))
        InfoCard(
            listOf(
                InfoRow(P.CAL, "Date", if (t.date.isEmpty()) "No date" else if (od) "Overdue · " + relTail(t.date, T) else relDay(t.date, T), if (od) C.RedText else C.Ink),
                InfoRow(P.CLOCK, "Time", t.time ?: "Anytime"),
                InfoRow(P.BELL, "Reminders", "None", badges = reminderTimes(t.time, t.reminderMinutes)),
            ) + listOfNotNull(
                t.prio?.let { InfoRow(P.FLAG, "Priority", PRIO.getValue(it).label, Color(PRIO.getValue(it).color)) },
                t.loc?.let { InfoRow(P.PIN, "Location", it) },
            ),
        )
        DetailLabel("Subtasks", if (t.subs.isNotEmpty()) "${t.subs.count { it.done }}/${t.subs.size}" else "")
        CheckList(store, t.subs.map { it.title to it.done }, color, t.id, "Add a subtask", { store.toggleSub(t, it) }, { store.deleteSub(t, it) }, { i, v -> store.renameSub(t, i, v) }) { store.addSubToTask(t) }
        DetailLabel("Notes", "")
        Box(Modifier.fillMaxWidth().card().padding(horizontal = 16.dp, vertical = 14.dp)) {
            val notes = t.notes ?: ""
            if (notes.isEmpty()) T("No notes yet.", ts(14.5f, 600, C.Muted2, lineHeight = 21f))
            BasicTextField(notes, { v -> store.setTask(t.id) { it.copy(notes = v.ifEmpty { null }) } }, Modifier.fillMaxWidth(), textStyle = ts(14.5f, 600, C.Ink, lineHeight = 21f), cursorBrush = SolidColor(accent))
        }
    }
    Footer {
        val bg = animateColorAsState(if (done) C.Track else accent, tween(200), label = "dp").value
        PrimaryButton(if (done) "Mark as not done" else "Mark complete", bg, if (done) C.Ink else C.OnColor) { store.toggleTask(t.id, true) }
    }
}

@Composable
private fun androidx.compose.foundation.layout.ColumnScope.HabitDetail(store: Store, h: Habit, accent: Color) {
    val T = store.today
    val c = store.cat(h.cat)
    val color = hex(c.color)
    val n = store.countOf(h, store.sel)
    val done = n >= h.target
    val removable = store.canRemove(h)
    val per = store.periodLabel(h)
    val unit = when (h.period) { "week" -> "wk"; "month" -> "mo"; else -> "days" }
    val daily = h.period == "day"
    val since = day(h.since)
    val rate = remember(store.data.counts, h.id) {
        var s = 0f
        if (daily) { for (i in 0 until 30) { val d = T.addDays(-i); if (d >= since) s += min(store.countOf(h, d).toFloat() / h.target, 1f) }; (s / 30 * 100).roundToInt() }
        else { for (i in 0 until 8) { val d = T.addDays(-7 * i); s += min(store.countOf(h, d).toFloat() / h.target, 1f) }; (s / 8 * 100).roundToInt() }
    }
    val live = store.active == h.id
    TopBar(store) {
        PillButton(P.EDIT, "Edit") { store.editHabit(h) }
        PillButton(P.ARCHIVE, "Archive") { store.archiveFromDetail(h) }
    }
    Column(Modifier.weight(1f).imePadding().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 24.dp)) {
        Row(Modifier.fillMaxWidth().card().padding(18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            Box(Modifier.size(112.dp), contentAlignment = Alignment.Center) {
                StepRing(h.target, color, 112.dp, 9.dp) { it < n }
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Ic(P.cat(c.icon), 22.dp, color)
                    Row {
                        RollText("$n", ts(22f, 800, lineHeight = 26f), animate = live)
                        T("/${h.target}", ts(22f, 700, C.Muted2, lineHeight = 26f))
                    }
                }
            }
            Column(Modifier.weight(1f)) {
                T(h.title, ts(22f, 800, lineHeight = 28f, letterSpacing = -0.02f))
                CatPath(store, h.cat, 0x26)
                T(if (done) "Done $per" else "${h.target - n} more $per", ts(13f, 650, C.Muted, lineHeight = 18f), Modifier.padding(top = 8.dp))
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            val streak = store.streakOf(h)
            listOf(Triple("$streak", unit, "Current streak"), Triple("${maxOf(store.bestOf(h), streak)}", unit, "Best streak"), Triple("$rate", "%", if (daily) "Last 30 days" else "Last 8 weeks")).forEach { (v, u, l) ->
                Column(Modifier.weight(1f).card().padding(horizontal = 12.dp, vertical = 14.dp)) {
                    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        T(v, ts(22f, 800, lineHeight = 28f))
                        T(u, ts(12.5f, 700, C.Muted), Modifier.padding(bottom = 4.dp))
                    }
                    T(l, ts(12f, 650, C.Muted, lineHeight = 16f), Modifier.padding(top = 2.dp))
                }
            }
        }
        val spk = store.pk(h, store.sel)
        val steps = h.steps.mapIndexed { i, s -> s to ((spk + "#" + i) in store.data.steps) }
        DetailLabel("Steps", if (steps.isNotEmpty()) "${steps.count { it.second }}/${steps.size}" else "")
        CheckList(store, steps, color, h.id, "Add a step", { store.toggleStep(h, it) }, { store.deleteStep(h, it) }, { i, v -> store.renameStep(h, i, v) }) { store.addStepToHabit(h) }
        val selected = store.sel
        DetailLabel("Check-ins", "${selected.dayOfMonth} ${MONTHS[selected.monthNumber - 1].take(3)} ${selected.year}")
        Row(Modifier.fillMaxWidth().card().padding(8.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            val start = weekStartOf(selected, store.data.weekStart)
            for (offset in 0..6) {
                val date = start.addDays(offset)
                val logged = store.loggedOn(h, date)
                val selectedDay = date == selected
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(10.dp))
                        .background(if (selectedDay) C.Ink else Color.Transparent)
                        .tap(enabled = date <= T) { store.pick(date) }.padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val fg = if (selectedDay) C.White else if (date > T) C.Muted2 else C.Ink
                    T("${date.dayOfMonth}", ts(13f, 750, fg))
                    T(if (logged > 0) "✓ $logged" else "–", ts(12f, 700, fg))
                }
            }
        }
        DetailLabel("History", if (daily) "Last 5 weeks" else "Last 8 weeks")
        Column(Modifier.fillMaxWidth().card().padding(14.dp)) {
            fun cell(frac: Float, future: Boolean): Triple<Color, Color, Boolean> = when {
                future -> Triple(Color.Transparent, C.Muted2, true)
                frac >= 1f -> Triple(color, C.OnColor, false)
                frac > 0f -> Triple(color.a(0x4D), C.Ink, false)
                else -> Triple(C.Chip, C.Muted, false)
            }
            if (daily) {
                val dow = if (store.data.weekStart == 1) listOf("M", "T", "W", "T", "F", "S", "S") else listOf("S", "M", "T", "W", "T", "F", "S")
                Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    dow.forEach { T(it, ts(11f, 750, C.Muted2).copy(textAlign = TextAlign.Center), Modifier.weight(1f)) }
                }
                val first = weekStartOf(T, store.data.weekStart).addDays(-28)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    (0 until 5).forEach { r ->
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            (0 until 7).forEach { cI ->
                                val d = first.addDays(r * 7 + cI)
                                val future = d > T
                                val cnt = if (future) 0 else store.countOf(h, d)
                                val (bg, fg, outline) = cell(cnt.toFloat() / h.target, future)
                                var m = Modifier.weight(1f).aspectRatio(1f)
                                if (d == T) m = m.border(2.dp, C.White, RoundedCornerShape(10.dp)).border(4.dp, C.Ink, RoundedCornerShape(12.dp)).padding(2.dp)
                                Box(
                                    m.tap(enabled = !future) { store.pick(d) }.clip(RoundedCornerShape(10.dp)).background(bg).let { if (outline) it.border(1.5.dp, C.Border2, RoundedCornerShape(10.dp)) else it },
                                    contentAlignment = Alignment.Center,
                                ) { T("${d.dayOfMonth}", ts(11.5f, 700, fg)) }
                            }
                        }
                    }
                }
            } else {
                val ws = weekStartOf(T, store.data.weekStart)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    (0 until 2).forEach { r ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            (0 until 4).forEach { cI ->
                                val i = 7 - (r * 4 + cI)
                                val d = ws.addDays(-7 * i)
                                val cnt = store.countOf(h, d)
                                val (bg, fg, _) = cell(cnt.toFloat() / h.target, false)
                                var m = Modifier.weight(1f).height(58.dp)
                                if (i == 0) m = m.border(4.dp, C.Ink, RoundedCornerShape(14.dp)).padding(2.dp)
                                Column(m.tap { store.pick(d) }.clip(RoundedCornerShape(12.dp)).background(bg), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(1.dp, Alignment.CenterVertically)) {
                                    T("$cnt/${h.target}", ts(14f, 800, fg))
                                    T("${d.dayOfMonth} " + MONTHS[d.monthNumber - 1].take(3), ts(11f, 650, if (fg == C.OnColor) Color.White.copy(alpha = 0.85f) else C.Muted))
                                }
                            }
                        }
                    }
                }
            }
        }
        DetailLabel("Schedule", "")
        val perWord = when (h.period) { "week" -> "a week"; "month" -> "a month"; else -> "a day" }
        val par = c.parent?.let { store.cat(it) }
        InfoCard(
            listOf(
                InfoRow(P.GOAL, "Goal", "${h.target}" + (if (h.target == 1) " time " else " times ") + perWord),
                InfoRow(P.BELL, "Reminders", "None", badges = reminderTimes(h.time, h.reminderMinutes, h.reminders)),
                InfoRow(P.TAG, "Category", if (c.id.isEmpty()) "None" else if (par != null) par.name + " › " + c.name else c.name),
                InfoRow(P.CAL, "Started", "${since.dayOfMonth} " + MONTHS[since.monthNumber - 1].take(3) + " " + since.year),
            ),
        )
    }
    Footer {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                Modifier.size(54.dp).press(enabled = removable, label = "Remove a check-in") { store.removeCheckIn(h.id) }.graphicsLayer { alpha = if (!removable) 0.45f else 1f }
                    .clip(RoundedCornerShape(16.dp)).background(C.White),
                contentAlignment = Alignment.Center,
            ) { Ic(P.MINUS, 20.dp, C.Ink, stroke = 2.6f) }
            val bg = animateColorAsState(if (done) color.a(0x26) else color, tween(200), label = "hi").value
            Row(
                Modifier.weight(1f).height(54.dp).press(enabled = !done) { if (store.countOf(h, store.sel) < h.target) store.checkIn(h.id, true) }
                    .clip(RoundedCornerShape(16.dp)).background(bg),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            ) {
                Ic(if (done) P.CHECK else P.PLUS, 20.dp, if (done) C.Ink else C.OnColor, stroke = 2.6f)
                T(if (done) "Done $per" else "Check in", ts(16f, 800, if (done) C.Ink else C.OnColor))
            }
        }
    }
}
