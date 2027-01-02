package app.tasko.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.tasko.core.Retime
import app.tasko.core.Store
import app.tasko.core.pad
import app.tasko.core.key
import kotlin.math.abs

private const val ROW = 44f
private const val PANEL_W = 208f

private fun hm(m: Int) = pad(m / 60) + ":" + pad(m % 60)

/** "+1h 15m", "−30m" or "No change". */
private fun delta(from: Int, to: Int): String {
    val d = to - from
    if (d == 0) return "No change"
    val a = abs(d)
    val s = (if (a >= 60) "${a / 60}h" else "") + (if (a % 60 != 0) (if (a >= 60) " " else "") + "${a % 60}m" else "")
    return (if (d > 0) "+" else "\u2212") + s
}

/**
 * The wheel shown while a timed card is held: slide up or down to pick a time, let go to set it,
 * slide sideways to cancel. It sits beside the finger, at the height where the hold began.
 */
@Composable
fun RetimeOverlay(store: Store, accent: Color) {
    val live = store.retime
    var last by remember { mutableStateOf<Retime?>(null) }
    if (live != null) last = live
    val open = live != null
    val shown by animateFloatAsState(if (open) 1f else 0f, if (open) spring(dampingRatio = 0.7f, stiffness = 520f) else tween(160), label = "rtOpen")
    val r = last ?: return
    if (shown <= 0.001f && !open) return

    // Every quarter hour, plus the original time if it's off the grid.
    val times = remember(r.orig) { ((0 until 96).map { it * 15 } + r.orig).distinct().sorted() }
    val idx by animateFloatAsState(times.indexOf(r.cur).toFloat(), spring(dampingRatio = 0.82f, stiffness = 900f), label = "rtIdx")
    val dim by animateFloatAsState(if (r.cancel) 1f else 0f, tween(160), label = "rtCancel")
    val hiBg by animateColorAsState(if (r.cancel) C.Faint else accent, tween(160), label = "rtHi")
    val density = LocalDensity.current.density

    BoxWithConstraints(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = shown }.background(Color(0xFF0B1230).copy(alpha = 0.32f)))
        val W = maxWidth.value
        val H = maxHeight.value
        val fx = r.x / density
        val fy = r.y / density
        // Beside the finger, on whichever side has room; vertically centred where the hold began.
        val left = if (fx > W / 2) (fx - 36f - PANEL_W) else (fx + 36f)
        val panelH = 60f + ROW * 5 + 64f
        val top = (fy - panelH / 2).coerceIn(56f, H - panelH - 40f)
        Column(
            Modifier.offset(x = left.coerceIn(12f, W - PANEL_W - 12f).dp, y = top.dp).width(PANEL_W.dp)
                .graphicsLayer {
                    alpha = shown
                    val s = 0.86f + 0.14f * shown - 0.04f * dim
                    scaleX = s; scaleY = s
                    transformOrigin = TransformOrigin(if (fx > W / 2) 1f else 0f, 0.5f)
                    translationX = r.dx.coerceIn(-40f, 40f) * 0.35f * density
                }
                .shadow(24.dp, RoundedCornerShape(24.dp), ambientColor = Color(0x660B1230), spotColor = Color(0x660B1230))
                .clip(RoundedCornerShape(24.dp)).background(C.White)
                .semantics { liveRegion = LiveRegionMode.Polite; contentDescription = if (r.cancel) "Let go to cancel" else "New time ${hm(r.cur)}" },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            T(r.title, ts(13f, 700, C.Muted), Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp), maxLines = 1)
            T(when {
                r.habit -> if (r.day == store.today.key) "Just today" else "Just " + app.tasko.core.relTail(r.day, store.today)
                r.movesToToday -> "Moves to today"
                r.setDate != null -> if (r.setDate == store.today.key) "For today" else "For " + app.tasko.core.relTail(r.setDate, store.today)
                r.fresh -> "Set a time"
                else -> "Reschedule"
            }, ts(11.5f, 700, C.Muted2), Modifier.padding(top = 2.dp, bottom = 8.dp))
            // the wheel
            // While cancelling, the panel stays solid and only the wheel fades.
            Box(Modifier.fillMaxWidth().height((ROW * 5).dp).graphicsLayer { alpha = 1f - 0.5f * dim }, contentAlignment = Alignment.Center) {
                Box(Modifier.padding(horizontal = 12.dp).fillMaxWidth().height((ROW - 4).dp).glossy(hiBg, RoundedCornerShape(14.dp)))
                val base = idx.toInt()
                for (i in (base - 3)..(base + 3)) {
                    val m = times.getOrNull(i) ?: continue
                    val off = i - idx
                    val dist = abs(off)
                    if (dist > 2.6f) continue
                    val centre = dist < 0.5f
                    val a = (1f - dist / 2.6f).coerceIn(0f, 1f)
                    val sc = 1f - 0.12f * dist.coerceAtMost(2f)
                    T(
                        hm(m),
                        ts(if (centre) 24f else 19f, if (centre) 800 else 650, if (centre) C.OnColor else if (m == r.orig) C.AccentText else C.Body2, tabular = true).copy(textAlign = TextAlign.Center),
                        Modifier.fillMaxWidth().graphicsLayer { translationY = off * ROW * density; alpha = if (centre) 1f else a * 0.9f; scaleX = sc; scaleY = sc },
                    )
                }
            }
            Box(Modifier.padding(top = 10.dp).height(22.dp), contentAlignment = Alignment.Center) {
                T(
                    if (r.cancel) "Let go to cancel" else if (r.fresh) "Let go to set" else delta(r.orig, r.cur),
                    ts(14f, 800, if (r.cancel) C.RedText else if (r.cur == r.orig && !r.fresh) C.Muted else C.AccentText, tabular = true),
                )
            }
            Row(Modifier.padding(top = 2.dp, bottom = 14.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                Ic(P.CLOSE, 11.dp, C.Muted2, stroke = 2.6f)
                T("Slide sideways to cancel", ts(11.5f, 650, C.Muted2))
            }
        }
    }
}
