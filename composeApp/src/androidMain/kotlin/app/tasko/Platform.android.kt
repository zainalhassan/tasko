package app.tasko

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.graphics.toArgb

@Composable
actual fun BackHandler(enabled: Boolean, onBack: () -> Unit) = androidx.activity.compose.BackHandler(enabled, onBack)

@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
private val JAKARTA = androidx.compose.ui.text.font.FontFamily(
    listOf(400, 500, 550, 600, 650, 700, 750, 800).map { w ->
        androidx.compose.ui.text.font.Font(
            R.font.plus_jakarta_sans,
            weight = androidx.compose.ui.text.font.FontWeight(w),
            variationSettings = androidx.compose.ui.text.font.FontVariation.Settings(androidx.compose.ui.text.font.FontVariation.weight(w)),
        )
    },
)

@Composable
actual fun taskoFontFamily(): androidx.compose.ui.text.font.FontFamily = JAKARTA

@Composable
actual fun SystemBars(dark: Boolean, bg: androidx.compose.ui.graphics.Color) {
    val view = androidx.compose.ui.platform.LocalView.current
    val window = (view.context as? android.app.Activity)?.window ?: return
    DisposableEffect(view, dark, bg) {
        window.decorView.setBackgroundColor(bg.toArgb())
        val controller = androidx.core.view.WindowCompat.getInsetsController(window, view)
        // Android can reset the icon colours independently of the app's theme override.
        val listener = android.view.ViewTreeObserver.OnPreDrawListener {
            if (controller.isAppearanceLightStatusBars == dark) {
                controller.isAppearanceLightStatusBars = !dark
            }
            if (controller.isAppearanceLightNavigationBars == dark) {
                controller.isAppearanceLightNavigationBars = !dark
            }
            true
        }
        view.viewTreeObserver.addOnPreDrawListener(listener)
        onDispose { view.viewTreeObserver.removeOnPreDrawListener(listener) }
    }
}
