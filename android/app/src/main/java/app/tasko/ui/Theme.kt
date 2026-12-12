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
    bg = Color(0xFFE7EBF3),
    surface = Color(0xFFFFFFFF),
    sunken = Color(0xFFEEF2F8),
    ink = Color(0xFF0C1222),
    muted = Color(0xFF5A6478),
    faint = Color(0xFF8E98AB),
    line = Color(0xFFE1E6F0),
    accent = Color(0xFF0E9F8A),
    onAccent = Color(0xFFF3FFFC),
    danger = Color(0xFFE11D5A),
    today = Color(0xFFFF3D6E),
    task = Color(0xFF3A5BFF),
    onTask = Color(0xFFF5F7FF),
    habit = Color(0xFF0E9F8A),
    high = Color(0xFFE11D5A),
)

val DarkColors = TaskoColors(
    bg = Color(0xFF07090F),
    surface = Color(0xFF12151C),
    sunken = Color(0xFF1A1E28),
    ink = Color(0xFFF4F7FB),
    muted = Color(0xFFA7B0C0),
    faint = Color(0xFF6E7788),
    line = Color(0xFF2A3142),
    accent = Color(0xFF2EE6C7),
    onAccent = Color(0xFF06221C),
    danger = Color(0xFFFF6B8A),
    today = Color(0xFFFF4D7A),
    task = Color(0xFF8AA4FF),
    onTask = Color(0xFF0C1020),
    habit = Color(0xFF2EE6C7),
    high = Color(0xFFFF6B8A),
)
