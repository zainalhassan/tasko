package app.tasko.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.tasko.data.AccountImage
import app.tasko.data.Api
import app.tasko.data.HabitItem
import app.tasko.data.Partner
import app.tasko.data.Prefs
import app.tasko.data.TaskItem
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal data class SharedCompletion(
    val id: String,
    val partners: List<Partner>,
    val mode: String,
    val done: Boolean,
    private val checkedByMe: Boolean?,
) {
    val myCheck: Boolean? get() = checkedByMe ?: when {
        mode == "each" || !done && mode == "anyone" -> done
        mode == "everyone" && done -> true
        mode == "anyone" && partners.none { it.doneToday } -> done
        else -> null
    }
    val checkedCount get() = partners.count { it.doneToday } + if (myCheck == true) 1 else 0
    val knownCount get() = partners.size + if (myCheck != null) 1 else 0
    val checkIns get() = listOfNotNull(myCheck) + partners.map { it.doneToday }
    val waitingLabel: String get() {
        val waiting = partners.filterNot { it.doneToday }.map { it.name }
        val self = myCheck
        if (waiting.isEmpty() && self == true) return "Everyone checked in"
        if (mode == "anyone" && done) return "Group done"
        if (waiting.isEmpty()) return if (self == false) "Your turn" else "Partners checked in"
        val names = listOfNotNull("you".takeIf { self == false }) + waiting
        val remaining = names.size - 2
        val visible = names.take(2).joinToString(", ")
        return "Waiting for $visible" + if (remaining > 0) " +$remaining" else ""
    }
    val countLabel get() = if (myCheck == null) "$checkedCount/${partners.size} partners checked" else "$checkedCount/$knownCount checked"
    val rule get() = when (mode) {
        "everyone" -> "Everyone checks in"
        "each" -> "Each person tracks their own progress"
        else -> "One check completes it for the group"
    }
}

internal fun TaskItem.sharedCompletion() = SharedCompletion(id, partners, doneWhen, done, checkedByMe)
internal fun HabitItem.sharedCompletion() = SharedCompletion(id, partners, doneWhen, doneToday, checkedByMe)

@Composable
internal fun HabitPartnerAvatars(habit: HabitItem, colors: TaskoColors) {
    if (habit.partners.isEmpty()) return
    val shown = habit.partners.take(3)
    val remaining = habit.partners.size - shown.size
    val summary = buildList {
        shown.forEach { add("${it.name}: ${if (it.doneToday) "checked in" else "pending"}") }
        if (remaining > 0) add("$remaining more, ${habit.partners.drop(shown.size).count { it.doneToday }} checked in")
    }.joinToString(". ")
    Row(
        Modifier.padding(top = 4.dp, bottom = 2.dp).clearAndSetSemantics { contentDescription = summary },
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        shown.forEach { person ->
            key(person.id) {
                CheckAvatar(person.name, person.doneToday, colors.habit, colors, habit.id, person.id.takeIf { person.hasAvatar })
            }
        }
        if (remaining > 0) {
            Box(Modifier.size(24.dp).background(colors.sunken, CircleShape).border(1.dp, colors.line, CircleShape), contentAlignment = Alignment.Center) {
                Text("+$remaining", color = colors.muted, fontFamily = TaskoFont, fontWeight = FontWeight.SemiBold, fontSize = 10.sp, maxLines = 1)
            }
        }
    }
}

