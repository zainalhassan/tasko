package app.tasko.ui

import androidx.compose.ui.zIndex
import androidx.compose.ui.semantics.selected
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import app.tasko.core.DAYS
import app.tasko.core.MONTHS
import app.tasko.core.Row as LRow
import app.tasko.core.Buzz
import app.tasko.core.Store
import app.tasko.core.addDays
import app.tasko.core.shortDay
import app.tasko.core.dayDiff
import app.tasko.core.nowHour

private val tabIds = listOf("all", "tasks", "habits")

@Composable
fun TodayScreen(store: Store, accent: Color) {
    val built = store.build()
    val density = LocalDensity.current.density
    val listP = remember(store.listFlip) { Animatable(if (store.listFlip > 0) 0f else 1f) }
    LaunchedEffect(store.listFlip) {
        if (store.listFlip > 0) listP.animateTo(1f, M.smooth())
    }
    val tab = store.data.tab
    val custom = store.data.sort == "custom"
    val list = rememberLazyListState()
    val swipeTabs = Modifier.pointerInput(store, list) {
        val threshold = 48.dp.toPx()
        val gutter = 16.dp.toPx()
        val gap = 8.dp.toPx()
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val start = down.position
            val item = list.layoutInfo.visibleItemsInfo.firstOrNull {
                start.y >= it.offset && start.y < it.offset + it.size
            }
            // Only empty space, including the margins and gaps around cards.
            if (item != null) {
                val blank = when (item.contentType) {
                    "empty" -> true
                    "card" -> start.x < gutter || start.x >= size.width - gutter ||
                        start.y >= item.offset + item.size - gap
                    else -> false
                }
                if (!blank) return@awaitEachGesture
            }
            var horizontal = false
            while (true) {
                val change = awaitPointerEvent().changes.singleOrNull() ?: break
                if (change.isConsumed || change.id != down.id) break
                val delta = change.position - start
                if (!horizontal && delta.getDistance() > viewConfiguration.touchSlop) {
                    if (kotlin.math.abs(delta.x) <= kotlin.math.abs(delta.y)) break
                    horizontal = true
                }
                if (horizontal) change.consume()
                if (!change.pressed) {
                    if (horizontal && kotlin.math.abs(delta.x) >= threshold) {
                        val direction = if (delta.x < 0f) 1 else -1
                        val index = tabIds.indexOf(store.data.tab) + direction
                        tabIds.getOrNull(index)?.let { store.setTab(it, direction) }
                    }
                    break
                }
            }
        }
    }
    // The greeting, week strip and tabs stay put; only the cards scroll beneath them.
    androidx.compose.foundation.layout.Column(Modifier.fillMaxSize()) {
    androidx.compose.foundation.layout.Column(Modifier.zIndex(1f).background(C.Bg)) {
        Header(store, accent)
        if (store.data.showStrip) WeekStrip(store, accent)
        TabsRow(store, built.counts, accent)
    }
    val scrolled = list.canScrollBackward
    val edge by animateFloatAsState(if (scrolled) 1f else 0f, tween(180), label = "edge")
    Box(Modifier.fillMaxWidth().weight(1f)) {
    LazyColumn(Modifier.fillMaxSize().then(swipeTabs), state = list, contentPadding = PaddingValues(top = 2.dp, bottom = 104.dp)) {
        items(built.rows, key = { "$tab:${it.key}" }, contentType = {
            when (it) {
                is LRow.TaskRow, is LRow.HabitRow -> "card"
                is LRow.Empty -> "empty"
                else -> null
            }
        }) { row ->
            val doneIdx = (row as? LRow.TaskRow)?.doneIdx ?: (row as? LRow.HabitRow)?.doneIdx ?: -1
            val n = built.rows.count { ((it as? LRow.TaskRow)?.doneIdx ?: (it as? LRow.HabitRow)?.doneIdx ?: -1) >= 0 }
            val id = (row as? LRow.TaskRow)?.task?.id ?: (row as? LRow.HabitRow)?.habit?.id
            val mod = Modifier.animateItem(
                fadeInSpec = if (doneIdx >= 0) tween(300, delayMillis = 60 + doneIdx * 35) else null,
                placementSpec = if (custom || store.stripMoving || (id != null && store.noPlace[id] == true)) null else spring(dampingRatio = 1f, stiffness = 260f, visibilityThreshold = IntOffset(1, 1)),
                fadeOutSpec = if (doneIdx >= 0) tween(200, delayMillis = (n - 1 - doneIdx) * 25) else null,
            )
            val added = remember { Animatable(1f) }
            LaunchedEffect(store.justAdded == id && id != null) {
                if (id != null && store.justAdded == id) { added.snapTo(0f); added.animateTo(1f, M.smooth()) }
            }
            Box(
                mod.padding(horizontal = 16.dp).graphicsLayer {
                    val lp = listP.value
                    val a = added.value
                    alpha = lp * a
                    translationX = (1 - lp) * 28f * store.listMove * density
                    translationY = ((if (store.listMove == 0) (1 - lp) * 8f else 0f) + (1 - a) * 10f) * density
                    val s = 0.97f + 0.03f * a
                    scaleX = s; scaleY = s
                },
            ) { ListRow(store, row, accent) }
        }
    }
    // a soft edge under the fixed header once cards scroll beneath it
    Box(Modifier.fillMaxWidth().height(10.dp).graphicsLayer { alpha = edge }.background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color(0x14000000), Color.Transparent))))
    }
    }
}

