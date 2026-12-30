package app.tasko.ui

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.draw.clip
import app.tasko.data.Milestone
import kotlin.math.roundToInt
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.runtime.key
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.tasko.data.categoryColors
import app.tasko.data.Project
import app.tasko.data.TaskItem
import kotlinx.coroutines.launch

@Composable
internal fun ProjectsHome(
    model: TaskoModel,
    colors: TaskoColors,
    selectedId: String?,
    milestones: List<Milestone>,
    milestoneId: String?,
    onMilestone: (String?) -> Unit,
    onSelect: (String?) -> Unit,
    onOpenTask: (TaskItem) -> Unit,
    onToggle: (TaskItem) -> Unit,
    onWontDo: (TaskItem) -> Unit,
    onAddProject: () -> Unit,
) {
    val projects = model.state.projects.filter { it.kind != "habit" }.sortedBy { it.position }
    val selected = projects.find { it.id == selectedId }
    val tasks = (model.state.rosterOpen + model.state.rosterDone + model.state.rosterWontDo + model.state.rosterDeferred)
        .distinctBy { it.id }
    val byProject = tasks.groupBy { it.project?.id }
    LaunchedEffect(selectedId, selected) {
        if (selectedId != null && selected == null) onSelect(null)
    }
    var editor by rememberSaveable(selectedId) { mutableStateOf<String?>(null) }
    var target by rememberSaveable(selectedId) { mutableStateOf<String?>(null) }
    val milestone = milestones.find { it.id == target }
    var message by remember(selectedId) { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val reduce = prefersReducedMotion()
    val scroll = key(selectedId) { rememberScrollState() }
    Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(horizontal = 20.dp, vertical = 8.dp)) {
        if (selected == null) {
            if (projects.isEmpty()) {
                Column(Modifier.fillMaxWidth().padding(top = 32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(GroupMark, null, tint = colors.accent, modifier = Modifier.size(36.dp))
                    Text("No projects yet", color = colors.ink, style = TaskoTypography.titleMedium,
                        modifier = Modifier.padding(top = 12.dp))
                    TextButton(onClick = onAddProject) { Text("Add project", color = colors.accent) }
                }
            } else {
                Column(Modifier.fillMaxWidth().paper(colors, radius = 24.dp)) {
                    projects.forEachIndexed { index, project ->
                        key(project.id) {
                            val tint = project.controlColor(colors.task)
                            val source = remember { MutableInteractionSource() }
                            val pressed by source.collectIsPressedAsState()
                            Row(
                                Modifier.fillMaxWidth().rowRule(index < projects.lastIndex, colors)
                                    .background(Brush.horizontalGradient(listOf(lerp(colors.card, tint, 0.07f), lerp(colors.card, tint, 0.02f))))
                                    .clickable(source, androidx.compose.foundation.LocalIndication.current, role = Role.Button) { onSelect(project.id) }
                                    .padding(horizontal = 14.dp, vertical = 16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                ProjectIconTile(project.icon, tint, colors, 32.dp, pressed)
                                Column(Modifier.weight(1f)) {
                                    Text(project.name, color = colors.ink, style = TaskoTypography.titleMedium)
                                    if (!project.mine) Text("Shared with you", color = colors.muted, style = TaskoTypography.bodySmall)
                                    ProjectProgress(byProject[project.id].orEmpty(), colors, tint)
                                }
                                DisclosureArrow(false, colors, Modifier)
                            }
                        }
                    }
                }
            }
        } else {
            val all = byProject[selected.id].orEmpty()
            val groups = all.groupBy { it.milestone?.id }
            val active = milestones.find { it.id == milestoneId }
            Row(verticalAlignment = Alignment.CenterVertically) {
                ProjectIconTile(selected.icon, selected.controlColor(colors.task), colors, 28.dp)
                Spacer(Modifier.width(10.dp))
                Text(selected.name, Modifier.weight(1f), color = colors.ink,
                    style = TaskoTypography.headlineMedium)
                if (selected.mine) Actions(selected.name, "project", colors, { editor = "project" }, { editor = "removeProject" })
            }
            ProjectProgress(all, colors, parseHex(selected.color))
            SectionTitle("Milestones", "Add milestone", colors, selected.mine) { target = null; editor = "new" }
            val list = key(selected.id) { rememberLazyListState() }
            LaunchedEffect(milestoneId, milestones.map { it.id }) {
                val index = milestones.indexOfFirst { it.id == milestoneId }
                if (index >= 0 && list.layoutInfo.visibleItemsInfo.none { it.index == index }) list.scrollToItem(index)
            }
            if (milestones.isNotEmpty()) Column(Modifier.fillMaxWidth().paper(colors, radius = 24.dp).padding(6.dp)) {
                LazyColumn(Modifier.heightIn(max = 220.dp), state = list) {
                    items(milestones, key = { it.id }) { item ->
                        val status = when {
                            item.behind -> "Behind"
                            item.complete -> "Done"
                            item.current -> "Current"
                            else -> null
                        }
                        FocusRow(item.name, groups[item.id].orEmpty(), item == active, colors,
                            listOfNotNull(status, item.dueOn).joinToString(" · "), { onMilestone(item.id) }) {
                            if (selected.mine) Actions(item.name, "milestone", colors,
                                { target = item.id; editor = "edit" }, { target = item.id; editor = "remove" })
                        }
                    }
                }
                FocusRow("Unassigned", groups[null].orEmpty(), active == null, colors, "", { onMilestone(null) }) {
                    if (selected.mine && milestones.isNotEmpty()) Spacer(Modifier.width(48.dp))
                }
            }
            Text(active?.name ?: if (milestones.isEmpty()) "Tasks" else "Unassigned tasks", color = colors.ink, style = TaskoTypography.titleMedium,
                modifier = Modifier.padding(top = 20.dp, bottom = 10.dp))
            val visible = groups[milestoneId].orEmpty()
            val finishing = remember(selected.id, milestoneId) { FinishingRows() }
            fun check(task: TaskItem) {
                finishing.update(task.id, !task.checked && task.withCheck(true).isFinished() && !reduce, scope)
                onToggle(task)
            }
            val (aside, remaining) = visible.partition { it.wontDo && !finishing.leavingAside(it.id) }
            val (finished, open) = remaining.partition { it.isFinished() && it.id !in finishing }
            // The model moves a changed task between rosters immediately. Keep its
            // original display order while its slot closes.
            val pending = open.sortedWith(compareBy<TaskItem> { it.position }.thenBy { it.id })
            val openIds = remember(model.state.rosterOpen) { model.state.rosterOpen.mapTo(mutableSetOf()) { it.id } }
            if (pending.isNotEmpty() || visible.isEmpty()) {
                Column(Modifier.fillMaxWidth().paper(colors, radius = 24.dp)) {
                    if (visible.isEmpty()) Text("No tasks yet", color = colors.muted, modifier = Modifier.padding(16.dp))
                    pending.forEachIndexed { index, task -> key(task.id) {
                        TaskCard(task, colors, showGroup = false, late = false, nested = true, modifier = finishing.row(task),
                            rowShape = RoundedCornerShape(0.dp), rowSeparator = index < pending.lastIndex,
                            onWontDo = if (task.id !in openIds) null else { {
                                finishing.update(task.id, !reduce, scope, aside = true)
                                onWontDo(task)
                            } },
                            onToggle = { check(task) }, onOpen = { onOpenTask(task) })
                    } }
                }
            }
            if (finished.isNotEmpty()) key(selected.id, milestoneId) {
                var expanded by rememberSaveable { mutableStateOf(false) }
                BoardAccordion("Completed", finished.size, expanded, colors, TasksMark, colors.task,
                    onToggle = { expanded = !expanded }, headerMotion = finishing.header(finished)) {
                    finished.forEach { task -> key(task.id) {
                        TaskCard(task, colors, showGroup = false, late = false, animateEntry = false,
                            modifier = finishing.row(task), onToggle = { check(task) }, onOpen = { onOpenTask(task) })
                    } }
                }
            }
            if (aside.isNotEmpty()) key(selected.id, milestoneId) {
                var expanded by rememberSaveable { mutableStateOf(false) }
                WontDoSection(aside, expanded, colors, finishing, onToggle = { expanded = !expanded },
                    onRestore = { task -> scope.launch { model.setTaskWontDo(task.id, false) } })
            }
            if (message.isNotBlank()) Text(message, color = colors.danger)
        }
        Spacer(Modifier.height(112.dp))
    }
    if (selected == null || !selected.mine) return
    ProjectEditorSheet(model, colors, selected.kind, selected, editor == "project") { editor = null }
    NamedItemSheet(editor == "new" || (editor == "edit" && milestone != null),
        if (milestone == null) "New milestone" else "Edit milestone", "Milestone name", colors,
        initialName = milestone?.name.orEmpty(), initialDate = milestone?.dueOn, withDate = true,
        onClose = { editor = null },
        properties = {
            if (milestone != null && milestones.size > 1) {
                if (message.isNotBlank()) Text(message, color = colors.danger)
                val index = milestones.indexOf(milestone)
                Row {
                    listOf(-1 to "Move up", 1 to "Move down").forEach { (offset, label) ->
                        TextButton(enabled = index + offset in milestones.indices, onClick = {
                            val ids = milestones.map { it.id }.toMutableList()
                            ids.add(index + offset, ids.removeAt(index))
                            scope.launch { message = model.orderMilestones(selected.id, ids).orEmpty() }
                        }) { Text(label) }
                    }
                }
            }
        },
        onSave = { title, date -> if (milestone == null) model.addMilestone(selected.id, title, date)
            else model.updateMilestone(milestone.id, title, date) })
    val projectDelete = editor == "removeProject"
    if (projectDelete || (editor == "remove" && milestone != null)) {
        val close = { editor = null }
        AlertDialog(onDismissRequest = close,
            title = { Text(if (projectDelete) "Delete project?" else "Delete milestone?") },
            text = { Text(if (projectDelete) "Delete “${selected.name}” and its milestones? Tasks will be kept."
                else "Tasks in “${milestone?.name}” will become unassigned.") },
            confirmButton = { TextButton(onClick = {
                close()
                scope.launch {
                    message = if (projectDelete) model.deleteProject(selected.id).orEmpty()
                        else model.deleteMilestone(requireNotNull(milestone).id).orEmpty()
                    if (projectDelete && message.isEmpty()) onSelect(null)
                }
            }) { Text("Delete", color = colors.danger) } },
            dismissButton = { TextButton(onClick = close) { Text("Cancel") } })
    }
}

private fun TaskItem.isFinished() = if (doneWhen == "each") checked else done

private fun List<TaskItem>.completed() = count { it.wontDo || it.isFinished() }

@Composable
private fun ProjectProgress(tasks: List<TaskItem>, colors: TaskoColors, tint: Color) {
    val done = tasks.completed()
    val fraction = done.toFloat() / tasks.size.coerceAtLeast(1)
    val progress = animateFloatAsState(fraction,
        if (prefersReducedMotion()) snap() else TaskoMotion.settle(), label = "Project progress")
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(if (tasks.isEmpty()) "No tasks yet" else "$done of ${tasks.size} complete",
            Modifier.weight(1f), color = colors.muted, style = TaskoTypography.bodyMedium)
        if (tasks.isNotEmpty()) Text("${(fraction * 100).roundToInt()}%",
            color = if (done == tasks.size) colors.complete else colors.ink, style = TaskoTypography.labelLarge)
    }
    if (tasks.isNotEmpty()) LinearProgressIndicator(
        progress = { progress.value.coerceIn(0f, 1f) },
        modifier = Modifier.fillMaxWidth().height(6.dp),
        color = tint, trackColor = colors.sunken, gapSize = 0.dp, drawStopIndicator = {})
}

@Composable
private fun SectionTitle(title: String, action: String, colors: TaskoColors, enabled: Boolean, click: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 12.dp).heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f).semantics { heading() }, color = colors.ink, style = TaskoTypography.titleMedium)
        if (enabled) TextButton(onClick = click) { Text(action, color = colors.accent) }
    }
}

