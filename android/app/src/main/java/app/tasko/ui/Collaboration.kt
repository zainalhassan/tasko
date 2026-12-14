package app.tasko.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.zIndex
import android.view.HapticFeedbackConstants
import sh.calvin.reorderable.ReorderableColumn
import sh.calvin.reorderable.ReorderableItem
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.tasko.data.Api
import app.tasko.data.HabitItem
import app.tasko.data.Partner
import app.tasko.data.Prefs
import app.tasko.data.Project
import app.tasko.data.categoryColors
import kotlinx.coroutines.launch

@Composable
internal fun CollaborationPage(model: TaskoModel, colors: TaskoColors, notice: String = "", onBack: () -> Unit, onDelete: (Project) -> Unit) {
    val context = LocalContext.current
    val signedIn = Prefs.accountToken(context).isNotBlank()
    val taskGroups = model.state.projects.filter { it.kind != "habit" }.sortedBy { it.position }
    val habitGroups = model.state.projects.filter { it.kind == "habit" }.sortedBy { it.position }
    val habits = (model.state.rosterHabits + model.state.rosterArchived).distinctBy { it.id }
    var shares by remember { mutableStateOf(mapOf<String, List<Partner>>()) }
    var openTask by remember { mutableStateOf<String?>(null) }
    var openHabitGroup by remember { mutableStateOf<String?>(null) }
    var openHabit by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(signedIn, taskGroups.joinToString { it.id }, habitGroups.joinToString { it.id }) {
        if (!signedIn) {
            shares = emptyMap()
            return@LaunchedEffect
        }
        val base = Prefs.baseUrl(context)
        val next = mutableMapOf<String, List<Partner>>()
        (taskGroups + habitGroups).filter { it.mine }.forEach { project ->
            next[project.id] = runCatching { Api.projectShares(base, project.id) }.getOrDefault(emptyList())
        }
        shares = next
    }
    fun reload(id: String) {
        scope.launch {
            val people = runCatching { Api.projectShares(Prefs.baseUrl(context), id) }.getOrDefault(shares[id].orEmpty())
            shares = shares + (id to people)
        }
    }
    Column(Modifier.fillMaxSize().background(colors.bg).edgeBack(onBack = onBack).statusBarsPadding().navigationBarsPadding().imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp)) {
        Text("Back", color = colors.muted, fontFamily = Plex, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable(onClick = onBack).padding(vertical = 14.dp))
        Text("Collaboration", color = colors.ink, fontFamily = Display, fontWeight = FontWeight.SemiBold, fontSize = 42.sp, letterSpacing = (-0.8).sp)
        Text("People on a shared group can see the work. On each task or habit, Done when chooses Anyone, Everyone, or Each of us.", color = colors.muted, fontFamily = Plex, fontSize = 15.sp, lineHeight = 21.sp, modifier = Modifier.padding(top = 8.dp))
        if (!signedIn) Text("Create an account before sharing. Groups still work on this phone.", color = colors.ink, fontFamily = Plex, fontSize = 14.sp, modifier = Modifier.padding(top = 12.dp))
        if (notice.isNotBlank()) Text(notice, color = colors.danger, fontFamily = Plex, fontSize = 14.sp, modifier = Modifier.padding(top = 12.dp))
        Nest("Task groups", colors) {
            GroupSection(model, taskGroups, "task", shares, openTask, signedIn, colors, onOpen = { openTask = if (openTask == it) null else it }, onReload = ::reload, onDelete = onDelete)
        }
        Nest("Habit groups", colors) {
            GroupSection(model, habitGroups, "habit", shares, openHabitGroup, signedIn, colors, onOpen = { openHabitGroup = if (openHabitGroup == it) null else it }, onReload = ::reload, onDelete = onDelete, caption = { project ->
                val count = habits.count { it.project?.id == project.id }
                if (count == 1) " · 1 habit" else " · $count habits"
            }) { project ->
                val inside = habits.filter { it.project?.id == project.id }
                Text("Habits", color = colors.faint, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, letterSpacing = 0.8.sp, modifier = Modifier.padding(top = 14.dp, bottom = 4.dp))
                if (inside.isEmpty()) Text("No habits in this group.", color = colors.muted, fontFamily = Plex, fontSize = 14.sp)
                inside.sortedBy { it.position }.forEach { habit ->
                    HabitNest(model, habit, openHabit == habit.id, signedIn, colors) { openHabit = if (openHabit == habit.id) null else habit.id }
                }
            }
            val inbox = habits.filter { it.project == null }
            if (inbox.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Box(Modifier.fillMaxWidth().height(1.dp).background(colors.line))
                Text("Inbox", color = colors.ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 12.dp, bottom = 4.dp))
                Text("Habits without a group.", color = colors.muted, fontFamily = Plex, fontSize = 13.sp, modifier = Modifier.padding(bottom = 6.dp))
                inbox.sortedBy { it.position }.forEach { habit ->
                    HabitNest(model, habit, openHabit == habit.id, signedIn, colors) { openHabit = if (openHabit == habit.id) null else habit.id }
                }
            }
        }
        Spacer(Modifier.height(28.dp))
    }
}

