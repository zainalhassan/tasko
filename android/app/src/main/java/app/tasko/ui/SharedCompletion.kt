package app.tasko.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.tasko.data.HabitItem
import app.tasko.data.Partner
import app.tasko.data.TaskItem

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
internal fun SharedCompletionPanel(
    progress: SharedCompletion,
    accent: Color,
    colors: TaskoColors,
    initiallyExpanded: Boolean = false,
    groupName: String? = null,
    onRemove: ((Partner) -> Unit)? = null,
) {
    if (progress.partners.isEmpty()) return
    var expanded by remember(progress.id) { mutableStateOf(initiallyExpanded) }
    var limit by remember(progress.id) { mutableIntStateOf(8) }
    val people = remember(progress.partners) { progress.partners.sortedBy { it.name.lowercase() } }
    val summary = if (progress.mode == "anyone" && progress.done) "Group done · ${progress.countLabel}" else progress.countLabel
    Column(Modifier.fillMaxWidth().padding(top = 12.dp).paper(colors).padding(12.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Shared progress", color = colors.ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Text(summary, color = accent, fontFamily = Plex, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
        Box(Modifier.fillMaxWidth().padding(top = 8.dp).height(4.dp).clip(CircleShape).background(colors.line)) {
            val progressFraction = if (progress.mode == "anyone") {
                if (progress.done) 1f else 0f
            } else progress.checkedCount.toFloat() / progress.knownCount
            Box(Modifier.fillMaxWidth(progressFraction).height(4.dp).clip(CircleShape).background(accent))
        }
        Text(progress.rule, color = colors.muted, fontFamily = Plex, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
        Text(
            if (expanded) "Hide people" else "Show people (${people.size + 1})",
            color = accent,
            fontFamily = Plex,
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
                CheckPerson(person.name, detail, person.doneToday, accent, colors, onRemove?.takeIf { person.removable }?.let { remove -> { remove(person) } })
            }
            if (limit < people.size) {
                Text(
                    "Show ${minOf(8, people.size - limit)} more",
                    color = accent,
                    fontFamily = Plex,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clickable { limit += 8 }.padding(vertical = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun CheckPerson(name: String, detail: String?, done: Boolean?, accent: Color, colors: TaskoColors, onRemove: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        CheckAvatar(name, done, accent, colors)
        Column(Modifier.weight(1f)) {
            Text(name, color = colors.ink, fontFamily = Plex, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (detail != null) Text(detail, color = colors.muted, fontFamily = Plex, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        val status = when (done) {
            true -> "Checked"
            false -> "Pending"
            null -> "Unknown"
        }
        Text(status, color = if (done == true) accent else colors.muted, fontFamily = Plex, fontSize = 12.sp)
        if (onRemove != null) {
            Text("Remove", color = colors.danger, fontFamily = Plex, fontSize = 12.sp, modifier = Modifier.clickable(onClick = onRemove).padding(vertical = 6.dp))
        }
    }
}

@Composable
private fun CheckAvatar(name: String, done: Boolean?, accent: Color, colors: TaskoColors) {
    val letter = name.firstOrNull { it.isLetterOrDigit() }?.uppercase() ?: "?"
    Box(Modifier.size(23.dp).clearAndSetSemantics {}) {
        Box(
            Modifier.size(21.dp).clip(CircleShape)
                .background(if (done == true) accent.copy(alpha = 0.25f) else colors.sunken)
                .border(1.dp, if (done == true) accent.copy(alpha = 0.55f) else colors.line, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(letter, color = if (done == true) accent else colors.muted, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 10.sp)
        }
        if (done == true) {
            Box(Modifier.align(Alignment.BottomEnd).size(10.dp).clip(CircleShape).background(accent), contentAlignment = Alignment.Center) {
                Text("✓", color = colors.bg, fontSize = 7.sp, lineHeight = 8.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}
