package app.tasko.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import app.tasko.core.ACTS
import app.tasko.core.PRIO
import app.tasko.core.ROW_STEP
import app.tasko.core.Row as LRow
import app.tasko.core.SW_FULL
import app.tasko.core.SW_W
import app.tasko.core.Store
import app.tasko.core.SwipeState
import app.tasko.core.mins
import app.tasko.core.dayDiff
import app.tasko.core.day
import app.tasko.core.key
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign

private val CardShadow = Color(0x10161628)

/** One task or habit row: swipe actions behind, the card on top, long-press reordering in Custom mode. */
@Composable
fun ItemCard(store: Store, row: LRow, accent: Color) {
    val isTask = row is LRow.TaskRow
    val id = if (row is LRow.TaskRow) row.task.id else (row as LRow.HabitRow).habit.id
    val kind = if (isTask) "task" else "habit"
    val grip = if (row is LRow.TaskRow) row.grip else (row as LRow.HabitRow).grip
    val dim = if (row is LRow.TaskRow) row.dim else (row as LRow.HabitRow).dim
    val done = if (row is LRow.TaskRow) row.task.done || row.task.wont else {
        val h = (row as LRow.HabitRow).habit
        store.countOf(h, store.sel) >= h.target || store.skipped(h, store.sel)
    }
    val density = LocalDensity.current.density
    val haptic = LocalHapticFeedback.current

    // --- swipe ---
    val w = store.swipe?.takeIf { it.id == id }
    val target = w?.x ?: 0f
    val sx by animateFloatAsState(target, if (w?.drag == true) snap() else M.smooth(), label = "sx")
    val rev = abs(sx)
    val full = abs(target) >= SW_FULL
    val cfg = store.data.swipe
    val primary = ACTS.getValue(if (target > 0) cfg.right[0] else cfg.left[0])
    val layerBg by animateColorAsState(if (full) Color(primary.bg) else C.Track, tween(160), label = "layer")
    val slop = LocalViewConfiguration.current.touchSlop

    // --- reorder ---
    val dg = store.drag
    val dragging = dg?.id == id
    val shiftY = when {
        dg == null || grip == null || dragging -> 0f
        dg.from < dg.to && grip > dg.from && grip <= dg.to -> -ROW_STEP
        dg.to < dg.from && grip >= dg.to && grip < dg.from -> ROW_STEP
        else -> 0f
    }
    val shift by animateFloatAsState(shiftY, if (dg == null) snap() else M.smooth(), label = "shift")
    val settleY = remember { Animatable(0f) }
    LaunchedEffect(store.settle) {
        val s = store.settle
        if (s != null && s.first == id) { settleY.snapTo(s.second); settleY.animateTo(0f, M.bouncy()) }
    }
    val retiming = store.retime?.id == id
    val lift by animateFloatAsState(if (dragging || retiming) 1.03f else 1f, M.bouncy(), label = "lift")
    val y = if (dragging) dg!!.dy else shift + settleY.value

    Box(
        Modifier.fillMaxWidth().height(60.dp).zIndex(if (dragging) 3f else 0f).graphicsLayer { translationY = y * density }
            .let { if (rev > 0.5f) it.clip(RoundedCornerShape(16.dp)) else it },
    ) {
        if (rev > 0.5f) {
            Row(Modifier.fillMaxSize().clip(RoundedCornerShape(16.dp)).background(layerBg)) {
                SwipeSide(store, kind, id, cfg.right, sx > 0, rev, full, 1)
                Box(Modifier.weight(1f))
                SwipeSide(store, kind, id, cfg.left.reversed(), sx < 0, rev, full, -1, reversed = true)
            }
        }
        val cardMod = Modifier.fillMaxSize()
            .graphicsLayer { translationX = sx * density; scaleX = lift; scaleY = lift; alpha = dim }
            .shadow(if (dragging) 14.dp else 1.dp, RoundedCornerShape(16.dp), ambientColor = if (dragging) Color(0x60141432) else CardShadow, spotColor = if (dragging) Color(0x60141432) else CardShadow)
            .clip(RoundedCornerShape(16.dp))
            .background(C.White)
            .onGloballyPositioned { store.cardRects[row.key] = it.boundsInRoot() }
            .pointerInput(id, grip, density) {
                val index = grip ?: return@pointerInput
                detectDragGesturesAfterLongPress(
                    onDragStart = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        store.sortMenu = false
                        store.swipe = null
                        store.drag = app.tasko.core.DragState(id, index, index, 0f)
                    },
                    onDrag = { change, amount ->
                        change.consume()
                        val drag = store.drag ?: return@detectDragGesturesAfterLongPress
                        val dy = drag.dy + amount.y / density
                        val to = (drag.from + (dy / ROW_STEP).roundToInt()).coerceIn(0, store.customIds.lastIndex)
                        if (to != drag.to) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        store.drag = drag.copy(dy = dy, to = to)
                    },
                    onDragEnd = { store.dropDrag() },
                    onDragCancel = { store.drag = null },
                )
            }
            .pointerInput(id, grip, done, (row as? LRow.TaskRow)?.task?.time ?: (row as? LRow.HabitRow)?.habit?.let { store.habitTime(it, false) }, density) {
                // Hold a timed task or habit (outside Custom order) to slide it to a new time.
                val t = (row as? LRow.TaskRow)?.task
                val h = (row as? LRow.HabitRow)?.habit
                if (grip != null || done || (h != null && store.sel < store.today)) return@pointerInput
                detectDragGesturesAfterLongPress(
                    onDragStart = { at ->
                        val r = store.cardRects[row.key] ?: return@detectDragGesturesAfterLongPress
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        if (t != null) store.startRetime(t, r.left + at.x, r.top + at.y) else store.startRetime(h!!, r.left + at.x, r.top + at.y)
                    },
                    onDrag = { change, amount -> change.consume(); store.moveRetime(amount.x / density, amount.y / density) },
                    onDragEnd = { store.endRetime() },
                    onDragCancel = { store.cancelRetime() },
                )
            }
            .pointerInput(id, done) {
                if (done) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val cur = store.swipe
                    if (cur != null && cur.id != id && cur.x != 0f) store.swipe = cur.copy(x = 0f, drag = false)
                    val base = if (cur?.id == id) cur.x else 0f
                    var axis = false
                    var tx = 0f
                    var ty = 0f
                    val vt = VelocityTracker()
                    vt.addPosition(down.uptimeMillis, down.position)
                    while (true) {
                        val ev = awaitPointerEvent()
                        val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                        if (store.drag?.id == id || store.retime?.id == id) return@awaitEachGesture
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
                        store.swipe = SwipeState(id, store.clampSwipe(base + tx / density), true)
                    }
                    if (!axis) return@awaitEachGesture
                    store.lastSwipe = app.tasko.core.nowMs()
                    val x = store.swipe?.x ?: 0f
                    val dir = sign(x).toInt()
                    val vx = vt.calculateVelocity().x / density / 1000f
                    val fling = abs(vx) > 1.3f && sign(vx).toInt() == dir && abs(x) > 130f
                    when {
                        abs(x) >= SW_FULL || fling -> {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            store.runAct(kind, id, (if (dir > 0) cfg.right else cfg.left)[0], dir)
                        }
                        abs(x) < 56f -> store.swipe = SwipeState(id, 0f, false)
                        else -> store.swipe = SwipeState(id, dir * SW_W, false)
                    }
                }
            }
        if (row is LRow.TaskRow) TaskCardBody(store, row, cardMod, accent)
        else HabitCardBody(store, row as LRow.HabitRow, cardMod, accent)
    }
}