@Composable
internal fun SharedCompletionPanel(
    progress: SharedCompletion,
    accent: Color,
    colors: TaskoColors,
    initiallyExpanded: Boolean = false,
    groupName: String? = null,
    habitPhotos: Boolean = false,
    onRemove: ((Partner) -> Unit)? = null,
) {
    if (progress.partners.isEmpty()) return
    var expanded by remember(progress.id) { mutableStateOf(initiallyExpanded) }
    var limit by remember(progress.id) { mutableIntStateOf(8) }
    val people = remember(progress.partners) { progress.partners.sortedBy { it.name.lowercase() } }
    val summary = if (progress.mode == "anyone" && progress.done) "Group done · ${progress.countLabel}" else progress.countLabel
    Column(Modifier.fillMaxWidth().padding(top = 12.dp).paper(colors).padding(12.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Shared progress", color = colors.ink, fontFamily = TaskoFont, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Text(summary, color = accent, fontFamily = TaskoFont, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
        Box(Modifier.fillMaxWidth().padding(top = 8.dp).height(4.dp).clip(CircleShape).background(colors.line)) {
            val progressFraction = if (progress.mode == "anyone") {
                if (progress.done) 1f else 0f
            } else progress.checkedCount.toFloat() / progress.knownCount
            Box(Modifier.fillMaxWidth(progressFraction).height(4.dp).clip(CircleShape).background(accent))
        }
        Text(progress.rule, color = colors.muted, fontFamily = TaskoFont, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
        Text(
            if (expanded) "Hide people" else "Show people (${people.size + 1})",
            color = accent,
            fontFamily = TaskoFont,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
            modifier = Modifier.semantics { stateDescription = if (expanded) "Expanded" else "Collapsed" }
                .clickable { if (!expanded) limit = 8; expanded = !expanded }.padding(top = 10.dp, bottom = 4.dp),
        )
        Reveal(expanded) {
            CheckPerson("You", null, progress.myCheck, accent, colors)
            people.take(limit).forEach { person ->
                val detail = listOfNotNull(
                    "@${person.username}",
                    if (person.viaGroup) "Via ${groupName ?: "group"}" else null,
                    person.streak.takeIf { it > 0 }?.let { "$it day streak" },
                ).joinToString(" · ")
                key(person.id) {
                    CheckPerson(
                        person.name, detail, person.doneToday, accent, colors,
                        habitId = progress.id.takeIf { habitPhotos },
                        photoPartnerId = person.id.takeIf { habitPhotos && person.hasAvatar },
                        onRemove = onRemove?.takeIf { person.removable }?.let { remove -> { remove(person) } },
                    )
                }
            }
            if (limit < people.size) {
                Text(
                    "Show ${minOf(8, people.size - limit)} more",
                    color = accent,
                    fontFamily = TaskoFont,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clickable { limit += 8 }.padding(vertical = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun CheckPerson(
    name: String, detail: String?, done: Boolean?, accent: Color, colors: TaskoColors,
    habitId: String? = null, photoPartnerId: String? = null, onRemove: (() -> Unit)? = null,
) {
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        CheckAvatar(name, done, accent, colors, habitId, photoPartnerId)
        Column(Modifier.weight(1f)) {
            Text(name, color = colors.ink, fontFamily = TaskoFont, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (detail != null) Text(detail, color = colors.muted, fontFamily = TaskoFont, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        val status = when (done) {
            true -> "Checked"
            false -> "Pending"
            null -> "Unknown"
        }
        Text(status, color = if (done == true) accent else colors.muted, fontFamily = TaskoFont, fontSize = 12.sp)
        if (onRemove != null) {
            Text("Remove", color = colors.danger, fontFamily = TaskoFont, fontSize = 12.sp, modifier = Modifier.clickable(onClick = onRemove).padding(vertical = 6.dp))
        }
    }
}

@Composable
private fun CheckAvatar(
    name: String, done: Boolean?, accent: Color, colors: TaskoColors,
    habitId: String? = null, photoPartnerId: String? = null,
) {
    val context = LocalContext.current
    val token = Prefs.accountToken(context)
    val base = Prefs.baseUrl(context)
    val photo = if (habitId != null && photoPartnerId != null && token.isNotEmpty() && base.isNotEmpty()) {
        key(base, token, habitId, photoPartnerId) {
            val image by produceState<Bitmap?>(initialValue = null) {
                value = withContext(Dispatchers.IO) {
                    try {
                        AccountImage.bitmap(Api.habitPartnerAvatar(base, token, habitId, photoPartnerId), sampleSize = 4)
                    } catch (_: IOException) {
                        null
                    }
                }
            }
            image
        }
    } else null
    val letter = name.firstOrNull { it.isLetterOrDigit() }?.uppercase() ?: "?"
    Box(Modifier.size(24.dp).clearAndSetSemantics {}) {
        Box(
            Modifier.fillMaxWidth().height(24.dp).clip(CircleShape)
                .background(if (done == true) accent.copy(alpha = 0.25f) else colors.sunken)
                .border(1.dp, if (done == true) accent.copy(alpha = 0.55f) else colors.line, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (photo == null) {
                Text(letter, color = if (done == true) accent else colors.muted, fontFamily = TaskoFont, fontWeight = FontWeight.SemiBold, fontSize = 10.sp)
            } else {
                val grayscale = remember { ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }) }
                Image(
                    remember(photo) { photo.asImageBitmap() }, null, Modifier.size(24.dp),
                    contentScale = ContentScale.Crop,
                    colorFilter = if (done == true) null else grayscale,
                    alpha = if (done == true) 1f else 0.68f,
                )
            }
        }
        if (done == true) {
            Box(Modifier.align(Alignment.BottomEnd).size(11.dp).background(accent, CircleShape).border(1.dp, colors.surface, CircleShape), contentAlignment = Alignment.Center) {
                Text("✓", color = colors.bg, fontSize = 7.sp, lineHeight = 8.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
internal fun TaskPartnerAvatars(task: TaskItem, colors: TaskoColors) {
    if (task.partners.isEmpty()) return
    Row(Modifier.padding(start = 8.dp).clearAndSetSemantics { contentDescription = task.partners.joinToString(". ") { "${it.name}: ${if (it.doneToday) "checked in" else "pending"}" } }, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        task.partners.take(2).forEach { person -> CheckAvatar(person.name, person.doneToday, colors.accent, colors) }
        if (task.partners.size > 2) Text("+${task.partners.size - 2}", color = colors.muted, fontFamily = TaskoFont, fontSize = 10.sp)
    }
}
