package app.tasko.ui

import android.os.Build
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.Alignment
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.DisposableEffect
import app.tasko.data.TaskItem
import androidx.compose.material3.Text
import androidx.compose.material3.Icon
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.graphics.graphicsLayer
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import kotlin.math.abs

private val lastPulse = java.util.WeakHashMap<View, Long>()

internal fun View.pulse(kind: Int = HapticFeedbackConstants.CONTEXT_CLICK) {
    val now = android.os.SystemClock.uptimeMillis()
    if (now - (lastPulse[this] ?: 0L) < 70L) return
    lastPulse[this] = now
    val resolved = if (Build.VERSION.SDK_INT < 30 && (kind == HapticFeedbackConstants.CONFIRM || kind == HapticFeedbackConstants.REJECT)) {
        HapticFeedbackConstants.LONG_PRESS
    } else {
        kind
    }
    performHapticFeedback(resolved)
}

/** Vertical pull: swipe down opens month calendar, swipe up closes it. */
@Composable
internal fun Modifier.calendarPull(
    enabled: Boolean = true,
    monthOpen: Boolean,
    bottomAnchored: Boolean = false,
    onOpen: () -> Unit,
    onClose: () -> Unit,
): Modifier {
    if (!enabled) return this
    val open = rememberUpdatedState(onOpen)
    val close = rememberUpdatedState(onClose)
    val expanded = rememberUpdatedState(monthOpen)
    val view = LocalView.current
    val density = LocalDensity.current
    val distance = with(density) { 48.dp.toPx() }
    return pointerInput(monthOpen, bottomAnchored) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val tracker = VelocityTracker()
            tracker.addPointerInputChange(down)
            var totalX = 0f
            var totalY = 0f
            var locked = false
            val slop = viewConfiguration.touchSlop
            while (true) {
                val event = awaitPointerEvent()
                val change = event.changes.firstOrNull { it.id == down.id } ?: return@awaitEachGesture
                if (event.changes.size != 1 || change.isConsumed) return@awaitEachGesture
                if (!change.pressed) break
                tracker.addPointerInputChange(change)
                val delta = change.positionChange()
                totalX += delta.x
                totalY += delta.y
                if (!locked) {
                    if (abs(totalX) > slop && abs(totalX) > abs(totalY)) return@awaitEachGesture
                    if (abs(totalY) > slop && abs(totalY) > abs(totalX)) locked = true
                }
                if (locked) change.consume()
            }
            if (!locked) return@awaitEachGesture
            val direction = if (bottomAnchored) -1f else 1f
            val velocity = tracker.calculateVelocity().y * direction
            val travel = totalY * direction
            when {
                !expanded.value && (travel >= distance || (velocity >= 900f && travel > slop)) -> {
                    view.pulse()
                    open.value()
                }
                expanded.value && (travel <= -distance || (velocity <= -900f && travel < -slop)) -> {
                    view.pulse()
                    close.value()
                }
            }
        }
    }
}

@Composable
internal fun Modifier.flick(enabled: Boolean = true, onFlick: (Int) -> Unit): Modifier {
    if (!enabled) return this
    val latest = rememberUpdatedState(onFlick)
    val view = LocalView.current
    val density = LocalDensity.current
    val edge = rememberGestureBounds()
    val distance = with(density) { 56.dp.toPx() }
    return then(edge.modifier).pointerInput(edge) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            if (edge.reserved(down.position.x)) return@awaitEachGesture
            val tracker = VelocityTracker()
            tracker.addPointerInputChange(down)
            var totalX = 0f
            var totalY = 0f
            var locked = false
            val slop = viewConfiguration.touchSlop
            while (true) {
                val event = awaitPointerEvent()
                val change = event.changes.firstOrNull { it.id == down.id } ?: return@awaitEachGesture
                if (event.changes.size != 1 || change.isConsumed) return@awaitEachGesture
                if (!change.pressed) break
                tracker.addPointerInputChange(change)
                val delta = change.positionChange()
                totalX += delta.x
                totalY += delta.y
                if (!locked) {
                    if (abs(totalY) > slop && abs(totalY) > abs(totalX)) return@awaitEachGesture
                    if (abs(totalX) > slop && abs(totalX) > abs(totalY)) locked = true
                }
                if (locked) change.consume()
            }
            if (!locked) return@awaitEachGesture
            val velocity = tracker.calculateVelocity().x
            val shift = dayStep(totalX, velocity, distance, slop)
            if (shift != 0) {
                view.pulse()
                latest.value(shift)
            }
        }
    }
}

