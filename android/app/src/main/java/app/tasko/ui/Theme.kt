package app.tasko.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import app.tasko.R

val Switzer = FontFamily(
    Font(R.font.switzer_regular, FontWeight.Normal),
    Font(R.font.switzer_medium, FontWeight.Medium),
    Font(R.font.switzer_semibold, FontWeight.SemiBold),
    Font(R.font.switzer_bold, FontWeight.Bold),
)
val Plex = Switzer
val Display = FontFamily(
    Font(R.font.fraunces, FontWeight.Normal),
    Font(R.font.fraunces, FontWeight.Medium),
    Font(R.font.fraunces, FontWeight.SemiBold),
    Font(R.font.fraunces, FontWeight.Bold),
)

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
    bg = Color.Black, surface = Color(0xFF171717), card = Color(0xFF171717), sunken = Color(0xFF242424),
    ink = Color(0xFFF5F5F5), muted = Color(0xFFB6B6B6), faint = Color(0xFF9F9F9F), line = Color(0xFF333333),
    accent = Color(0xFF7795FF), onAccent = Color(0xFF101010), danger = Color(0xFFFFADA4),
    today = Color(0xFF7795FF), task = Color(0xFF7795FF), onTask = Color(0xFF101010),
    habit = Color(0xFFA8A4FF), high = Color(0xFFFFADA4),
)
val LightColors = TaskoColors(
    bg = Color(0xFFF7F8FA), surface = Color.White, card = Color.White, sunken = Color(0xFFE9EAEC),
    ink = Color(0xFF181818), muted = Color(0xFF626262), faint = Color(0xFF686868), line = Color(0xFFE3E4E7),
    accent = Color(0xFF294FE4), onAccent = Color.White, danger = Color(0xFFAE403C),
    today = Color(0xFF294FE4), task = Color(0xFF294FE4), onTask = Color.White,
    habit = Color(0xFF5753BF), high = Color(0xFFAE403C),
)

internal fun TaskoColors.primaryBrush(): Brush = SolidColor(Color(0xFF294FE4))

internal val PrimaryGradientInk = Color.White

internal fun TaskoColors.actionBrush(): Brush = SolidColor(sunken)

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
