package app.tasko.ui

import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Springy press feedback (scale to 0.9) plus click, like the prototype's `.press`. */
fun Modifier.press(enabled: Boolean = true, role: Role = Role.Button, label: String? = null, onClick: () -> Unit): Modifier = composed {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val s by animateFloatAsState(if (pressed && enabled) 0.9f else 1f, M.bouncy(), label = "press")
    this.graphicsLayer { scaleX = s; scaleY = s }
        .clickable(src, indication = null, enabled = enabled, onClickLabel = label, role = role, onClick = onClick)
}

/** Plain click with no ripple. */
fun Modifier.tap(enabled: Boolean = true, role: Role = Role.Button, onClick: () -> Unit): Modifier = composed {
    clickable(remember { MutableInteractionSource() }, indication = null, enabled = enabled, role = role, onClick = onClick)
}

fun Modifier.card(radius: Dp = 18.dp, bg: Color = C.White): Modifier =
    this.shadow(1.dp, RoundedCornerShape(radius), ambientColor = Color(0x10161628), spotColor = Color(0x10161628))
        .clip(RoundedCornerShape(radius))
        .background(bg)

@Composable
fun T(text: String, style: TextStyle, modifier: Modifier = Modifier, maxLines: Int = Int.MAX_VALUE) {
    Text(text, modifier, style = style, maxLines = maxLines, overflow = if (maxLines == 1) TextOverflow.Ellipsis else TextOverflow.Clip, softWrap = maxLines != 1)
}

@Composable
fun SectionLabel(text: String, count: String = "", color: Color = C.Muted, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        T(text.uppercase(), Label.copy(color = color))
        if (count.isNotEmpty()) T(" $count", Label.copy(color = C.Muted2))
    }
}

/** Springy on/off switch, 52×32. */
@Composable
fun Toggle(on: Boolean, accent: Color = C.Accent) {
    val track by animateColorAsState(if (on) accent else C.Handle, tween(220), label = "track")
    val x by androidx.compose.animation.core.animateDpAsState(if (on) 20.dp else 0.dp, M.bouncy(), label = "knob")
    Box(Modifier.size(52.dp, 32.dp).glossy(track, RoundedCornerShape(16.dp))) {
        Box(Modifier.padding(4.dp).offset(x = x).size(24.dp).shadow(2.dp, CircleShape).background(C.White, CircleShape))
    }
}

/** Each slot has its own arc, so even an empty or full goal shows the individual steps. */
@Composable
internal fun StepRing(steps: Int, color: Color, diameter: Dp, stroke: Dp, animate: Boolean = true, checked: (Int) -> Boolean) {
    if (steps <= 0) return
    val tints = List(steps) { i ->
        animateColorAsState(
            if (checked(i)) color else color.a(0x36),
            tween(if (animate) 200 else 0),
            label = "step",
        )
    }
    Canvas(Modifier.size(diameter)) {
        val width = stroke.toPx()
        val side = size.minDimension - width
        val sector = 360f / steps
        // Convert the desired gap along the circumference to degrees.
        val gap = if (steps == 1) 0f else minOf(sector * 0.35f, 360f * (width + 1.dp.toPx()) / (side * kotlin.math.PI.toFloat()))
        tints.forEachIndexed { index, tint ->
            drawArc(
                color = tint.value,
                startAngle = -90f + index * sector + gap / 2f,
                sweepAngle = sector - gap,
                useCenter = false,
                topLeft = Offset(width / 2f, width / 2f),
                size = Size(side, side),
                style = Stroke(width, cap = StrokeCap.Butt),
            )
        }
    }
}

/** Progress ring drawn from 12 o'clock. */
@Composable
fun Ring(progress: Float, color: Color, track: Color, size: Dp, stroke: Dp, modifier: Modifier = Modifier, animate: Boolean = true) {
    val p by animateFloatAsState(progress.coerceIn(0f, 1f), if (animate) M.bouncy() else tween(0), label = "ring")
    Canvas(modifier.size(size)) {
        val sw = stroke.toPx()
        val d = this.size.width - sw
        val tl = Offset(sw / 2, sw / 2)
        drawArc(track, 0f, 360f, false, tl, Size(d, d), style = Stroke(sw))
        if (p > 0.001f) drawArc(color, -90f, 360f * p, false, tl, Size(d, d), style = Stroke(sw, cap = StrokeCap.Round))
    }
}

