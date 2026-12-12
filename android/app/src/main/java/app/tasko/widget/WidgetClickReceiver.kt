package app.tasko.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.tasko.MainActivity
import app.tasko.data.Api
import app.tasko.data.Prefs

class WidgetClickReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val kind = intent.getStringExtra(EXTRA_KIND)
        val id = intent.getStringExtra(EXTRA_ID)
        if (kind == "habit" && !id.isNullOrBlank()) {
            val pending = goAsync()
            Thread {
                try {
                    Api.attach(context)
                    val base = Prefs.baseUrl(context)
                    if (base.isNotBlank()) Api.markHabitDone(base, id, Api.deviceToday())
                } catch (_: Exception) {
                    // The next refresh shows the previous state if the server was unreachable.
                } finally {
                    TaskoWidgetProvider.refresh(context)
                    pending.finish()
                }
            }.start()
            return
        }
        val open = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        context.startActivity(open)
    }

    companion object {
        const val ACTION = "app.tasko.WIDGET_CLICK"
        const val EXTRA_KIND = "kind"
        const val EXTRA_ID = "id"
    }
}
