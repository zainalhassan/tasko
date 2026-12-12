package app.tasko.widget

import android.content.Intent
import android.graphics.Color
import android.view.View
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import app.tasko.R
import app.tasko.data.Api
import app.tasko.data.LocalStore
import app.tasko.data.Prefs
import app.tasko.data.WidgetPayload
import app.tasko.data.WidgetHabit
import app.tasko.data.WidgetTask

class TaskoWidgetService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsService.RemoteViewsFactory = Factory(applicationContext)

    private class Factory(private val context: android.content.Context) : RemoteViewsService.RemoteViewsFactory {
        private val rows = mutableListOf<Row>()

        override fun onCreate() = Unit

        override fun onDestroy() = Unit

        override fun getCount() = rows.size

        override fun getViewTypeCount() = 4

        override fun getItemId(position: Int) = position.toLong()

        override fun hasStableIds() = false

        override fun getLoadingView(): RemoteViews? = null

        override fun onDataSetChanged() {
            rows.clear()
            Api.attach(context)
            val base = Prefs.baseUrl(context)
            if (base.isBlank()) {
                rows.add(Row.Message("Set the server in Tasko."))
                return
            }
            try {
                show(Api.widget(base, Api.deviceToday()))
            } catch (_: Exception) {
                val saved = LocalStore.widget(context, Api.deviceToday())
                if (saved.tasks.isEmpty() && saved.habits.isEmpty()) rows.add(Row.Message("Can't reach the server."))
                else show(saved)
            }
        }

        private fun show(payload: WidgetPayload) {
            if (payload.tasks.isEmpty() && payload.habits.isEmpty()) {
                rows.add(Row.Message("Nothing due today."))
                return
            }
            if (payload.tasks.isNotEmpty()) {
                rows.add(Row.Header("Tasks"))
                payload.tasks.forEach { rows.add(Row.Task(it)) }
            }
            if (payload.habits.isNotEmpty()) {
                rows.add(Row.Header("Habits"))
                payload.habits.forEach { rows.add(Row.Habit(it)) }
            }
        }

        override fun getViewAt(position: Int): RemoteViews {
            return when (val row = rows[position]) {
                is Row.Header -> RemoteViews(context.packageName, R.layout.tasko_widget_header).apply {
                    setTextViewText(R.id.header_text, row.text)
                    setOnClickFillInIntent(R.id.header_text, Intent().putExtra(WidgetClickReceiver.EXTRA_KIND, "open"))
                }
                is Row.Message -> RemoteViews(context.packageName, R.layout.tasko_widget_message).apply {
                    setTextViewText(R.id.message_text, row.text)
                    setOnClickFillInIntent(R.id.message_text, Intent().putExtra(WidgetClickReceiver.EXTRA_KIND, "open"))
                }
                is Row.Task -> RemoteViews(context.packageName, R.layout.tasko_widget_task).apply {
                    setTextViewText(R.id.task_title, row.item.title)
                    setTextViewText(R.id.task_meta, meta(row.item.overdue, row.item.project, row.item.category))
                    if (row.item.color.isBlank()) {
                        setViewVisibility(R.id.task_dot, View.GONE)
                    } else {
                        setViewVisibility(R.id.task_dot, View.VISIBLE)
                        setInt(R.id.task_dot, "setColorFilter", Color.parseColor(row.item.color))
                    }
                    setOnClickFillInIntent(
                        R.id.task_root,
                        Intent()
                            .putExtra(WidgetClickReceiver.EXTRA_KIND, "task")
                            .putExtra(WidgetClickReceiver.EXTRA_ID, row.item.id),
                    )
                }
                is Row.Habit -> RemoteViews(context.packageName, R.layout.tasko_widget_habit).apply {
                    setTextViewText(R.id.habit_title, row.item.title)
                    setTextViewText(R.id.habit_mark, if (row.item.done) "✓" else "○")
                    setTextViewText(R.id.habit_meta, meta(false, row.item.project, row.item.category))
                    if (row.item.color.isBlank()) {
                        setViewVisibility(R.id.habit_dot, View.GONE)
                    } else {
                        setViewVisibility(R.id.habit_dot, View.VISIBLE)
                        setInt(R.id.habit_dot, "setColorFilter", Color.parseColor(row.item.color))
                    }
                    setOnClickFillInIntent(
                        R.id.habit_root,
                        Intent()
                            .putExtra(WidgetClickReceiver.EXTRA_KIND, "habit")
                            .putExtra(WidgetClickReceiver.EXTRA_ID, row.item.id),
                    )
                }
            }
        }

        private fun meta(overdue: Boolean, project: String, category: String): String {
            return listOfNotNull(
                "Overdue".takeIf { overdue },
                project.ifBlank { null },
                category.ifBlank { null },
            ).joinToString(" · ")
        }
    }

    private sealed interface Row {
        data class Header(val text: String) : Row
        data class Message(val text: String) : Row
        data class Task(val item: WidgetTask) : Row
        data class Habit(val item: WidgetHabit) : Row
    }
}
