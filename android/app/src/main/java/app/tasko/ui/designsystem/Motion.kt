package app.tasko.ui

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.spring
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.invisibleToUser
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties

internal object TaskoMotion {
    const val CheckHold = 420L
    const val Streak = 760
    const val Ring = 480
    const val Feedback = 110
    const val Change = 200
    const val Enter = 280
    const val Exit = 180
    val Ease = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)

    fun <T> press() = spring<T>(dampingRatio = .90f, stiffness = 1200f)
    fun <T> release() = spring<T>(dampingRatio = .65f, stiffness = 650f)
    fun <T> settle() = spring<T>(dampingRatio = .85f, stiffness = 450f)
    fun <T> surface() = spring<T>(dampingRatio = .82f, stiffness = 380f)
    fun <T> control() = press<T>()
    fun <T> celebrate(speed: Int = 1) = spring<T>(dampingRatio = .55f, stiffness = 550f / (speed * speed))
    fun <T> navigation() = spring<T>(dampingRatio = .95f, stiffness = 420f)

    fun pageEnter(direction: Int) = slideInHorizontally(navigation()) { direction * it / 16 } +
        fadeIn(tween(Change, easing = Ease))
    fun pageExit(direction: Int) = slideOutHorizontally(navigation()) { -direction * it / 24 } +
        fadeOut(tween(Feedback, easing = Ease))
    fun pageChange(forward: Boolean) = if (forward) pageEnter(1) togetherWith pageExit(1)
        else pageEnter(-1) togetherWith pageExit(-1)

}

internal val LocalSheetReady = androidx.compose.runtime.staticCompositionLocalOf { false }
internal val LocalSheetDismiss = androidx.compose.runtime.staticCompositionLocalOf<suspend () -> Unit> { {} }

@Composable
internal fun FocusSheetInput(requester: androidx.compose.ui.focus.FocusRequester, enabled: Boolean = true) {
    val ready = LocalSheetReady.current
    val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    LaunchedEffect(ready, enabled) {
        if (ready && enabled) {
            androidx.compose.runtime.withFrameNanos { }
            requester.requestFocus()
            keyboard?.show()
        }
    }
}

internal fun Modifier.ignoreInputWhileClosing(open: Boolean): Modifier {
    if (open) return this
    return clearAndSetSemantics { invisibleToUser() }.pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
        }
    }
}

@Composable
internal fun Reveal(open: Boolean, content: @Composable () -> Unit) {
    // The capture editor owns one size transition; nested disclosures must not
    // animate independently and compete for the keyboard-constrained space.
    if (LocalCaptureChoice.current != null) {
        if (open) Column { content() }
        return
    }
    val reduce = prefersReducedMotion()
    AnimatedVisibility(
        visible = open,
        modifier = Modifier.ignoreInputWhileClosing(open),
        enter = if (reduce) fadeIn(snap()) else expandVertically(TaskoMotion.surface()) + fadeIn(tween(TaskoMotion.Enter)),
        exit = if (reduce) fadeOut(snap()) else shrinkVertically(TaskoMotion.control()) + fadeOut(tween(TaskoMotion.Exit)),
    ) { Column { content() } }
}

@Composable
internal fun CaptureReveal(open: Boolean, content: @Composable () -> Unit) {
    val reduce = prefersReducedMotion()
    Column(Modifier.animateContentSize(animationSpec = if (reduce) snap() else TaskoMotion.surface())) {
        if (open) content()
    }
}

@Composable
internal fun DisclosureArrow(open: Boolean, colors: TaskoColors, modifier: Modifier = Modifier) {
    val reduce = prefersReducedMotion()
    val rotation by animateFloatAsState(if (open) 90f else 0f, if (reduce) snap() else TaskoMotion.control(), label = "disclosure arrow")
    Text("›", color = colors.faint, fontFamily = TaskoFont, fontSize = 18.sp, modifier = modifier.rotate(rotation))
}

@Composable
internal fun AnimatedMenu(open: Boolean, alignEnd: Boolean = false, onDismiss: () -> Unit, content: @Composable () -> Unit) {
    val visibility = remember { MutableTransitionState(false) }
    visibility.targetState = open
    if (!visibility.currentState && !visibility.targetState && visibility.isIdle) return
    val reduce = prefersReducedMotion()
    val origin = TransformOrigin(if (alignEnd) 1f else 0f, 0f)
    val offset = with(LocalDensity.current) { 44.dp.roundToPx() }
    Popup(
        alignment = if (alignEnd) Alignment.TopEnd else Alignment.TopStart,
        onDismissRequest = onDismiss,
        offset = IntOffset(0, offset),
        properties = PopupProperties(focusable = open),
    ) {
        AnimatedVisibility(
            visibleState = visibility,
            modifier = Modifier.ignoreInputWhileClosing(open),
            enter = fadeIn(snap()),
            exit = if (reduce) fadeOut(snap()) else fadeOut(tween(TaskoMotion.Exit)) +
                scaleOut(tween(TaskoMotion.Feedback, easing = TaskoMotion.Ease), targetScale = 0.98f, transformOrigin = origin),
        ) { content() }
    }
}

