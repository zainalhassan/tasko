package app.tasko.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.tasko.core.DAYS
import app.tasko.core.MONTHS
import app.tasko.core.Store
import app.tasko.core.addDays
import app.tasko.core.addMonths
import app.tasko.core.grid
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private const val ROW = 44f

/** The week strip: swipe sideways to change week (or month), drag down to open the month. */
@Composable
fun WeekStrip(store: Store, accent: Color) {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current.density
    val slop = LocalViewConfiguration.current.touchSlop
    val ws = store.data.weekStart
    val p = remember { Animatable(if (store.expanded) 1f else 0f) }
    // While the strip changes height, the list below must follow it exactly, not on its own spring.
    val moving = p.isRunning || (p.value != 0f && p.value != 1f)
    androidx.compose.runtime.SideEffect { if (store.stripMoving != moving) store.stripMoving = moving }
    val dx = remember { Animatable(0f) }
    var still by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }

    fun moveAnchor(dir: Int) {
        store.anchor = if (store.expanded) store.anchor.addMonths(dir) else store.anchor.addDays(7 * dir)
    }

    BoxWithConstraints(Modifier.padding(horizontal = 16.dp).fillMaxWidth()) {
        val sw = maxWidth.value
        fun shift(dir: Int) {
            pending?.cancel()
            pending = scope.launch {
                dx.animateTo(-dir * sw, M.smooth())
                still = true
                moveAnchor(dir)
                dx.snapTo(0f)
                still = false
            }
        }
        Column(
            Modifier.fillMaxWidth().card(22.dp).padding(top = 8.dp, bottom = 4.dp)
                .semantics { contentDescription = "Calendar" }
                .pointerInput(store.expanded, ws) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        var axis = 0
                        var tx = 0f
                        var ty = 0f
                        val p0 = p.value
                        val vt = VelocityTracker()
                        vt.addPosition(down.uptimeMillis, down.position)
                        while (true) {
                            val ev = awaitPointerEvent()
                            val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                            if (!ch.pressed) break
                            val d = ch.positionChange()
                            tx += d.x; ty += d.y
                            vt.addPosition(ch.uptimeMillis, ch.position)
                            if (axis == 0) {
                                if (abs(tx) < slop && abs(ty) < slop) continue
                                axis = if (abs(tx) > abs(ty)) 1 else 2
                                pending?.cancel()
                            }
                            ch.consume()
                            if (axis == 2) {
                                val rows = grid(store.anchor, ws).rows
                                var np = p0 + (ty / density) / ((rows - 1) * ROW)
                                np = if (np < 0f) np * 0.25f else if (np > 1f) 1f + (np - 1f) * 0.25f else np
                                scope.launch { p.snapTo(np) }
                            } else scope.launch { dx.snapTo(tx / density) }
                        }
                        if (axis == 0) return@awaitEachGesture
                        val v = vt.calculateVelocity()
                        if (axis == 2) {
                            val vy = v.y / density / 1000f
                            val target = if (vy > 0.35f) 1f else if (vy < -0.35f) 0f else if (p.value > 0.5f) 1f else 0f
                            if ((target == 1f) != store.expanded) store.buzz(app.tasko.core.Buzz.Tick)
                            store.expanded = target == 1f
                            scope.launch { p.animateTo(target, M.smooth()) }
                        } else {
                            val vx = v.x / density / 1000f
                            val x = dx.value
                            val dir = if (x < -sw * 0.25f || vx < -0.45f) 1 else if (x > sw * 0.25f || vx > 0.45f) -1 else 0
                            if (dir != 0) shift(dir) else scope.launch { dx.animateTo(0f, M.smooth()) }
                        }
                    }
                },
        ) {
            val T = store.today
            val isT = store.sel == T
            Row(Modifier.padding(start = 16.dp, end = 6.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                T(MONTHS[store.anchor.monthNumber - 1] + " " + store.anchor.year, ts(15f, 750), Modifier.weight(1f))
                AnimatedVisibility(!isT || store.anchor != T, enter = scaleIn(M.bouncy()) + fadeIn(), exit = scaleOut(M.snappy()) + fadeOut()) {
                    Box(
                        Modifier.padding(end = 4.dp).height(32.dp).press { store.goToday() }.clip(RoundedCornerShape(10.dp)).background(accent.a(0x1F)).padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) { T("Today", ts(13f, 800, C.AccentText)) }
                }
                IconBox(P.BACK, 40.dp, Color.Transparent, iconSize = 20.dp, stroke = 2.2f, radius = 12.dp, label = if (store.expanded) "Previous month" else "Previous week") { shift(-1) }
                IconBox(P.NEXT, 40.dp, Color.Transparent, iconSize = 20.dp, stroke = 2.2f, radius = 12.dp, label = if (store.expanded) "Next month" else "Next week") { shift(1) }
            }
            val dow = if (ws == 1) listOf("M", "T", "W", "T", "F", "S", "S") else listOf("S", "M", "T", "W", "T", "F", "S")
            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                dow.forEach { T(it, ts(11f, 750, C.Muted2, lineHeight = 16f).copy(textAlign = androidx.compose.ui.text.style.TextAlign.Center), Modifier.weight(1f)) }
            }
            val pc = p.value.coerceIn(0f, 1f)
            val rowsNow = grid(store.anchor, ws).rows
            val h = ROW + p.value.coerceIn(-0.12f, 1.1f) * (rowsNow - 1) * ROW
            val anchors = if (store.expanded) listOf(store.anchor.addMonths(-1), store.anchor, store.anchor.addMonths(1))
            else listOf(store.anchor.addDays(-7), store.anchor, store.anchor.addDays(7))
            val openDates = remember(store.data.tasks) { store.data.tasks.filter { !it.done && !it.wont }.map { it.date }.toSet() }
            Box(Modifier.fillMaxWidth().height(h.dp).clipToBounds()) {
                // Measure every week before translating the selected one into the viewport.
                Row(
                    Modifier.requiredWidth((sw * 3).dp)
                        .wrapContentHeight(Alignment.Top, unbounded = true)
                        .graphicsLayer { translationX = dx.value * density }
                ) {
                    anchors.forEach { a ->
                        val g = grid(a, ws)
                        Column(Modifier.requiredWidth(sw.dp).graphicsLayer { translationY = -g.rowIdx * ROW * (1 - pc) * density }) {
                            g.cells.chunked(7).forEach { week ->
                                Row(Modifier.fillMaxWidth()) {
                                    week.forEach { d ->
                                        DayCell(store, d, g.month, pc, accent, openDates, still, Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }
            // Swiping the strip opens the month; tapping the handle does too (and screen readers use it).
            Box(
                Modifier.fillMaxWidth().tap {
                    val open = !store.expanded
                    store.buzz(app.tasko.core.Buzz.Tick)
                    store.expanded = open
                    scope.launch { p.animateTo(if (open) 1f else 0f, M.smooth()) }
                }.semantics { contentDescription = if (store.expanded) "Show week" else "Show month" }.padding(top = 4.dp, bottom = 2.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.size(36.dp, 4.dp).clip(RoundedCornerShape(2.dp)).background(C.Handle))
            }
        }
    }
}

@Composable
private fun DayCell(store: Store, d: kotlinx.datetime.LocalDate, month: Int, pc: Float, accent: Color, openDates: Set<String>, still: Boolean, modifier: Modifier) {
    val T = store.today
    val k = d.toString()
    val isSel = d == store.sel
    val isToday = d == T
    val outside = d.monthNumber != month
    val prog = store.progress(d)
    val dot = k > T.toString() && k in openDates
    val bg by animateColorAsState(if (isSel) C.Ink else Color.Transparent, if (still) snap() else tween(260), label = "dbg")
    val fg by animateColorAsState(if (isSel) C.White else if (isToday) C.AccentText else C.Ink, if (still) snap() else tween(260), label = "dfg")
    Box(
        modifier.height(44.dp).graphicsLayer { alpha = if (outside) 1f - 0.7f * pc else 1f }
            .tap { store.pick(d) }
            .semantics { contentDescription = DAYS[d.dayOfWeek.ordinal.let { (it + 1) % 7 }] + " " + d.dayOfMonth + " " + MONTHS[d.monthNumber - 1] + (prog?.let { ", ${(it * 100).roundToInt()}% done" } ?: "") },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(36.dp).clip(CircleShape).background(bg), contentAlignment = Alignment.Center) {
            if (prog != null) Ring(prog, if (isSel) C.White else if (prog >= 0.999f) C.Green2 else accent, if (isSel) C.White.copy(alpha = 0.22f) else C.RingTrack, 36.dp, 2.5.dp, animate = !still)
            T("${d.dayOfMonth}", ts(14f, if (isSel || isToday) 800 else 600, fg))
            if (dot) Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 3.dp).size(4.dp).clip(CircleShape).background(if (isSel) C.White else accent))
        }
    }
}
