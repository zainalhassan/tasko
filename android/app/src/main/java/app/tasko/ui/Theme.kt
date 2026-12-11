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
    val ink: Color,
    val muted: Color,
    val line: Color,
    val accent: Color,
    val onAccent: Color,
    val danger: Color,
)

val LightColors = TaskoColors(
    bg = Color(0xFFF3F6F4),
    surface = Color(0xFFFFFFFF),
    ink = Color(0xFF13201B),
    muted = Color(0xFF3E5149),
    line = Color(0xFFD9E3DE),
    accent = Color(0xFF146B58),
    onAccent = Color(0xFFF4FFFA),
    danger = Color(0xFF8D2A2A),
)

val DarkColors = TaskoColors(
    bg = Color(0xFF101412),
    surface = Color(0xFF1A211E),
    ink = Color(0xFFF2F7F4),
    muted = Color(0xFFC5D2CB),
    line = Color(0xFF2C3833),
    accent = Color(0xFF8EE4C7),
    onAccent = Color(0xFF06241C),
    danger = Color(0xFFFFB4B4),
)
