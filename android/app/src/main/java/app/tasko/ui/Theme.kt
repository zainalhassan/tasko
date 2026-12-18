package app.tasko.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import app.tasko.R

val Plex = FontFamily.Default
val Display = FontFamily.Default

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
)

val TaskoTheme = TaskoColors(
    bg = Color(0xFF101824), surface = Color(0xFF172231), sunken = Color(0xFF1D2B3E),
    ink = Color(0xFFE6EDF7), muted = Color(0xFFACBDD3), faint = Color(0xFF91A6C1), line = Color(0xFF30435C),
    accent = Color(0xFFA6C9FF), onAccent = Color(0xFF10325C), danger = Color(0xFFFFB4AB),
    today = Color(0xFFA6C9FF), task = Color(0xFFA6C9FF), onTask = Color(0xFF10325C),
    habit = Color(0xFFA6C9FF), high = Color(0xFFFFB4AB),
)
val LightColors = TaskoColors(
    bg = Color(0xFFF7F9FD), surface = Color.White, sunken = Color(0xFFEDF3FB),
    ink = Color(0xFF182A40), muted = Color(0xFF53677F), faint = Color(0xFF657991), line = Color(0xFFDCE5F1),
    accent = Color(0xFF245FAB), onAccent = Color.White, danger = Color(0xFFAD3C38),
    today = Color(0xFF245FAB), task = Color(0xFF245FAB), onTask = Color.White,
    habit = Color(0xFF245FAB), high = Color(0xFFAD3C38),
)

val DarkColors = TaskoTheme

internal fun usesDarkTheme(mode: String, systemDark: Boolean): Boolean = when (mode) {
    "dark" -> true
    "light" -> false
    else -> systemDark
}
