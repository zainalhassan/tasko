package app.tasko.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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

internal fun needsOutline(fill: Color, background: Color, minimum: Float = 3f): Boolean {
    val a = fill.luminance() + .05f
    val b = background.luminance() + .05f
    return maxOf(a, b) < minimum * minOf(a, b)
}

// Keep the original project colour wherever it can carry a small symbol.
internal fun projectInk(tint: Color, surface: Color): Color {
    if (!needsOutline(tint, surface, 4.5f)) return tint
    val target = contrastInk(surface)
    for (step in 1..10) {
        val adjusted = lerp(tint, target, step / 10f)
        if (!needsOutline(adjusted, surface, 4.5f)) return adjusted
    }
    return target
}

internal enum class ProjectFace { Outline, Tinted, Solid }

@Composable
internal fun ProjectIconTile(
    icon: String?,
    tint: Color,
    colors: TaskoColors,
    size: Dp = 22.dp,
    pressed: Boolean = false,
    face: ProjectFace = if (size <= 22.dp) ProjectFace.Outline else ProjectFace.Tinted,
    inbox: Boolean = false,
) {
    val scale by pressScale(pressed, prefersReducedMotion())
    val surface = colors.surface
    val background = remember(tint, surface, face) {
        when (face) {
            ProjectFace.Outline -> Color.Transparent
            ProjectFace.Tinted -> lerp(surface, tint, if (surface.luminance() < .5f) .18f else .11f)
            ProjectFace.Solid -> tint
        }
    }
    val ink = remember(tint, surface, background) {
        projectInk(tint, if (background == Color.Transparent) surface else background)
    }
    Box(
        Modifier.size(size).graphicsLayer { scaleX = scale; scaleY = scale }
            .background(background, RoundedCornerShape(size * .31f)),
        contentAlignment = Alignment.Center,
    ) {
        val mark = if (inbox) InboxTray else groupIcon(icon).mark
        Icon(mark, null, tint = ink, modifier = Modifier.size(size * if (face == ProjectFace.Outline) .94f else .68f))
    }
}