/** The pop keyframes: 0.55 → 1.18 → 1. Replays whenever [trigger] changes to a non-null value. */
@Composable
fun popScale(trigger: Any?, durationMs: Int = 520): Float {
    val a = remember { Animatable(1f) }
    LaunchedEffect(trigger) {
        if (trigger != null) {
            a.snapTo(0.55f)
            a.animateTo(1f, keyframes { durationMillis = durationMs; 1.18f at (durationMs * 0.55f).toInt(); 1f at durationMs })
        }
    }
    return a.value
}

/** Round checkbox used by tasks and subtasks. */
@Composable
fun CheckCircle(done: Boolean, color: Color, size: Dp, border: Dp, tick: Dp, popKey: Any?, fillColor: Color = color, animate: Boolean = true) {
    val bg by animateColorAsState(if (done) fillColor else Color.Transparent, if (animate) tween(160) else tween(0), label = "check")
    val tickA by animateFloatAsState(if (done) 1f else 0f, if (animate) tween(150) else tween(0), label = "tick")
    val s = popScale(popKey)
    Box(
        Modifier.size(size).graphicsLayer { scaleX = s; scaleY = s }.glossy(bg, CircleShape).border(border, color, CircleShape),
        contentAlignment = Alignment.Center,
    ) { Ic(P.CHECK, tick, C.OnColor.copy(alpha = tickA), stroke = if (size > 26.dp) 3.2f else if (size < 21.dp) 3.6f else 3.2f) }
}

/** A number that rolls in from above when it changes. */
@Composable
fun RollText(value: String, style: TextStyle, animate: Boolean = true) {
    AnimatedContent(
        targetState = value,
        transitionSpec = {
            if (animate) (slideInVertically(M.bouncy()) { -it * 7 / 10 } + fadeIn(tween(200))) togetherWith fadeOut(tween(0))
            else fadeIn(tween(0)) togetherWith fadeOut(tween(0))
        },
        label = "roll",
    ) { T(it, style) }
}

/** Filled pill button used for primary actions. */
@Composable
fun PrimaryButton(text: String, bg: Color, fg: Color = C.OnColor, enabled: Boolean = true, height: Dp = 54.dp, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier.fillMaxWidth().height(height).press(enabled) { onClick() }
            .graphicsLayer { alpha = if (enabled) 1f else 0.45f }
            .glossy(bg, RoundedCornerShape(16.dp)),
        contentAlignment = Alignment.Center,
    ) { T(text, ts(16f, 800, fg)) }
}

/** Dark-or-grey choice chip (40 tall). */
@Composable
fun ChoiceChip(label: String, sel: Boolean, modifier: Modifier = Modifier, height: Dp = 40.dp, onClick: () -> Unit) {
    val bg by animateColorAsState(if (sel) C.Ink else C.Chip, tween(200), label = "chip")
    val fg by animateColorAsState(if (sel) C.White else C.Ink, tween(200), label = "chipfg")
    Box(
        modifier.height(height).press { onClick() }.clip(RoundedCornerShape(12.dp)).background(bg).padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) { T(label, ts(13.5f, 750, fg)) }
}

@Composable
fun IconBox(d: String, size: Dp = 44.dp, bg: Color = C.White, fg: Color = C.Ink, iconSize: Dp = 22.dp, stroke: Float = 2.3f, radius: Dp = 14.dp, label: String? = null, onClick: () -> Unit) {
    Box(
        Modifier.size(size).press(label = label) { onClick() }.clip(RoundedCornerShape(radius)).background(bg),
        contentAlignment = Alignment.Center,
    ) { Ic(d, iconSize, fg, stroke = stroke) }
}

@Composable
fun Handle() {
    Box(Modifier.fillMaxWidth().padding(bottom = 10.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.size(36.dp, 4.dp).clip(RoundedCornerShape(2.dp)).background(C.Handle))
    }
}

@Composable
fun RowScope.Spacer1() = Box(Modifier.weight(1f))

@Composable
fun Gap(h: Dp) = Box(Modifier.height(h).width(1.dp))

@Composable
fun Col(modifier: Modifier = Modifier, gap: Dp = 0.dp, content: @Composable () -> Unit) =
    Column(modifier, verticalArrangement = Arrangement.spacedBy(gap)) { content() }

