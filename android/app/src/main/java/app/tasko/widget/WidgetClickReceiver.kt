package app.tasko.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.tasko.MainActivity
import app.tasko.data.Prefs

class WidgetClickReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.getStringExtra(EXTRA_KIND)) {
            "tab" -> {
                Prefs.setWidgetTab(context, intent.getStringExtra(EXTRA_TAB) ?: "task")
                TaskoWidgetProvider.refresh(context)
            }
            "add" -> {
                val kind = Prefs.widgetTab(context)
                context.startActivity(Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra(MainActivity.EXTRA_COMPOSE, kind)
                })
            }
            "task" -> {
                val id = intent.getStringExtra(EXTRA_ID) ?: return
                val done = !intent.getBooleanExtra(EXTRA_DONE, false)
                val pending = goAsync()
                Thread {
                    try {
                        WidgetActions.setTaskDone(context, id, done)
                    } finally {
                        pending.finish()
                    }
                }.start()
            }
            "habit" -> {
                val id = intent.getStringExtra(EXTRA_ID) ?: return
                val done = intent.getBooleanExtra(EXTRA_DONE, false)
                val target = intent.getIntExtra(EXTRA_TARGET, 1)
                val count = intent.getIntExtra(EXTRA_COUNT, if (done) target else 0)
                val pending = goAsync()
                Thread {
                    try {
                        WidgetActions.toggleHabit(context, id, done, count, target)
                    } finally {
                        pending.finish()
                    }
                }.start()
            }
        }
    }

    companion object {
        const val ACTION = "app.tasko.WIDGET_CLICK"
        const val EXTRA_KIND = "kind"
        const val EXTRA_ID = "id"
        const val EXTRA_TAB = "tab"
        const val EXTRA_DONE = "done"
        const val EXTRA_COUNT = "count"
        const val EXTRA_TARGET = "target"
    }
}
