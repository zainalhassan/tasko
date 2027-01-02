package app.tasko

import app.tasko.ui.glossy
import app.tasko.ui.quickAddGestures
import app.tasko.ui.QuickCats
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import app.tasko.core.Snack
import app.tasko.core.Store
import app.tasko.ui.C
import app.tasko.ui.CategoriesScreen
import app.tasko.ui.DetailLayer
import app.tasko.ui.EmailStep
import app.tasko.ui.Ic
import app.tasko.ui.M
import app.tasko.ui.NameStep
import app.tasko.ui.P
import app.tasko.ui.SettingsScreen
import app.tasko.ui.SheetLayer
import app.tasko.ui.T
import app.tasko.ui.TodayScreen
import app.tasko.ui.UsernameStep
import app.tasko.ui.Welcome
import app.tasko.ui.obBack
import app.tasko.ui.press
import app.tasko.ui.ts
import kotlinx.coroutines.delay

@Composable
fun App(store: Store) {
    app.tasko.ui.TaskoFont = taskoFontFamily()
    val systemDark = androidx.compose.foundation.isSystemInDarkTheme()
    app.tasko.ui.DarkMode = when (store.data.theme) { "dark" -> true; "light" -> false; else -> systemDark }
    SystemBars(app.tasko.ui.DarkMode, C.Bg)
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    androidx.compose.runtime.SideEffect {
        store.buzz = { b ->
            haptic.performHapticFeedback(
                when (b) {
                    app.tasko.core.Buzz.Tick -> androidx.compose.ui.hapticfeedback.HapticFeedbackType.SegmentTick
                    app.tasko.core.Buzz.Fine -> androidx.compose.ui.hapticfeedback.HapticFeedbackType.SegmentFrequentTick
                    app.tasko.core.Buzz.On -> androidx.compose.ui.hapticfeedback.HapticFeedbackType.ToggleOn
                    app.tasko.core.Buzz.Off -> androidx.compose.ui.hapticfeedback.HapticFeedbackType.ToggleOff
                    app.tasko.core.Buzz.Confirm -> androidx.compose.ui.hapticfeedback.HapticFeedbackType.Confirm
                    app.tasko.core.Buzz.Reject -> androidx.compose.ui.hapticfeedback.HapticFeedbackType.Reject
                },
            )
        }
    }
    val accent = C.Accent
    LaunchedEffect(Unit) { while (true) { delay(20_000); store.tick() } }

    BackHandler(true) {
        when {
            store.sheetOpen -> if (store.picker != null) store.pickBack() else if (store.catReturn) store.backFromCat() else store.closeSheet()
            store.detail != null && store.detailOpen -> store.closeDetail()
            store.sortMenu -> store.sortMenu = false
            store.step in 1..3 -> obBack(store)
            store.step == 0 && store.data.onboarded -> store.step = 4
            store.nav == "cats" -> store.setNav("me", "pop")
            store.nav == "me" -> store.setNav("today", "pop")
            store.swipe?.x?.let { it != 0f } == true -> store.swipe = store.swipe?.copy(x = 0f, drag = false)
            else -> store.finishApp()
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(C.Bg)) {
        val w = constraints.maxWidth.toFloat()
        val step = store.step
        // Onboarding pages sit under the app; each next page slides over the last.
        (0..4).forEach { i ->
            val target = if (i < step) -0.28f else if (i == step) 0f else 1f
            val x by animateFloatAsState(target, M.smooth(), label = "ob$i")
            if (x < 0.999f && (i == step || x > -0.279f || i == 4)) {
                Box(
                    Modifier.fillMaxSize().zIndex(i.toFloat()).graphicsLayer { translationX = x * w }
                        .shadow(if (i > 0 && x > 0.001f) 24.dp else 0.dp).background(C.Bg),
                ) {
                    when (i) {
                        0 -> Welcome(store, accent)
                        1 -> EmailStep(store, accent)
                        2 -> NameStep(store, accent)
                        3 -> UsernameStep(store, accent)
                        else -> MainApp(store, accent)
                    }
                }
            }
        }
        SnackBar(store, Modifier.align(Alignment.BottomCenter).zIndex(20f))
    }
}

@Composable
private fun MainApp(store: Store, accent: Color) {
    Box(Modifier.fillMaxSize()) {
        AnimatedContent(
            targetState = store.nav,
            transitionSpec = {
                val pop = store.navDir == "pop"
                (slideInHorizontally(M.smooth()) { (if (pop) -40 else 40) * it / it.coerceAtLeast(1) * 3 } + fadeIn(tween(300))) togetherWith fadeOut(tween(120))
            },
            label = "nav",
            modifier = Modifier.fillMaxSize().statusBarsPadding(),
        ) { nav ->
            when (nav) {
                "me" -> SettingsScreen(store, accent)
                "cats" -> CategoriesScreen(store, accent)
                else -> TodayScreen(store, accent)
            }
        }
        Box(Modifier.fillMaxSize().zIndex(14f)) { QuickCats(store, accent) }
        Box(Modifier.fillMaxSize().zIndex(14.8f)) { app.tasko.ui.RetimeOverlay(store, accent) } // above the + button
        Fab(store, accent, Modifier.align(Alignment.BottomEnd).zIndex(14.5f))
        Box(Modifier.fillMaxSize().zIndex(15f)) { DetailLayer(store, accent) }
        Box(Modifier.fillMaxSize().zIndex(16f)) { SheetLayer(store, accent) }
    }
}

@Composable
private fun Fab(store: Store, accent: Color, modifier: Modifier) {
    val snackOn = store.snack != null
    val y by animateFloatAsState(if (snackOn && store.nav != "me") -64f else 0f, M.bouncy(), label = "fabY")
    val rot by animateFloatAsState(if (store.sheetOpen || store.quickOpen) 45f else 0f, M.bouncy(), label = "fabR")
    val pressScale by animateFloatAsState(if (store.fabPressed && !store.quickOpen) 0.9f else if (store.quickOpen) 1.06f else 1f, M.bouncy(), label = "fabP")
    val sc by animateFloatAsState(if (store.nav == "me") 0f else 1f, M.bouncy(), label = "fabS")
    val cats = store.nav == "cats"
    Box(
        modifier.navigationBarsPadding().padding(end = 18.dp, bottom = 24.dp)
            .graphicsLayer { translationY = y * density; rotationZ = rot; scaleX = sc * pressScale; scaleY = sc * pressScale }
            .size(58.dp)
            .onGloballyPositioned { store.fabCoords = it }
            .quickAddGestures(store, enabled = sc > 0.5f && !cats) {
                if (store.sheetOpen) store.closeSheet() else store.openSheet("add")
            }
            .then(if (cats) Modifier.press(enabled = sc > 0.5f, label = "New category") { if (store.sheetOpen) store.closeSheet() else store.openSheet("cat") } else Modifier)
            .semantics { if (!cats) { contentDescription = "Add task or habit"; role = androidx.compose.ui.semantics.Role.Button; onClick { if (store.sheetOpen) store.closeSheet() else store.openSheet("add"); true } } }
            .shadow(14.dp, RoundedCornerShape(19.dp), ambientColor = Color(0x8C282878), spotColor = Color(0x8C282878))
            .glossy(accent, RoundedCornerShape(19.dp)),
        contentAlignment = Alignment.Center,
    ) { Ic(P.PLUS, 26.dp, C.OnColor, stroke = 2.6f) }
}

@Composable
private fun SnackBar(store: Store, modifier: Modifier) {
    val s = store.snack
    val last = remember { arrayOfNulls<Snack>(1) }
    if (s != null) last[0] = s
    val shown = s ?: last[0]
    val y by animateFloatAsState(if (s != null) 0f else 1.6f, M.bouncy(), label = "snackY")
    val a by animateFloatAsState(if (s != null) 1f else 0f, tween(220), label = "snackA")
    if (shown == null || a < 0.01f && s == null) return
    // In a detail view, sit above its pinned buttons instead of covering them.
    val lift by androidx.compose.animation.core.animateDpAsState(if (store.detail != null && store.detailOpen) 102.dp else 24.dp, M.smooth(), label = "snackLift")
    Row(
        modifier.navigationBarsPadding().padding(start = 16.dp, end = 16.dp, bottom = lift).fillMaxWidth().heightIn(min = 52.dp)
            .graphicsLayer { translationY = y * size.height; alpha = a }
            .shadow(14.dp, RoundedCornerShape(16.dp), ambientColor = Color(0x66000000), spotColor = Color(0x66000000))
            .clip(RoundedCornerShape(16.dp)).background(C.Snack).padding(start = 16.dp, end = 6.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        T(shown.text, ts(14f, 650, C.OnColor, lineHeight = 19f), Modifier.weight(1f).padding(vertical = 14.dp))
        val undo = shown.undo
        if (undo != null) Box(Modifier.height(40.dp).press { undo() }.padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
            T(shown.action, ts(14f, 800, C.SnackAction))
        }
    }
}
