package app.tasko

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.tasko.data.Prefs
import app.tasko.remind.ReminderScheduler
import app.tasko.ui.TaskoApp

class MainActivity : ComponentActivity() {
    var composeRequest by mutableStateOf<String?>(null)
    var sharedText by mutableStateOf<String?>(null)

    private val notifications = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        ReminderScheduler.arm(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        requestSmoothRefreshRate()
        readCompose(intent)
        readShare(intent)
        ReminderScheduler.prepare(this)
        ReminderScheduler.opened(this, intent)
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED &&
            !Prefs.askedNotifications(this)
        ) {
            Prefs.setAskedNotifications(this)
            notifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        setContent { TaskoApp() }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        readCompose(intent)
        readShare(intent)
        ReminderScheduler.opened(this, intent)
        ReminderScheduler.arm(this)
    }

    private fun readCompose(intent: Intent?) {
        val kind = intent?.getStringExtra(EXTRA_COMPOSE) ?: return
        intent.removeExtra(EXTRA_COMPOSE)
        composeRequest = kind
    }

    private fun readShare(intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_SEND && action != Intent.ACTION_PROCESS_TEXT) return
        val text = if (action == Intent.ACTION_PROCESS_TEXT) {
            intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString()
        } else {
            intent.getStringExtra(Intent.EXTRA_TEXT)
        }
        intent.removeExtra(Intent.EXTRA_TEXT)
        intent.removeExtra(Intent.EXTRA_PROCESS_TEXT)
        if (!text.isNullOrBlank()) sharedText = text.trim()
    }

    override fun onResume() {
        super.onResume()
        requestSmoothRefreshRate()
        ReminderScheduler.opened(this, intent)
        ReminderScheduler.arm(this)
    }

    @Suppress("DEPRECATION")
    private fun requestSmoothRefreshRate() {
        val screen = if (Build.VERSION.SDK_INT >= 30) display else windowManager.defaultDisplay
        val refreshRate = screen?.supportedRefreshRates
            ?.filter { it <= 120.5f }
            ?.maxOrNull() ?: return
        val attributes = window.attributes
        if (attributes.preferredRefreshRate != refreshRate) {
            attributes.preferredRefreshRate = refreshRate
            window.attributes = attributes
        }
    }

    companion object {
        const val EXTRA_COMPOSE = "app.tasko.COMPOSE"
    }
}
