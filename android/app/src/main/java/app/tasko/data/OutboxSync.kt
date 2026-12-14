package app.tasko.data

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import app.tasko.remind.ReminderScheduler
import app.tasko.widget.TaskoWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class OutboxSync : JobService() {
    private var sync: Job? = null

    override fun onStartJob(params: JobParameters): Boolean {
        sync = CoroutineScope(Dispatchers.Main).launch {
            val flushed = withContext(Dispatchers.IO) {
                val base = Prefs.baseUrl(this@OutboxSync)
                Api.attach(this@OutboxSync)
                base.isNotBlank() && LocalStore.flush(this@OutboxSync, base)
            }
            if (flushed) {
                TaskoWidgetProvider.refresh(this@OutboxSync)
                sendBroadcast(Intent(ReminderScheduler.RELOAD).setPackage(packageName))
            }
            jobFinished(params, false)
            LocalStore.schedulePendingSync(this@OutboxSync)
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        sync?.cancel()
        return true
    }

    companion object {
        private const val JOB_ID = 1

        fun schedule(context: Context) {
            val scheduler = context.getSystemService(JobScheduler::class.java)
            if (scheduler.getPendingJob(JOB_ID) != null) return
            scheduler.schedule(
                JobInfo.Builder(JOB_ID, ComponentName(context, OutboxSync::class.java))
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                    .setPeriodic(15 * 60 * 1000L)
                    .setPersisted(true)
                    .build(),
            )
        }

        fun cancel(context: Context) {
            context.getSystemService(JobScheduler::class.java).cancel(JOB_ID)
        }
    }
}
