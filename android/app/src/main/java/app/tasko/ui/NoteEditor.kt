package app.tasko.ui

import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mohamedrejeb.richeditor.model.rememberRichTextState
import com.mohamedrejeb.richeditor.ui.BasicRichTextEditor

@Composable
internal fun NoteEditor(
    text: String,
    onChange: (String) -> Unit,
    colors: TaskoColors,
    tone: Color,
    onTone: Color,
    rich: Boolean,
) {
    val glance = noteGlance(text)
    var open by remember { mutableStateOf(glance != null) }
    var focused by remember { mutableStateOf(false) }
    var seen by remember { mutableStateOf(false) }
    var wantFocus by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(glance) { if (glance != null) open = true }
    LaunchedEffect(open, wantFocus) {
        if (open && wantFocus) {
            try {
                focus.requestFocus()
            } catch (_: IllegalStateException) {
            }
            wantFocus = false
        }
    }
    fun focusChanged(now: Boolean) {
        focused = now
        if (now) seen = true
        else if (seen && noteGlance(text) == null) {
            seen = false
            open = false
        }
    }
    if (!open) {
        Row(
            Modifier.fillMaxWidth().padding(top = 12.dp).paper(colors).clickable { open = true; wantFocus = true }.padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Add a note", color = colors.faint, fontFamily = Plex, fontSize = 16.sp)
        }
        return
    }
    Column(Modifier.fillMaxWidth().padding(top = 10.dp).paper(colors).padding(vertical = 4.dp)) {
        if (rich) {
            RichNote(text, onChange, colors, tone, onTone, focus, focused) { focusChanged(it) }
        } else {
            BasicTextField(
                text,
                onChange,
                textStyle = TextStyle(color = colors.ink, fontFamily = Plex, fontSize = 16.sp, lineHeight = 22.sp),
                cursorBrush = SolidColor(tone),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                minLines = 3,
                modifier = Modifier.fillMaxWidth().focusRequester(focus).onFocusChanged { focusChanged(it.isFocused) }.padding(horizontal = 14.dp, vertical = 10.dp),
                decorationBox = { inner ->
                    Box {
                        if (text.isEmpty()) Text("Add a note", color = colors.faint, fontFamily = Plex, fontSize = 16.sp, lineHeight = 22.sp)
                        inner()
                    }
                },
            )
        }
    }
}

@Composable
private fun RichNote(
    text: String,
    onChange: (String) -> Unit,
    colors: TaskoColors,
    tone: Color,
    onTone: Color,
    focus: FocusRequester,
    focused: Boolean,
    onFocus: (Boolean) -> Unit,
) {
    val state = rememberRichTextState()
    var lastEmitted by remember { mutableStateOf<String?>(null) }
    var ready by remember { mutableStateOf(false) }
    LaunchedEffect(text) {
        if (text == lastEmitted) return@LaunchedEffect
        ready = false
        state.setHtml(if (text.trimStart().startsWith("<")) text else "<p>${escapeHtml(text)}</p>")
        lastEmitted = state.toHtml()
        ready = true
    }
    LaunchedEffect(state.annotatedString) {
        if (!ready) return@LaunchedEffect
        val html = state.toHtml()
        if (html == lastEmitted) return@LaunchedEffect
        lastEmitted = html
        onChange(html)
    }
    val span = state.currentSpanStyle
    BasicRichTextEditor(
        state = state,
        modifier = Modifier.fillMaxWidth().focusRequester(focus).onFocusChanged { onFocus(it.isFocused) }.padding(horizontal = 14.dp, vertical = 10.dp),
        textStyle = TextStyle(color = colors.ink, fontFamily = Plex, fontSize = 16.sp, lineHeight = 22.sp),
        minLines = 3,
        cursorBrush = SolidColor(tone),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        decorationBox = { inner ->
            Box {
                if (state.annotatedString.text.isEmpty()) Text("Add a note", color = colors.faint, fontFamily = Plex, fontSize = 16.sp, lineHeight = 22.sp)
                inner()
            }
        },
    )
    AnimatedVisibility(visible = focused, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
        Column {
            Box(Modifier.fillMaxWidth().height(1.dp).background(colors.line))
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Mark(BoldMark, span.fontWeight == FontWeight.Bold, colors, tone, onTone) { state.toggleSpanStyle(SpanStyle(fontWeight = FontWeight.Bold)) }
                Mark(ItalicMark, span.fontStyle == FontStyle.Italic, colors, tone, onTone) { state.toggleSpanStyle(SpanStyle(fontStyle = FontStyle.Italic)) }
                Mark(UnderlineMark, span.textDecoration?.contains(TextDecoration.Underline) == true, colors, tone, onTone) { state.toggleSpanStyle(SpanStyle(textDecoration = TextDecoration.Underline)) }
                Mark(StrikeMark, span.textDecoration?.contains(TextDecoration.LineThrough) == true, colors, tone, onTone) { state.toggleSpanStyle(SpanStyle(textDecoration = TextDecoration.LineThrough)) }
                Box(Modifier.padding(horizontal = 4.dp).size(width = 1.dp, height = 16.dp).background(colors.line))
                Mark(BulletMark, state.isUnorderedList, colors, tone, onTone) { state.toggleUnorderedList() }
                Mark(NumberMark, state.isOrderedList, colors, tone, onTone) { state.toggleOrderedList() }
                Mark(HeadingMark, span.fontSize == 22.sp, colors, tone, onTone) { state.toggleSpanStyle(SpanStyle(fontSize = 22.sp, fontWeight = FontWeight.SemiBold)) }
            }
        }
    }
}

