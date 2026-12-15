package app.tasko.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import app.tasko.R

val Plex = FontFamily(
    Font(R.font.dm_sans_regular, FontWeight.Normal),
    Font(R.font.dm_sans_semibold, FontWeight.SemiBold),
    Font(R.font.dm_sans_bold, FontWeight.Bold),
)

val Display = FontFamily(
    Font(R.font.dm_sans_semibold, FontWeight.SemiBold),
    Font(R.font.dm_sans_bold, FontWeight.Bold),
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
)

val TaskoTheme = TaskoColors(
    bg = Color(0xFF0C0E12),
    surface = Color(0xFF161A21),
    sunken = Color(0xFF10141A),
    ink = Color(0xFFE8EAEE),
    muted = Color(0xFF9AA1AD),
    faint = Color(0xFF6B7280),
    line = Color(0x18FFFFFF),
    accent = Color(0xFF8FA3D1),
    onAccent = Color(0xFF10141C),
    danger = Color(0xFFE28B84),
    today = Color(0xFFE0A878),
    task = Color(0xFF8FA3D1),
    onTask = Color(0xFF10141C),
    habit = Color(0xFF7DC4A8),
    high = Color(0xFFE28B84),
)

val LightColors = TaskoColors(
    bg = Color(0xFFF5F6F8),
    surface = Color(0xFFFFFFFF),
    sunken = Color(0xFFEDEFF3),
    ink = Color(0xFF1B1F24),
    muted = Color(0xFF5E6672),
    faint = Color(0xFF6D7581),
    line = Color(0xFFE3E6EB),
    accent = Color(0xFF3F6B5E),
    onAccent = Color(0xFFF6FBF9),
    danger = Color(0xFFA9453F),
    today = Color(0xFFA8623C),
    task = Color(0xFF55689B),
    onTask = Color(0xFFF7F9FF),
    habit = Color(0xFF3F7A69),
    high = Color(0xFFA9453F),
)

val DarkColors = TaskoTheme

internal fun usesDarkTheme(mode: String, systemDark: Boolean): Boolean = when (mode) {
    "dark" -> true
    "light" -> false
    else -> systemDark
}
