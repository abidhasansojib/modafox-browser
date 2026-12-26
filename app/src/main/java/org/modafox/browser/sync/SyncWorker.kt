package org.modafox.browser.sync

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import mozilla.appservices.syncmanager.SyncReason
import org.modafox.browser.profiles.ActiveProfile
import org.modafox.browser.profiles.ProfileRepository
import org.modafox.browser.profiles.WebProfiles
import java.util.concurrent.TimeUnit

class SyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val profileId = inputData.getString(KEY_PROFILE_ID)
            ?.takeIf { it.isNotBlank() }
            ?: ActiveProfile.id(applicationContext)
        val summary = SyncStorage.loadProfileSummary(applicationContext, profileId)
        if (!summary.isSignedIn || summary.hasAuthIssues) {
            return Result.success()
        }
        val prefs = SyncStorage.loadSyncPreferences(applicationContext, profileId)
        if (prefs.frequency == SyncFrequency.MANUAL || prefs.enabledEngines().isEmpty()) {
            return Result.success()
        }

        val outcome = SyncEngine.syncProfile(
            context = applicationContext,
            profileId = profileId,
            reason = SyncReason.SCHEDULED
        )
        if (!outcome.authError && prefs.sendTabEnabled) {
            val received = SyncAccountManager.pollIncomingCommands(applicationContext, profileId)
            if (received.isNotEmpty()) {
                SendTabNotifications.showReceivedTabs(applicationContext, received)
            }
        }
        return when {
            outcome.succeeded || outcome.authError -> Result.success()
            else -> Result.retry()
        }
    }

    companion object {
        private const val LEGACY_WORK_NAME = "modafox_firefox_sync_periodic"
        private const val KEY_PROFILE_ID = "profile_id"

        private fun workNameFor(profileId: String): String =
            "modafox_firefox_sync_periodic_$profileId"

        fun rescheduleAllProfiles(context: Context) {
            val app = context.applicationContext
            WorkManager.getInstance(app).cancelUniqueWork(LEGACY_WORK_NAME)
            val ids = buildList {
                add(WebProfiles.DEFAULT_ID)
                ProfileRepository.all(app)
                    .filterNot { it.temporary }
                    .forEach { add(it.id) }
            }
            ids.forEach { reschedule(app, it) }
        }

        fun reschedule(context: Context, profileId: String = ActiveProfile.id(context)) {
            val app = context.applicationContext
            val workManager = WorkManager.getInstance(app)
            val workName = workNameFor(profileId)
            val summary = SyncStorage.loadProfileSummary(app, profileId)
            val prefs = SyncStorage.loadSyncPreferences(app, profileId)
            if (!summary.isSignedIn ||
                summary.hasAuthIssues ||
                prefs.frequency == SyncFrequency.MANUAL ||
                prefs.enabledEngines().isEmpty()
            ) {
                workManager.cancelUniqueWork(workName)
                return
            }

            val intervalMinutes = prefs.frequency.intervalMinutes.coerceAtLeast(15L)
            val networkType = if (prefs.wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(networkType)
                .build()
            val request = PeriodicWorkRequestBuilder<SyncWorker>(intervalMinutes, TimeUnit.MINUTES)
                .setConstraints(constraints)
                .setInputData(androidx.work.workDataOf(KEY_PROFILE_ID to profileId))
                .build()

            workManager.enqueueUniquePeriodicWork(
                workName,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }

        fun cancel(context: Context, profileId: String = ActiveProfile.id(context)) {
            WorkManager.getInstance(context.applicationContext).cancelUniqueWork(workNameFor(profileId))
        }
    }
}
