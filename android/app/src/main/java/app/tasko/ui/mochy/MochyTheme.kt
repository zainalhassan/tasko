package app.tasko.ui.mochy

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.tasko.ui.TaskoColors
import app.tasko.ui.TaskoTheme

/** Layout tokens for motion/card helpers still used by DayHome. */
data class LayoutTokens(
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

val MochyTokensDefault = LayoutTokens()

/** Aliases so existing motion helpers keep compiling. */
val MochyDarkColors: TaskoColors = TaskoTheme
val MochyLightColors: TaskoColors = TaskoTheme
val MochyAccent = TaskoTheme.accent
val MochyAccentSoft = Color(0xFF6E82B5)
val MochyPastelA = TaskoTheme.habit
val MochyPastelB = Color(0xFFE0A878)
val MochyPastelC = TaskoTheme.task
