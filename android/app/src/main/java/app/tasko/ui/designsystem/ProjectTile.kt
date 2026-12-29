package app.tasko.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.tasko.data.Project

internal fun Project?.controlColor(fallback: Color): Color =
    this?.color?.takeIf { it.matches(projectHex) }?.let { Color(0xff000000L or it.drop(1).toLong(16)) } ?: fallback

private val projectHex = Regex("#[0-9a-fA-F]{6}")

internal fun contrastInk(fill: Color) = if (fill.luminance() > .179f) Color.Black else Color.White

internal fun needsOutline(fill: Color, background: Color): Boolean {
    val a = fill.luminance() + .05f
    val b = background.luminance() + .05f
    return maxOf(a, b) < 3f * minOf(a, b)
}

@Composable
internal fun ProjectIconTile(icon: String?, tint: Color, colors: TaskoColors,
                             size: Dp = 22.dp, pressed: Boolean = false) {
    val dark = colors.card.luminance() < .5f
    val shape = RoundedCornerShape(size * .318f)
    val scale by pressScale(pressed, prefersReducedMotion())
    val face = remember(tint, dark) {
        Brush.verticalGradient(0f to lerp(tint, Color.White, if (dark) .14f else .22f),
            .52f to tint, 1f to lerp(tint, Color.Black, if (dark) .24f else .14f))
    }
    val rim = remember(dark) {
        Brush.verticalGradient(listOf(Color.White.copy(alpha = if (dark) .32f else .48f),
            Color.Transparent, Color.Black.copy(alpha = .24f)))
    }
    Box(Modifier.size(size).graphicsLayer { scaleX = scale; scaleY = scale }
        .shadow(if (pressed) .5.dp else 2.dp, shape, clip = false)
        .background(face, shape).border(1.dp, rim, shape), contentAlignment = Alignment.Center) {
        Icon(groupIcon(icon).mark, null, tint = contrastInk(tint), modifier = Modifier.size(size * .62f))
    }
}