/** The profile picture, or the first letter of the name on the accent colour. */
@androidx.compose.runtime.Composable
fun Avatar(store: app.tasko.core.Store, size: androidx.compose.ui.unit.Dp, textSize: Float, accent: Color, modifier: Modifier = Modifier, name: String = store.data.name) {
    val img = store.avatar
    Box(modifier.size(size).glossy(accent, androidx.compose.foundation.shape.CircleShape), contentAlignment = androidx.compose.ui.Alignment.Center) {
        if (img != null) androidx.compose.foundation.Image(
            img, contentDescription = "Profile photo", modifier = Modifier.matchParentSize(),
            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
        ) else T(name.trim().ifEmpty { "T" }.take(1).uppercase(), ts(textSize, 800, C.OnColor))
    }
}

/** An avatar that opens the photo picker, with a small camera badge. */
@androidx.compose.runtime.Composable
fun PhotoAvatar(store: app.tasko.core.Store, size: androidx.compose.ui.unit.Dp, textSize: Float, accent: Color, name: String = store.data.name) {
    val pick = app.tasko.rememberPhotoPicker { store.setPhoto(it) }
    Box(Modifier.size(size).press(label = if (store.avatar == null) "Add profile photo" else "Change profile photo") { pick() }) {
        Avatar(store, size, textSize, accent, name = name)
        Box(
            Modifier.align(androidx.compose.ui.Alignment.BottomEnd).size(size * 0.38f).clip(androidx.compose.foundation.shape.CircleShape)
                .background(C.White).padding(2.dp).clip(androidx.compose.foundation.shape.CircleShape).background(C.Ink),
            contentAlignment = androidx.compose.ui.Alignment.Center,
        ) { Ic(P.cat("camera"), size * 0.2f, C.White, stroke = 2.4f) }
    }
}

/** The Tasko logo, drawn like the app icon: a blue tile, a frosted card (one peeking behind) and a blue check. */
@Composable
fun TaskoLogo(size: Dp, modifier: Modifier = Modifier) {
    androidx.compose.foundation.Canvas(modifier.size(size).semantics { contentDescription = "Tasko" }) {
        val u = this.size.width / 72f // the icon's visible 72 units (18..90 of 108)
        fun o(x: Float, y: Float) = androidx.compose.ui.geometry.Offset((x - 18f) * u, (y - 18f) * u)
        fun rr(l: Float, t: Float, r: Float, b: Float, rad: Float) = androidx.compose.ui.geometry.RoundRect(
            (l - 18f) * u, (t - 18f) * u, (r - 18f) * u, (b - 18f) * u, androidx.compose.ui.geometry.CornerRadius(rad * u))
        fun fill(rect: androidx.compose.ui.geometry.RoundRect, brush: androidx.compose.ui.graphics.Brush) =
            drawPath(androidx.compose.ui.graphics.Path().apply { addRoundRect(rect) }, brush)
        fun fill(rect: androidx.compose.ui.geometry.RoundRect, c: Color) = fill(rect, androidx.compose.ui.graphics.SolidColor(c))
        val tile = rr(18f, 18f, 90f, 90f, 17f)
        fill(tile, androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color(0xFF6BB3FF), Color(0xFF2E7CF6), Color(0xFF1A4FC4)), o(18f, 6f), o(90f, 102f)))
        fill(tile, androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color(0x24FFFFFF), Color.Transparent), o(0f, 18f).y, o(0f, 54f).y))
        fill(rr(26f, 45f, 82f, 80f, 11f), Color(0x0D0B2E73))
        fill(rr(28f, 44f, 80f, 78f, 10f), Color(0x140B2E73))
        fill(rr(30f, 43f, 78f, 76f, 9f), Color(0x1F0B2E73))
        fill(rr(35f, 32f, 73f, 52f, 7f), androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color(0xC8FFFFFF), Color(0x80DCEBFF)), o(0f, 32f).y, o(0f, 45f).y))
        fill(rr(31f, 38f, 77f, 73f, 9f), androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color.White, Color(0xFFDCEAFF)), o(40f, 38f), o(66f, 73f)))
        val tick = androidx.compose.ui.graphics.Path().apply { moveTo(o(45.5f, 56f).x, o(45.5f, 56f).y); lineTo(o(51.5f, 62f).x, o(51.5f, 62f).y); lineTo(o(63f, 50f).x, o(63f, 50f).y) }
        drawPath(tick, androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color(0xFF5AA9FF), Color(0xFF1F5FD9)), o(45f, 50f), o(63f, 62f)),
            style = androidx.compose.ui.graphics.drawscope.Stroke(6f * u, cap = androidx.compose.ui.graphics.StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
    }
}
