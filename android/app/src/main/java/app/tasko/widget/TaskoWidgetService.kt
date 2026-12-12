package app.tasko.widget

import android.content.Intent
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

class TaskoWidgetService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsService.RemoteViewsFactory = Factory(applicationContext)

    private class Factory(private val context: android.content.Context) : RemoteViewsService.RemoteViewsFactory {
        private val rows = mutableListOf<Row>()
        private var habits = false

        override fun onCreate() = Unit

        override fun onDestroy() = Unit

        override fun getCount() = rows.size

        override fun getViewTypeCount() = 4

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
            val payload = try {
                Api.widget(base, Api.deviceToday())
            } catch (_: Exception) {
                val saved = LocalStore.widget(context, Api.deviceToday())
                if (saved.tasks.isEmpty() && saved.habits.isEmpty()) {
                    rows.add(Row.Tabs)
                    rows.add(Row.Message("Can't reach the server."))
                    return
                }
                saved
            }
            show(payload)
        }

        private fun show(payload: WidgetPayload) {
            rows.add(Row.Tabs)
            rows.add(Row.Add)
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
                Row.Add -> RemoteViews(context.packageName, R.layout.tasko_widget_add).apply {
                    setTextViewText(R.id.widget_add, if (habits) "Add habit" else "Add task")
                    setTextColor(R.id.widget_add, context.getColor(if (habits) R.color.widget_habit else R.color.widget_task))
                    setOnClickFillInIntent(R.id.widget_add, Intent().putExtra(WidgetClickReceiver.EXTRA_KIND, "add"))
                }
                is Row.Message -> RemoteViews(context.packageName, R.layout.tasko_widget_message).apply {
                    setTextViewText(R.id.message_text, row.text)
                }
                is Row.Task -> rowView(row.item.title, "○", false, context.getColor(R.color.widget_task), note(row.item), row.item.overdue).apply {
                    setOnClickFillInIntent(
                        R.id.row_root,
                        Intent()
                            .putExtra(WidgetClickReceiver.EXTRA_KIND, "task")
                            .putExtra(WidgetClickReceiver.EXTRA_ID, row.item.id),
                    )
                }
                is Row.Habit -> rowView(row.item.title, if (row.item.done) "✓" else "○", row.item.done, context.getColor(R.color.widget_habit), row.item.project, false).apply {
                    setOnClickFillInIntent(
                        R.id.row_root,
                        Intent()
                            .putExtra(WidgetClickReceiver.EXTRA_KIND, "habit")
                            .putExtra(WidgetClickReceiver.EXTRA_ID, row.item.id)
                            .putExtra(WidgetClickReceiver.EXTRA_DONE, row.item.done),
                    )
                }
            }
        }

        private fun rowView(title: String, mark: String, done: Boolean, tone: Int, meta: String, late: Boolean): RemoteViews {
            return RemoteViews(context.packageName, R.layout.tasko_widget_row).apply {
                setTextViewText(R.id.row_mark, mark)
                setTextColor(R.id.row_mark, tone)
                setTextViewText(R.id.row_title, title)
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

        private fun note(task: WidgetTask): String = if (task.overdue) "Late" else task.project
    }

    private sealed interface Row {
        data object Tabs : Row
        data object Add : Row
        data class Message(val text: String) : Row
        data class Task(val item: WidgetTask) : Row
        data class Habit(val item: WidgetHabit) : Row
    }
}
