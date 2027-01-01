package app.tasko.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import app.tasko.core.Buzz
import app.tasko.core.Cat
import app.tasko.core.Store
import kotlinx.coroutines.delay

/** Categories in fan order: each top-level category followed by its subcategories. */
private fun fanOrder(cats: List<Cat>): List<Cat> =
    cats.filter { it.parent == null }.flatMap { p -> listOf(p) + cats.filter { it.parent == p.id } } +
        cats.filter { c -> c.parent != null && cats.none { it.id == c.parent } }

private const val PER_COLUMN = 7

/**
 * The add button's gestures: a tap opens the add sheet; holding it fans out the categories.
 * Slide onto one and let go to start a new task or habit in it; let go anywhere else to cancel.
 */
fun Modifier.quickAddGestures(store: Store, enabled: Boolean, onTap: () -> Unit): Modifier = this.pointerInput(enabled) {
    if (!enabled) return@pointerInput
    awaitEachGesture {
        val down = awaitFirstDown()
        store.fabPressed = true
        // true: released (a tap); false: cancelled; null: still held after the hold time.
        val early = withTimeoutOrNull(300) { waitForUpOrCancellation() != null }
        if (early != null) {
            store.fabPressed = false
            if (early) onTap()
            return@awaitEachGesture
        }
        if (store.data.cats.isEmpty() || store.sheetOpen) {
            store.fabPressed = false
            waitForUpOrCancellation()
            onTap()
            return@awaitEachGesture
        }
        store.buzz(Buzz.Confirm)
        store.quickHover = null
        store.quickOpen = true
        var pointer = down.position
        while (true) {
            val ev = awaitPointerEvent()
            val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
            ch.consume()
            pointer = ch.position
            val at = store.fabCoords?.takeIf { it.isAttached }?.localToRoot(pointer)
            val hit = at?.let { p -> store.quickRects.entries.firstOrNull { it.value.inflate(6f).contains(p) }?.key }
            if (hit != store.quickHover) {
                if (hit != null) store.buzz(Buzz.Tick)
                store.quickHover = hit
            }
            if (!ch.pressed) break
        }
        store.fabPressed = false
        val pick = store.quickHover
        store.quickOpen = false
        store.quickHover = null
        if (pick != null) store.quickAdd(pick)
    }
}

/** The fan of category pills above the add button, shown while it is held. */
@Composable
fun QuickCats(store: Store, accent: Color) {
    val open = store.quickOpen
    val scrim by animateFloatAsState(if (open) 1f else 0f, tween(if (open) 180 else 220), label = "qscrim")
    if (scrim <= 0.001f && !open) return
    val cats = remember(store.data.cats) { fanOrder(store.data.cats) }
    val columns = cats.chunked(PER_COLUMN)
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = scrim }.background(C.Bg.copy(alpha = 0.82f)))
        Row(
            Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(end = 18.dp, bottom = 24.dp + 58.dp + 14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            columns.withIndex().reversed().forEach { (col, list) ->
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (col == columns.lastIndex) T(
                        "Slide to a category", ts(12.5f, 700, C.Muted), Modifier.padding(end = 6.dp, bottom = 2.dp).graphicsLayer { alpha = scrim },
                    )
                    // The pill nearest the button comes first, so build the column bottom-up.
                    list.withIndex().reversed().forEach { (i, c) ->
                        QuickPill(store, c, cats, order = col * PER_COLUMN + i, open = open)
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickPill(store: Store, c: Cat, all: List<Cat>, order: Int, open: Boolean) {
    val col = hex(c.color)
    val shown = remember(c.id) { Animatable(0f) }
    LaunchedEffect(open) {
        if (open) { delay(order * 28L); shown.animateTo(1f, M.bouncy()) }
        else shown.animateTo(0f, M.snappy())
    }
    val hover = store.quickHover == c.id
    val grow by animateFloatAsState(if (hover) 1.08f else 1f, M.bouncy(), label = "qgrow")
    val nudge by animateFloatAsState(if (hover) -10f else 0f, M.bouncy(), label = "qnudge")
    val parent = c.parent?.let { p -> all.firstOrNull { it.id == p } }
    Row(
        Modifier
            .onGloballyPositioned { store.quickRects[c.id] = it.boundsInRoot() }
            .graphicsLayer {
                val v = shown.value
                alpha = v.coerceIn(0f, 1f)
                translationY = (1f - v) * 26f * density
                translationX = nudge * density
                val s = (0.7f + 0.3f * v) * grow
                scaleX = s; scaleY = s
                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(1f, 0.5f)
            }
            .height(50.dp).widthIn(min = 140.dp)
            .shadow(if (hover) 12.dp else 4.dp, RoundedCornerShape(16.dp), ambientColor = Color(0x33141432), spotColor = Color(0x33141432))
            .background(if (hover) col.a(0x2A).compositeOver(C.White) else C.White, RoundedCornerShape(16.dp))
            .border(1.5.dp, if (hover) col else Color.Transparent, RoundedCornerShape(16.dp))
            .padding(start = 8.dp, end = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(Modifier.size(34.dp).background(col.a(0x24), RoundedCornerShape(11.dp)), contentAlignment = Alignment.Center) {
            Ic(P.cat(c.icon), 18.dp, col)
        }
        Column {
            T(c.name, ts(15f, 750, lineHeight = 19f), maxLines = 1)
            if (parent != null) T(parent.name, ts(11.5f, 650, C.Muted, lineHeight = 14f), maxLines = 1)
        }
    }
}

private fun Color.compositeOver(bg: Color): Color {
    val a = alpha
    return Color(red * a + bg.red * (1 - a), green * a + bg.green * (1 - a), blue * a + bg.blue * (1 - a), 1f)
}

private fun Rect.inflate(px: Float) = Rect(left - px, top - px, right + px, bottom + px)