@Composable
private fun Mark(icon: ImageVector, on: Boolean, colors: TaskoColors, tone: Color, onTone: Color, click: () -> Unit) {
    val view = LocalView.current
    Box(
        Modifier
            .size(34.dp)
            .focusProperties { canFocus = false }
            .clip(CircleShape)
            .background(if (on) tone else Color.Transparent)
            .clickable {
                view.pulse(HapticFeedbackConstants.CLOCK_TICK)
                click()
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, tint = if (on) onTone else colors.muted, modifier = Modifier.size(18.dp))
    }
}

internal fun storedNote(value: String): String? = noteGlance(value)?.let { value.trim() }

internal fun noteGlance(value: String?): String? {
    if (value.isNullOrBlank()) return null
    val plain = value
        .replace(Regex("<[^>]+>"), " ")
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&nbsp;", " ")
        .replace(Regex("\\s+"), " ")
        .trim()
    return plain.ifBlank { null }
}

private fun escapeHtml(value: String): String = value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

private fun mark(name: String, path: String): ImageVector = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
    addPath(PathParser().parsePathString(path).toNodes(), fill = SolidColor(Color.Black))
}.build()

private val BoldMark = mark("Bold", "M15.6,10.79c0.97,-0.67 1.65,-1.77 1.65,-2.79c0,-2.26 -1.75,-4 -4,-4H7v14h7.04c2.09,0 3.71,-1.7 3.71,-3.79c0,-1.52 -0.86,-2.82 -2.15,-3.42zM10,6.5h3c0.83,0 1.5,0.67 1.5,1.5s-0.67,1.5 -1.5,1.5h-3v-3zM13.5,15.5H10v-3h3.5c0.83,0 1.5,0.67 1.5,1.5s-0.67,1.5 -1.5,1.5z")
private val ItalicMark = mark("Italic", "M10,4v3h2.21l-3.42,8H6v3h8v-3h-2.21l3.42,-8H18V4z")
private val UnderlineMark = mark("Underline", "M12,17c3.31,0 6,-2.69 6,-6V3h-2.5v8c0,1.93 -1.57,3.5 -3.5,3.5S8.5,12.93 8.5,11V3H6v8c0,3.31 2.69,6 6,6zM5,19v2h14v-2H5z")
private val StrikeMark = mark("Strike", "M10,19h4v-3h-4v3zM5,4v3h5v3h4V7h5V4H5zM3,14h18v-2H3v2z")
private val BulletMark = mark("Bullets", "M4,10.5c-0.83,0 -1.5,0.67 -1.5,1.5s0.67,1.5 1.5,1.5 1.5,-0.67 1.5,-1.5 -0.67,-1.5 -1.5,-1.5zM4,4.5c-0.83,0 -1.5,0.67 -1.5,1.5s0.67,1.5 1.5,1.5 1.5,-0.67 1.5,-1.5 -0.67,-1.5 -1.5,-1.5zM4,16.5c-0.83,0 -1.5,0.67 -1.5,1.5s0.67,1.5 1.5,1.5 1.5,-0.67 1.5,-1.5 -0.67,-1.5 -1.5,-1.5zM7,19h14v-2H7v2zM7,13h14v-2H7v2zM7,5v2h14V5H7z")
private val NumberMark = mark("Numbers", "M2,17h2v0.5H3v1h1v0.5H2v1h3v-4H2v1zM3,8h1V4H2v1h1v3zM2,11h1.8L2,13.1v0.9h3v-1H3.2L5,10.9V10H2v1zM7,5v2h14V5H7zM7,19h14v-2H7v2zM7,13h14v-2H7v2z")
private val HeadingMark = mark("Heading", "M5,4v3h5.5v12h3V7H19V4H5z")
