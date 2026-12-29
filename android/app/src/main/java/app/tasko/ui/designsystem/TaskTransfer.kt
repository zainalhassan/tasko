package app.tasko.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.dp
import app.tasko.data.TaskItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** A presentation-only handoff. The roster remains the authority, including on rollback. */
internal class FinishingRows {
    private class Transfer(val aside: Boolean) {
        val height = Animatable(1f)
        var arriving by mutableStateOf(false)
    }

    private val active = mutableStateMapOf<String, Transfer>()

    operator fun contains(id: String) = active[id]?.arriving == false

    fun leavingAside(id: String) = id in this && active[id]?.aside == true

    fun update(id: String, hold: Boolean, scope: CoroutineScope, aside: Boolean = false) {
        if (!hold) {
            active.remove(id)
            return
        }
        val move = Transfer(aside)
        active[id] = move
        scope.launch {
            try {
                if (!aside) delay(TaskoMotion.CheckHold)
                if (active[id] !== move) return@launch
                move.height.animateTo(0f, tween(TaskoMotion.Exit, easing = FastOutLinearInEasing))
                if (active[id] !== move) return@launch
                move.arriving = true
                move.height.animateTo(1f, tween(TaskoMotion.Enter, easing = TaskoMotion.Ease))
            } finally {
                if (active[id] === move) active.remove(id)
            }
        }
    }

    fun row(task: TaskItem): Modifier {
        val move = active[task.id] ?: return Modifier
        if (move.aside != task.wontDo || (!move.aside && !task.checked)) return Modifier
        return move.motion().ignoreInputWhileClosing(!move.aside || move.arriving)
    }

    // An existing section already rolls its count. Only grow a new header from zero.
    fun header(tasks: List<TaskItem>): Modifier {
        val task = tasks.singleOrNull() ?: return Modifier
        val move = active[task.id] ?: return Modifier
        return if (move.arriving) move.motion() else Modifier
    }

    // Measure at full width throughout so text never reflows during the transfer.
    private fun Transfer.motion() = Modifier.clipToBounds().layout { measurable, constraints ->
        val child = measurable.measure(constraints)
        val fraction = height.value.coerceIn(0f, 1f)
        val h = (child.height * fraction).roundToInt().coerceIn(constraints.minHeight, constraints.maxHeight)
        layout(child.width, h) {
            child.placeWithLayer(0, 0) {
                alpha = fraction
                scaleX = .96f + .04f * fraction
                scaleY = scaleX
                translationY = (if (arriving) -12.dp.toPx() else 12.dp.toPx()) * (1f - fraction)
            }
        }
    }
}
