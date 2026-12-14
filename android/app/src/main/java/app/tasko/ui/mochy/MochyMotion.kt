package app.tasko.ui.mochy

import android.os.Build
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.tasko.ui.TaskoColors

fun mochySpring(reduce: Boolean) = if (reduce) {
    tween<Float>(0)
} else {
    spring<Float>(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)
}

fun mochyPop(reduce: Boolean) = if (reduce) {
    tween<Float>(0)
} else {
    spring<Float>(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)
}

@Composable
fun mochyReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember {
        android.provider.Settings.Global.getFloat(
            context.contentResolver,
            android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        ) == 0f
    }
}

/** Borderless elevated charcoal card — depth via surface contrast, not borders. */
fun Modifier.mochyCard(
    colors: TaskoColors,
    radius: Dp = MochyTokensDefault.radiusCard,
    raised: Boolean = false,
): Modifier {
    val shape = RoundedCornerShape(radius)
    return this
        .then(
            if (raised) Modifier.shadow(20.dp, shape, ambientColor = Color(0x66000000), spotColor = Color(0x99000000))
            else Modifier.shadow(6.dp, shape, ambientColor = Color(0x33000000), spotColor = Color(0x44000000)),
        )
        .clip(shape)
        .background(colors.surface)
}

/** Frosted floating chrome for dock / mini strips. */
fun Modifier.mochyFrost(
    colors: TaskoColors,
    radius: Dp = MochyTokensDefault.radiusDock,
): Modifier {
    val shape = RoundedCornerShape(radius)
    val frost = colors.surface.copy(alpha = if (Build.VERSION.SDK_INT >= 31) 0.72f else 0.92f)
    return this
        .shadow(24.dp, shape, ambientColor = Color(0x88000000), spotColor = Color(0xAA000000))
        .clip(shape)
        .background(
            Brush.verticalGradient(
                listOf(
                    Color.White.copy(alpha = 0.10f),
                    frost,
                    colors.sunken.copy(alpha = 0.94f),
                ),
            ),
        )
}

fun Modifier.mochyScrim(colors: TaskoColors): Modifier =
    this.background(colors.bg)

fun Modifier.mochyPress(scale: Float): Modifier =
    this.graphicsLayer {
        compositingStrategy = CompositingStrategy.ModulateAlpha
        scaleX = scale
        scaleY = scale
    }

/** Kept for older call sites. */
fun Modifier.mochyGlass(
    colors: TaskoColors,
    radius: Dp = MochyTokensDefault.radiusCard,
    alpha: Float = 0.55f,
    raised: Boolean = false,
): Modifier = mochyCard(colors, radius, raised)