@Composable
private fun Nest(title: String, colors: TaskoColors, content: @Composable () -> Unit) {
    SectionLabel(title, colors)
    Column(Modifier.fillMaxWidth().paper(colors).padding(horizontal = 14.dp, vertical = 6.dp)) { content() }
}

@Composable
private fun GroupSection(
    model: TaskoModel,
    projects: List<Project>,
    kind: String,
    shares: Map<String, List<Partner>>,
    openId: String?,
    signedIn: Boolean,
    colors: TaskoColors,
    onOpen: (String) -> Unit,
    onReload: (String) -> Unit,
    onDelete: (Project) -> Unit,
    caption: (Project) -> String = { "" },
    extra: @Composable (Project) -> Unit = {},
) {
    var adding by remember(kind) { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    if (projects.isEmpty()) Text("No groups yet.", color = colors.muted, fontFamily = Plex, fontSize = 14.sp, modifier = Modifier.padding(vertical = 10.dp))
    projects.forEachIndexed { index, project ->
        key(project.id) {
        if (index > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(colors.line))
        val people = shares[project.id].orEmpty()
        val open = openId == project.id
        Row(Modifier.fillMaxWidth().clickable { onOpen(project.id) }.padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Dot(project.color)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(project.name, color = colors.ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                Text(
                    when {
                        !project.mine -> "Shared with you"
                        people.isEmpty() -> "Only you"
                        people.size == 1 -> "1 person"
                        else -> "${people.size} people"
                    } + caption(project),
                    color = colors.muted,
                    fontFamily = Plex,
                    fontSize = 13.sp,
                )
            }
            Text(if (open) "▾" else "›", color = colors.faint, fontFamily = Plex, fontSize = 18.sp)
        }
        AnimatedVisibility(visible = open, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
            Column(Modifier.padding(bottom = 12.dp).fillMaxWidth().background(colors.sunken, androidx.compose.foundation.shape.RoundedCornerShape(12.dp)).padding(12.dp)) {
                if (project.mine) {
                    var renaming by remember(project.id) { mutableStateOf(false) }
                    var name by remember(project.id, project.name) { mutableStateOf(project.name) }
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Text(if (renaming) "Close" else "Rename", color = colors.ink, fontFamily = Plex, modifier = Modifier.clickable { renaming = !renaming }.padding(vertical = 4.dp))
                        Text("Delete", color = colors.danger, fontFamily = Plex, modifier = Modifier.clickable { onDelete(project) }.padding(vertical = 4.dp))
                    }
                    if (renaming) {
                        Spacer(Modifier.height(8.dp))
                        Field(name, { name = it }, "Name", colors)
                        if (name.isNotBlank() && name.trim() != project.name) Text("Save name", color = colors.ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable { scope.launch { model.renameProject(project.id, name.trim()) } }.padding(top = 8.dp))
                    }
                }
                Text("People", color = colors.faint, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, letterSpacing = 0.8.sp, modifier = Modifier.padding(top = 14.dp, bottom = 6.dp))
                if (!project.mine) Text("You can use this group. Only the owner can change who is on it.", color = colors.muted, fontFamily = Plex, fontSize = 14.sp)
                else if (people.isEmpty()) Text("Only you.", color = colors.muted, fontFamily = Plex, fontSize = 14.sp)
                people.forEach { person ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(person.name, color = colors.ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        if (project.mine) Text("Remove", color = colors.danger, fontFamily = Plex, fontSize = 13.sp, modifier = Modifier.clickable {
                            scope.launch {
                                model.unshareProject(project.id, person.id)
                                onReload(project.id)
                            }
                        })
                    }
                }
                if (project.mine && signedIn) ShareRow(colors, "Username") { handle ->
                    val error = model.shareProject(project.id, handle)
                    if (error == null) onReload(project.id)
                    error
                }
                extra(project)
            }
        }
        }
    }
    Row(Modifier.padding(top = 8.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) { Field(adding, { adding = it }, "New group", colors) }
        Text("Add", color = colors.onAccent, fontFamily = Plex, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 8.dp).background(colors.accent, androidx.compose.foundation.shape.CircleShape).clickable {
            scope.launch { if (model.addProject(adding, kind) == null) adding = "" }
        }.padding(horizontal = 14.dp, vertical = 12.dp))
    }
}