@Composable
private fun FocusRow(name: String, tasks: List<TaskItem>, active: Boolean, colors: TaskoColors,
                     status: String, click: () -> Unit, actions: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
        .background(if (active) colors.accent.copy(alpha = .14f) else colors.card),
        verticalAlignment = Alignment.CenterVertically) {
        val tint = if (active) colors.accent else colors.ink
        Row(Modifier.weight(1f).selectable(active, onClick = click).heightIn(min = 48.dp)
            .padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(end = 8.dp)) {
                Text(name, color = tint, fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal)
                if (status.isNotBlank()) Text(status, color = colors.muted, fontSize = 12.sp, lineHeight = 16.sp)
            }
            Text("${tasks.completed()}/${tasks.size}", color = tint, fontSize = 14.sp)
        }
        actions()
    }
}

@Composable
private fun Actions(name: String, kind: String, colors: TaskoColors, edit: () -> Unit, delete: () -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) { Icon(MoreMark, "Actions for $name", tint = colors.muted) }
        DropdownMenu(expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(text = { Text("Edit $kind") }, onClick = { expanded = false; edit() })
            DropdownMenuItem(text = { Text("Delete $kind", color = colors.danger) }, onClick = { expanded = false; delete() })
        }
    }
}

@Composable
internal fun AddProjectButton(model: TaskoModel, colors: TaskoColors, kind: String) {
    val noun = if (kind == "habit") "habit group" else "project"
    var open by rememberSaveable(kind) { mutableStateOf(false) }
    TextButton(onClick = { open = true }) { Text("Add $noun", color = colors.accent) }
    ProjectEditorSheet(model, colors, kind, null, open) { open = false }
}

