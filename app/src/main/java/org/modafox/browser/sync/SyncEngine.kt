package org.modafox.browser.sync

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import mozilla.appservices.places.PlacesApi
import mozilla.appservices.remotetabs.TabsStore
import mozilla.appservices.sync15.EngineChoicesModel
import mozilla.appservices.syncmanager.DeviceSettings
import mozilla.appservices.syncmanager.ServiceStatus
import mozilla.appservices.syncmanager.SyncAuthInfo
import mozilla.appservices.syncmanager.SyncEngineSelection
import mozilla.appservices.syncmanager.SyncManager
import mozilla.appservices.syncmanager.SyncParams
import mozilla.appservices.syncmanager.SyncReason
import mozilla.appservices.syncmanager.SyncResult
import org.modafox.browser.R
import org.modafox.browser.bookmarks.BookmarkManager
import org.modafox.browser.profiles.ActiveProfile
import org.modafox.browser.util.runQuietly

data class SyncRunOutcome(
    val succeeded: Boolean,
    val syncedEngines: List<String> = emptyList(),
    val authError: Boolean = false,
    val errorMessage: String? = null
)

internal data class SyncAuthCredentials(
    val authInfo: SyncAuthInfo,
    val deviceSettings: DeviceSettings
)

object SyncEngine {

    private val trimScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val syncMutex = Mutex()
    private var openProfileId: String? = null
    private var placesApi: PlacesApi? = null
    private var tabsStore: TabsStore? = null
    private var syncManager: SyncManager? = null

    suspend fun syncActiveProfile(
        context: Context,
        reason: SyncReason = SyncReason.USER,
        onlyEngines: List<String>? = null
    ): SyncRunOutcome {
        val app = context.applicationContext
        val profileId = ActiveProfile.id(app)
        return syncProfile(app, profileId, reason, onlyEngines)
    }

