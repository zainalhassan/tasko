package app.tasko

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import kotlinx.coroutines.launch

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

@Composable
actual fun rememberPhotoPicker(onPicked: (ByteArray) -> Unit): () -> Unit {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val launcher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) scope.launch {
            val bytes = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { runCatching { squareAvatar(context, uri) }.getOrNull() }
            if (bytes != null) onPicked(bytes)
        }
    }
    return {
        launcher.launch(
            androidx.activity.result.PickVisualMediaRequest(androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly),
        )
    }
}

/** Loads the picture (upright, thanks to ImageDecoder), crops the centre square and shrinks it to 384px. */
private fun squareAvatar(context: android.content.Context, uri: android.net.Uri): ByteArray {
    val full: android.graphics.Bitmap = if (android.os.Build.VERSION.SDK_INT >= 28) {
        val src = android.graphics.ImageDecoder.createSource(context.contentResolver, uri)
        android.graphics.ImageDecoder.decodeBitmap(src) { decoder, info, _ ->
            decoder.allocator = android.graphics.ImageDecoder.ALLOCATOR_SOFTWARE
            val short = minOf(info.size.width, info.size.height)
            if (short > 1024) {
                val f = 1024f / short
                decoder.setTargetSize((info.size.width * f).toInt(), (info.size.height * f).toInt())
            }
        }
    } else {
        val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri).use { android.graphics.BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (minOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= 768) sample *= 2
        val opts = android.graphics.BitmapFactory.Options().apply { inSampleSize = sample }
        context.contentResolver.openInputStream(uri).use { android.graphics.BitmapFactory.decodeStream(it, null, opts) }
            ?: error("Unreadable image")
    }
    val side = minOf(full.width, full.height)
    val square = android.graphics.Bitmap.createBitmap(full, (full.width - side) / 2, (full.height - side) / 2, side, side)
    val small = android.graphics.Bitmap.createScaledBitmap(square, 384, 384, true)
    return java.io.ByteArrayOutputStream().use { out ->
        small.compress(android.graphics.Bitmap.CompressFormat.JPEG, 88, out)
        out.toByteArray()
    }
}

actual fun decodeImage(bytes: ByteArray): androidx.compose.ui.graphics.ImageBitmap? =
    android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
