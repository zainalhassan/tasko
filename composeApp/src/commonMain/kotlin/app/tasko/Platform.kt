package app.tasko

import androidx.compose.runtime.Composable

/** System back gesture / button. */
@Composable
expect fun BackHandler(enabled: Boolean, onBack: () -> Unit)

/** The app font (Plus Jakarta Sans) for this platform. */
@Composable
expect fun taskoFontFamily(): androidx.compose.ui.text.font.FontFamily
