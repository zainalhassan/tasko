package app.tasko.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import app.tasko.R
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal object TaskoSize {
    val gutter = 20.dp
    val target = 48.dp
    val rowCorner = 16.dp
    val sheetCorner = 24.dp
}

val TaskoFont = FontFamily(
    Font(R.font.dm_sans_regular, FontWeight.Normal),
    Font(R.font.dm_sans_semibold, FontWeight.SemiBold),
    Font(R.font.dm_sans_bold, FontWeight.Bold),
)
val Display = TaskoFont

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
    val complete: Color,
    val card: Color = surface,
)

val TaskoTheme = TaskoColors(
    bg = Color(0xFF101114), surface = Color(0xFF1A1C21), card = Color(0xFF1A1C21), sunken = Color(0xFF262931),
    ink = Color(0xFFF2F3F5), muted = Color(0xFFA6ABB7), faint = Color(0xFF9F9F9F), line = Color(0xFF333333),
    accent = Color(0xFF89A5FF), onAccent = Color(0xFF101010), danger = Color(0xFFFF888D),
    today = Color(0xFF89A5FF), task = Color(0xFF89A5FF), onTask = Color(0xFF101010),
    complete = Color(0xFF53D6A0), habit = Color(0xFFB49AFF), high = Color(0xFFFF888D),
)
val LightColors = TaskoColors(
    bg = Color(0xFFF8F9FB), surface = Color.White, card = Color.White, sunken = Color(0xFFE9EAEC),
    ink = Color(0xFF191B20), muted = Color(0xFF636873), faint = Color(0xFF686868), line = Color(0xFFE3E4E7),
    accent = Color(0xFF365FE8), onAccent = Color.White, danger = Color(0xFFC23F45),
    today = Color(0xFF365FE8), task = Color(0xFF365FE8), onTask = Color.White,
    complete = Color(0xFF16815C), habit = Color(0xFF7552C7), high = Color(0xFFC23F45),
)

internal fun TaskoColors.primaryBrush(): Brush = SolidColor(accent)

internal fun TaskoColors.actionBrush(): Brush = SolidColor(sunken)

val DarkColors = TaskoTheme

internal fun usesDarkTheme(mode: String, systemDark: Boolean): Boolean = when (mode) {
    "dark" -> true
    "light" -> false
    else -> systemDark
}

private val BaseTypography = androidx.compose.material3.Typography()
val TaskoTypography = androidx.compose.material3.Typography(
    displayLarge = BaseTypography.displayLarge.copy(fontFamily = TaskoFont),
    displayMedium = BaseTypography.displayMedium.copy(fontFamily = TaskoFont),
    displaySmall = BaseTypography.displaySmall.copy(fontFamily = TaskoFont),
    headlineLarge = BaseTypography.headlineLarge.copy(fontFamily = TaskoFont, fontSize = 32.sp, fontWeight = FontWeight.Bold),
    headlineMedium = BaseTypography.headlineMedium.copy(fontFamily = TaskoFont, fontSize = 26.sp, fontWeight = FontWeight.Bold),
    headlineSmall = BaseTypography.headlineSmall.copy(fontFamily = TaskoFont),
    titleLarge = BaseTypography.titleLarge.copy(fontFamily = TaskoFont),
    titleMedium = BaseTypography.titleMedium.copy(fontFamily = TaskoFont, fontSize = 18.sp, fontWeight = FontWeight.SemiBold),
    titleSmall = BaseTypography.titleSmall.copy(fontFamily = TaskoFont),
    bodyLarge = BaseTypography.bodyLarge.copy(fontFamily = TaskoFont, fontSize = 16.sp, fontWeight = FontWeight.Normal),
    bodyMedium = BaseTypography.bodyMedium.copy(fontFamily = TaskoFont, fontSize = 14.sp, fontWeight = FontWeight.Normal),
    bodySmall = BaseTypography.bodySmall.copy(fontFamily = TaskoFont, fontSize = 12.sp, fontWeight = FontWeight.Normal),
    labelLarge = BaseTypography.labelLarge.copy(fontFamily = TaskoFont, fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
    labelMedium = BaseTypography.labelMedium.copy(fontFamily = TaskoFont),
    labelSmall = BaseTypography.labelSmall.copy(fontFamily = TaskoFont),
)
