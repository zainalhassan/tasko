package app.tasko.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import app.tasko.R

val Plex = FontFamily(
    Font(R.font.ibm_plex_sans_regular, FontWeight.Normal),
    Font(R.font.ibm_plex_sans_semibold, FontWeight.SemiBold),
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
    bg = Color(0xFFF7F6F3),
    surface = Color(0xFFFFFCF8),
    sunken = Color(0xFFEEECE7),
    ink = Color(0xFF1C1B19),
    muted = Color(0xFF6F6B64),
    faint = Color(0xFF8A857C),
    line = Color(0x1A1C1B19),
    accent = Color(0xFF1B7A4E),
    onAccent = Color(0xFFF3FFF8),
    danger = Color(0xFFC4453C),
    today = Color(0xFFC56A12),
    task = Color(0xFF2F62C4),
    onTask = Color(0xFFF5F8FF),
    habit = Color(0xFF1B7A4E),
    high = Color(0xFFC4453C),
)

val DarkColors = TaskoColors(
    bg = Color(0xFF161615),
    surface = Color(0xFF1E1E1C),
    sunken = Color(0xFF242422),
    ink = Color(0xFFF3F1EB),
    muted = Color(0xFF9C978E),
    faint = Color(0xFF7C776E),
    line = Color(0x1AF3F1EB),
    accent = Color(0xFF8FCEB4),
    onAccent = Color(0xFF10261C),
    danger = Color(0xFFEF9A8F),
    today = Color(0xFFE4B15A),
    task = Color(0xFF8EB6EF),
    onTask = Color(0xFF101A28),
    habit = Color(0xFF8FCEB4),
    high = Color(0xFFEF9A8F),
)