@Composable
private fun SwipeSide(store: Store, kind: String, id: String, list: List<String>, active: Boolean, rev: Float, full: Boolean, dir: Int, reversed: Boolean = false) {
    Row(Modifier.fillMaxHeight()) {
        list.forEachIndexed { i, a ->
            val first = if (reversed) i == list.size - 1 else i == 0
            val tw = if (!active) 0f else if (full) (if (first) rev else 0f) else rev / 2f
            val wd by animateDpAsState(tw.dp, if (store.swipe?.drag == true) M.snappy() else M.smooth(), label = "aw")
            val A = ACTS.getValue(a)
            Column(
                Modifier.width(wd).fillMaxHeight().background(Color(A.bg)).tap { store.runAct(kind, id, a, dir) }
                    .semantics { contentDescription = if (kind == "task") A.task else A.habit },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
            ) {
                if (wd > 24.dp) {
                    Ic(if (kind == "task") A.taskIcon else A.habitIcon, 20.dp, C.OnColor, stroke = 2.3f)
                    T(if (kind == "task") A.task else A.habit, ts(11.5f, 800, C.OnColor), maxLines = 1)
                }
            }
        }
    }
}

@Composable
internal fun TimeChip(text: String, icon: String, done: Boolean, overdue: Boolean) {
    val bg = if (overdue) C.RedBg else if (done) C.Bg else C.Chip
    val fg = if (overdue) C.RedText else if (done) C.Muted2 else C.Body2
    val outline = if (overdue) {
        val red = C.Red
        val opacity = rememberInfiniteTransition(label = "overdue").animateFloat(
            initialValue = 0.15f, targetValue = 0.95f,
            animationSpec = infiniteRepeatable(tween(1100), RepeatMode.Reverse),
            label = "borderOpacity",
        )
        Modifier.drawBehind {
            val width = 1.5.dp.toPx()
            val inset = width / 2f
            drawRoundRect(
                color = red.copy(alpha = opacity.value),
                topLeft = Offset(inset, inset),
                size = Size(size.width - width, size.height - width),
                cornerRadius = CornerRadius(9.dp.toPx() - inset),
                style = Stroke(width),
            )
        }
    } else Modifier
    Row(
        Modifier.height(28.dp).clip(RoundedCornerShape(9.dp)).background(bg)
            .then(outline).padding(start = 7.dp, end = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Ic(icon, 13.dp, fg, stroke = 2.3f)
        T(text, ts(12.5f, 750, fg, lineHeight = 16f, tabular = true), maxLines = 1)
    }
}

@Composable
internal fun TaskCheck(task: app.tasko.core.Task, color: Color, popKey: Any?, large: Boolean = false, animate: Boolean = true) {
    val done = task.done || task.wont
    Box(contentAlignment = Alignment.Center) {
        if (task.subs.isNotEmpty()) {
            StepRing(task.subs.size, color, if (large) 42.dp else 34.dp, 3.dp, animate) { task.subs[it].done }
        }
        CheckCircle(
            done, color, if (large) 30.dp else 22.dp, if (large) 2.5.dp else 2.dp,
            if (large) 18.dp else 14.dp, popKey, fillColor = if (task.wont) C.Faint else color, animate = animate,
        )
    }
}

@Composable
internal fun CategoryIcon(icon: String, name: String, color: Color) {
    Box(
        Modifier.size(28.dp).clip(RoundedCornerShape(9.dp)).background(color.a(0x1F))
            .semantics { contentDescription = name },
        contentAlignment = Alignment.Center,
    ) { Ic(P.cat(icon), 14.dp, color) }
}

@Composable
private fun TaskCardBody(store: Store, row: LRow.TaskRow, mod: Modifier, accent: Color) {
    val t = row.task
    val c = store.cat(t.cat)
    val color = hex(c.color)
    val wont = t.wont
    val done = t.done || wont
    val od = row.overdue && !done
    val live = store.active == t.id
    val popKey = if (done && live && store.justAdded != t.id) t.id + t.done + t.wont else null
    Row(mod.padding(start = 4.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            Modifier.size(44.dp).press(label = if (done) "Mark not done" else "Complete") { store.guard { store.toggleTask(t.id) } },
            contentAlignment = Alignment.Center,
        ) { TaskCheck(t, color, popKey, animate = live) }
        Row(
            Modifier.weight(1f).fillMaxHeight().tap { store.guard { store.openDetail("task", t.id) } },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(Modifier.weight(1f)) {
                val tc by animateColorAsState(if (done) C.Muted2 else C.Ink, if (live) tween(250) else snap(), label = "tc")
                T(t.title, ts(15f, 650, tc, lineHeight = 20f, decoration = if (done) TextDecoration.LineThrough else null), maxLines = 1)
                val hasMeta = (t.prio != null && !done) || t.loc != null || t.subs.isNotEmpty()
                if (hasMeta) Row(Modifier.padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (t.prio != null && !done) {
                        val pc = Color(PRIO.getValue(t.prio).color)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            Ic(P.FLAG, 12.dp, pc, stroke = 2.6f)
                            T(PRIO.getValue(t.prio).label, ts(12f, 750, pc, lineHeight = 16f), maxLines = 1)
                        }
                    }
                    if (t.loc != null) Row(Modifier.weight(1f, fill = false), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        Ic(P.PIN, 12.dp, C.Muted, stroke = 2.4f)
                        T(t.loc, ts(12f, 600, C.Muted, lineHeight = 16f), maxLines = 1)
                    }
                    if (t.subs.isNotEmpty()) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Ic(P.LIST, 13.dp, C.Muted, stroke = 2.2f)
                        T("${t.subs.count { it.done }}/${t.subs.size}", ts(12f, 600, C.Muted, lineHeight = 16f), maxLines = 1)
                    }
                }
            }
            if (c.id.isNotEmpty()) CategoryIcon(c.icon, c.name, color)
            if (t.time != null || od || wont) {
                val text = when {
                    wont -> "Won\u2019t do"
                    od -> if (dayDiff(store.today, day(t.date)) == 1) "Yesterday" else "Overdue"
                    else -> t.time!!
                }
                TimeChip(
                    text, if (wont) P.XCIRC else P.CLOCK,
                    done = done,
                    overdue = od || (!done && t.date == store.today.key && t.time != null && mins(t.time) < store.minuteTick),
                )
            }
        }
    }
}

