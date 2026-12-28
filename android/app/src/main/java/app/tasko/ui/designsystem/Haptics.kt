package app.tasko.ui

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.Indication
import androidx.compose.foundation.clickable as foundationClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.remember
import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.ButtonDefaults
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role

@Composable
internal fun TextButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentPadding: PaddingValues = ButtonDefaults.TextButtonContentPadding,
    content: @Composable RowScope.() -> Unit,
) {
    val view = LocalView.current
    androidx.compose.material3.TextButton(onClick = {
        onClick()
        view.pulse(HapticFeedbackConstants.CLOCK_TICK)
    }, modifier = modifier, enabled = enabled, contentPadding = contentPadding, content = content)
}

@Composable
internal fun IconButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable () -> Unit) {
    val view = LocalView.current
    androidx.compose.material3.IconButton(onClick = {
        onClick()
        view.pulse(HapticFeedbackConstants.CLOCK_TICK)
    }, modifier = modifier, enabled = enabled, content = content)
}

/** Feedback follows successful activation, so cancelled presses and scrolling stay quiet. */
internal fun Modifier.clickable(
    enabled: Boolean = true,
    onClickLabel: String? = null,
    role: Role? = null,
    onClick: () -> Unit,
): Modifier = composed {
    val view = LocalView.current
    foundationClickable(enabled = enabled, onClickLabel = onClickLabel, role = role) {
        onClick()
        view.pulse(HapticFeedbackConstants.CLOCK_TICK)
    }
}

internal fun Modifier.clickable(
    interactionSource: MutableInteractionSource?,
    indication: Indication?,
    enabled: Boolean = true,
    onClickLabel: String? = null,
    role: Role? = null,
    onClick: () -> Unit,
): Modifier = composed {
    val view = LocalView.current
    val source = interactionSource ?: remember { MutableInteractionSource() }
    foundationClickable(interactionSource = source, indication = indication, enabled = enabled, onClickLabel = onClickLabel, role = role) {
        onClick()
        view.pulse(HapticFeedbackConstants.CLOCK_TICK)
    }
}
