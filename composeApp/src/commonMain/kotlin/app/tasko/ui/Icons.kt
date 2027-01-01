package app.tasko.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private fun circ(cx: Float, cy: Float, r: Float): String =
    "M${cx - r} ${cy}a$r $r 0 1 0 ${2 * r} 0a$r $r 0 1 0 ${-2 * r} 0z"

/** Stroke icon paths on a 24-unit grid, copied from the prototype. */
object P {
    const val EDIT = "M14 5l5 5M3 21l5-1L21 7a2 2 0 0 0 0-3l-1-1a2 2 0 0 0-3 0L4 16z"
    const val CHECK = "M5 12.5l4.5 4.5L19 7.5"
    const val PLUS = "M12 5v14M5 12h14"
    const val MINUS = "M5 12h14"
    const val BACK = "M14.5 6l-6 6 6 6"
    const val NEXT = "M9.5 6l6 6-6 6"
    const val CHEV_DOWN = "M6 9.5l6 6 6-6"
    const val CLOSE = "M6 6l12 12M18 6L6 18"
    const val CLOCK = "M3.5 12a8.5 8.5 0 1 0 17 0a8.5 8.5 0 1 0 -17 0zM12 7.5V12l3 2"
    const val BELL = "M6 16.5V11a6 6 0 0 1 12 0v5.5l1.5 1.5h-15zM10 20.5a2 2 0 0 0 4 0"
    const val CAL = "M4 6h16v14H4zM4 10h16M8.5 3.5v4M15.5 3.5v4"
    val TAG = "M3.5 12.5V4h8.5l8.5 8.5-8.5 8.5z" + circ(8f, 8.5f, 1.3f)
    val GOAL = circ(12f, 12f, 8.5f) + circ(12f, 12f, 4.5f) + "M12 12h.01"
    const val TRASH = "M4.5 7h15M9.5 7V4.5h5V7M6.5 7l1 13h9l1-13M10 11v5.5M14 11v5.5"
    val XCIRC = circ(12f, 12f, 8.5f) + "M9 9l6 6M15 9l-6 6"
    const val POSTPONE = "M4 6h16v14H4zM4 10h16M8.5 3.5v4M15.5 3.5v4M10 15h5M13 13l2 2-2 2"
    const val SKIP = "M5 6l6 6-6 6M12 6l6 6-6 6"
    const val ARCHIVE = "M3.5 4.5h17v4h-17zM5 8.5V20h14V8.5M10 12.5h4"
    const val OPEN = "M14 4h6v6M20 4l-8.5 8.5M18 14v6H4V6h6"
    const val UNDO = "M4 9h10a5 5 0 0 1 0 10H8M4 9l4-4M4 9l4 4"
    const val FLAG = "M5.5 21V4.5M5.5 4.5h11l-2.2 4 2.2 4h-11"
    const val PIN = "M12 21s-6.5-5.6-6.5-11a6.5 6.5 0 0 1 13 0c0 5.4-6.5 11-6.5 11zM12 12.3a2.3 2.3 0 1 0 0-4.6 2.3 2.3 0 0 0 0 4.6z"
    const val REPEAT = "M17 3.5l3 3-3 3M4 11.5v-1a4 4 0 0 1 4-4h12M7 20.5l-3-3 3-3M20 12.5v1a4 4 0 0 1-4 4H4"
    const val LIST = "M9 6.5h11M9 12h11M9 17.5h11M4.5 6.5h.01M4.5 12h.01M4.5 17.5h.01"
    const val SORT = "M7 4v16M4 7l3-3 3 3M17 20V4M14 17l3 3 3-3"
    const val SLASH = "M4.5 4.5l15 15"
    const val GRID = "M4 4h7v7H4zM13 4h7v7h-7zM4 13h7v7H4zM13 13h7v7h-7z"
    const val MAIL = "M3.5 6h17v12h-17zM4 6.5l8 6.5 8-6.5"
    const val TASK_TYPE = "M3.5 12a8.5 8.5 0 1 0 17 0a8.5 8.5 0 1 0 -17 0zM8.5 12.2l2.4 2.4 4.6-4.8"
    const val ARROW_R = "M5 12h14M13 6l6 6-6 6"
    const val ARROW_L = "M19 12H5M11 6l-6 6 6 6"
    const val LOGO_RING = "M19.5 12a7.5 7.5 0 1 1-3.2-6.15"
    const val LOGO_TICK = "M8.5 11.8l2.6 2.6 7.9-8.2"
    val EYE = "M2.5 12s3.5-6.5 9.5-6.5 9.5 6.5 9.5 6.5-3.5 6.5-9.5 6.5S2.5 12 2.5 12z" + circ(12f, 12f, 3f)
    val EYE_OFF = EYE + "M4 4l16 16"
    const val FLAME = "M12 21c3.6 0 6-2.4 6-5.8 0-3.6-2.7-5.8-4-9.7-1.8 1.5-2.6 3.5-2.6 5.2-1-.6-1.8-1.7-2-3C7.6 9.3 6 11.8 6 15.2 6 18.6 8.4 21 12 21z"
    const val GRIP = "M7.4 6a1.6 1.6 0 1 0 3.2 0a1.6 1.6 0 1 0 -3.2 0zM13.4 6a1.6 1.6 0 1 0 3.2 0a1.6 1.6 0 1 0 -3.2 0zM7.4 12a1.6 1.6 0 1 0 3.2 0a1.6 1.6 0 1 0 -3.2 0zM13.4 12a1.6 1.6 0 1 0 3.2 0a1.6 1.6 0 1 0 -3.2 0zM7.4 18a1.6 1.6 0 1 0 3.2 0a1.6 1.6 0 1 0 -3.2 0zM13.4 18a1.6 1.6 0 1 0 3.2 0a1.6 1.6 0 1 0 -3.2 0z"

