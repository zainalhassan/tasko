package app.tasko.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.tasko.MainActivity
import app.tasko.data.Api
import app.tasko.data.LocalStore
import app.tasko.data.Prefs
import java.io.IOException
import org.json.JSONObject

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
                } catch (error: Exception) {
                    if (error is IOException && error !is Api.ApiException) {
                        val day = Api.deviceToday()
                        LocalStore.enqueue(context, "toggleHabit", JSONObject().put("id", id).put("day", day).put("done", true))
                        LocalStore.markHabit(context, id, true)
                    }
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
