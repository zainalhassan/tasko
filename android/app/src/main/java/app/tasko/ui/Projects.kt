package app.tasko.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.tasko.data.Milestone
import app.tasko.data.Project
import app.tasko.data.TaskItem
import kotlinx.coroutines.launch

@Composable
internal fun ProjectsHome(
    model: TaskoModel,
    colors: TaskoColors,
    selectedId: String?,
    onSelect: (String?) -> Unit,
    onOpenTask: (TaskItem) -> Unit,
    onToggle: (TaskItem) -> Unit,
    onAdd: (String, String?) -> Unit,
    onSettings: () -> Unit,
) {
    val projects = model.state.projects.filter { it.kind != "habit" }.sortedBy { it.position }
    val selected = projects.find { it.id == selectedId }
    val tasks = (model.state.rosterOpen + model.state.rosterDone + model.state.rosterWontDo + model.state.rosterDeferred)
        .distinctBy { it.id }
    if (selected != null) {
        ProjectDetail(model, selected, colors, tasks.filter { it.project?.id == selected.id }, onBack = { onSelect(null) }, onOpenTask, onToggle, onAdd)
        return
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text("Projects", color = colors.ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 24.sp)
        Text("Milestone progress across your work.", color = colors.muted, fontFamily = Plex, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp, bottom = 16.dp))
        if (projects.isEmpty()) {
            Text("No projects yet.", color = colors.ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold)
            Text("Create a project in Settings, then add milestones here.", color = colors.muted, fontFamily = Plex, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp, bottom = 12.dp))
            Text("Open Settings", color = colors.accent, fontFamily = Plex, fontWeight = FontWeight.SemiBold, modifier = Modifier.heightIn(min = 48.dp).clickable(onClick = onSettings).padding(vertical = 12.dp))
        }
        projects.forEach { project ->
            val items = tasks.filter { it.project?.id == project.id }
            val done = items.count { it.wontDo || it.checked }
            val track = model.state.milestones.filter { it.projectId == project.id }.sortedBy { it.position }
            val behind = track.count { it.behind }
            val current = track.find { it.current }
            Row(
                Modifier.fillMaxWidth().padding(bottom = 8.dp).clip(RoundedCornerShape(13.dp)).background(colors.surface)
                    .clickable(role = Role.Button) { onSelect(project.id) }.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(groupIcon(project.icon).mark, null, tint = parseHex(project.color), modifier = Modifier.size(28.dp))
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text(project.name, color = colors.ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                    Text(
                        buildString {
                            append(if (items.isEmpty()) "No tasks yet" else "$done of ${items.size} done")
                            if (current != null) append(" · ${current.name}")
                            if (behind > 0) append(" · $behind behind")
                            if (!project.mine) append(" · Shared with you")
                        },
                        color = colors.muted, fontFamily = Plex, fontSize = 12.sp,
                    )
                    Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (track.isEmpty()) Spacer(Modifier.weight(1f).height(8.dp).clip(RoundedCornerShape(99.dp)).background(colors.sunken))
                        track.forEach { item ->
                            Spacer(
                                Modifier.weight(1f).height(8.dp).clip(RoundedCornerShape(99.dp)).background(
                                    when {
                                        item.behind -> colors.danger
                                        item.complete || item.current -> parseHex(project.color)
                                        else -> colors.sunken
                                    },
                                ),
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(96.dp))
    }
}

@Composable
private fun ProjectDetail(
    model: TaskoModel,
    project: Project,
    colors: TaskoColors,
    tasks: List<TaskItem>,
    onBack: () -> Unit,
    onOpenTask: (TaskItem) -> Unit,
    onToggle: (TaskItem) -> Unit,
    onAdd: (String, String?) -> Unit,
) {
    val milestones = model.state.milestones.filter { it.projectId == project.id }.sortedBy { it.position }
    val done = tasks.count { it.wontDo || it.checked }
    val behind = milestones.count { it.behind }
    val current = milestones.find { it.current }
    val owner = project.mine
    var name by remember { mutableStateOf("") }
    var dueOn by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text("Projects", color = colors.muted, fontFamily = Plex, fontWeight = FontWeight.SemiBold, modifier = Modifier.heightIn(min = 48.dp).clickable(onClick = onBack).padding(vertical = 12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(groupIcon(project.icon).mark, null, tint = parseHex(project.color), modifier = Modifier.size(28.dp))
            Column(Modifier.padding(start = 12.dp)) {
                Text(project.name, color = colors.ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 24.sp)
                Text(
                    buildString {
                        append(if (tasks.isEmpty()) "No tasks yet" else "$done of ${tasks.size} done")
                        if (behind > 0) append(" · $behind behind")
                        if (current != null) append(" · Now: ${current.name}")
                    },
                    color = colors.muted, fontFamily = Plex, fontSize = 13.sp,
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        milestones.forEachIndexed { index, milestone ->
            MilestoneBlock(model, project, milestone, index, milestones.lastIndex, tasks.filter { it.milestone?.id == milestone.id }, colors, owner, editing == milestone.id, { editing = if (editing == milestone.id) null else milestone.id }, onOpenTask, onToggle, onAdd) { message = it }
        }
        Column(Modifier.fillMaxWidth().padding(bottom = 10.dp).clip(RoundedCornerShape(13.dp)).background(colors.surface).padding(14.dp)) {
            Text("Project tasks", color = colors.ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
            Text("On this project, not on a milestone.", color = colors.muted, fontFamily = Plex, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp, bottom = 8.dp))
            tasks.filter { it.milestone == null }.forEach { task ->
                TaskCard(task, colors, showGroup = false, late = false, onToggle = { onToggle(task) }, onOpen = { onOpenTask(task) })
            }
            Text("Add task to ${project.name}", color = colors.accent, fontFamily = Plex, fontWeight = FontWeight.SemiBold, modifier = Modifier.heightIn(min = 48.dp).clickable { onAdd(project.id, null) }.padding(vertical = 12.dp))
        }
        if (owner) {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(13.dp)).background(colors.surface).padding(14.dp)) {
                Text("New milestone", color = colors.ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                Field(name, { name = it }, "Milestone name", colors)
                Field(dueOn, { dueOn = it }, "Due date YYYY-MM-DD", colors)
                Text("Add milestone", color = colors.accent, fontFamily = Plex, fontWeight = FontWeight.SemiBold, modifier = Modifier.heightIn(min = 48.dp).clickable {
                    if (name.isBlank()) return@clickable
                    scope.launch {
                        message = model.addMilestone(project.id, name.trim(), dueOn.trim().ifBlank { null }).orEmpty()
                        if (message.isEmpty()) { name = ""; dueOn = "" }
                    }
                }.padding(vertical = 12.dp))
            }
        }
        if (message.isNotBlank()) Text(message, color = colors.danger, fontFamily = Plex, modifier = Modifier.padding(top = 8.dp))
        Spacer(Modifier.height(96.dp))
    }
}

@Composable
private fun MilestoneBlock(
    model: TaskoModel,
    project: Project,
    milestone: Milestone,
    index: Int,
    last: Int,
    tasks: List<TaskItem>,
    colors: TaskoColors,
    owner: Boolean,
    editing: Boolean,
    onEdit: () -> Unit,
    onOpenTask: (TaskItem) -> Unit,
    onToggle: (TaskItem) -> Unit,
    onAdd: (String, String?) -> Unit,
    onMessage: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var name by remember(milestone.id, milestone.name) { mutableStateOf(milestone.name) }
    var dueOn by remember(milestone.id, milestone.dueOn) { mutableStateOf(milestone.dueOn.orEmpty()) }
    val state = when {
        milestone.complete -> "Done"
        milestone.behind -> "Behind"
        milestone.current -> "Current"
        else -> "Upcoming"
    }
    Column(Modifier.fillMaxWidth().padding(bottom = 10.dp).clip(RoundedCornerShape(13.dp)).background(colors.surface).padding(14.dp)) {
        Column(Modifier.fillMaxWidth()) {
            Text(milestone.name, color = colors.ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
            Text(
                "$state${milestone.dueOn?.let { " · $it" } ?: ""}${if (milestone.total > 0) " · ${milestone.done} of ${milestone.total}" else " · No tasks yet"}",
                color = if (milestone.behind) colors.danger else colors.muted, fontFamily = Plex, fontSize = 12.sp,
            )
            if (owner) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Move up", color = colors.ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold, modifier = Modifier.heightIn(min = 48.dp).clickable(enabled = index > 0) {
                        val ids = model.state.milestones.filter { it.projectId == project.id }.sortedBy { it.position }.map { it.id }.toMutableList()
                        ids.add(index - 1, ids.removeAt(index))
                        scope.launch { onMessage(model.orderMilestones(project.id, ids).orEmpty()) }
                    }.padding(12.dp))
                    Text("Move down", color = colors.ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold, modifier = Modifier.heightIn(min = 48.dp).clickable(enabled = index < last) {
                        val ids = model.state.milestones.filter { it.projectId == project.id }.sortedBy { it.position }.map { it.id }.toMutableList()
                        ids.add(index + 1, ids.removeAt(index))
                        scope.launch { onMessage(model.orderMilestones(project.id, ids).orEmpty()) }
                    }.padding(12.dp))
                    Text(if (editing) "Close" else "Edit", color = colors.accent, fontFamily = Plex, fontWeight = FontWeight.SemiBold, modifier = Modifier.heightIn(min = 48.dp).clickable(onClick = onEdit).padding(12.dp))
                }
            }
        }
        if (editing && owner) {
            Field(name, { name = it }, "Milestone name", colors)
            Field(dueOn, { dueOn = it }, "Due date YYYY-MM-DD", colors)
            Text("Save milestone", color = colors.accent, fontFamily = Plex, fontWeight = FontWeight.SemiBold, modifier = Modifier.heightIn(min = 48.dp).clickable {
                scope.launch { onMessage(model.updateMilestone(milestone.id, name.trim(), dueOn.trim().ifBlank { null }).orEmpty()); onEdit() }
            }.padding(vertical = 12.dp))
            Text("Delete milestone", color = colors.danger, fontFamily = Plex, fontWeight = FontWeight.SemiBold, modifier = Modifier.heightIn(min = 48.dp).clickable {
                scope.launch { onMessage(model.deleteMilestone(milestone.id).orEmpty()) }
            }.padding(vertical = 12.dp))
        }
        tasks.forEach { task ->
            TaskCard(task, colors, showGroup = false, late = false, onToggle = { onToggle(task) }, onOpen = { onOpenTask(task) })
        }
        Text("Add task to ${milestone.name}", color = colors.accent, fontFamily = Plex, fontWeight = FontWeight.SemiBold, modifier = Modifier.heightIn(min = 48.dp).clickable { onAdd(project.id, milestone.id) }.padding(vertical = 12.dp))
    }
}
