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
    bg = Color(0xFF181B21),
    surface = Color(0xFF22262E),
    sunken = Color(0xFF1D2128),
    ink = Color(0xFFE9EAF0),
    muted = Color(0xFFA2A8B3),
    faint = Color(0xFF7C8491),
    line = Color(0x24FFFFFF),
    accent = Color(0xFF526F97),
    onAccent = Color(0xFFF9F8FC),
    danger = Color(0xFFE28B84),
    today = Color(0xFFE0A878),
    task = Color(0xFF526F97),
    onTask = Color(0xFFF8FAFD),
    habit = Color(0xFF74548C),
    high = Color(0xFFE28B84),
)

val LightColors = TaskoColors(
    bg = Color(0xFFFAF7F0),
    surface = Color(0xFFFFFDF8),
    sunken = Color(0xFFF1EDE3),
    ink = Color(0xFF292B31),
    muted = Color(0xFF666A72),
    faint = Color(0xFF777B83),
    line = Color(0xFFE4DED2),
    accent = Color(0xFF7898BF),
    onAccent = Color(0xFF263A53),
    danger = Color(0xFFA9453F),
    today = Color(0xFFA8623C),
    task = Color(0xFFB8D3F0),
    onTask = Color(0xFF293B55),
    habit = Color(0xFFD8C2EB),
    high = Color(0xFFA9453F),
)

val DarkColors = TaskoTheme

internal fun usesDarkTheme(mode: String, systemDark: Boolean): Boolean = when (mode) {
    "dark" -> true
    "light" -> false
    else -> systemDark
}
