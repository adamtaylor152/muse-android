package com.muse360.app.widget

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.muse360.app.SharedPrefsSessionStore
import com.muse360.app.network.Muse360ApiClient
import java.util.concurrent.TimeUnit

class Muse360SyncWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val store = SharedPrefsSessionStore(applicationContext)
        val session = store.load() ?: return Result.success()
        val api = Muse360ApiClient(store)

        val queue = runCatching { api.fetchQueue() }.getOrNull().orEmpty()
        val dropping = runCatching { api.fetchDroppingToday() }.getOrNull()
        val requests = runCatching { api.fetchRequests() }.getOrNull().orEmpty()

        Muse360StatusWidget.saveAndRefresh(
            context = applicationContext,
            serverName = session.serverName,
            activeDownloads = queue.size,
            topTitle = queue.firstOrNull()?.title,
            topProgressPct = ((queue.firstOrNull()?.progress ?: 0.0) * 100).toInt(),
            droppingToday = dropping?.total ?: 0,
            pendingRequests = requests.count { it.status == "pending" },
        )
        return Result.success()
    }

    companion object {
        private const val WORK_NAME = "muse360_periodic_status_sync"

        fun schedule(context: Context) {
            val req = PeriodicWorkRequestBuilder<Muse360SyncWorker>(30, TimeUnit.MINUTES).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                req,
            )
        }
    }
}
