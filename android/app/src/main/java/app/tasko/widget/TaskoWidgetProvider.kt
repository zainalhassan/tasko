package app.tasko.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.RemoteViews
import app.tasko.MainActivity
import app.tasko.data.Prefs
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
            val kind = Prefs.widgetTab(context)
            val habit = kind == "habit"
            val add = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(MainActivity.EXTRA_COMPOSE, kind)
                data = Uri.parse("tasko://widget/add/$id/$kind")
            }
            views.setOnClickPendingIntent(
                R.id.widget_plus,
                PendingIntent.getActivity(context, id, add, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE),
            )
            views.setTextViewText(R.id.widget_plus, context.getString(if (habit) R.string.widget_add_habit else R.string.widget_add_task))
            views.setInt(R.id.widget_plus, "setBackgroundResource", if (habit) R.drawable.widget_tab_habit else R.drawable.widget_tab_task)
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
