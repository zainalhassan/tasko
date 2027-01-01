package app.tasko.ui

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.spring
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/** Colours, type and motion shared by every screen. Values match the prototype. */
object C {
    val Ink = Color(0xFF15161A)
    val Bg = Color(0xFFF3F3F6)
    val White = Color.White
    val Muted = Color(0xFF5C6070)
    val Muted2 = Color(0xFF6A6F7E)
    val Faint = Color(0xFF8B8FA0)
    val Body2 = Color(0xFF3A3D49)
    val Body3 = Color(0xFF4A4E5C)
    val Line = Color(0xFFF0F0F4)
    val Chip = Color(0xFFF0F0F4)
    val Track = Color(0xFFE7E7ED)
    val Border = Color(0xFFDCDCE4)
    val Border2 = Color(0xFFE3E3EA)
    val Underline = Color(0xFFE6E6EC)
    val Handle = Color(0xFFD5D6DE)
    val Red = Color(0xFFC9372C)
    val RedText = Color(0xFFB42E24)
    val RedBg = Color(0xFFFCEBEA)
    val Green = Color(0xFF1E7A4C)
    val Green2 = Color(0xFF2F9E67)
    val Snack = Color(0xFF1B1C22)
    val SnackAction = Color(0xFFB5B5FF)
    val Grip = Color(0xFF7D8196)
    val Flame = Color(0xFFF0792B)
    val RingTrack = Color(0xFFE8E8EE)
    val Accent = Color(0xFF5B5BD6)
    val AccentTint = Accent.copy(alpha = 0x1F / 255f)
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
