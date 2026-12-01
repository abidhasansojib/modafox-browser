package org.modafox.browser.extensions

import android.content.Context
import androidx.preference.PreferenceManager
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

class ExtensionUpdateWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        if (!ModaFoxExtensions.isInitialized()) {
            markPendingCheck(applicationContext, true)
            return Result.success()
        }
        suspendCancellableCoroutine<Unit> { continuation ->
            ModaFoxExtensions.checkAllUpdatesInBackground {
                if (continuation.isActive) continuation.resume(Unit)
            }
        }
        markPendingCheck(applicationContext, false)
        return Result.success()
    }

    companion object {
        private const val WORK_NAME = "modafox_extension_auto_updates"
        private const val PREF_UPDATE_DUE = "ext_bg_update_due"
        private const val INTERVAL_HOURS = 12L

        fun schedule(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .setRequiresBatteryNotLow(true)
                .build()
            val request = PeriodicWorkRequestBuilder<ExtensionUpdateWorker>(
                INTERVAL_HOURS, TimeUnit.HOURS
            )
                .setConstraints(constraints)
                .build()
            WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }

        fun markPendingCheck(context: Context, due: Boolean) {
            PreferenceManager.getDefaultSharedPreferences(context.applicationContext)
                .edit()
                .putBoolean(PREF_UPDATE_DUE, due)
                .apply()
        }

        fun consumePendingCheck(context: Context): Boolean {
            val prefs = PreferenceManager.getDefaultSharedPreferences(context.applicationContext)
            if (!prefs.getBoolean(PREF_UPDATE_DUE, false)) return false
            prefs.edit().putBoolean(PREF_UPDATE_DUE, false).apply()
            return true
        }
    }
}
