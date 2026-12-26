package app.tasko.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.tasko.data.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch

@Composable
internal fun GroupsPage(model: TaskoModel, colors: TaskoColors, notice: String = "", only: String? = null, onBack: () -> Unit, onDelete: (Project) -> Unit) {
    var kind by remember { mutableStateOf(only ?: "task") }
    var open by remember { mutableStateOf<String?>(null) }
    var adding by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val groups = model.state.projects.filter { it.kind == kind }.sortedBy { it.position }
    val signedIn = Prefs.accountToken(LocalContext.current).isNotBlank()
    val projectsOnly = kind == "task"
    val noun = if (projectsOnly) "project" else "group"
    fun move(index: Int, delta: Int) {
        val next = groups.toMutableList()
        val target = index + delta
        if (busy || target !in next.indices) return
        next.add(target, next.removeAt(index))
        scope.launch {
            busy = true
            error = model.orderProjects(kind, next.map { it.id }).orEmpty()
            busy = false
        }
    }
    Column(Modifier.fillMaxSize().background(colors.bg).edgeBack(onBack = onBack).statusBarsPadding().navigationBarsPadding().imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp)) {
        ScreenHeading(if (projectsOnly) "Projects" else "Habit groups", "Organise, personalise, and share.", colors, "Back", onBack, horizontalPadding = 0.dp)
        if (only == null) Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("task" to "Projects", "habit" to "Habits").forEach { (id, label) ->
                FilterChip(enabled = !busy, selected = kind == id, onClick = { kind = id; open = null; adding = ""; error = "" }, label = { Text(label, fontFamily = Plex) }, modifier = Modifier.weight(1f).heightIn(min = 48.dp))
            }
        }
        Text("Tap a $noun to edit it. Inbox and All are always available.", color = colors.muted, fontFamily = Plex, fontSize = 13.sp)
        if (groups.isEmpty()) Text("No ${if (projectsOnly) "projects" else "habit groups"} yet. Add your first below.", color = colors.muted, fontFamily = Plex, modifier = Modifier.padding(vertical = 18.dp))
        groups.forEachIndexed { index, project ->
            key(project.id) {
                Column(Modifier.padding(top = 10.dp).fillMaxWidth().paper(colors).padding(12.dp)) {
                    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).semantics { stateDescription = if (open == project.id) "Expanded" else "Collapsed" }.clickable(role = Role.Button) { open = if (open == project.id) null else project.id }, verticalAlignment = Alignment.CenterVertically) {
                        Icon(groupIcon(project.icon).mark, null, tint = parseHex(project.color), modifier = Modifier.size(28.dp))
                        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                            Text(project.name, color = colors.ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                            Text(if (project.mine) "Edit appearance & sharing" else "Shared with you · Owner manages this $noun", color = colors.muted, fontFamily = Plex, fontSize = 12.sp)
                        }
                        DisclosureArrow(open == project.id, colors)
                    }
                    Reveal(open == project.id) {
                        GroupDetails(model, project, colors, signedIn, busy,
                            canUp = index > 0 && groups[index - 1].mine,
                            canDown = index < groups.lastIndex && groups[index + 1].mine,
                            onMove = { move(index, it) }, onDelete = { onDelete(project) })
                    }
                }
            }
        }
        SectionLabel("New ${if (projectsOnly) "project" else "habit group"}", colors)
        Field(adding, { adding = it }, if (projectsOnly) "Project name" else "Group name", colors)
        Button(enabled = adding.isNotBlank() && !busy, onClick = {
            scope.launch {
                busy = true
                error = model.addProject(adding.trim(), kind).orEmpty()
                if (error.isEmpty()) adding = ""
                busy = false
            }
        }, modifier = Modifier.padding(top = 8.dp).heightIn(min = 48.dp)) { Text(if (projectsOnly) "Add project" else "Add group", fontFamily = Plex) }
        if (error.isNotBlank() || notice.isNotBlank()) Text(error.ifBlank { notice }, color = colors.danger, fontFamily = Plex, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }.padding(top = 8.dp))
        Spacer(Modifier.height(28.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GroupDetails(model: TaskoModel, project: Project, colors: TaskoColors, signedIn: Boolean, ordering: Boolean, canUp: Boolean, canDown: Boolean, onMove: (Int) -> Unit, onDelete: () -> Unit) {
    var name by remember(project.name) { mutableStateOf(project.name) }
    var color by remember(project.color) { mutableStateOf(project.color) }
    var icon by remember(project.icon) { mutableStateOf(project.icon) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var picker by remember { mutableStateOf<String?>(null) }
    var username by remember { mutableStateOf("") }
    var people by remember { mutableStateOf<List<Partner>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var loadError by remember { mutableStateOf("") }
    var retry by remember { mutableStateOf(0) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    LaunchedEffect(project.id, signedIn, retry) {
        if (signedIn && project.mine) {
            loading = true
            loadError = ""
            try { people = withContext(Dispatchers.IO) { Api.projectShares(Prefs.baseUrl(context), project.id) } }
            catch (error: Exception) { if (error is kotlinx.coroutines.CancellationException) throw error; loadError = error.message ?: "Couldn't load people." }
            finally { loading = false }
        }
    }
    Column(Modifier.padding(top = 12.dp)) {
        if (project.mine) {
            Text("Name", color = colors.muted, fontFamily = Plex, modifier = Modifier.padding(bottom = 6.dp))
            Field(name, { name = it.take(60) }, if (project.kind == "habit") "Group name" else "Project name", colors)
            TextButton(onClick = { picker = if (picker == "icon") null else "icon" }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).semantics { stateDescription = if (picker == "icon") "Expanded" else "Collapsed" }) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Icon(groupIcon(icon).mark, null, tint = parseHex(color), modifier = Modifier.size(20.dp))
                    Text("Icon · ${groupIcon(icon).label}", color = colors.ink, fontFamily = Plex, modifier = Modifier.weight(1f).padding(start = 8.dp))
                    DisclosureArrow(picker == "icon", colors)
                }
            }
            Reveal(picker == "icon") {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                groupIconChoices.forEach { choice ->
                    OutlinedButton(enabled = !busy, onClick = { icon = choice.id }, modifier = Modifier.semantics { selected = icon == choice.id }.heightIn(min = 48.dp), contentPadding = PaddingValues(8.dp), border = androidx.compose.foundation.BorderStroke(1.dp, if (icon == choice.id) parseHex(color) else colors.line)) {
                        Icon(choice.mark, null, tint = if (icon == choice.id) parseHex(color) else colors.muted, modifier = Modifier.size(18.dp))
                        Text(choice.label, color = colors.ink, fontFamily = Plex, fontSize = 12.sp, modifier = Modifier.padding(start = 5.dp))
                    }
                }
            }
            }
            TextButton(onClick = { picker = if (picker == "colour") null else "colour" }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).semantics { stateDescription = if (picker == "colour") "Expanded" else "Collapsed" }) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(16.dp).background(parseHex(color), RoundedCornerShape(4.dp)))
                    Text("Colour", color = colors.ink, fontFamily = Plex, modifier = Modifier.weight(1f).padding(start = 12.dp))
                    DisclosureArrow(picker == "colour", colors)
                }
            }
            Reveal(picker == "colour") {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                categoryColors.zip(listOf("Terracotta", "Blue", "Green", "Rose", "Purple", "Gold", "Teal", "Stone")).forEach { (swatch, label) ->
                    OutlinedButton(enabled = !busy, onClick = { color = swatch }, modifier = Modifier.semantics { selected = color.equals(swatch, true) }.heightIn(min = 48.dp), contentPadding = PaddingValues(8.dp), border = androidx.compose.foundation.BorderStroke(1.dp, if (color.equals(swatch, true)) colors.ink else colors.line)) {
                        Box(Modifier.size(12.dp).background(parseHex(swatch), RoundedCornerShape(4.dp)))
                        Text(label, color = colors.ink, fontFamily = Plex, fontSize = 12.sp, modifier = Modifier.padding(start = 5.dp))
                    }
                }
            }
            }
            Button(enabled = !busy && name.isNotBlank() && (name.trim() != project.name || color != project.color || icon != project.icon), onClick = {
                scope.launch {
                    busy = true
                    message = model.restyleProject(project.id, name.trim(), color, icon) ?: "Changes saved"
                    busy = false
                }
            }, modifier = Modifier.padding(top = 10.dp).heightIn(min = 48.dp)) { Text(if (busy) "Saving…" else "Save changes", fontFamily = Plex) }
            SectionLabel("Order", colors)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(enabled = canUp && !ordering && !busy, onClick = { onMove(-1) }, modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = "Move ${project.name} up" }) { Text("↑ Move up") }
                OutlinedButton(enabled = canDown && !ordering && !busy, onClick = { onMove(1) }, modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = "Move ${project.name} down" }) { Text("↓ Move down") }
            }
            SectionLabel("Sharing", colors)
            Text("People you add can see and use this ${if (project.kind == "habit") "group's habits" else "project's tasks"}.", color = colors.muted, fontFamily = Plex, fontSize = 13.sp)
            if (!signedIn) Text("Sign in from Settings to share this ${if (project.kind == "habit") "group" else "project"}.", color = colors.muted, fontFamily = Plex, modifier = Modifier.padding(vertical = 8.dp))
            else {
                if (loading) Text("Loading people…", color = colors.muted, fontFamily = Plex)
                if (loadError.isNotBlank()) {
                    Text(loadError, color = colors.danger, fontFamily = Plex)
                    TextButton(onClick = { retry++ }) { Text("Retry") }
                } else if (!loading && people.isEmpty()) Text("Only you", color = colors.muted, fontFamily = Plex, modifier = Modifier.padding(top = 8.dp))
                people.forEach { person ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(person.name, color = colors.ink, fontFamily = Plex)
                            Text("@${person.username}", color = colors.muted, fontFamily = Plex, fontSize = 12.sp)
                        }
                        TextButton(enabled = !busy, onClick = { scope.launch { busy = true; message = model.unshareProject(project.id, person.id).orEmpty(); retry++; busy = false } }, modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = "Remove ${person.name} from ${project.name}" }) { Text("Remove", color = colors.danger) }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Field(username, { username = it }, "Username to invite", colors)
                TextButton(enabled = !busy && !loading && loadError.isEmpty() && username.isNotBlank(), onClick = { scope.launch { busy = true; message = model.shareProject(project.id, username.trim()).orEmpty(); if (message.isEmpty()) { username = ""; retry++ }; busy = false } }, modifier = Modifier.heightIn(min = 48.dp)) { Text(if (project.kind == "habit") "Share group" else "Share project") }
            }
            HorizontalDivider(color = colors.line, modifier = Modifier.padding(top = 12.dp))
            TextButton(enabled = !busy, onClick = onDelete, modifier = Modifier.heightIn(min = 48.dp)) { Text(if (project.kind == "habit") "Delete group…" else "Delete project…", color = colors.danger) }
            Text("Choose whether to keep its items in Inbox before deleting.", color = colors.muted, fontFamily = Plex, fontSize = 12.sp)
        } else Text("Only the owner can edit this ${if (project.kind == "habit") "group" else "project"} or manage its members. You can still use the items shared with you.", color = colors.muted, fontFamily = Plex, fontSize = 14.sp)
        if (message.isNotBlank()) Text(message, color = colors.ink, fontFamily = Plex, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }.padding(top = 8.dp))
    }
}
