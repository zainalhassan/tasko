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
class FileStorage(private val file: File) : Storage {
    override fun load(): String? = if (file.exists()) file.readText() else null
    override fun save(json: String) {
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.writeText(json)
        if (!tmp.renameTo(file)) { file.writeText(json); tmp.delete() }
    }
}

class MainActivity : ComponentActivity() {
    private lateinit var store: Store

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        store = Store(
            FileStorage(File(filesDir, "tasko.json")),
            lifecycleScope,
            CloudConfig(BuildConfig.SUPABASE_URL, BuildConfig.SUPABASE_PUBLISHABLE_KEY),
            AndroidGoogleAuth(this, BuildConfig.GOOGLE_WEB_CLIENT_ID),
        )
        store.onExit = { moveTaskToBack(true) }
        handleAuthLink(intent)
        setContent { App(store) }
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

    override fun onResume() { super.onResume(); store.tick(); store.syncNow() }
    override fun onPause() { store.flushSave(); super.onPause() }
}
