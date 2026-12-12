package app.tasko.ui

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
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
    Column(Modifier.fillMaxWidth().padding(top = 8.dp).background(colors.sunken, RoundedCornerShape(16.dp)).padding(horizontal = 12.dp, vertical = 10.dp)) {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Tool("B", span.fontWeight == FontWeight.Bold, tone, onTone, colors) { state.toggleSpanStyle(SpanStyle(fontWeight = FontWeight.Bold)) }
            Tool("I", span.fontStyle == FontStyle.Italic, tone, onTone, colors) { state.toggleSpanStyle(SpanStyle(fontStyle = FontStyle.Italic)) }
            Tool("U", span.textDecoration?.contains(TextDecoration.Underline) == true, tone, onTone, colors) { state.toggleSpanStyle(SpanStyle(textDecoration = TextDecoration.Underline)) }
            Tool("S", span.textDecoration?.contains(TextDecoration.LineThrough) == true, tone, onTone, colors) { state.toggleSpanStyle(SpanStyle(textDecoration = TextDecoration.LineThrough)) }
            Tool("•", state.isUnorderedList, tone, onTone, colors) { state.toggleUnorderedList() }
            Tool("1.", state.isOrderedList, tone, onTone, colors) { state.toggleOrderedList() }
            Tool("H", span.fontSize == 22.sp, tone, onTone, colors) { state.toggleSpanStyle(SpanStyle(fontSize = 22.sp, fontWeight = FontWeight.SemiBold)) }
        }
        BasicRichTextEditor(
            state = state,
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            textStyle = TextStyle(color = colors.ink, fontFamily = Plex, fontSize = 16.sp, lineHeight = 22.sp),
            minLines = 4,
            cursorBrush = SolidColor(colors.ink),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            decorationBox = { inner ->
                if (state.annotatedString.text.isEmpty()) Text("Write a note", color = colors.faint, fontFamily = Plex, fontSize = 16.sp)
                inner()
            },
        )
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

@Composable
private fun Tool(label: String, on: Boolean, tone: Color, onTone: Color, colors: TaskoColors, click: () -> Unit) {
    Text(
        label,
        color = if (on) onTone else colors.ink,
        fontFamily = Plex,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        modifier = Modifier.background(if (on) tone else colors.surface, RoundedCornerShape(10.dp)).clickable(onClick = click).padding(horizontal = 10.dp, vertical = 6.dp),
    )
}

private fun escapeHtml(value: String): String = value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
