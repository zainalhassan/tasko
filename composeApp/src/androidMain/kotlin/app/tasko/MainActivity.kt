package app.tasko

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.lifecycleScope
import app.tasko.core.CloudConfig
import app.tasko.core.Storage
import app.tasko.core.Store
import io.github.jan.supabase.auth.handleDeeplinks
import java.io.File

/** Saves the whole app state as one JSON file in the app's private storage. */
class FileStorage(private val file: File, private val onSaved: () -> Unit) : Storage {
    override fun load(): String? = if (file.exists()) file.readText() else null
    override fun save(json: String) {
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.writeText(json)
        if (!tmp.renameTo(file)) { file.writeText(json); tmp.delete() }
        onSaved()
    }
}

/** The profile photo, kept as avatar.jpg next to the app data. */
class FilePhotoStore(private val file: File) : app.tasko.core.PhotoStore {
    override fun load(): ByteArray? = if (file.exists()) file.readBytes() else null
    override fun save(bytes: ByteArray?) {
        if (bytes == null) { file.delete(); return }
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.writeBytes(bytes)
        if (!tmp.renameTo(file)) { file.writeBytes(bytes); tmp.delete() }
    }
}

class MainActivity : ComponentActivity() {
    // Notification actions must see unsaved edits and update the same state as Compose.
    companion object {
        internal var currentStore: Store? = null
            private set
    }

    private lateinit var store: Store

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        store = Store(
            FileStorage(File(filesDir, "tasko.json")) {
                scheduleReminders()
                requestReminderPermission()
            },
            lifecycleScope,
            CloudConfig(BuildConfig.SUPABASE_URL, BuildConfig.SUPABASE_PUBLISHABLE_KEY),
            AndroidGoogleAuth(this, BuildConfig.GOOGLE_WEB_CLIENT_ID),
            FilePhotoStore(File(filesDir, "avatar.jpg")),
        )
        currentStore = store
        store.onExit = { moveTaskToBack(true) }
        handleAuthLink(intent)
        setContent { App(store) }
    }

    override fun onDestroy() {
        if (currentStore === store) currentStore = null
        super.onDestroy()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleAuthLink(intent)
    }

    /** Email confirmation and password reset links sign the user in here. */
    private fun handleAuthLink(intent: Intent?) {
        if (intent?.data?.scheme != "app.tasko") return
        store.cloud?.client?.handleDeeplinks(intent) { store.snack("You\u2019re signed in") }
    }

    private fun requestReminderPermission() {
        if (android.os.Build.VERSION.SDK_INT < 33 || isFinishing || !hasWindowFocus()) return
        if (checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) == android.content.pm.PackageManager.PERMISSION_GRANTED) return
        val prefs = getSharedPreferences("reminders", MODE_PRIVATE)
        if (prefs.getBoolean("asked", false)) return
        val data = store.data
        if (data.tasks.any { it.time != null && it.reminderMinutes.isNotEmpty() && !it.done && !it.wont } ||
            data.habits.any { (it.time != null && it.reminderMinutes.isNotEmpty()) || it.reminders.isNotEmpty() }) {
            prefs.edit().putBoolean("asked", true).apply()
            requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 45)
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && ::store.isInitialized) requestReminderPermission()
    }

    override fun onResume() {
        super.onResume()
        store.tick()
        store.syncNow()
        scheduleReminders()
    }
    override fun onPause() { store.flushSave(); super.onPause() }
}
