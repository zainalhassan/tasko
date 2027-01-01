package app.tasko

import androidx.compose.runtime.Composable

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
