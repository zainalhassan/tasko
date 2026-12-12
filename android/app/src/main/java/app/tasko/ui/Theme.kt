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
    bg = Color(0xFFF3EEE6),
    surface = Color(0xFFFFFCF7),
    sunken = Color(0xFFE8E0D4),
    ink = Color(0xFF1E1A16),
    muted = Color(0xFF6E655C),
    faint = Color(0xFF74685E),
    line = Color(0x1A1E1A16),
    accent = Color(0xFF2A6248),
    onAccent = Color(0xFFF4FBF7),
    danger = Color(0xFF9E2F2A),
    today = Color(0xFFB14A30),
    task = Color(0xFF2C3E6E),
    onTask = Color(0xFFF4F6FB),
    habit = Color(0xFF2A6248),
    high = Color(0xFF9E2F2A),
)

val DarkColors = TaskoColors(
    bg = Color(0xFF121622),
    surface = Color(0xFF1B2133),
    sunken = Color(0xFF262D42),
    ink = Color(0xFFF4EFE6),
    muted = Color(0xFFC4BCC8),
    faint = Color(0xFF9A94A8),
    line = Color(0x1AF4EFE6),
    accent = Color(0xFF9DCFB4),
    onAccent = Color(0xFF102018),
    danger = Color(0xFFF0A8A0),
    today = Color(0xFFF0A892),
    task = Color(0xFFC5D0F2),
    onTask = Color(0xFF141824),
    habit = Color(0xFF9DCFB4),
    high = Color(0xFFF0A8A0),
)
