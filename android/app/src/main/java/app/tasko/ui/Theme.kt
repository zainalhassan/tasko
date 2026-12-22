package app.tasko.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import app.tasko.R

val Plex = FontFamily(
    Font(R.font.switzer_regular, FontWeight.Normal),
    Font(R.font.switzer_medium, FontWeight.Medium),
    Font(R.font.switzer_semibold, FontWeight.SemiBold),
    Font(R.font.switzer_bold, FontWeight.Bold),
)
val Display = Plex

data class TaskoColors(
    val bg: Color,
    val surface: Color,
    val sunken: Color,
    val ink: Color,
    val muted: Color,
    val faint: Color,
    val line: Color,
    val accent: Color,
    val onAccent: Color,
    val danger: Color,
    val today: Color,
    val task: Color,
    val onTask: Color,
    val habit: Color,
    val high: Color,
    val card: Color = surface,
)

val TaskoTheme = TaskoColors(
    bg = Color.Black, surface = Color(0xFF141416), card = Color(0xFF19191C), sunken = Color(0xFF232326),
    ink = Color(0xFFF7F6F4), muted = Color(0xFFB8B6BE), faint = Color(0xFFA6A4AC), line = Color(0xFF323237),
    accent = Color(0xFFF4F1ED), onAccent = Color(0xFF171619), danger = Color(0xFFFFADA4),
    today = Color(0xFFF4F1ED), task = Color(0xFFF4F1ED), onTask = Color(0xFF171619),
    habit = Color(0xFFD3BBF4), high = Color(0xFFFFADA4),
)
val LightColors = TaskoColors(
    bg = Color(0xFFFAF9F8), surface = Color.White, card = Color(0xFFF1F0EF), sunken = Color(0xFFEDEBEF),
    ink = Color(0xFF19181B), muted = Color(0xFF605D66), faint = Color(0xFF716E76), line = Color(0xFFE0DDE1),
    accent = Color(0xFF242227), onAccent = Color.White, danger = Color(0xFFAE403C),
    today = Color(0xFF242227), task = Color(0xFF242227), onTask = Color.White,
    habit = Color(0xFF705393), high = Color(0xFFAE403C),
)

private fun TaskoColors.baseTints(): List<Color> {
    val palette = if (ink.red < 0.5f) listOf(Color(0xFFF1DAD7), Color(0xFFE6E0EF), Color(0xFFDCE3F2))
    else listOf(Color(0xFF34292D), Color(0xFF2D2938), Color(0xFF242C3A))
    return palette.map { lerp(it, accent, if (ink.red < 0.5f) 0.035f else 0.045f) }
}

internal fun TaskoColors.actionBrush(): Brush = Brush.horizontalGradient(baseTints())

internal fun TaskoColors.captureBrush(): Brush {
    val stops = baseTints()
    return Brush.verticalGradient(listOf(surface, lerp(surface, stops[0], 0.38f), stops[2]))
}

internal fun TaskoColors.canvasBrush(): Brush {
    val bottom = if (ink.red < 0.5f) lerp(bg, baseTints()[1], 0.26f) else bg
    return Brush.verticalGradient(0f to bg, 0.72f to bg, 1f to bottom)
}

val DarkColors = TaskoTheme

internal fun usesDarkTheme(mode: String, systemDark: Boolean): Boolean = when (mode) {
    "dark" -> true
    "light" -> false
    else -> systemDark
}

private val BaseTypography = androidx.compose.material3.Typography()
val TaskoTypography = androidx.compose.material3.Typography(
    displayLarge = BaseTypography.displayLarge.copy(fontFamily = Plex),
    displayMedium = BaseTypography.displayMedium.copy(fontFamily = Plex),
    displaySmall = BaseTypography.displaySmall.copy(fontFamily = Plex),
    headlineLarge = BaseTypography.headlineLarge.copy(fontFamily = Plex),
    headlineMedium = BaseTypography.headlineMedium.copy(fontFamily = Plex),
    headlineSmall = BaseTypography.headlineSmall.copy(fontFamily = Plex),
    titleLarge = BaseTypography.titleLarge.copy(fontFamily = Plex),
    titleMedium = BaseTypography.titleMedium.copy(fontFamily = Plex),
    titleSmall = BaseTypography.titleSmall.copy(fontFamily = Plex),
    bodyLarge = BaseTypography.bodyLarge.copy(fontFamily = Plex),
    bodyMedium = BaseTypography.bodyMedium.copy(fontFamily = Plex),
    bodySmall = BaseTypography.bodySmall.copy(fontFamily = Plex),
    labelLarge = BaseTypography.labelLarge.copy(fontFamily = Plex),
    labelMedium = BaseTypography.labelMedium.copy(fontFamily = Plex),
    labelSmall = BaseTypography.labelSmall.copy(fontFamily = Plex),
)
