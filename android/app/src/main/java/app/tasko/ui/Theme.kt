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

val LightColors = TaskoColors(
    bg = Color(0xFFF5F6F8),
    surface = Color(0xFFFFFFFF),
    sunken = Color(0xFFEDEFF3),
    ink = Color(0xFF1B1F24),
    muted = Color(0xFF5E6672),
    faint = Color(0xFF8C939D),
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

val DarkColors = TaskoColors(
    bg = Color(0xFF121417),
    surface = Color(0xFF1A1D21),
    sunken = Color(0xFF23272C),
    ink = Color(0xFFEDEFF2),
    muted = Color(0xFFA5ABB4),
    faint = Color(0xFF757C86),
    line = Color(0xFF2C3137),
    accent = Color(0xFF7DBAA6),
    onAccent = Color(0xFF10211B),
    danger = Color(0xFFDD837C),
    today = Color(0xFFD89A75),
    task = Color(0xFF98A8CE),
    onTask = Color(0xFF141821),
    habit = Color(0xFF7DBAA6),
    high = Color(0xFFDD837C),
)
