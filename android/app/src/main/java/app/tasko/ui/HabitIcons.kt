package app.tasko.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal data class HabitIcon(val id: String?, val label: String, val mark: ImageVector)

private fun habitMark(id: String?, label: String, path: String): HabitIcon {
    val vector = ImageVector.Builder(label, 24.dp, 24.dp, 24f, 24f).apply {
        addPath(
            PathParser().parsePathString(path).toNodes(),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.7f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
    }.build()
    return HabitIcon(id, label, vector)
}

private val habitIcons = listOf(
    habitMark(null, "None", "M5 12H19"),
    habitMark("fitness", "Workout", "M3 9V15M6 7V17M6 12H18M18 7V17M21 9V15"),
    habitMark("walk", "Walk", "M12 5a1.5 1.5 0 1 0 0-3a1.5 1.5 0 0 0 0 3zM8 12l3-4l3 2l3 1M11 8l-1 6l-4 6M10 14l5 2l1 4"),
    habitMark("water", "Water", "M12 3C9 7 6 10 6 14a6 6 0 0 0 12 0c0-4-3-7-6-11zM9 15c0 1.5 1.5 3 3 3"),
    habitMark("book", "Read", "M12 6C9 4 6 4 3 5v13c3-1 6-1 9 1c3-2 6-2 9-1V5c-3-1-6-1-9 1zM12 6v13"),
    habitMark("sleep", "Sleep", "M19 14A8 8 0 0 1 10 5a8 8 0 1 0 9 9zM17 4v4M15 6h4"),
    habitMark("focus", "Focus", "M12 4a8 8 0 1 0 0 16a8 8 0 1 0 0-16zM12 9a3 3 0 1 0 0 6a3 3 0 1 0 0-6z"),
    habitMark("heart", "Health", "M12 20l-7-7a4.6 4.6 0 0 1 7-6a4.6 4.6 0 0 1 7 6z"),
    habitMark("sun", "Morning", "M12 8a4 4 0 1 0 0 8a4 4 0 1 0 0-8zM12 2v2M12 20v2M2 12h2M20 12h2M5 5l1.5 1.5M17.5 17.5L19 19M5 19l1.5-1.5M17.5 6.5L19 5"),
    habitMark("plant", "Grow", "M12 21V12M12 15C7 15 4 12 4 7c5 0 8 3 8 8zM12 13c0-5 3-8 8-8c0 5-3 8-8 8z"),
    habitMark("music", "Music", "M9 17V6l10-2v11M9 17a2.5 2 0 1 1-5 0a2.5 2 0 0 1 5 0zM19 15a2.5 2 0 1 1-5 0a2.5 2 0 0 1 5 0z"),
    habitMark("journal", "Journal", "M5 20l4-.8L20 8l-4-4L5 15zM14 6l4 4M5 15l4 4"),
    habitMark("meal", "Meals", "M5 3v6c0 3 5 3 5 0V3M7.5 3v18M17 3c-2 2-3 5-3 8h4v10M18 3v8"),
)

internal fun habitIcon(id: String?): HabitIcon = habitIcons.firstOrNull { it.id == id } ?: habitIcons.first()

@Composable
internal fun HabitIconBadge(id: String?, tint: Color, modifier: Modifier = Modifier) {
    val icon = habitIcon(id)
    if (icon.id == null) return
    Box(modifier.size(30.dp).clip(RoundedCornerShape(9.dp)).background(tint.copy(alpha = 0.15f)), contentAlignment = Alignment.Center) {
        Icon(icon.mark, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
    }
}

@Composable
internal fun HabitIconPicker(selectedId: String?, accent: Color, colors: TaskoColors, onSelect: (String?) -> Unit) {
    Column(Modifier.fillMaxWidth().background(colors.sunken).padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        habitIcons.chunked(4).forEach { icons ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                icons.forEach { icon ->
                    val active = icon.id == selectedId
                    val tint = if (active) accent else colors.ink
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(12.dp))
                            .background(if (active) accent.copy(alpha = 0.18f) else colors.surface)
                            .semantics { selected = active }
                            .clickable { onSelect(icon.id) }.padding(horizontal = 3.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(icon.mark, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
                        Text(icon.label, color = tint, fontFamily = TaskoFont, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                repeat(4 - icons.size) { Box(Modifier.weight(1f)) }
            }
        }
    }
}

internal val InboxTray = habitMark(null, "Inbox", "M3 13l3-9h12l3 9v7H3zM3 13h5l2 3h4l2-3h5").mark

internal val groupIconChoices = listOf(
    habitMark(null, "Folder", "M3 5h7l2 2h9v12H3z"),
    habitMark("home", "Home", "M3 11l9-8l9 8M5 10v11h14V10M9 21v-7h6v7"),
    habitMark("work", "Work", "M3 7h18v14H3zM8 7V3h8v4M3 12c6 4 12 4 18 0M10 14h4"),
    habitMark("people", "People", "M9 11a4 4 0 1 0 0-8a4 4 0 1 0 0 8zM2 21v-2a7 7 0 0 1 14 0v2M17 4a4 4 0 0 1 0 8M19 15a6 6 0 0 1 3 6"),
    habitMark("faith", "Faith", "M12 3l2.7 5.5l6.1.9l-4.4 4.3l1 6.1l-5.4-2.9l-5.4 2.9l1-6.1l-4.4-4.3l6.1-.9z"),
    habitMark("travel", "Travel", "M3 8h18v13H3zM8 8V3h8v5M7 8v13M17 8v13"),
) + habitIcons.filter { it.id != null }

internal fun groupIcon(id: String?): HabitIcon = groupIconChoices.firstOrNull { it.id == id } ?: groupIconChoices.first()
