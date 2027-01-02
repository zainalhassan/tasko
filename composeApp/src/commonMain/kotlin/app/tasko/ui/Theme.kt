package app.tasko.ui

import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.clip
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.spring
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/** Colours, type and motion shared by every screen. Values match the prototype. */
/** True while the dark palette is showing. App sets it from the Appearance setting. */
var DarkMode by mutableStateOf(false)

private fun pick(light: Long, dark: Long) = Color(if (DarkMode) dark else light)

/**
 * The palette. Each colour reads [DarkMode], so screens recolour the moment it changes.
 * [White] means the card and sheet surface (dark in dark mode); use [OnColor] for text and
 * icons that sit on a coloured fill and must stay white.
 */
object C {
    val Ink get() = pick(0xFF15161A, 0xFFF1F1F4)
    val Bg get() = pick(0xFFF3F3F6, 0xFF0D0E12)
    val White get() = pick(0xFFFFFFFF, 0xFF1A1B21)
    val OnColor = Color.White
    val Muted get() = pick(0xFF5C6070, 0xFFA3A7B5)
    val Muted2 get() = pick(0xFF6A6F7E, 0xFF9397A6)
    val Faint get() = pick(0xFF8B8FA0, 0xFF6F7383)
    val Body2 get() = pick(0xFF3A3D49, 0xFFD3D5DC)
    val Body3 get() = pick(0xFF4A4E5C, 0xFFBABDC8)
    val Line get() = pick(0xFFF0F0F4, 0xFF25262E)
    val Chip get() = pick(0xFFF0F0F4, 0xFF26272F)
    val Field get() = pick(0xFFF6F6F9, 0xFF212229)
    val Track get() = pick(0xFFE7E7ED, 0xFF2D2E37)
    val Border get() = pick(0xFFDCDCE4, 0xFF363742)
    val Border2 get() = pick(0xFFE3E3EA, 0xFF30313B)
    val Underline get() = pick(0xFFE6E6EC, 0xFF32333D)
    val Handle get() = pick(0xFFD5D6DE, 0xFF43444F)
    val Red get() = pick(0xFFC9372C, 0xFFE5564C)
    val RedText get() = pick(0xFFB42E24, 0xFFF07268)
    val RedBg get() = pick(0xFFFCEBEA, 0xFF3A1D1C)
    val Green get() = pick(0xFF1E7A4C, 0xFF4CC38A)
    val Green2 get() = pick(0xFF2F9E67, 0xFF38B277)
    val Snack get() = pick(0xFF1B1C22, 0xFF2C2D36)
    val SnackAction = Color(0xFF92BFFF)
    val Grip = Color(0xFF7D8196)
    val Gold get() = pick(0xFF996000, 0xFFFFCE52)
    val Flame = Color(0xFFF0792B)
    val RingTrack get() = pick(0xFFE8E8EE, 0xFF2D2E37)
    val Accent = Color(0xFF2E7CF6)
    val AccentText get() = pick(0xFF155AC6, 0xFF92BFFF)
    val AccentTint get() = Accent.copy(alpha = 0x1F / 255f)
    /** A soft shadow colour; shadows barely show on dark, so they fade out there. */
    fun shade(light: Long): Color = if (DarkMode) Color(light).copy(alpha = Color(light).alpha * 0.5f) else Color(light)
}

fun hex(s: String): Color {
    val h = s.removePrefix("#")
    val v = h.toLong(16)
    return if (h.length == 8) Color(((v and 0xFF) shl 24 or (v shr 8)).toInt()) else Color((0xFF000000 or v).toInt())
}

fun Color.a(alphaByte: Int): Color = copy(alpha = alphaByte / 255f)

/** Plus Jakarta Sans goes here once the font file is added; the system font stands in until then. */
var TaskoFont: FontFamily = FontFamily.Default

fun ts(
    size: Float,
    weight: Int,
    color: Color = C.Ink,
    lineHeight: Float? = null,
    letterSpacing: Float = 0f,
    decoration: TextDecoration? = null,
    tabular: Boolean = false,
): TextStyle = TextStyle(
    fontFamily = TaskoFont,
    fontSize = size.sp,
    fontWeight = FontWeight(weight),
    color = color,
    lineHeight = lineHeight?.sp ?: androidx.compose.ui.unit.TextUnit.Unspecified,
    letterSpacing = if (letterSpacing != 0f) letterSpacing.em else androidx.compose.ui.unit.TextUnit.Unspecified,
    textDecoration = decoration,
    fontFeatureSettings = if (tabular) "tnum" else null,
)

/** Section labels: 12sp, heavy, spaced capitals. */
val Label get() = ts(12f, 800, C.Muted, lineHeight = 16f, letterSpacing = 0.06f)

/** Springs fitted to the prototype's CSS curves. */
object M {
    fun <T> smooth(): FiniteAnimationSpec<T> = spring(dampingRatio = 1f, stiffness = 200f)
    fun <T> bouncy(): FiniteAnimationSpec<T> = spring(dampingRatio = 0.57f, stiffness = 380f)
    fun <T> snappy(): FiniteAnimationSpec<T> = spring(dampingRatio = 0.86f, stiffness = 600f)
}

/** The logo's not-flat look for any colour: lighter top left, deeper bottom right, a soft top sheen. */
fun androidx.compose.ui.Modifier.glossy(c: Color, shape: androidx.compose.ui.graphics.Shape): androidx.compose.ui.Modifier =
    this.clip(shape).drawBehind {
        if (c.alpha == 0f) return@drawBehind
        val solid = c.copy(alpha = 1f)
        val light = androidx.compose.ui.graphics.lerp(solid, Color.White, 0.2f).copy(alpha = c.alpha)
        val deep = androidx.compose.ui.graphics.lerp(solid, Color.Black, 0.16f).copy(alpha = c.alpha)
        drawRect(androidx.compose.ui.graphics.Brush.linearGradient(listOf(light, c, deep), androidx.compose.ui.geometry.Offset.Zero, androidx.compose.ui.geometry.Offset(size.width, size.height)))
        drawRect(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.2f * c.alpha), Color.Transparent), endY = size.height * 0.55f))
    }
