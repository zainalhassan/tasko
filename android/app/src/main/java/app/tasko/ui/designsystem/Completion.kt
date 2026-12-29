package app.tasko.ui

import android.view.HapticFeedbackConstants
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

@Composable
internal fun pressScale(pressed: Boolean, reduce: Boolean) = animateFloatAsState(
    if (pressed && !reduce) .90f else 1f,
    if (reduce) snap() else if (pressed) TaskoMotion.press() else TaskoMotion.release(),
    label = "Press and release",
)

/** A short-lived input marker shared by the swipe, checkbox and streak indicator.
 * It never changes the underlying task or habit state. */
internal class CompletionInput {
    private var activatedAt: Long? = null

    fun mark() { activatedAt = android.os.SystemClock.uptimeMillis() }

    fun consume(): Boolean {
        val time = activatedAt ?: return false
        activatedAt = null
        return android.os.SystemClock.uptimeMillis() - time < 1000L
    }
}

@Composable
internal fun CheckBox(
    done: Boolean,
    fill: Color,
    onFill: Color,
    label: String,
    celebrate: Boolean = true,
    enabled: Boolean = true,
    waiting: Boolean = false,
    segments: List<Boolean> = emptyList(),
    progressLabel: String = "",
    fraction: Float? = null,
    input: CompletionInput = remember { CompletionInput() },
    onClick: () -> Unit,
) {
    val reduce = prefersReducedMotion()
    val speed = LocalCheckSpeed.current
    val view = LocalView.current
    val bg by animateColorAsState(if (waiting) fill.copy(alpha = 0.25f) else if (done) fill else Color.Transparent, tween(if (reduce) 0 else TaskoMotion.Exit), label = "check")
    val background = MaterialTheme.colorScheme.surface
    val outline = needsOutline(fill, background)
    val visibleInk = if (outline) contrastInk(background) else fill
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val compression by pressScale(pressed, reduce)
    val ring = remember { Animatable(1f) }
    val rebound = remember { Animatable(1f) }
    val stroke by animateFloatAsState(
        if (done) 1f else 0f,
        if (reduce) snap() else tween(TaskoMotion.Change * speed, easing = TaskoMotion.Ease),
        label = "Check stroke",
    )
    LaunchedEffect(done, reduce) {
        val play = input.consume() && done && !waiting && celebrate && !reduce
        if (play) {
            launch {
                ring.snapTo(0f)
                ring.animateTo(1f, tween(TaskoMotion.Ring * speed, easing = TaskoMotion.Ease))
            }
            rebound.snapTo(.72f)
            rebound.animateTo(1f, TaskoMotion.celebrate(speed))
        } else {
            ring.snapTo(1f)
            rebound.snapTo(1f)
        }
    }
    Box(
        Modifier.size(TaskoSize.target).clip(CircleShape)
            .semantics {
                contentDescription = label
                if (waiting) stateDescription = "Waiting for others"
                else if (segments.isNotEmpty()) {
                    val checkState = if (done) "Checked" else "Unchecked"
                    stateDescription = "$checkState, ${segments.count { it }} of ${segments.size} $progressLabel"
                }
            }
            .toggleable(value = done, interactionSource = source, indication = null, enabled = enabled, role = Role.Checkbox) {
                if (!done) input.mark()
                view.pulse(if (done) HapticFeedbackConstants.CONTEXT_CLICK else HapticFeedbackConstants.CONFIRM)
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        if (outline) Box(Modifier.size(25.dp).border(1.dp, visibleInk.copy(alpha = .66f), CircleShape))
        if (segments.isNotEmpty()) {
            Canvas(Modifier.size(32.dp)) {
                val stroke = 2.dp.toPx()
                val inset = stroke / 2
                val bounds = Size(size.width - stroke, size.height - stroke)
                val segment = 360f / segments.size
                val gap = if (segments.size == 1) 0f else minOf(8f, segment / 3)
                segments.forEachIndexed { index, checked ->
                    drawArc(
                        color = if (checked) fill else visibleInk.copy(alpha = 0.25f),
                        startAngle = -90f + index * segment + gap / 2,
                        sweepAngle = segment - gap,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = bounds,
                        style = Stroke(stroke),
                    )
                }
            }
        }
        Box(
            Modifier.size(22.dp).graphicsLayer {
                val spread = 0.85f + ring.value * 1.25f
                scaleX = spread
                scaleY = spread
                alpha = (1f - ring.value) * 0.5f
            }.border(1.5.dp, fill, CircleShape),
        )
        Box(
            Modifier.size(23.dp).graphicsLayer {
                scaleX = compression * rebound.value
                scaleY = scaleX
            }.background(bg, CircleShape).border(1.5.dp, fill, CircleShape)
                .clearAndSetSemantics {},
            contentAlignment = Alignment.Center,
        ) {
            if (fraction != null && fraction > 0f && fraction < 1f) {
                Canvas(Modifier.matchParentSize()) { drawArc(fill, -90f, 360f * fraction, useCenter = true) }
            }
            if (waiting) {
                Box(Modifier.size(10.dp, 2.dp).background(visibleInk, RoundedCornerShape(1.dp)))
            } else if (stroke > 0f) {
                Canvas(Modifier.size(15.dp)) {
                    val start = Offset(size.width * .13f, size.height * .51f)
                    val corner = Offset(size.width * .40f, size.height * .77f)
                    val end = Offset(size.width * .89f, size.height * .23f)
                    val weight = 2.2.dp.toPx()
                    drawLine(onFill, start, start + (corner - start) * (stroke / .34f).coerceAtMost(1f), weight, StrokeCap.Round)
                    if (stroke > .34f) {
                        drawLine(onFill, corner, corner + (end - corner) * ((stroke - .34f) / .66f), weight, StrokeCap.Round)
                    }
                }
            }
        }
    }
}
internal val LocalCheckSpeed = compositionLocalOf { 1 }

/** Keep stable list keys until the completion stroke has had time to draw. */
internal class FinishingRows {
    private val active = mutableStateMapOf<String, Any>()

    operator fun contains(id: String) = id in active

    fun update(id: String, hold: Boolean, scope: kotlinx.coroutines.CoroutineScope) {
        if (!hold) {
            active.remove(id)
            return
        }
        val activation = Any()
        active[id] = activation
        scope.launch {
            kotlinx.coroutines.delay(TaskoMotion.CheckHold)
            if (active[id] === activation) active.remove(id)
        }
    }
}

internal const val DayCompleteMessage = "All tasks due today are done!"

/** Only rendered for a successful local completion. No second haptic on top of the check. */
@Composable
internal fun DayCompleteBadge(colors: TaskoColors) {
    val reduce = prefersReducedMotion()
    val scale = remember { Animatable(if (reduce) 1f else .55f) }
    val burst = remember { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(reduce) {
        if (reduce) {
            scale.snapTo(1f)
            burst.snapTo(1f)
        } else {
            launch { scale.animateTo(1f, TaskoMotion.celebrate()) }
            burst.animateTo(1f, tween(TaskoMotion.Streak, easing = LinearOutSlowInEasing))
        }
    }
    Canvas(Modifier.size(44.dp)) {
        val radius = 12.dp.toPx() * scale.value
        drawCircle(colors.complete, radius)
        val p = burst.value
        val weight = 2.dp.toPx()
        val ink = onPaint(colors.complete)
        val corner = center + Offset(-.15f, .34f) * radius
        drawLine(ink, center + Offset(-.49f, -.02f) * radius, corner, weight, StrokeCap.Round)
        drawLine(ink, corner, center + Offset(.51f, -.34f) * radius, weight, StrokeCap.Round)
        if (p < 1f) repeat(8) { i ->
            val angle = i * Math.PI / 4 + p * .3
            val unit = Offset(kotlin.math.cos(angle).toFloat(), kotlin.math.sin(angle).toFloat())
            val start = center + unit * ((12 + p * 9).dp.toPx())
            val tint = when (i % 3) { 0 -> colors.complete; 1 -> colors.accent; else -> colors.habit }
            drawLine(tint.copy(alpha = 1f - p), start, start + unit * (4.dp.toPx() * (1f - p)), weight, StrokeCap.Round)
        }
    }
}