@Composable
private fun LazyItemScope.ListRow(store: Store, row: LRow, accent: Color) {
    when (row) {
        is LRow.Header -> Row(Modifier.padding(start = 4.dp, end = 4.dp, top = 10.dp, bottom = 8.dp)) {
            SectionLabel(row.label, "${row.count}", row.color?.let { Color(it) } ?: C.Muted)
        }
        is LRow.DoneHeader -> {
            val rot by animateFloatAsState(if (store.doneOpen) 180f else 0f, M.bouncy(), label = "done")
            Row(
                Modifier.fillMaxWidth().tap(role = Role.Button) {
                    store.buzz(Buzz.Tick)
                    store.doneOpen = !store.doneOpen
                }.padding(start = 4.dp, end = 4.dp, top = 12.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SectionLabel("Completed", "${row.n}")
                Box(Modifier.weight(1f))
                Ic(P.CHEV_DOWN, 18.dp, C.Muted, Modifier.rotate(rot), stroke = 2.4f)
            }
        }
        // The preceding card or section header already supplies 8.dp below it.
        is LRow.Now -> Row(
            Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 4.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            T("NOW ${row.time}", ts(11f, 800, accent, lineHeight = 16f, letterSpacing = 0.04f))
            Box(Modifier.weight(1f).height(2.dp).clip(RoundedCornerShape(1.dp)).background(accent.copy(alpha = 0.45f)))
        }
        // Hidden Anytime cards fold away like Completed; the chevron opens them in place.
        is LRow.Hidden -> {
            val rot by animateFloatAsState(if (store.anyOpen) 180f else 0f, M.bouncy(), label = "any")
            Row(
                Modifier.fillMaxWidth().tap(role = Role.Button) {
                    store.buzz(Buzz.Tick)
                    store.anyOpen = !store.anyOpen
                }.semantics { contentDescription = (if (store.anyOpen) "Hide" else "Show") + " ${row.n} anytime items" }
                    .padding(start = 4.dp, end = 4.dp, top = 12.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SectionLabel("Anytime", "${row.n}")
                Box(Modifier.weight(1f))
                Ic(P.CHEV_DOWN, 18.dp, C.Muted, Modifier.rotate(rot), stroke = 2.4f)
            }
        }
        is LRow.Empty -> Column(Modifier.fillMaxWidth().padding(vertical = 28.dp, horizontal = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            T(row.title, ts(16f, 750))
            T(row.text, ts(13.5f, 550, C.Muted, lineHeight = 20f).copy(textAlign = androidx.compose.ui.text.style.TextAlign.Center), Modifier.padding(top = 4.dp))
        }
        is LRow.TaskRow, is LRow.HabitRow -> Box(Modifier.padding(bottom = 8.dp)) { ItemCard(store, row, accent) }
    }
}

@Composable
private fun Header(store: Store, accent: Color) {
    val T = store.today
    val sel = store.sel
    val name = store.data.name.trim()
    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 14.dp), verticalAlignment = Alignment.Top) {
        if (store.data.showStrip) {
            val hour = nowHour()
            val greeting = if (hour < 12) "Good morning" else if (hour < 18) "Good afternoon" else "Good evening"
            val title = when (dayDiff(sel, T)) {
                0 -> "$greeting, ${name.ifEmpty { "there" }}"
                1 -> "Tomorrow"
                -1 -> "Yesterday"
                else -> DAYS[(sel.dayOfWeek.ordinal + 1) % 7] + " " + sel.dayOfMonth + " " + MONTHS[sel.monthNumber - 1].take(3)
            }
            T(title, ts(26f, 800, lineHeight = 32f, letterSpacing = -0.02f), Modifier.weight(1f).padding(top = 6.dp, end = 12.dp))
        } else {
            Row(Modifier.weight(1f).padding(end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                IconBox(P.BACK, bg = Color.Transparent, label = "Previous day") { store.pick(sel.addDays(-1)) }
                Box(
                    Modifier.weight(1f).height(44.dp).press(label = "Go to today") { store.pick(store.today) },
                    contentAlignment = Alignment.Center,
                ) {
                    val date = shortDay(sel) + if (sel.year == T.year) "" else " ${sel.year}"
                    T(date, ts(19f, 800, lineHeight = 24f), maxLines = 1)
                }
                IconBox(P.NEXT, bg = Color.Transparent, label = "Next day") { store.pick(sel.addDays(1)) }
            }
        }
        Avatar(store, 44.dp, 17f, accent, Modifier.press(label = "Settings") { store.setNav("me") })
    }
}

@Composable
private fun TabsRow(store: Store, counts: Map<String, Int>, accent: Color) {
    val ids = tabIds
    val labels = listOf("All", "Tasks", "Habits")
    val idx = ids.indexOf(store.data.tab).coerceAtLeast(0)
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        BoxWithConstraints(Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(14.dp)).background(C.Track).padding(4.dp)) {
            val tw = maxWidth / 3
            val compact = tw < 80.dp
            val x by animateDpAsState(tw * idx, M.bouncy(), label = "pill")
            Box(Modifier.offset(x = x).width(tw).height(36.dp).shadow(2.dp, RoundedCornerShape(11.dp)).background(C.White, RoundedCornerShape(11.dp)))
            Row(Modifier.fillMaxSize()) {
                ids.forEachIndexed { i, id ->
                    val col by animateColorAsState(if (i == idx) C.Ink else C.Muted, tween(200), label = "tab")
                    Row(
                        Modifier.weight(1f).height(36.dp).tap(role = Role.Tab) { store.setTab(id) },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        val badgeBg by animateColorAsState(if (i == idx) accent else C.White, tween(200), label = "countBg")
                        val badgeFg by animateColorAsState(if (i == idx) C.OnColor else C.Muted, tween(200), label = "countFg")
                        T(labels[i], ts(if (compact) 12f else 14f, 750, col), maxLines = 1)
                        val size = if (compact) 17.dp else 20.dp
                        Box(
                            Modifier.padding(start = if (compact) 3.dp else 6.dp)
                                .height(size).widthIn(min = size).clip(CircleShape).background(badgeBg)
                                .padding(horizontal = if (compact) 3.dp else 5.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            T((counts[id] ?: 0).toString(), ts(if (compact) 10f else 11.5f, 800, badgeFg, tabular = true), maxLines = 1)
                        }
                    }
                }
            }
        }
        val anyOn = store.data.showAny
        val anyBg by animateColorAsState(if (anyOn) C.Track else C.Ink, tween(200), label = "anyBg")
        val anyFg by animateColorAsState(if (anyOn) C.Ink else C.White, tween(200), label = "anyFg")
        val slash by animateFloatAsState(if (anyOn) 0f else 1f, M.smooth(), label = "slash")
        Box(
            Modifier.size(44.dp).press(label = if (anyOn) "Hide anytime items" else "Show anytime items") { store.toggleAny() }
                .clip(RoundedCornerShape(14.dp)).background(anyBg),
            contentAlignment = Alignment.Center,
        ) {
            Ic(P.CLOCK, 20.dp, anyFg, stroke = 2.2f)
            Canvas(Modifier.size(20.dp)) {
                val s = size.width / 24f
                if (slash > 0.01f) withTransform({ scale(s, s, Offset.Zero) }) {
                    drawLine(anyFg, Offset(4.5f, 4.5f), Offset(4.5f + 15f * slash, 4.5f + 15f * slash), strokeWidth = 2.2f, cap = StrokeCap.Round)
                }
            }
        }
        val sortOn = store.data.sort != "time" || store.sortMenu
        val sBg by animateColorAsState(if (sortOn) C.Ink else C.Track, tween(200), label = "sBg")
        val sFg by animateColorAsState(if (sortOn) C.White else C.Ink, tween(200), label = "sFg")
        Box {
            Box(
                Modifier.size(44.dp).press(label = "Sort") { store.sortMenu = !store.sortMenu }.clip(RoundedCornerShape(14.dp)).background(sBg),
                contentAlignment = Alignment.Center,
            ) { Ic(P.SORT, 20.dp, sFg, stroke = 2.2f) }
            SortMenu(store, accent)
        }
    }
}

@Composable
private fun SortMenu(store: Store, accent: Color) {
    val vis = remember { MutableTransitionState(false) }
    vis.targetState = store.sortMenu
    if (!vis.currentState && !vis.targetState) return
    val density = LocalDensity.current
    Popup(
        alignment = Alignment.TopEnd,
        offset = IntOffset(0, with(density) { 52.dp.roundToPx() }),
        onDismissRequest = { store.sortMenu = false },
        properties = PopupProperties(focusable = true),
    ) {
        AnimatedVisibility(
            vis,
            enter = scaleIn(M.bouncy(), initialScale = 0.6f, transformOrigin = TransformOrigin(1f, 0f)) + fadeIn(tween(160)),
            exit = scaleOut(tween(160), targetScale = 0.6f, transformOrigin = TransformOrigin(1f, 0f)) + fadeOut(tween(160)),
        ) {
            Column(
                Modifier.width(256.dp).shadow(18.dp, RoundedCornerShape(18.dp), ambientColor = Color(0x52141432), spotColor = Color(0x52141432))
                    .background(C.White, RoundedCornerShape(18.dp)).padding(6.dp),
            ) {
                listOf(
                    Triple("time", "Time", "Overdue first, then by time") to P.CLOCK,
                    Triple("prio", "Priority", "High first, then by time. Habits after") to P.FLAG,
                    Triple("custom", "Custom", "Hold and drag any card to reorder") to P.LIST,
                ).forEach { (o, icon) ->
                    val sel = store.data.sort == o.first
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(if (sel) C.Bg else Color.Transparent)
                            .tap(role = Role.RadioButton) { store.setSort(o.first) }.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Ic(icon, 20.dp, C.Body2, stroke = 2.2f)
                        Column(Modifier.weight(1f)) {
                            T(o.second, ts(14.5f, 750))
                            T(o.third, ts(12.5f, 600, C.Muted, lineHeight = 17f))
                        }
                        Ic(P.CHECK, 18.dp, accent.copy(alpha = if (sel) 1f else 0f), stroke = 2.8f)
                    }
                }
                GroupByRow(store, accent)
            }
        }
    }
}

