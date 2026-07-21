package com.ruptr.app.data

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.util.Log
import java.util.concurrent.atomic.AtomicReference
import kotlin.concurrent.thread

/**
 * Lets Android refresh the public adult-domain cache on validated unmetered networks. The bundled
 * baseline remains active on cellular or offline connections, so scheduled maintenance never spends
 * mobile data or contacts list publishers from a metered connection.
 */
object BlocklistRefreshScheduler {
    private const val JOB_ID = 7_274
    private const val DAILY_INTERVAL_MILLIS = 24L * 60 * 60 * 1_000
    private const val DAILY_FLEX_MILLIS = 4L * 60 * 60 * 1_000

    fun schedule(context: Context) {
        val job = JobInfo.Builder(
            JOB_ID,
            ComponentName(context, BlocklistRefreshJobService::class.java),
        )
            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_UNMETERED)
            .setPeriodic(DAILY_INTERVAL_MILLIS, DAILY_FLEX_MILLIS)
            .build()
        context.getSystemService(JobScheduler::class.java).schedule(job)
    }
}

class BlocklistRefreshJobService : JobService() {
    private val activeRefresh = AtomicReference<BlocklistRefreshCancellation?>(null)

    override fun onStartJob(params: JobParameters): Boolean {
        val cancellation = BlocklistRefreshCancellation()
        // JobScheduler normally serializes one instance of a periodic job. Keep an explicit guard
        // anyway: it prevents a stale worker from surviving into a replacement schedule.
        if (!activeRefresh.compareAndSet(null, cancellation)) return false
        thread(name = "ruptr-blocklist-refresh") {
            val result = runCatching {
                BlocklistManager.refreshIfDueForScheduler(applicationContext, cancellation)
            }.getOrElse { error ->
                Log.w(TAG, "Scheduled blocklist refresh failed", error)
                BlocklistRefreshResult.FAILED
            }
            try {
                // onStopJob disconnects the active source and asks Android to reschedule. Do not
                // call jobFinished after that point or continue work past the stop signal.
                if (!cancellation.isCancelled()) jobFinished(params, result.shouldRetry)
            } finally {
                activeRefresh.compareAndSet(cancellation, null)
            }
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        activeRefresh.getAndSet(null)?.cancel()
        return true
    }

    private companion object {
        private const val TAG = "BlocklistRefreshJob"
    }
}