@Composable
private fun HabitNest(model: TaskoModel, habit: HabitItem, open: Boolean, signedIn: Boolean, colors: TaskoColors, onOpen: () -> Unit) {
    val scope = rememberCoroutineScope()
    Column(Modifier.padding(top = 6.dp).fillMaxWidth().background(colors.bg, androidx.compose.foundation.shape.RoundedCornerShape(14.dp)).padding(horizontal = 12.dp, vertical = 10.dp)) {
        Row(Modifier.fillMaxWidth().clickable(onClick = onOpen), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(habit.title, color = colors.ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold)
                Text(
                    when {
                        !habit.mine -> "Shared with you"
                        habit.partners.isEmpty() -> "Only you"
                        else -> habit.partners.joinToString { it.name }
                    },
                    color = colors.muted,
                    fontFamily = Plex,
                    fontSize = 13.sp,
                    maxLines = 1,
                )
            }
            Text(if (open) "▾" else "›", color = colors.faint, fontFamily = Plex)
        }
        AnimatedVisibility(visible = open, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
            Column(Modifier.padding(top = 8.dp)) {
                if (habit.partners.isEmpty() && !habit.mine) Text("Shared with you.", color = colors.muted, fontFamily = Plex, fontSize = 14.sp)
                if (habit.mine && !signedIn) Text("Create an account to share this habit.", color = colors.muted, fontFamily = Plex, fontSize = 14.sp)
                habit.partners.forEach { person ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(person.name, color = colors.ink, fontFamily = Plex, modifier = Modifier.weight(1f))
                        Text(if (person.doneToday) "Done" else "Not yet", color = if (person.doneToday) colors.habit else colors.muted, fontFamily = Plex, fontSize = 13.sp)
                        if (habit.mine) Text("Remove", color = colors.danger, fontFamily = Plex, fontSize = 13.sp, modifier = Modifier.padding(start = 12.dp).clickable {
                            scope.launch { model.unshareHabit(habit.id, person.id) }
                        })
                    }
                }
                if (habit.mine && signedIn) ShareRow(colors, "Username") { model.shareHabit(habit.id, it) }
            }
        }
    }
}

@Composable
private fun ShareRow(colors: TaskoColors, placeholder: String, share: suspend (String) -> String?) {
    var username by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) { Field(username, { username = it }, placeholder, colors) }
        Text("Share", color = colors.onAccent, fontFamily = Plex, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 8.dp).background(colors.accent, androidx.compose.foundation.shape.CircleShape).clickable {
            val handle = username.trim()
            if (handle.isBlank()) return@clickable
            scope.launch {
                note = share(handle).orEmpty()
                if (note.isBlank()) username = ""
            }
        }.padding(horizontal = 14.dp, vertical = 12.dp))
    }
    if (note.isNotBlank()) Text(note, color = colors.danger, fontFamily = Plex, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
}

@Composable
internal fun GroupOrderList(model: TaskoModel, kind: String, title: String, colors: TaskoColors, onError: (String) -> Unit) {
    val projects = model.state.projects.filter { if (kind == "habit") it.kind == "habit" else it.kind != "habit" }.sortedBy { it.position }
    var rows by remember { mutableStateOf(projects) }
    var painting by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(projects) { rows = projects }
    val canDrag = rows.count { it.mine } > 1
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    Text(title, color = colors.ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp, bottom = 4.dp))
    if (rows.isEmpty()) {
        Text("None yet.", color = colors.muted, fontFamily = Plex, fontSize = 14.sp, modifier = Modifier.padding(bottom = 6.dp))
        return
    }
    ReorderableColumn(
        list = rows,
        onSettle = { from, to ->
            if (from == to) return@ReorderableColumn
            val next = rows.toMutableList().apply { add(to, removeAt(from)) }
            rows = next
            painting = null
            scope.launch { onError(model.orderProjects(kind, next.map { it.id }).orEmpty()) }
        },
        onMove = { view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK) },
        modifier = Modifier.fillMaxWidth(),
    ) { index, project, dragging ->
        key(project.id) {
            ReorderableItem {
                if (index > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(colors.line))
                Column(
                    Modifier
                        .fillMaxWidth()
                        .zIndex(if (dragging) 1f else 0f)
                        .clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
                        .background(if (dragging) colors.sunken else Color.Transparent)
                        .padding(vertical = 8.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (project.mine && canDrag) {
                            Icon(
                                GripMark,
                                "Reorder",
                                tint = colors.faint,
                                modifier = Modifier.padding(end = 8.dp).size(22.dp).longPressDraggableHandle(
                                    onDragStarted = { view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS) },
                                    onDragStopped = {},
                                ),
                            )
                        } else if (canDrag) {
                            Spacer(Modifier.width(30.dp))
                        }
                        Box(
                            Modifier
                                .clip(CircleShape)
                                .clickable(enabled = project.mine) {
                                    view.pulse()
                                    painting = if (painting == project.id) null else project.id
                                }
                                .padding(2.dp),
                        ) {
                            Dot(project.color)
                        }
                        Spacer(Modifier.width(10.dp))
                        Text(project.name, color = colors.ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, modifier = Modifier.weight(1f))
                    }
                    if (painting == project.id && project.mine) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(start = if (canDrag) 40.dp else 0.dp, top = 10.dp),
                        ) {
                            categoryColors.forEach { swatch ->
                                Box(
                                    Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .border(
                                            2.dp,
                                            if (project.color.equals(swatch, true)) colors.ink else Color.Transparent,
                                            CircleShape,
                                        )
                                        .clickable {
                                            view.pulse()
                                            painting = null
                                            scope.launch { onError(model.recolorProject(project.id, swatch).orEmpty()) }
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Dot(swatch)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