/** Group by None / Category, under the sort options. Custom order is one hand-made list, so it can't group. */
@Composable
private fun GroupByRow(store: Store, accent: Color) {
    val custom = store.data.sort == "custom"
    val on = store.data.group == "cat" && !custom
    Box(Modifier.padding(horizontal = 12.dp, vertical = 6.dp).fillMaxWidth().height(1.dp).background(C.Line))
    Column(Modifier.padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 8.dp).graphicsLayer { alpha = if (custom) 0.45f else 1f }) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Ic(P.TAG, 20.dp, C.Body2, stroke = 2.2f)
            Column(Modifier.weight(1f)) {
                T("Group by", ts(14.5f, 750))
                T(if (custom) "Pick Time or Priority to group" else "Sections for each category", ts(12.5f, 600, C.Muted, lineHeight = 17f))
            }
        }
        Row(Modifier.padding(top = 10.dp).fillMaxWidth().height(36.dp).clip(RoundedCornerShape(11.dp)).background(C.Chip).padding(3.dp)) {
            listOf("none" to "None", "cat" to "Category").forEach { (v, label) ->
                val sel = if (v == "cat") on else !on
                val bg by animateColorAsState(if (sel) C.White else Color.Transparent, tween(180), label = "grp")
                Box(
                    Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(9.dp)).background(bg)
                        .tap(role = Role.RadioButton, enabled = !custom) { if (!sel) store.setGroup(v) }
                        .semantics { contentDescription = "Group by $label"; selected = sel },
                    contentAlignment = Alignment.Center,
                ) { T(label, ts(13.5f, if (sel) 800 else 650, if (sel) C.Ink else C.Muted)) }
            }
        }
    }
}