    suspend fun syncProfile(
        context: Context,
        profileId: String,
        reason: SyncReason = SyncReason.USER,
        onlyEngines: List<String>? = null
    ): SyncRunOutcome = withContext(Dispatchers.IO) {
        val app = context.applicationContext
        if (SyncAccountManager.isTemporaryProfile(app, profileId)) {
            return@withContext SyncRunOutcome(succeeded = false, errorMessage = app.getString(R.string.sync_temp_profile_unsupported))
        }

        val summary = SyncStorage.loadProfileSummary(app, profileId)
        if (!summary.isSignedIn) {
            return@withContext SyncRunOutcome(succeeded = false)
        }

        val prefs = SyncStorage.loadSyncPreferences(app, profileId)
        val requestedEngines = (onlyEngines ?: prefs.enabledEngines())
            .filter { it in prefs.enabledEngines() }
            .distinct()
        if (requestedEngines.isEmpty()) {
            return@withContext SyncRunOutcome(succeeded = true, syncedEngines = emptyList())
        }

        syncMutex.withLock {
            val syncBookmarks = "bookmarks" in requestedEngines
            val syncHistory = "history" in requestedEngines
            val syncTabs = "tabs" in requestedEngines
            val syncPasswords = "passwords" in requestedEngines
            val syncCreditCards = "creditcards" in requestedEngines
            val syncAddresses = "addresses" in requestedEngines
            SyncAccountManager.setSyncingState(profileId, isSyncing = true, errorMessage = null)
            if (syncTabs) SyncAccountManager.setTabsSyncing(true)
            var pinnedPasswordSync = false
            var pinnedAutofillSync = false
            try {
                SyncViaductClient.ensureInitialized()
                val places = if (syncBookmarks || syncHistory) {
                    ensurePlacesLocked(app, profileId).also { it.registerWithSyncManager() }
                } else null
                val tabs = if (syncTabs) {
                    ensureTabsLocked(app, profileId).also { it.registerWithSyncManager() }
                } else null
                val passwordsReady = if (syncPasswords) {
                    org.modafox.browser.passwords.PasswordRepository.beginSync(app, profileId)
                        .also { pinnedPasswordSync = it }
                } else false
                val autofillReady = if (syncCreditCards || syncAddresses) {
                    org.modafox.browser.autofill.AutofillRepository.beginSync(app, profileId)
                        .also { pinnedAutofillSync = it }
                } else false
                val effectiveRequested = requestedEngines.filter { engine ->
                    when (engine) {
                        "passwords" -> passwordsReady
                        "creditcards", "addresses" -> autofillReady
                        else -> true
                    }
                }
                if (effectiveRequested.isEmpty()) {
                    SyncAccountManager.setSyncingState(profileId, isSyncing = false, errorMessage = null)
                    return@withLock SyncRunOutcome(succeeded = true, syncedEngines = emptyList())
                }
                val manager = ensureSyncManagerLocked()

                // Phase A: Push local ModaFox edits into Places & Tabs SQLite before running Sync 1.5.
                if (places != null) {
                    val writer = places.getWriter()
                    if (syncBookmarks) {
                        BookmarksSyncBridge.pushLocalChanges(app, profileId, writer)
                    }
                    if (syncHistory) {
                        HistorySyncBridge.pushLocalChanges(app, profileId, writer)
                    }
                }
                if (tabs != null) {
                    TabsSyncBridge.pushLocalTabs(app, profileId, tabs)
                }

                // Phase B: Execute Mozilla SyncManager against Firefox Sync 1.5 server.
                val allEnabledEngines = prefs.enabledEngines()
                var result = runSyncAttempt(app, profileId, manager, effectiveRequested, allEnabledEngines, reason, clearTokenCache = false)
                if (result?.status == ServiceStatus.AUTH_ERROR) {
                    result = runSyncAttempt(app, profileId, manager, effectiveRequested, allEnabledEngines, reason, clearTokenCache = true)
                }

                if (result == null) {
                    val msg = app.getString(R.string.sync_error_auth)
                    SyncAccountManager.markSyncAuthIssues(app, profileId)
                    SyncAccountManager.setSyncingState(profileId, isSyncing = false, errorMessage = msg)
                    return@withLock SyncRunOutcome(succeeded = false, authError = true, errorMessage = msg)
                }

                if (result.persistedState.isNotBlank()) {
                    SyncStorage.saveSyncManagerState(app, profileId, result.persistedState)
                }

                if (result.status == ServiceStatus.AUTH_ERROR) {
                    val msg = app.getString(R.string.sync_error_auth)
                    SyncAccountManager.markSyncAuthIssues(app, profileId)
                    SyncAccountManager.setSyncingState(profileId, isSyncing = false, errorMessage = msg)
                    return@withLock SyncRunOutcome(succeeded = false, authError = true, errorMessage = msg)
                }

                // Phase C: Pull reconciled Places & Tabs state back into ModaFox DBs for every engine that succeeded.
                if (places != null && ((syncBookmarks && "bookmarks" in result.successful) ||
                    (syncHistory && "history" in result.successful))
                ) {
                    val reader = places.openReader()
                    try {
                        if (syncBookmarks && "bookmarks" in result.successful) {
                            BookmarksSyncBridge.pullRemoteTree(app, profileId, reader)
                        }
                        if (syncHistory && "history" in result.successful) {
                            HistorySyncBridge.pullRemoteHistory(app, profileId, reader)
                        }
                    } finally {
                        runQuietly { reader.close() }
                    }
                }
                if (tabs != null && "tabs" in result.successful) {
                    val deviceId = SyncAccountManager.currentDeviceIdOrNull(profileId)
                    TabsSyncBridge.pullRemoteTabs(app, profileId, deviceId, tabs)
                }
                if (syncPasswords && "passwords" in result.successful) {
                    org.modafox.browser.passwords.PasswordRepository.notifyChanged()
                }
                val syncedCards = syncCreditCards && "creditcards" in result.successful
                val syncedAddresses = syncAddresses && "addresses" in result.successful
                if (syncedCards || syncedAddresses) {
                    org.modafox.browser.autofill.AutofillRepository.notifySynced(
                        syncedCards = syncedCards,
                        syncedAddresses = syncedAddresses
                    )
                }

                val now = System.currentTimeMillis()
                val failureMessage = when {
                    result.status == ServiceStatus.OK && result.failures.isEmpty() -> null
                    result.status == ServiceStatus.NETWORK_ERROR -> app.getString(R.string.sync_error_network)
                    result.status == ServiceStatus.BACKED_OFF -> app.getString(R.string.sync_error_backed_off)
                    result.failures.isNotEmpty() -> result.failures.values.firstOrNull()
                        ?.takeIf { it.isNotBlank() } ?: app.getString(R.string.sync_error_generic)
                    else -> app.getString(R.string.sync_error_generic)
                }

                if (result.successful.isNotEmpty()) {
                    SyncStorage.setLastSyncedAt(app, profileId, now)
                }
                SyncAccountManager.setSyncingState(
                    profileId = profileId,
                    isSyncing = false,
                    lastSyncedAtMs = if (result.successful.isNotEmpty()) now else null,
                    errorMessage = failureMessage
                )

                SyncRunOutcome(
                    succeeded = failureMessage == null,
                    syncedEngines = result.successful,
                    errorMessage = failureMessage
                )
            } catch (err: Throwable) {
                val msg = err.message?.takeIf { it.isNotBlank() } ?: app.getString(R.string.sync_error_generic)
                SyncAccountManager.setSyncingState(profileId, isSyncing = false, errorMessage = msg)
                SyncRunOutcome(succeeded = false, errorMessage = msg)
            } finally {
                if (pinnedPasswordSync) {
                    org.modafox.browser.passwords.PasswordRepository.endSync(profileId)
                }
                if (pinnedAutofillSync) {
                    org.modafox.browser.autofill.AutofillRepository.endSync(profileId)
                }
                if (syncTabs) SyncAccountManager.setTabsSyncing(false)
            }
        }
    }