    /** Category icons. */
    val CI: Map<String, String> = linkedMapOf(
        "heart" to "M12 20s-7.5-4.6-7.5-10A4.3 4.3 0 0 1 12 7.3 4.3 4.3 0 0 1 19.5 10c0 5.4-7.5 10-7.5 10z",
        "dumbbell" to "M6.5 6.5v11M17.5 6.5v11M3.5 9v6M20.5 9v6M6.5 12h11",
        "droplet" to "M12 3.5c3.5 4.2 6 7.6 6 10.5a6 6 0 0 1-12 0c0-2.9 2.5-6.3 6-10.5z",
        "briefcase" to "M3.5 8.5h17v11h-17zM8.5 8.5V6a1.5 1.5 0 0 1 1.5-1.5h4A1.5 1.5 0 0 1 15.5 6v2.5M3.5 13h17",
        "home" to "M4 11l8-6.5 8 6.5M6 9.5V20h12V9.5M10 20v-5h4v5",
        "cart" to "M3.5 4.5h2.2l2 10.5h10l2-7.5H7" + circ(9.5f, 19.5f, 1.2f) + circ(17f, 19.5f, 1.2f),
        "book" to "M4.5 5.5A1.5 1.5 0 0 1 6 4h13v14H6a1.5 1.5 0 0 0-1.5 1.5zM4.5 19.5A1.5 1.5 0 0 0 6 21h13v-3",
        "bulb" to "M9 18h6M10 21h4M12 3a6 6 0 0 0-3.5 10.9c.6.5 1 1.2 1 2V16h5v-.1c0-.8.4-1.5 1-2A6 6 0 0 0 12 3z",
        "leaf" to "M5 19C5 10 10 5 19 5c0 9-5 14-14 14zM5 19l7-7",
        "wallet" to "M4 7.5h14.5A1.5 1.5 0 0 1 20 9v9.5a1.5 1.5 0 0 1-1.5 1.5h-13A1.5 1.5 0 0 1 4 18.5zM4 7.5V6a1.5 1.5 0 0 1 1.5-1.5H16M16 14h.01",
        "moon" to "M19.5 14.5A8 8 0 0 1 9.5 4.5a8 8 0 1 0 10 10z",
        "sun" to circ(12f, 12f, 3.5f) + "M12 2.5v2M12 19.5v2M2.5 12h2M19.5 12h2M5.3 5.3l1.4 1.4M17.3 17.3l1.4 1.4M5.3 18.7l1.4-1.4M17.3 6.7l1.4-1.4",
        "code" to "M8.5 8l-4 4 4 4M15.5 8l4 4-4 4M13.5 5l-3 14",
        "music" to "M9 18V5.5l10-2V16" + circ(6.5f, 18f, 2.5f) + circ(16.5f, 16f, 2.5f),
        "pill" to "M10.6 19.4a4.24 4.24 0 0 1-6-6l8.8-8.8a4.24 4.24 0 0 1 6 6zM8 9l7 7",
        "send" to "M21 3.5L3 11l7 2.5 2.5 7zM10 13.5l11-10",
        "car" to "M5 16.5h14M6.5 16.5v2M17.5 16.5v2M4 16.5v-4l2-5h12l2 5v4M4 12.5h16M7.5 14.5h.01M16.5 14.5h.01",
        "paw" to circ(8f, 7.5f, 1.7f) + circ(16f, 7.5f, 1.7f) + circ(4.8f, 12f, 1.6f) + circ(19.2f, 12f, 1.6f) + "M12 11.5c-3 0-5.5 3.5-5.5 5.5 0 1.5 1.2 2.2 2.5 2.2 1.2 0 2-.7 3-.7s1.8.7 3 .7c1.3 0 2.5-.7 2.5-2.2 0-2-2.5-5.5-5.5-5.5z",
        "gift" to "M4 9h16v3.5H4zM5.5 12.5V20h13v-7.5M12 9v11M12 9c-1.5-3-5-3.5-5-1.2C7 9 9 9 12 9zM12 9c1.5-3 5-3.5 5-1.2 0 1.2-2 1.2-5 1.2",
        "users" to circ(9f, 7.8f, 3.3f) + "M2.5 20c.6-3.4 3.2-5.5 6.5-5.5s5.9 2.1 6.5 5.5M16 4.6a3.3 3.3 0 0 1 0 6.3M18 14.8c1.9.7 3.2 2.5 3.5 5.2",
        "camera" to "M4 8h3l1.8-2.5h6.4L17 8h3v11H4z" + circ(12f, 13.3f, 3.2f),
        "coffee" to "M5 9h11v5a5 5 0 0 1-5 5h-1a5 5 0 0 1-5-5zM16 10.5h1.5a2.5 2.5 0 0 1 0 5H16M8 3.5v2.5M11 3.5v2.5M14 3.5v2.5",
        "star" to "M12 3.8l2.5 5.2 5.7.8-4.1 4 1 5.7L12 16.8l-5.1 2.7 1-5.7-4.1-4 5.7-.8z",
        "bike" to circ(6f, 16.5f, 3.5f) + circ(18f, 16.5f, 3.5f) + "M6 16.5l3.5-8h5l3.5 8M12 16.5l2.5-8M9.5 8.5L8.5 5.5h-2",
    )

