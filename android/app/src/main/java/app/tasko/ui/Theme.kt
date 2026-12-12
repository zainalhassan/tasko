@file:OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)

package app.tasko.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import app.tasko.R

val Plex = FontFamily(
    Font(R.font.dm_sans_regular, FontWeight.Normal),
    Font(R.font.dm_sans_semibold, FontWeight.SemiBold),
    Font(R.font.dm_sans_bold, FontWeight.Bold),
)

private fun display(weight: Int) = Font(
    R.font.fraunces,
    FontWeight(weight),
    variationSettings = FontVariation.Settings(
        FontVariation.weight(weight),
        FontVariation.Setting("opsz", 72f),
        FontVariation.Setting("SOFT", 20f),
        FontVariation.Setting("WONK", 1f),
    ),
)

val Display = FontFamily(
    display(560),
    display(680),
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
    bg = Color(0xFFE6DDD0),
    surface = Color(0xFFF7F1E7),
    sunken = Color(0xFFDDD3C4),
    ink = Color(0xFF16110E),
    muted = Color(0xFF5C534A),
    faint = Color(0xFF8A7E72),
    line = Color(0x3316110E),
    accent = Color(0xFF1E7A46),
    onAccent = Color(0xFFF3FFF6),
    danger = Color(0xFFC4321A),
    today = Color(0xFFD63A22),
    task = Color(0xFF1A2C78),
    onTask = Color(0xFFF4F6FF),
    habit = Color(0xFF1E7A46),
    high = Color(0xFFC4321A),
)

val DarkColors = TaskoColors(
    bg = Color(0xFF10141C),
    surface = Color(0xFF1A2030),
    sunken = Color(0xFF262E40),
    ink = Color(0xFFF6F0E6),
    muted = Color(0xFFC9C0B4),
    faint = Color(0xFF8E8794),
    line = Color(0x33F6F0E6),
    accent = Color(0xFF7DDBA4),
    onAccent = Color(0xFF102018),
    danger = Color(0xFFFF8A72),
    today = Color(0xFFFF5D3A),
    task = Color(0xFFB7C4FF),
    onTask = Color(0xFF12151C),
    habit = Color(0xFF7DDBA4),
    high = Color(0xFFFF8A72),
)
