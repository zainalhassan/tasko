package app.tasko.widget

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.tasko.data.Prefs
import app.tasko.data.Api
import app.tasko.data.parseSentence
import app.tasko.data.remindLabel
import app.tasko.ui.AnimatedSheet
import app.tasko.ui.CaptureHeading
import app.tasko.ui.FocusSheetInput
import androidx.compose.runtime.saveable.rememberSaveable
import app.tasko.ui.DarkColors
import app.tasko.ui.Display
import app.tasko.ui.LightColors
import app.tasko.ui.TaskoFont
import app.tasko.ui.usesDarkTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class WidgetAddActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val habit = intent.getStringExtra(WidgetClickReceiver.EXTRA_KIND) == "habit"
        setContent {
            val dark = usesDarkTheme(Prefs.theme(this), isSystemInDarkTheme())
            val colors = if (dark) DarkColors else LightColors
            val tone = if (habit) colors.habit else colors.task
            val onTone = if (habit) colors.onAccent else colors.onTask
            var title by rememberSaveable { mutableStateOf("") }
            var message by remember { mutableStateOf("") }
            var saving by remember { mutableStateOf(false) }
            val parsed = parseSentence(title, Api.deviceToday(), emptyList(), if (habit) "habit" else "task")
            val focus = remember { FocusRequester() }
            val scope = rememberCoroutineScope()
            fun save() {
                if (saving || title.isBlank()) return
                saving = true
                message = ""
                scope.launch {
                    val error = withContext(Dispatchers.IO) { WidgetActions.add(this@WidgetAddActivity, if (habit) "habit" else "task", title) }
                    if (error == null) finish()
                    else {
                        saving = false
                        message = error
                    }
                }
            }
            AnimatedSheet(Unit, colors, onDismiss = { finish() }) {
                FocusSheetInput(focus)
                Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp)) {
                    CaptureHeading(if (habit) "New habit" else "New task", colors)
                    BasicTextField(
                        title,
                        { title = it.replace("\n", "") },
                        textStyle = TextStyle(color = colors.ink, fontFamily = Display, fontWeight = FontWeight.SemiBold, fontSize = 22.sp),
                        cursorBrush = SolidColor(tone),
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { save() }),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().padding(top = 14.dp).focusRequester(focus),
                        decorationBox = { inner ->
                            Box {
                                if (title.isEmpty()) Text(if (habit) "Habit name" else "Task name", color = colors.faint, fontFamily = Display, fontWeight = FontWeight.SemiBold, fontSize = 22.sp)
                                inner()
                            }
                        },
                    )
                    val time = remindLabel(parsed.remindAt, parsed.remindEarly)
                    if (parsed.heardDate || time != null) {
                        Text(listOfNotNull(if (habit) null else parsed.dueOn ?: Api.deviceToday(), time).joinToString(" · "),
                            color = colors.accent, fontFamily = TaskoFont, fontSize = 13.sp,
                            modifier = Modifier.padding(vertical = 8.dp))
                    }
                    if (message.isNotBlank()) Text(message, color = colors.danger, fontFamily = TaskoFont, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
                    Spacer(Modifier.height(16.dp))
                    Text(
                        if (saving) "Saving…" else if (habit) "Add habit" else "Add task",
                        color = if (parsed.title.isBlank() || saving) colors.muted else onTone,
                        fontFamily = TaskoFont,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(if (parsed.title.isBlank() || saving) colors.sunken else tone).clickable(enabled = parsed.title.isNotBlank() && !saving) { save() }.padding(vertical = 14.dp),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    )
                }
            }
        }
    }
}