// Input coordinates are local to a row, but the system owns the window edges.
private class GestureBounds(val view: View, val left: Int, val right: Int) {
    private var origin = 0f
    val modifier = Modifier.onGloballyPositioned { origin = it.positionInWindow().x }
    fun reserved(x: Float) = systemEdge(origin + x, view.rootView.width, left, right)
}

@Composable
private fun rememberGestureBounds(): GestureBounds {
    val view = LocalView.current
    val density = LocalDensity.current
    val direction = LocalLayoutDirection.current
    val insets = WindowInsets.systemGestures
    val left = insets.getLeft(density, direction)
    val right = insets.getRight(density, direction)
    return remember(view, left, right) { GestureBounds(view, left, right) }
}

internal class SwipeConfig(
    val start: String = "done",
    val end: String = "actions",
) {
    var postponing by mutableStateOf<TaskItem?>(null)
    var opened by mutableStateOf<Pair<Any, Int>?>(null)
}

internal val LocalSwipes = staticCompositionLocalOf { SwipeConfig() }

@Composable
internal fun SwipeCard(
    title: String,
    done: Boolean,
    canComplete: Boolean,
    colors: TaskoColors,
    nested: Boolean,
    gesturesEnabled: Boolean = true,
    onComplete: () -> Unit,
    onOpen: () -> Unit,
    onWontDo: (() -> Unit)? = null,
    onPostpone: (() -> Unit)? = null,
    asideLabel: String = "Won't do",
    rowShape: RoundedCornerShape? = null,
    content: @Composable () -> Unit,
) {
    val config = LocalSwipes.current
    val startAction = config.start
    val endAction = config.end
    val view = LocalView.current
    val reduce = prefersReducedMotion()
    val token = remember { Any() }
    val opened = config.opened?.takeIf { it.first === token }?.second ?: 0
    fun close() { if (config.opened?.first === token) config.opened = null }
    DisposableEffect(config) { onDispose { close() } }
    BackHandler(opened != 0) { close() }
    val actions = buildList {
        if (onPostpone != null) add("postpone") else add("open")
        if (onWontDo != null) add("wontdo")
    }
    fun buttons(setting: String) = when (setting) {
        "actions" -> actions
        "done" -> if (canComplete) listOf("done") else emptyList()
        "wontdo" -> if (onWontDo != null) listOf("wontdo") else emptyList()
        "open" -> listOf("open")
        else -> emptyList()
    }
    fun label(action: String) = when (action) {
        "postpone" -> "Postpone"
        "wontdo" -> asideLabel
        "open" -> "Open"
        else -> if (done) "Undo" else "Done"
    }
    fun perform(action: String) {
        close()
        when (action) {
            "postpone" -> onPostpone?.invoke()
            "wontdo" -> onWontDo?.invoke()
            "open" -> onOpen()
            "done" -> onComplete()
        }
    }
    val start = buttons(startAction)
    val end = buttons(endAction)
    val startEnabled = start.isNotEmpty()
    val endEnabled = end.isNotEmpty()
    var displacement by remember { mutableFloatStateOf(0f) }
    var dragging by remember { mutableStateOf(false) }
    var armed by remember { mutableStateOf(false) }
    val density = LocalDensity.current
    val buttonWidth = (100 * density.fontScale.coerceIn(1f, 1.3f)).dp
    val buttonPx = with(density) { buttonWidth.toPx() }
    var rowWidth by remember { mutableFloatStateOf(0f) }
    fun width(side: Int) = minOf(rowWidth * .88f, buttonPx * (if (side > 0) start else end).size)
    val target = if (dragging) displacement else opened * width(opened)
    val offset by animateFloatAsState(target, if (reduce || dragging) snap() else TaskoMotion.settle(), label = "Swipe buttons")
    val currentSide by rememberUpdatedState(opened)
    val shape = rowShape ?: RoundedCornerShape(if (nested) 0.dp else TaskoSize.rowCorner)
    val bounds = rememberGestureBounds()
    val drag = bounds.modifier.pointerInput(start, end, bounds, gesturesEnabled, buttonPx, rowWidth) {
        if (!gesturesEnabled) { close(); return@pointerInput }
        try {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                if (bounds.reserved(down.position.x)) return@awaitEachGesture
                val initial = currentSide
                val travel = SwipeTravel(size.width.toFloat(), this.density)
                val slop = viewConfiguration.touchSlop
                var locked = false
                var distance = 0f
                var cancelled = true
                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (change.isConsumed || event.changes.size != 1) break
                    if (!change.pressed && !locked) break
                    val movement = change.position - down.position
                    if (!locked) {
                        if (abs(movement.y) > slop && abs(movement.y) >= abs(movement.x)) break
                        if (abs(movement.x) <= slop) continue
                        // A disabled action still owns this horizontal gesture. Never page the board.
                        if (initial == 0 && (if (movement.x > 0) !startEnabled else !endEnabled)) {
                            change.consume()
                            return@awaitEachGesture
                        }
                        dragging = true
                        locked = true
                    }
                    change.consume()
                    distance = movement.x
                    displacement = (initial * width(initial) + distance).coerceIn(
                        if (initial > 0) 0f else -width(-1),
                        if (initial < 0) 0f else width(1),
                    )
                    if (!change.pressed) {
                        cancelled = false
                        break
                    }
                    val ready = travel.reveal(initial, distance, false) != initial
                    if (ready && !armed) view.pulse(HapticFeedbackConstants.CLOCK_TICK)
                    armed = ready
                }
                if (!locked) return@awaitEachGesture
                val side = travel.reveal(initial, distance, cancelled)
                config.opened = if (side != 0 && width(side) > 0) token to side else null
                dragging = false
                armed = false
            }
        } finally {
            dragging = false
            armed = false
        }
    }
    Box(Modifier.fillMaxWidth().clip(shape).onGloballyPositioned { rowWidth = it.size.width.toFloat() }.then(drag)) {
        val side = if (abs(offset) < 0.5f) 0 else offset.compareTo(0f)
        if (side != 0) {
            val visible = if (side > 0) start else end
            Box(Modifier.matchParentSize()) {
                Row(Modifier.align(if (side > 0) androidx.compose.ui.AbsoluteAlignment.CenterLeft else androidx.compose.ui.AbsoluteAlignment.CenterRight)
                    .width(with(density) { width(side).toDp() }).fillMaxHeight()) {
                    visible.forEach { action ->
                        val tint = when (action) {
                            "done" -> colors.complete
                            "wontdo" -> colors.danger
                            else -> colors.accent
                        }
                        Box(Modifier.weight(1f).fillMaxHeight().background(tint)
                            .clickable(enabled = opened == side && !dragging, role = Role.Button) { perform(action) },
                            contentAlignment = Alignment.Center) {
                            Text(label(action), color = onPaint(tint), style = TaskoTypography.labelMedium,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                        }
                    }
                }
            }
        }
        Box(Modifier.fillMaxWidth().graphicsLayer { translationX = offset }.semantics {
            customActions = actions.map { action -> CustomAccessibilityAction(label(action)) { perform(action); true } }
        }) {
            content()
            if (opened != 0) {
                // Keep the item identifiable even when its entire title slid off screen.
                Box(Modifier.matchParentSize().background(colors.card)
                    .clickable(role = Role.Button, onClickLabel = "Close actions") { close() }) {
                    Row(Modifier.align(if (opened < 0) androidx.compose.ui.AbsoluteAlignment.CenterRight else androidx.compose.ui.AbsoluteAlignment.CenterLeft)
                        .width(with(density) { (rowWidth - width(opened)).toDp() })
                        .padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(title, modifier = Modifier.weight(1f), color = colors.ink, style = TaskoTypography.labelLarge,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Icon(CloseMark, null, tint = colors.muted, modifier = Modifier.padding(start = 4.dp).size(16.dp))
                    }
                }
            }
        }
    }
}
