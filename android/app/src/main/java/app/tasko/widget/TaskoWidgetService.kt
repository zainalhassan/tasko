package app.tasko.widget

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.text.SpannableString
import android.text.Spanned
import android.text.style.StrikethroughSpan
import android.view.View
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import app.tasko.R
import app.tasko.data.Api
import app.tasko.data.LocalStore
import app.tasko.data.Prefs
import app.tasko.data.WidgetHabit
import app.tasko.data.WidgetPayload
import app.tasko.data.WidgetTask
import kotlin.math.roundToInt

class TaskoWidgetService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsService.RemoteViewsFactory = Factory(applicationContext)

    private class Factory(private val context: android.content.Context) : RemoteViewsService.RemoteViewsFactory {
        private val rows = mutableListOf<Row>()
        private var habits = false

        override fun onCreate() = Unit

        override fun onDestroy() = Unit

        override fun getCount() = rows.size

        override fun getViewTypeCount() = 3

        override fun getItemId(position: Int) = position.toLong()

        override fun hasStableIds() = false

        override fun getLoadingView(): RemoteViews? = null

        override fun onDataSetChanged() {
            rows.clear()
            habits = Prefs.widgetTab(context) == "habit"
            Api.attach(context)
            val base = Prefs.baseUrl(context)
            if (base.isBlank()) {
                rows.add(Row.Tabs)
                rows.add(Row.Message("Set the server in Tasko."))
                return
            }
            val today = Api.deviceToday()
            val groupBy = Prefs.groupTasks(context)
            var showingSaved = false
            val payload = try {
                LocalStore.requireSynced(context)
                val remote = Api.widget(base, today, groupBy)
                remote.copy(tasks = withFinished(base, today, withSavedProgress(remote.tasks)))
            } catch (_: Exception) {
                val saved = LocalStore.load(context)
                if (saved == null) {
                    rows.add(Row.Tabs)
                    rows.add(Row.Message("Can't reach the server."))
                    return
                }
                showingSaved = true
                LocalStore.widget(saved, today, groupBy)
            }
            show(payload, showingSaved)
        }

        private fun withSavedProgress(tasks: List<WidgetTask>): List<WidgetTask> {
            if (tasks.none { it.subtaskChecks == null }) return tasks
            val saved = LocalStore.load(context) ?: return tasks
            val byId = (saved.rosterOpen + saved.rosterDone).associateBy { it.id }
            return tasks.map { task ->
                if (task.subtaskChecks != null) task
                else task.copy(subtaskChecks = byId[task.id]?.subtasks?.map { it.done })
            }
        }

        private fun withFinished(base: String, today: String, tasks: List<WidgetTask>): List<WidgetTask> {
            val finished = try {
                Api.tasks(base, null, null, "done", "today")
            } catch (_: Exception) {
                LocalStore.load(context)?.rosterDone?.filter { it.dueOn == today }.orEmpty()
            }
            val seen = tasks.map { it.id }.toSet()
            val extra = finished.filter { it.dueOn == today && it.id !in seen }.map { task ->
                WidgetTask(
                    id = task.id,
                    title = task.title,
                    dueOn = task.dueOn,
                    overdue = false,
                    project = task.project?.name ?: "",
                    category = task.category?.name ?: "",
                    color = task.project?.color ?: "",
                    done = true,
                    subtaskChecks = task.subtasks.map { it.done },
                )
            }
            return (tasks + extra).distinctBy { it.id }.sortedBy { it.done }
        }

        private fun show(payload: WidgetPayload, showingSaved: Boolean) {
            rows.add(Row.Tabs)
            if (showingSaved) rows.add(Row.Message("Offline · showing saved items."))
            if (habits) {
                if (payload.habits.isEmpty()) rows.add(Row.Message("Nothing scheduled."))
                else payload.habits.forEach { rows.add(Row.Habit(it)) }
            } else if (payload.tasks.isEmpty()) {
                rows.add(Row.Message("Nothing due."))
            } else {
                payload.tasks.forEach { rows.add(Row.Task(it)) }
            }
        }

        override fun getViewAt(position: Int): RemoteViews {
            return when (val row = rows[position]) {
                Row.Tabs -> RemoteViews(context.packageName, R.layout.tasko_widget_tabs).apply {
                    setInt(R.id.widget_tab_tasks, "setBackgroundResource", if (habits) R.drawable.widget_tab_idle else R.drawable.widget_tab_task)
                    setInt(R.id.widget_tab_habits, "setBackgroundResource", if (habits) R.drawable.widget_tab_habit else R.drawable.widget_tab_idle)
                    setTextColor(R.id.widget_tab_tasks, context.getColor(if (habits) R.color.widget_muted else R.color.widget_on_task))
                    setTextColor(R.id.widget_tab_habits, context.getColor(if (habits) R.color.widget_on_habit else R.color.widget_muted))
                    setOnClickFillInIntent(R.id.widget_tab_tasks, Intent().putExtra(WidgetClickReceiver.EXTRA_KIND, "tab").putExtra(WidgetClickReceiver.EXTRA_TAB, "task"))
                    setOnClickFillInIntent(R.id.widget_tab_habits, Intent().putExtra(WidgetClickReceiver.EXTRA_KIND, "tab").putExtra(WidgetClickReceiver.EXTRA_TAB, "habit"))
                }
                is Row.Message -> RemoteViews(context.packageName, R.layout.tasko_widget_message).apply {
                    setTextViewText(R.id.message_text, row.text)
                }
                is Row.Task -> rowView(
                    row.item.title, row.item.done, true, context.getColor(R.color.widget_task), note(row.item),
                    row.item.overdue, row.item.subtaskChecks.orEmpty(),
                ).apply {
                    setOnClickFillInIntent(
                        R.id.row_root,
                        Intent()
                            .putExtra(WidgetClickReceiver.EXTRA_KIND, "task")
                            .putExtra(WidgetClickReceiver.EXTRA_ID, row.item.id)
                            .putExtra(WidgetClickReceiver.EXTRA_DONE, row.item.done),
                    )
                }
                is Row.Habit -> rowView(row.item.title, row.item.done, false, context.getColor(R.color.widget_habit), row.item.project, false, count = row.item.countToday, target = row.item.dailyTarget).apply {
                    setOnClickFillInIntent(
                        R.id.row_root,
                        Intent()
                            .putExtra(WidgetClickReceiver.EXTRA_COUNT, row.item.countToday)
                            .putExtra(WidgetClickReceiver.EXTRA_TARGET, row.item.dailyTarget)
                            .putExtra(WidgetClickReceiver.EXTRA_KIND, "habit")
                            .putExtra(WidgetClickReceiver.EXTRA_ID, row.item.id)
                            .putExtra(WidgetClickReceiver.EXTRA_DONE, row.item.done),
                    )
                }
            }
        }

        private fun rowView(title: String, done: Boolean, task: Boolean, tone: Int, meta: String, late: Boolean, steps: List<Boolean> = emptyList(), count: Int = 0, target: Int = 1): RemoteViews {
            val fraction = if (target > 1) count.toFloat() / target else null
            val status = when {
                done -> "Completed"
                target > 1 -> "$count of $target check-ins"
                else -> "Open"
            }
            val struck = SpannableString(title).apply {
                if (task && done) setSpan(StrikethroughSpan(), 0, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
            return RemoteViews(context.packageName, R.layout.tasko_widget_row).apply {
                val details = if (steps.isEmpty()) "" else "${steps.count { it }} of ${steps.size} subtasks complete"
                setContentDescription(R.id.row_root, listOf(title, status, details, meta).filter { it.isNotBlank() }.joinToString(", "))
                setViewVisibility(R.id.row_progress, if (steps.isEmpty()) View.GONE else View.VISIBLE)
                if (steps.isNotEmpty()) {
                    setImageViewBitmap(R.id.row_progress, progressRing(steps, tone))
                    setContentDescription(R.id.row_progress, "${steps.count { it }} of ${steps.size} subtasks complete")
                }
                setImageViewResource(R.id.row_ring, R.drawable.widget_check_ring)
                setContentDescription(R.id.row_ring, "")
                setViewVisibility(R.id.row_ring, if (done) View.GONE else View.VISIBLE)
                setViewVisibility(R.id.row_done_task, if (done && task) View.VISIBLE else View.GONE)
                setViewVisibility(R.id.row_done_habit, if (done && !task) View.VISIBLE else View.GONE)
                if (!done) setInt(R.id.row_ring, "setColorFilter", tone)
                if (fraction != null && fraction > 0f && fraction < 1f) {
                    val density = context.resources.displayMetrics.density
                    val size = (32 * density).roundToInt()
                    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
                    val canvas = Canvas(bitmap)
                    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = tone }
                    val bounds = RectF(5f * density, 5f * density, 27f * density, 27f * density)
                    canvas.drawArc(bounds, -90f, 360f * fraction, true, paint)
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = 2f * density
                    canvas.drawOval(bounds, paint)
                    setImageViewBitmap(R.id.row_ring, bitmap)
                    setContentDescription(R.id.row_ring, status)
                }
                setTextViewText(R.id.row_title, struck)
                setTextColor(R.id.row_title, context.getColor(if (done) R.color.widget_muted else R.color.widget_ink))
                if (meta.isBlank()) {
                    setViewVisibility(R.id.row_meta, View.GONE)
                } else {
                    setViewVisibility(R.id.row_meta, View.VISIBLE)
                    setTextViewText(R.id.row_meta, meta)
                    setTextColor(R.id.row_meta, context.getColor(if (late) R.color.widget_today else R.color.widget_muted))
                }
            }
        }

        private fun progressRing(steps: List<Boolean>, tone: Int): Bitmap {
            val density = context.resources.displayMetrics.density
            val size = (32 * density).roundToInt()
            val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            val inset = density
            val bounds = RectF(inset, inset, size - inset, size - inset)
            val segment = 360f / steps.size
            val gap = if (steps.size == 1) 0f else minOf(8f, segment / 3)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = tone
                style = Paint.Style.STROKE
                strokeWidth = 2f * density
            }
            steps.forEachIndexed { index, done ->
                paint.alpha = if (done) 255 else 64
                canvas.drawArc(bounds, -90f + index * segment + gap / 2, segment - gap, false, paint)
            }
            return bitmap
        }

        private fun note(task: WidgetTask): String = if (task.overdue) "Late" else task.project
    }

    private sealed interface Row {
        data object Tabs : Row
        data class Message(val text: String) : Row
        data class Task(val item: WidgetTask) : Row
        data class Habit(val item: WidgetHabit) : Row
    }
}