@Composable
internal fun ProjectEditorSheet(model: TaskoModel, colors: TaskoColors, kind: String, project: Project?, open: Boolean, onClose: () -> Unit) {
    val noun = if (kind == "habit") "habit group" else "project"
    var color by rememberSaveable(open, project?.id) { mutableStateOf(project?.color) }
    var icon by rememberSaveable(open, project?.id) { mutableStateOf(project?.icon) }
    NamedItemSheet(open, if (project == null) "New $noun" else "Edit $noun",
        if (kind == "habit") "Group name" else "Project name", colors, initialName = project?.name.orEmpty(),
        onClose = onClose, properties = {
            ProjectAppearance(colors, color, icon, { color = it }, { icon = it })
        }, onSave = { name, _ ->
            if (project == null) model.addProject(name, kind, color, icon)
            else model.restyleProject(project.id, name, color ?: project.color, icon)
        })
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProjectAppearance(colors: TaskoColors, color: String?, icon: String?, onColor: (String) -> Unit, onIcon: (String?) -> Unit) {
    var panel by rememberSaveable { mutableStateOf<String?>(null) }
    val tint = color?.let(::parseHex) ?: colors.accent
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PropertyChip(groupIcon(icon).mark, groupIcon(icon).label, icon != null, tint, colors) {
            panel = if (panel == "icon") null else "icon"
        }
        PropertyChip(GroupMark, "Colour", color != null, tint, colors) {
            panel = if (panel == "colour") null else "colour"
        }
    }
    if (panel != null) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (panel == "icon") groupIconChoices.forEach { choice ->
            FilterChip(selected = icon == choice.id, onClick = { onIcon(choice.id); panel = null },
                label = { Text(choice.label) }, leadingIcon = { Icon(choice.mark, null, modifier = Modifier.size(18.dp)) })
        } else categoryColors.zip(listOf("Terracotta", "Blue", "Green", "Rose", "Purple", "Gold", "Teal", "Stone")).forEach { (hex, label) ->
            FilterChip(selected = hex.equals(color, true), onClick = { onColor(hex); panel = null },
                label = { Text(label) }, leadingIcon = { Spacer(Modifier.size(14.dp).background(parseHex(hex), RoundedCornerShape(4.dp))) })
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NamedItemSheet(
    open: Boolean, title: String, nameLabel: String, colors: TaskoColors,
    initialName: String = "", initialDate: String? = null, withDate: Boolean = false,
    onClose: () -> Unit, properties: @Composable () -> Unit = {}, onSave: suspend (String, String?) -> String?,
) {
    var saving by remember { mutableStateOf(false) }
    val dismiss = { if (!saving) onClose() }
    AnimatedSheet(if (open) title else null, colors, dismiss, dismissEnabled = !saving) { heading ->
        var name by rememberSaveable { mutableStateOf(initialName) }
        var date by rememberSaveable { mutableStateOf(initialDate) }
        var picking by rememberSaveable { mutableStateOf(false) }
        var error by rememberSaveable { mutableStateOf("") }
        val scope = rememberCoroutineScope()
        val focus = remember { FocusRequester() }
        FocusSheetInput(focus, open && initialName.isEmpty())
        val save: () -> Unit = {
            if (!saving && name.isNotBlank()) {
                saving = true
                scope.launch {
                    try {
                        val failure = onSave(name.trim(), date)
                        if (failure == null) onClose() else error = failure
                    } finally { saving = false }
                }
            }
        }
        Column(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(colors.surface, lerp(colors.surface, colors.bg, 0.35f)))).navigationBarsPadding().imePadding()) {
            CaptureHeader(heading, colors, dismiss, null)
            Column(Modifier.weight(1f, fill = false).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = TaskoSize.gutter),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SentenceField(name, null, colors, colors.accent, nameLabel, focus) {
                    if (!saving) name = it.replace("\n", " ").take(if (withDate) 80 else 60)
                }
                if (withDate) Row(verticalAlignment = Alignment.CenterVertically) {
                    PropertyChip(CalendarMark, date ?: "No due date", date != null, colors.accent, colors) { picking = true }
                    if (date != null) TextButton(onClick = { date = null }) { Text("Clear date") }
                }
                properties()
                if (error.isNotBlank()) Text(error, color = colors.danger, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            }
            SheetSubmit(if (saving) "Saving…" else if (initialName.isNotEmpty()) "Save changes"
                else heading.replaceFirst("New ", "Add "), colors, name.isNotBlank() && !saving, save)
            Spacer(Modifier.height(10.dp))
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
