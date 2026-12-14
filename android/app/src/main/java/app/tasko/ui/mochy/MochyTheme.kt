package app.tasko.ui.mochy

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.tasko.ui.TaskoColors

val LocalMochyLayout = compositionLocalOf { false }

data class MochyTokens(
    val radiusCard: Dp = 22.dp,
    val radiusSheet: Dp = 32.dp,
    val radiusPill: Dp = 999.dp,
    val radiusDock: Dp = 999.dp,
    val radiusThumb: Dp = 16.dp,
    val checkSize: Dp = 28.dp,
    val dockHeight: Dp = 68.dp,
    val rowGap: Dp = 10.dp,
    val pagePad: Dp = 18.dp,
)

val MochyTokensDefault = MochyTokens()

/**
 * Tasko Mochy palette — classic chrome on a quiet night canvas.
 *
 * Surfaces stay charcoal (easy on the eyes for daily use).
 * Tasks = cool blue, habits = mint, today = warm apricot so modes stay obvious.
 */
val MochyDarkColors = TaskoColors(
    bg = Color(0xFF0C0E12),
    surface = Color(0xFF161A21),
    sunken = Color(0xFF10141A),
    ink = Color(0xFFE8EAEE),
    muted = Color(0xFF9AA1AD),
    faint = Color(0xFF6B7280),
    line = Color(0x18FFFFFF),
    // Chrome / selected pills follow the active mode (task or habit).
    accent = Color(0xFF8FA3D1),
    onAccent = Color(0xFF10141C),
    danger = Color(0xFFE28B84),
    today = Color(0xFFE0A878),
    task = Color(0xFF8FA3D1),
    onTask = Color(0xFF10141C),
    habit = Color(0xFF7DC4A8),
    high = Color(0xFFE28B84),
)

val MochyLightColors = MochyDarkColors

/** Kept for any leftover call sites. */
val MochyAccent = MochyDarkColors.accent
val MochyAccentSoft = Color(0xFF6E82B5)
val MochyPastelA = MochyDarkColors.habit
val MochyPastelB = Color(0xFFE0A878)
val MochyPastelC = MochyDarkColors.task