@Composable
private fun HabitCardBody(store: Store, row: LRow.HabitRow, mod: Modifier, accent: Color) {
    val h = row.habit
    val c = store.cat(h.cat)
    val color = hex(c.color)
    val n = store.countOf(h, store.sel)
    val skipped = store.skipped(h, store.sel)
    val done = n >= h.target || skipped
    val isT = store.sel == store.today
    val per = store.periodLabel(h)
    val ht = store.habitTime(h, isT)
    val live = store.active == h.id
    Row(mod.padding(start = 4.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        val label = if (skipped) "Undo skip" else if (done) "Undo check-in" else "Check in"
        Box(
            Modifier.size(44.dp).press(label = label) {
                store.guard { if (skipped) store.unskip(h.id) else store.checkIn(h.id) }
            },
            contentAlignment = Alignment.Center,
        ) {
            StepRing(h.target, color, 34.dp, 3.dp, live) { it < n }
            if (skipped) Ic(P.UNDO, 18.dp, C.Body2, stroke = 2.6f)
            else CheckCircle(done, color, 22.dp, 2.dp, 14.dp, if (done && live) h.id else null, animate = live)
        }
        Row(
            Modifier.weight(1f).fillMaxHeight().tap { store.guard { store.openDetail("habit", h.id) } },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(Modifier.weight(1f)) {
                T(h.title, ts(15f, 650, C.Ink, lineHeight = 20f), maxLines = 1)
                Row(Modifier.padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    RollText("$n", ts(12f, 800, if (done) C.Green else C.Ink, lineHeight = 16f), animate = live && store.justAdded != h.id)
                    T("/${h.target}" + if (per.isNotEmpty()) " $per" else "", ts(12f, 600, C.Muted, lineHeight = 16f), maxLines = 1)
                }
            }
            val streak = store.streakOf(h)
            val record = streak > 0 && remember(h, store.today, store.data.counts, store.data.skips, store.data.weekStart) {
                store.bestOf(h)
            } == streak
            StreakBadge(streak, record)
            if (c.id.isNotEmpty()) CategoryIcon(c.icon, c.name, color)
            if (ht != null || skipped) TimeChip(
                if (skipped) "Skipped" else ht!!,
                if (skipped) P.SKIP else if (h.reminders.isNotEmpty()) P.BELL else P.CLOCK,
                done = done,
                overdue = !done && isT && ht != null && mins(ht) < store.minuteTick,
            )
        }
    }
}

@Composable
internal fun StreakBadge(streak: Int, record: Boolean) {
    val tint = if (record) C.Gold else if (streak > 0) C.Flame else C.Muted
    val label = "Streak: $streak" + if (record) ", personal best" else ""
    Row(
        Modifier.height(28.dp).clip(RoundedCornerShape(9.dp))
            .background(if (record) C.Gold.a(0x32) else C.Chip)
            .padding(start = 7.dp, end = 9.dp)
            .semantics { contentDescription = label },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Ic(P.FLAME, 13.dp, tint, fill = true)
        T("$streak", ts(12.5f, 750, if (record) C.Gold else C.Body2, lineHeight = 16f, tabular = true), maxLines = 1)
    }
}
