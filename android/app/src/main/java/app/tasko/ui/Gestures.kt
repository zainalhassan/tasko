package app.tasko.ui

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import kotlinx.coroutines.delay
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                if (!change.pressed) break
                if (!locked && change.isConsumed) return@awaitEachGesture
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
    val edge = with(density) { 36.dp.toPx() }
    val distance = with(density) { 56.dp.toPx() }
    return pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            if (down.position.x < edge || down.position.x > size.width - edge) return@awaitEachGesture
            val tracker = VelocityTracker()
            tracker.addPointerInputChange(down)
            var totalX = 0f
            var totalY = 0f
            var locked = false
            val slop = viewConfiguration.touchSlop
            while (true) {
                val event = awaitPointerEvent()
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                if (!change.pressed) break
                if (!locked && change.isConsumed) return@awaitEachGesture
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
            val shift = when {
                totalX <= -distance || (velocity <= -900f && totalX < -slop) -> 1
                totalX >= distance || (velocity >= 900f && totalX > slop) -> -1
                else -> 0
            }
            if (shift != 0) {
                view.pulse()
                latest.value(shift)
            }
        }
    }
}

@Composable
internal fun Modifier.edgeBack(enabled: Boolean = true, onBack: () -> Unit): Modifier {
    if (!enabled) return this
    val latest = rememberUpdatedState(onBack)
    val view = LocalView.current
    val density = LocalDensity.current
    val edge = with(density) { 32.dp.toPx() }
    val trigger = with(density) { 72.dp.toPx() }
    return pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            if (down.position.x > edge) return@awaitEachGesture
            var dragged = 0f
            var across = 0f
            var locked = false
            val slop = viewConfiguration.touchSlop
            while (true) {
                val event = awaitPointerEvent()
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                if (!change.pressed) break
                if (!locked && change.isConsumed) return@awaitEachGesture
                val delta = change.positionChange()
                dragged += delta.x
                across += delta.y
                if (!locked) {
                    if (abs(across) > slop && abs(across) > dragged) return@awaitEachGesture
                    if (dragged > slop) locked = true
                }
                if (locked) change.consume()
            }
            if (locked && dragged > trigger) {
                view.pulse()
                latest.value()
            }
        }
    }
}

internal data class SwipeConfig(
    val start: String = "done",
    val end: String = "open",
    val onWontDo: (String) -> Unit = {},
)

internal val LocalSwipes = staticCompositionLocalOf { SwipeConfig() }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SwipeCard(
    done: Boolean,
    canComplete: Boolean,
    tone: Color,
    onTone: Color,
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
    val complete by rememberUpdatedState(onComplete)
    val open by rememberUpdatedState(onOpen)
    val wont by rememberUpdatedState(onWontDo ?: {})
    val allowComplete by rememberUpdatedState(canComplete)
    val canAside = onWontDo != null
    val view = LocalView.current
    val state = rememberSwipeToDismissBoxState(positionalThreshold = { width -> width * 0.5f })
    LaunchedEffect(state) {
        var crossed = false
        snapshotFlow { state.progress to state.dismissDirection }
            .collect { (progress, dir) ->
                if (dir != SwipeToDismissBoxValue.Settled && progress >= 0.5f && !crossed) {
                    crossed = true
                    view.pulse(android.view.HapticFeedbackConstants.CLOCK_TICK)
                }
                if (dir == SwipeToDismissBoxValue.Settled) crossed = false
            }
    }
    fun allowed(action: String): Boolean = when (action) {
        "off" -> false
        "done" -> allowComplete
        "wontdo" -> canAside
        "open" -> true
        else -> false
    }
    fun act(action: String) {
        when (action) {
            "done" -> if (allowComplete) complete()
            "wontdo" -> if (canAside) wont()
            "open" -> open()
        }
    }
    var acted by remember { mutableStateOf(false) }
    LaunchedEffect(state.currentValue) {
        when (state.currentValue) {
            SwipeToDismissBoxValue.StartToEnd -> {
                if (!acted && allowed(startAction) && state.progress >= 0.5f) {
                    acted = true
                    view.pulse(HapticFeedbackConstants.CONFIRM)
                    act(startAction)
                }
                state.reset()
            }
            SwipeToDismissBoxValue.EndToStart -> {
                if (!acted && allowed(endAction) && state.progress >= 0.5f) {
                    acted = true
                    view.pulse()
                    act(endAction)
                }
                state.reset()
            }
            SwipeToDismissBoxValue.Settled -> {
                acted = false
            }
            else -> Unit
        }
    }
    fun label(action: String): String = when (action) {
        "wontdo" -> asideLabel
        "open" -> "Open"
        "done" -> if (done) "Undo" else "Done"
        else -> ""
    }
    val resting = state.targetValue == SwipeToDismissBoxValue.Settled && state.currentValue == SwipeToDismissBoxValue.Settled
    val shape = rowShape ?: RoundedCornerShape(if (nested) 0.dp else 18.dp)
    SwipeToDismissBox(
        state = state,
        enableDismissFromStartToEnd = gesturesEnabled && allowed(startAction),
        enableDismissFromEndToStart = gesturesEnabled && allowed(endAction),
        gesturesEnabled = gesturesEnabled,
        backgroundContent = {
            Row(
                Modifier.fillMaxSize().clip(shape).background(if (resting) Color.Transparent else colors.sunken).padding(horizontal = 18.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (!resting && startAction != "off") Text(label(startAction), color = tone, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                if (!resting && endAction != "off") Text(label(endAction), color = colors.muted, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            }
        },
        modifier = if (nested) Modifier else Modifier.clip(shape),
    ) {
        content()
    }
}
