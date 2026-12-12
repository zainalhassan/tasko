package app.tasko.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.RemoteViews
import app.tasko.R
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

class TaskoWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        for (id in ids) updateWidget(context, manager, id)
    }

    companion object {
        fun updateWidget(context: Context, manager: AppWidgetManager, id: Int) {
            val views = RemoteViews(context.packageName, R.layout.tasko_widget)
            val date = LocalDate.now().format(DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault()))
            views.setTextViewText(R.id.widget_date, date)
            val service = Intent(context, TaskoWidgetService::class.java).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                data = Uri.parse(toUri(Intent.URI_INTENT_SCHEME))
            }
            views.setRemoteAdapter(R.id.widget_list, service)
            val template = Intent(context, WidgetClickReceiver::class.java).apply {
                action = WidgetClickReceiver.ACTION
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                data = Uri.parse(toUri(Intent.URI_INTENT_SCHEME))
            }
            val pending = PendingIntent.getBroadcast(
                context,
                id,
                template,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
            )
            views.setPendingIntentTemplate(R.id.widget_list, pending)
            val add = Intent(context, WidgetClickReceiver::class.java).apply {
                action = WidgetClickReceiver.ACTION
                putExtra(WidgetClickReceiver.EXTRA_KIND, "add")
                data = Uri.parse("tasko://widget/add/$id")
            }
            views.setOnClickPendingIntent(
                R.id.widget_plus,
                PendingIntent.getBroadcast(
                    context,
                    id + 1000,
                    add,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                ),
            )
            val habit = app.tasko.data.Prefs.widgetTab(context) == "habit"
            views.setInt(R.id.widget_plus, "setBackgroundResource", if (habit) R.drawable.widget_plus_habit else R.drawable.widget_plus_task)
            views.setTextColor(R.id.widget_plus, context.getColor(if (habit) R.color.widget_on_habit else R.color.widget_on_task))
            manager.updateAppWidget(id, views)
            manager.notifyAppWidgetViewDataChanged(id, R.id.widget_list)
        }

        fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, TaskoWidgetProvider::class.java))
            for (id in ids) updateWidget(context, manager, id)
        }

    }
}
