package app.tasko.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal class InlineTypingSession(
    val parentTitle: String,
    val label: String,
    val action: String,
    initial: String,
    val onChange: (String) -> Unit,
    val submit: (String) -> Boolean,
) {
    var text by mutableStateOf(initial)
}

internal val LocalInlineTyping = staticCompositionLocalOf<((InlineTypingSession) -> Unit)?> { null }

@Composable
internal fun InlineTypingHost(colors: TaskoColors, resetKey: String, content: @Composable () -> Unit) {
    var session by remember { mutableStateOf<InlineTypingSession?>(null) }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    fun close() {
        focusManager.clearFocus()
        keyboard?.hide()
        session = null
    }
    LaunchedEffect(resetKey) { if (session != null) close() }
    CompositionLocalProvider(LocalInlineTyping provides { session = it }) {
        Box(Modifier.fillMaxSize()) {
            content()
            BackHandler(enabled = session != null) { close() }
            session?.let { entry ->
                val requester = remember(entry) { FocusRequester() }
                val keyboardVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
                var keyboardWasVisible by remember(entry) { mutableStateOf(false) }
                LaunchedEffect(entry, keyboardVisible) {
                    if (keyboardVisible) keyboardWasVisible = true
                    else if (keyboardWasVisible && session === entry) close()
                }
                LaunchedEffect(entry) {
                    withFrameNanos { }
                    requester.requestFocus()
                    keyboard?.show()
                }
                fun save() {
                    val title = entry.text.trim()
                    if (title.isNotEmpty() && entry.submit(title)) {
                        if (entry.action == "Save") close()
                        else { entry.text = ""; entry.onChange("") }
                    }
                }
                Column(Modifier.align(Alignment.BottomCenter).imePadding().navigationBarsPadding()
                    .fillMaxWidth().background(Brush.verticalGradient(listOf(colors.surface, lerp(colors.surface, colors.bg, 0.35f)))).padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(entry.parentTitle, color = colors.muted, fontFamily = TaskoFont, fontSize = 12.sp,
                            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        IconButton(onClick = { close() }, modifier = Modifier.size(48.dp)) {
                            Icon(CloseMark, "Close subtask input", tint = colors.muted, modifier = Modifier.size(18.dp))
                        }
                    }
                    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                        BasicTextField(entry.text, { next ->
                            if (next.length <= 200) { entry.text = next; entry.onChange(next) }
                        }, singleLine = true,
                            modifier = Modifier.weight(1f).focusRequester(requester).padding(vertical = 10.dp),
                            textStyle = TextStyle(color = colors.ink, fontFamily = TaskoFont, fontSize = 16.sp),
                            cursorBrush = SolidColor(colors.task),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { save() }),
                            decorationBox = { inner -> Box { if (entry.text.isEmpty()) Text(entry.label, color = colors.muted, fontFamily = TaskoFont, fontSize = 16.sp); inner() } })
                        TextButton(enabled = entry.text.isNotBlank(), onClick = { save() }) {
                            Text(entry.action, color = if (entry.text.isBlank()) colors.muted else colors.task, fontFamily = TaskoFont, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}
