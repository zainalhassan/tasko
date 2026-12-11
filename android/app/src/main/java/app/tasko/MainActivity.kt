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
import app.tasko.data.Prefs
import app.tasko.remind.ReminderScheduler
import app.tasko.ui.TaskoApp

class MainActivity : ComponentActivity() {
    private val notifications = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        ReminderScheduler.arm(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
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
        ReminderScheduler.opened(this, intent)
        ReminderScheduler.arm(this)
    }

    override fun onResume() {
        super.onResume()
        ReminderScheduler.opened(this, intent)
        ReminderScheduler.arm(this)
    }
}
