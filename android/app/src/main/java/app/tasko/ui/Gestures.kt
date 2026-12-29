package app.tasko.ui

import android.os.Build
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.systemGestures
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.animation.core.animate
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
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

internal data class SwipeConfig(
    val start: String = "done",
    val end: String = "open",
    val onWontDo: (String) -> Unit = {},
)

internal val LocalSwipes = staticCompositionLocalOf { SwipeConfig() }

@Composable
internal fun SwipeCard(
    done: Boolean,
    canComplete: Boolean,
    colors: TaskoColors,
    nested: Boolean,
    gesturesEnabled: Boolean = true,
    onComplete: () -> Unit,
    onOpen: () -> Unit,
    onWontDo: (() -> Unit)? = null,
    asideLabel: String = "Won't do",
    rowShape: RoundedCornerShape? = null,
    content: @Composable () -> Unit,
) {
    val config = LocalSwipes.current
    val startAction = config.start
    val endAction = config.end
    val view = LocalView.current
    val reduce = prefersReducedMotion()
    val scope = rememberCoroutineScope()
    val startEnabled = gesturesEnabled && actionEnabled(startAction, canComplete, onWontDo != null)
    val endEnabled = gesturesEnabled && actionEnabled(endAction, canComplete, onWontDo != null)
    val perform by rememberUpdatedState<(String) -> Unit> { action ->
        when (action) {
            "done" -> if (canComplete) onComplete()
            "open" -> onOpen()
            "wontdo" -> onWontDo?.invoke()
        }
    }
    var displacement by remember { mutableFloatStateOf(0f) }
    var settling by remember { mutableStateOf<Job?>(null) }
    var armed by remember { mutableStateOf(false) }
    var direction by remember { mutableStateOf(0) }
    val shape = rowShape ?: RoundedCornerShape(if (nested) 0.dp else TaskoSize.rowCorner)
    val bounds = rememberGestureBounds()
    val drag = bounds.modifier.pointerInput(startEnabled, endEnabled, startAction, endAction, reduce, bounds, gesturesEnabled) {
        if (!gesturesEnabled) return@pointerInput
        try {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                if (bounds.reserved(down.position.x)) return@awaitEachGesture
                val travel = SwipeTravel(size.width.toFloat(), density)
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
                        if (if (movement.x > 0) !startEnabled else !endEnabled) {
                            change.consume()
                            return@awaitEachGesture
                        }
                        settling?.cancel()
                        locked = true
                    }
                    change.consume()
                    distance = when {
                        !startEnabled -> movement.x.coerceAtMost(0f)
                        !endEnabled -> movement.x.coerceAtLeast(0f)
                        else -> movement.x
                    }
                    if (!change.pressed) {
                        cancelled = false
                        break
                    }
                    direction = distance.compareTo(0f)
                    displacement = travel.offset(distance)
                    val ready = travel.armed(distance)
                    if (ready && !armed) view.pulse(HapticFeedbackConstants.CLOCK_TICK)
                    armed = ready
                }
                if (!locked) return@awaitEachGesture
                val result = travel.release(distance, cancelled)
                armed = false
                if (result != 0) {
                    view.pulse(HapticFeedbackConstants.CONFIRM)
                    perform(if (result > 0) startAction else endAction)
                }
                settling = scope.launch {
                    if (!reduce) animate(displacement, 0f, animationSpec = TaskoMotion.settle()) { value, _ ->
                        displacement = value
                    }
                    displacement = 0f
                    direction = 0
                }
            }
        } finally {
            settling?.cancel()
            displacement = 0f
            direction = 0
            armed = false
        }
    }
    Box(Modifier.fillMaxWidth().clip(shape).then(drag)) {
        if (direction != 0) {
            val action = if (direction > 0) startAction else endAction
            val label = when (action) {
                "wontdo" -> asideLabel
                "open" -> "Open"
                else -> if (done) "Undo" else "Done"
            }
            val tint = when (action) {
                "wontdo" -> colors.danger
                "done" -> if (done) colors.accent else colors.complete
                else -> colors.accent
            }
            Box(Modifier.matchParentSize().background(if (armed) tint else colors.sunken)
                .padding(horizontal = 14.dp).clearAndSetSemantics {},
                contentAlignment = if (direction > 0) androidx.compose.ui.AbsoluteAlignment.CenterLeft
                    else androidx.compose.ui.AbsoluteAlignment.CenterRight) {
                Text(label, color = if (armed) onPaint(tint) else colors.ink, style = TaskoTypography.labelLarge,
                    modifier = Modifier.graphicsLayer {
                        val fraction = (abs(displacement) / 80.dp.toPx()).coerceIn(0f, 1f)
                        alpha = fraction
                        if (!reduce) translationX = -direction * (1f - fraction) * 16.dp.toPx()
                    })
            }
        }
        Box(Modifier.fillMaxWidth().graphicsLayer { translationX = displacement }) { content() }
    }
}

private fun actionEnabled(action: String, complete: Boolean, aside: Boolean) = when (action) {
    "done" -> complete
    "wontdo" -> aside
    "open" -> true
    else -> false
}
