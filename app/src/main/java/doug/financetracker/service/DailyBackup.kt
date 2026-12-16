package doug.financetracker.service

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.os.PersistableBundle
import doug.financetracker.FinanceTrackerApp
import doug.financetracker.data.remote.supabase.SyncEngine.Status
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.*

/** The persisted job itself is the opt-in, scoped to the current backup account. */
class DailyBackup : JobService() {
    private var running: Job? = null

    override fun onStartJob(params: JobParameters): Boolean {
        val owner = params.extras.getString(OWNER) ?: return false
        val engine = (application as FinanceTrackerApp).container.syncEngine
        running = CoroutineScope(Dispatchers.Main).launch {
            val result = withContext(Dispatchers.IO) { engine.syncNow(owner) }
            val retry = when (result) {
                is Status.Success -> result.errors > 0
                is Status.Error, Status.Syncing -> true
                else -> false
            }
            jobFinished(params, retry)
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        running?.cancel()
        return true
    }

    companion object {
        const val ID = 1205
        private const val OWNER = "owner"
        private fun scheduler(context: Context) = context.getSystemService(JobScheduler::class.java)

        fun enabled(context: Context, owner: String): Boolean =
            scheduler(context).getPendingJob(ID)?.extras?.getString(OWNER) == owner

        fun enable(context: Context, owner: String): Boolean {
            val job = JobInfo.Builder(ID, ComponentName(context, DailyBackup::class.java))
                .setPeriodic(TimeUnit.DAYS.toMillis(1))
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setPersisted(true)
                .setExtras(PersistableBundle().apply { putString(OWNER, owner) })
                .build()
            return scheduler(context).schedule(job) == JobScheduler.RESULT_SUCCESS
        }

        fun disable(context: Context) = scheduler(context).cancel(ID)
    }
}
