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
import androidx.compose.material3.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import java.time.LocalDate
import java.time.Instant
import java.time.ZoneOffset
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
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Projects", color = colors.ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 24.sp, modifier = Modifier.weight(1f))
            AddProjectButton(model, colors, "task")
        }
        if (projects.isEmpty()) Text("No projects yet", color = colors.muted, fontFamily = Plex, modifier = Modifier.padding(vertical = 16.dp))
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
    var creating by rememberSaveable(project.id) { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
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
        if (owner) TextButton(onClick = { creating = true }) { Text("Add milestone", color = colors.accent) }
        milestones.forEachIndexed { index, milestone ->
            androidx.compose.runtime.key(milestone.id) {
                MilestoneBlock(model, project, milestone, index, milestones.lastIndex, tasks.filter { it.milestone?.id == milestone.id }, colors, owner, onOpenTask, onToggle, onAdd) { message = it }
            }
        }
        Column(Modifier.fillMaxWidth().padding(bottom = 10.dp).clip(RoundedCornerShape(13.dp)).background(colors.surface).padding(14.dp)) {
            Text("Project tasks", color = colors.ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
            Text("On this project, not on a milestone.", color = colors.muted, fontFamily = Plex, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp, bottom = 8.dp))
            tasks.filter { it.milestone == null }.forEach { task ->
                TaskCard(task, colors, showGroup = false, late = false, onToggle = { onToggle(task) }, onOpen = { onOpenTask(task) })
            }
            Text("Add task to ${project.name}", color = colors.accent, fontFamily = Plex, fontWeight = FontWeight.SemiBold, modifier = Modifier.heightIn(min = 48.dp).clickable { onAdd(project.id, null) }.padding(vertical = 12.dp))
        }
        if (message.isNotBlank()) Text(message, color = colors.danger, fontFamily = Plex, modifier = Modifier.padding(top = 8.dp))
        Spacer(Modifier.height(96.dp))
    }
    NamedItemSheet(creating && owner, "New milestone", "Milestone name", colors, withDate = true,
        onClose = { creating = false }, onSave = { title, date -> model.addMilestone(project.id, title, date) })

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
    onOpenTask: (TaskItem) -> Unit,
    onToggle: (TaskItem) -> Unit,
    onAdd: (String, String?) -> Unit,
    onMessage: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var editing by rememberSaveable(milestone.id) { mutableStateOf(false) }
    var deleting by rememberSaveable(milestone.id) { mutableStateOf(false) }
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
                    Text("Edit", color = colors.accent, fontFamily = Plex, fontWeight = FontWeight.SemiBold, modifier = Modifier.heightIn(min = 48.dp).clickable { editing = true }.padding(12.dp))
                }
            }
        }
        tasks.forEach { task ->
            TaskCard(task, colors, showGroup = false, late = false, onToggle = { onToggle(task) }, onOpen = { onOpenTask(task) })
        }
        Text("Add task to ${milestone.name}", color = colors.accent, fontFamily = Plex, fontWeight = FontWeight.SemiBold, modifier = Modifier.heightIn(min = 48.dp).clickable { onAdd(project.id, milestone.id) }.padding(vertical = 12.dp))
    }
    NamedItemSheet(editing && owner, "Edit milestone", "Milestone name", colors,
        initialName = milestone.name, initialDate = milestone.dueOn, withDate = true,
        onClose = { editing = false }, onDelete = { deleting = true },
        onSave = { title, date -> model.updateMilestone(milestone.id, title, date) })
    if (deleting && owner) AlertDialog(
        onDismissRequest = { deleting = false },
        title = { Text("Delete milestone?") },
        text = { Text(milestone.name) },
        confirmButton = { TextButton(onClick = {
            deleting = false
            scope.launch {
                val error = model.deleteMilestone(milestone.id)
                editing = false
                if (error != null) onMessage(error)
            }
        }) { Text("Delete", color = colors.danger) } },
        dismissButton = { TextButton(onClick = { deleting = false }) { Text("Cancel") } },
    )
}

@Composable
internal fun AddProjectButton(model: TaskoModel, colors: TaskoColors, kind: String) {
    val noun = if (kind == "habit") "habit group" else "project"
    var open by rememberSaveable(kind) { mutableStateOf(false) }
    TextButton(onClick = { open = true }) { Text("Add $noun", color = colors.accent) }
    NamedItemSheet(open, "New $noun", if (kind == "habit") "Group name" else "Project name", colors,
        onClose = { open = false }, onSave = { name, _ -> model.addProject(name, kind) })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NamedItemSheet(
    open: Boolean, title: String, nameLabel: String, colors: TaskoColors,
    initialName: String = "", initialDate: String? = null, withDate: Boolean = false,
    onClose: () -> Unit, onDelete: (() -> Unit)? = null, onSave: suspend (String, String?) -> String?,
) {
    var saving by remember { mutableStateOf(false) }
    val dismiss = { if (!saving) onClose() }
    AnimatedSheet(if (open) title else null, colors, dismiss, dismissEnabled = !saving) { heading ->
        var name by rememberSaveable { mutableStateOf(initialName) }
        var date by rememberSaveable { mutableStateOf(initialDate) }
        var picking by rememberSaveable { mutableStateOf(false) }
        var error by rememberSaveable { mutableStateOf("") }
        val scope = rememberCoroutineScope()
        CaptureHeader(heading, colors, dismiss, null, if (name.isBlank() || saving) null else ({
            if (!saving) {
                saving = true
                scope.launch {
                    try {
                        val failure = onSave(name.trim(), date)
                        if (failure == null) onClose() else error = failure
                    } finally { saving = false }
                }
            }
        }))
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(value = name, onValueChange = { name = it.take(if (withDate) 80 else 60) },
                label = { Text(nameLabel) }, enabled = !saving, singleLine = true, modifier = Modifier.fillMaxWidth())
            if (withDate) Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(enabled = !saving, onClick = { picking = true }) { Text("Due date · ${date ?: "None"}") }
                if (date != null) TextButton(enabled = !saving, onClick = { date = null }) { Text("Clear") }
            }
            if (error.isNotBlank()) Text(error, color = colors.danger, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            if (saving) LinearProgressIndicator(Modifier.fillMaxWidth())
            if (onDelete != null) TextButton(enabled = !saving, onClick = onDelete) { Text("Delete milestone", color = colors.danger) }
        }
        if (picking) {
            val picker = rememberDatePickerState(initialSelectedDateMillis = date?.let {
                LocalDate.parse(it).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
            })
            DatePickerDialog(onDismissRequest = { picking = false },
                confirmButton = { TextButton(enabled = picker.selectedDateMillis != null, onClick = {
                    date = picker.selectedDateMillis?.let { Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toString() }
                    picking = false
                }) { Text("Set date") } },
                dismissButton = { TextButton(onClick = { picking = false }) { Text("Cancel") } },
            ) { DatePicker(picker) }
        }
    }
}
