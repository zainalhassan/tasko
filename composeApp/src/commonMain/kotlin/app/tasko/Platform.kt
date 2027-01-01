package app.tasko

import androidx.compose.runtime.Composable

/** System back gesture / button. */
@Composable
expect fun BackHandler(enabled: Boolean, onBack: () -> Unit)

/** Matches the status and navigation bar icons (and the window behind the app) to the theme. */
@Composable
expect fun SystemBars(dark: Boolean, bg: androidx.compose.ui.graphics.Color)

/** The app font (Plus Jakarta Sans) for this platform. */
@Composable
expect fun taskoFontFamily(): androidx.compose.ui.text.font.FontFamily

@Composable
expect fun UpdateSetting()

@Composable
expect fun ReminderSetting()

/**
 * Opens the system photo picker. The chosen picture arrives already cropped to a square and
 * shrunk to avatar size, as JPEG bytes. Nothing is called if the user backs out.
 */
@Composable
expect fun rememberPhotoPicker(onPicked: (ByteArray) -> Unit): () -> Unit

/** Turns stored image bytes back into a picture, or null if they can't be read. */
expect fun decodeImage(bytes: ByteArray): androidx.compose.ui.graphics.ImageBitmap?