    fun cat(icon: String): String = CI[icon] ?: CI.getValue("star")

    /** Google "G", four filled paths on a 48-unit grid. */
    val GOOGLE = listOf(
        0xFFEA4335 to "M24 9.5c3.54 0 6.71 1.22 9.21 3.6l6.85-6.85C35.9 2.38 30.47 0 24 0 14.62 0 6.51 5.38 2.56 13.22l7.98 6.19C12.43 13.72 17.74 9.5 24 9.5z",
        0xFF4285F4 to "M46.98 24.55c0-1.57-.15-3.09-.38-4.55H24v9.02h12.94c-.58 2.96-2.26 5.48-4.78 7.18l7.73 6c4.51-4.18 7.09-10.36 7.09-17.65z",
        0xFFFBBC05 to "M10.53 28.59c-.48-1.45-.76-2.99-.76-4.59s.27-3.14.76-4.59l-7.98-6.19C.92 16.46 0 20.12 0 24c0 3.88.92 7.54 2.56 10.78l7.97-6.19z",
        0xFF34A853 to "M24 48c6.48 0 11.93-2.13 15.89-5.81l-7.73-6c-2.15 1.45-4.92 2.3-8.16 2.3-6.26 0-11.57-4.22-13.47-9.91l-7.98 6.19C6.51 42.62 14.62 48 24 48z",
    )
}

private val pathCache = HashMap<String, Path>()

fun pathOf(d: String): Path = pathCache.getOrPut(d) { PathParser().parsePathString(d).toPath() }

/** Draws an SVG-style icon: stroked by default, filled when [fill] is true. */
@Composable
fun Ic(
    d: String,
    size: Dp,
    color: Color,
    modifier: Modifier = Modifier,
    stroke: Float = 2f,
    fill: Boolean = false,
    viewport: Float = 24f,
) {
    val path = remember(d) { pathOf(d) }
    Canvas(modifier.size(size)) {
        val s = this.size.width / viewport
        withTransform({ scale(s, s, Offset.Zero) }) {
            if (fill) drawPath(path, color)
            else drawPath(path, color, style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

@Composable
fun GoogleG(size: Dp = 20.dp) {
    Canvas(Modifier.size(size)) {
        val s = this.size.width / 48f
        withTransform({ scale(s, s, Offset.Zero) }) {
            P.GOOGLE.forEach { (c, d) -> drawPath(pathOf(d), Color(c)) }
        }
    }
}