    private suspend fun runSyncAttempt(
        app: Context,
        profileId: String,
        manager: SyncManager,
        requestedEngines: List<String>,
        allEnabledEngines: List<String>,
        reason: SyncReason,
        clearTokenCache: Boolean
    ): SyncResult? {
        val creds = SyncAccountManager.obtainSyncCredentials(
            context = app,
            profileId = profileId,
            enabledEngines = allEnabledEngines,
            clearTokenCache = clearTokenCache
        ) ?: return null

        val persistedState = SyncStorage.loadSyncManagerState(app, profileId).orEmpty()
        val params = SyncParams(
            reason = reason,
            engines = SyncEngineSelection.Some(requestedEngines),
            engineChoicesModel = EngineChoicesModel.Device,
            localEncryptionKeys = emptyMap(),
            authInfo = creds.authInfo,
            persistedState = persistedState,
            deviceSettings = creds.deviceSettings
        )
        return manager.sync(params)
    }

    fun trimMemory() {
        if (placesApi == null && tabsStore == null) return
        trimScope.launch {
            if (syncMutex.tryLock()) {
                try {
                    closeOpenStoresLocked()
                } finally {
                    syncMutex.unlock()
                }
            }
        }
    }

    internal suspend fun resetProfileState(context: Context, profileId: String) = withContext(Dispatchers.IO) {
        val app = context.applicationContext
        syncMutex.withLock {
            if (openProfileId == profileId) {
                runQuietly { syncManager?.disconnect() }
                closeOpenStoresLocked()
            }
            SyncStorage.deletePlacesDbFiles(app, profileId)
            SyncStorage.deleteTabsDbFiles(app, profileId)
            BookmarkManager.clearSyncMetadataForProfile(app, profileId)
            org.modafox.browser.passwords.PasswordRepository.resetSyncState(app, profileId)
        }
    }

    private fun ensurePlacesLocked(app: Context, profileId: String): PlacesApi {
        val existing = placesApi
        if (existing != null && openProfileId == profileId) return existing
        if (openProfileId != profileId) closeOpenStoresLocked()
        val dbFile = SyncStorage.placesDbFile(app, profileId)
        val created = PlacesApi(dbFile.absolutePath)
        placesApi = created
        openProfileId = profileId
        return created
    }

    private fun ensureTabsLocked(app: Context, profileId: String): TabsStore {
        val existing = tabsStore
        if (existing != null && openProfileId == profileId) return existing
        if (openProfileId != profileId) closeOpenStoresLocked()
        val dbFile = SyncStorage.tabsDbFile(app, profileId)
        val created = TabsStore(dbFile.absolutePath)
        tabsStore = created
        openProfileId = profileId
        return created
    }

    private fun ensureSyncManagerLocked(): SyncManager {
        syncManager?.let { return it }
        return SyncManager().also { syncManager = it }
    }

    private fun closeOpenStoresLocked() {
        runQuietly { placesApi?.close() }
        runQuietly { tabsStore?.close() }
        placesApi = null
        tabsStore = null
        openProfileId = null
    }
}
