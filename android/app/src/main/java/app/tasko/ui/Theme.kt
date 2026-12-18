package app.tasko.ui

import androidx.compose.ui.graphics.Color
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
    bg = Color.Black, surface = Color(0xFF0E1117), sunken = Color(0xFF161B24),
    ink = Color(0xFFEEF3FC), muted = Color(0xFF9AA9BF), faint = Color(0xFF9AA9BF), line = Color(0xFF252E3C),
    accent = Color(0xFF9BBAFF), onAccent = Color(0xFF101724), danger = Color(0xFFFFADA4),
    today = Color(0xFF9BBAFF), task = Color(0xFF9BBAFF), onTask = Color(0xFF101724),
    habit = Color(0xFFFFB17E), high = Color(0xFFFFADA4),
)
val LightColors = TaskoColors(
    bg = Color.White, surface = Color.White, card = Color(0xFFEBF1F8), sunken = Color(0xFFF2F6FC),
    ink = Color(0xFF19283E), muted = Color(0xFF617088), faint = Color(0xFF617088), line = Color(0xFFE4EAF3),
    accent = Color(0xFF265FE5), onAccent = Color.White, danger = Color(0xFFB74738),
    today = Color(0xFF265FE5), task = Color(0xFF265FE5), onTask = Color.White,
    habit = Color(0xFFBA5011), high = Color(0xFFB74738),
)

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