@Composable
internal fun Modifier.pageBack(open: Boolean, onClose: () -> Unit): Modifier {
    val reduce = prefersReducedMotion()
    val progress = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    var edge by remember { mutableStateOf(1f) }
    LaunchedEffect(open) { progress.snapTo(0f) }
    PredictiveBackHandler(enabled = open) { events ->
        try {
            events.collect { event ->
                if (!reduce) {
                    edge = if (event.swipeEdge == androidx.activity.BackEventCompat.EDGE_RIGHT) -1f else 1f
                    progress.snapTo(event.progress.coerceIn(0f, 1f))
                }
            }
            onClose()
        } catch (cancelled: CancellationException) {
            scope.launch { progress.animateTo(0f, TaskoMotion.settle()) }
            throw cancelled
        }
    }
    return this.graphicsLayer {
            val fraction = if (reduce) 0f else progress.value
            translationX = edge * size.width * .10f * fraction
            scaleX = 1f - .055f * fraction
            scaleY = scaleX
            if (fraction > 0f) shape = RoundedCornerShape(24.dp * fraction)
            clip = fraction > 0f
        }
}

@Composable
internal fun AnimatedPage(open: Boolean, onClose: () -> Unit, content: @Composable () -> Unit) {
    val reduce = prefersReducedMotion()
    AnimatedVisibility(
        visible = open,
        modifier = Modifier.fillMaxSize().ignoreInputWhileClosing(open).pageBack(open, onClose),
        enter = if (reduce) fadeIn(snap()) else TaskoMotion.pageEnter(1),
        exit = if (reduce) fadeOut(snap()) else TaskoMotion.pageExit(-1),
    ) { content() }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun <T : Any> AnimatedSheet(
    item: T?,
    colors: TaskoColors,
    onDismiss: () -> Unit,
    dismissEnabled: Boolean = true,
    content: @Composable ColumnScope.(T) -> Unit,
) {
    var retained by remember { mutableStateOf<T?>(null) }
    val shown = item ?: retained ?: return
    val canDismiss by androidx.compose.runtime.rememberUpdatedState(dismissEnabled)
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true,
        confirmValueChange = { it != androidx.compose.material3.SheetValue.Hidden || canDismiss })
    var closing by remember { mutableStateOf(false) }
    SideEffect { if (item != null) retained = item }
    LaunchedEffect(item != null) {
        if (item == null) {
            closing = true
            if (state.isVisible) state.hide()
            retained = null
        } else if (closing) {
            closing = false
            state.show()
        }
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = state,
        scrimColor = androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.12f),
        containerColor = colors.surface,
        tonalElevation = 0.dp,
        shape = RoundedCornerShape(topStart = TaskoSize.sheetCorner, topEnd = TaskoSize.sheetCorner),
        dragHandle = {
            Box(Modifier.fillMaxWidth().background(colors.surface), contentAlignment = Alignment.Center) {
                BottomSheetDefaults.DragHandle(color = colors.ink.copy(alpha = 0.28f), width = 36.dp, height = 4.dp)
            }
        },
    ) {
        // The modal owns a separate window and cannot inherit the activity's icon contrast.
        val sheetView = androidx.compose.ui.platform.LocalView.current
        SideEffect {
            val window = (sheetView.parent as? androidx.compose.ui.window.DialogWindowProvider)?.window
                ?: return@SideEffect
            androidx.core.view.WindowCompat.getInsetsController(window, sheetView).apply {
                isAppearanceLightStatusBars = colors.ink.red < .5f
                isAppearanceLightNavigationBars = colors.ink.red < .5f
            }
        }
        val focus = LocalFocusManager.current
        LaunchedEffect(item != null) {
            if (item == null) focus.clearFocus(force = true)
        }
        val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
        androidx.compose.runtime.CompositionLocalProvider(
            LocalSheetReady provides (item != null &&
                state.currentValue == androidx.compose.material3.SheetValue.Expanded &&
                state.targetValue == androidx.compose.material3.SheetValue.Expanded),
            LocalSheetDismiss provides {
                kotlinx.coroutines.coroutineScope {
                    launch { state.hide() }
                    focus.clearFocus(force = true)
                    keyboard?.hide()
                }
                onDismiss()
            },
        ) {
        Column(Modifier.fillMaxWidth().ignoreInputWhileClosing(item != null)) {
            content(shown)
        }
        }
    }
}

// Material 3 registers Back on the sheet window itself on Android 13+.
// Register only while a picker is visible so the sheet keeps its normal exit animation.
@Composable
internal fun SheetChoiceBackHandler(enabled: Boolean, onBack: () -> Unit) {
    val view = androidx.compose.ui.platform.LocalView.current
    if (android.os.Build.VERSION.SDK_INT >= 33 && enabled) {
        val currentBack by androidx.compose.runtime.rememberUpdatedState(onBack)
        androidx.compose.runtime.DisposableEffect(view) {
            val dispatcher = view.findOnBackInvokedDispatcher()
            val callback = android.window.OnBackInvokedCallback { currentBack() }
            dispatcher?.registerOnBackInvokedCallback(
                android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT, callback
            )
            onDispose { dispatcher?.unregisterOnBackInvokedCallback(callback) }
        }
    } else {
        androidx.activity.compose.BackHandler(enabled, onBack)
    }
}
