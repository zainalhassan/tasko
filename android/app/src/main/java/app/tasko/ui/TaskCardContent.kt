package app.tasko.ui

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.tasko.data.Project
import app.tasko.data.TaskItem
import app.tasko.data.priorityLabel

@Composable
internal fun CardTiming(time: String?, priority: Int, colors: TaskoColors) {
    if (time == null && priority == 0) return
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        if (priority > 0) {
            val tint = when (priority) {
                3 -> colors.high
                2 -> if (colors.ink.red > .5f) Color(0xFFFFC366) else Color(0xFFA36000)
                else -> colors.task
            }
            Icon(priorityMark(priority), "${priorityLabel(priority)} priority", tint = tint, modifier = Modifier.size(15.dp))
        }
        if (time != null) Text(timeLabel(time), color = colors.muted, fontFamily = TaskoFont,
            fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp,
            modifier = Modifier.clearAndSetSemantics { contentDescription = "Reminder ${timeLabel(time)}" })
    }
}

@Composable
internal fun CardGroupTag(project: Project, colors: TaskoColors, pressed: Boolean = false) {
    Row(Modifier.widthIn(max = 138.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        ProjectIconTile(project.icon, project.controlColor(colors.task), colors, pressed = pressed)
        Text(project.name, color = colors.muted, fontFamily = TaskoFont, fontWeight = FontWeight.Medium,
            fontSize = 12.sp, lineHeight = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
internal fun CardFooterItem(icon: ImageVector, text: String, colors: TaskoColors, tint: Color = colors.muted) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(13.dp))
        Text(text, color = colors.muted, fontFamily = TaskoFont, fontWeight = FontWeight.Medium,
            fontSize = 12.sp, lineHeight = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TaskMetadata(task: TaskItem, project: Project?, colors: TaskoColors, pressed: Boolean) {
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)) {
        if (project != null) Box(Modifier.align(Alignment.CenterVertically)) { CardGroupTag(project, colors, pressed) }
        task.milestone?.let {
            Box(Modifier.align(Alignment.CenterVertically).clearAndSetSemantics { contentDescription = "Milestone ${it.name}" }) {
                CardFooterItem(MilestoneMark, it.name, colors)
            }
        }
        if (task.subtasks.isNotEmpty()) {
            val n = task.subtasks.count { it.checked }
            Box(Modifier.align(Alignment.CenterVertically).clearAndSetSemantics {
                contentDescription = "$n of ${task.subtasks.size} subtasks complete"
            }) { CardFooterItem(TasksMark, "$n/${task.subtasks.size}", colors) }
        }
        task.assignee?.let { CardFooterItem(PersonMark, it.name, colors) }
        if (task.partners.isNotEmpty()) TaskPartnerAvatars(task, colors)
    }
}

@Composable
internal fun TaskCardContent(
    task: TaskItem, colors: TaskoColors, showProject: Boolean, late: Boolean,
    interactions: MutableInteractionSource, pressed: Boolean, completion: CompletionInput,
    onToggle: () -> Unit, onOpen: () -> Unit,
) {
    val tone = task.project.controlColor(colors.task)
    val waiting = task.doneWhen == "everyone" && task.checked && !task.done
    val project = task.project.takeIf { showProject }
    val metadata = project != null || task.milestone != null || task.subtasks.isNotEmpty() ||
        task.partners.isNotEmpty() || task.assignee != null
    Row(Modifier.fillMaxWidth().clickable(interactions, null, role = Role.Button,
        onClickLabel = "Edit task", onClick = onOpen).heightIn(min = if (metadata) 56.dp else 44.dp)
        .padding(start = 4.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        CheckBox(task.checked, tone, contrastInk(tone), input = completion, waiting = waiting,
            segments = task.subtasks.map { it.checked }, progressLabel = "subtasks complete",
            label = if (task.checked) "Remove check" else "Complete task", onClick = onToggle)
        Column(Modifier.weight(1f).padding(vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            val shownTime = task.dayTimes[task.dueOn ?: app.tasko.data.Api.deviceToday()] ?: task.remindAt
            val stacked = LocalDensity.current.fontScale >= 1.5f && shownTime != null
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.weight(1f)) { StrikeTitle(task.title, task.done, if (task.done) colors.muted else colors.ink) }
                if (!stacked) CardTiming(shownTime, task.priority, colors)
            }
            if (stacked) Box(Modifier.align(Alignment.End)) { CardTiming(shownTime, task.priority, colors) }
            if (late) Text("Overdue", color = colors.high, style = TaskoTypography.bodySmall)
            if (waiting) Text("Waiting for others", color = colors.muted, style = TaskoTypography.bodySmall)
            if (metadata) TaskMetadata(task, project, colors, pressed)
        }
    }
}
