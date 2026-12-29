package org.modafox.browser.sync

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.PowerManager
import android.util.Log
import android.util.LruCache
import androidx.core.net.toUri
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import mozilla.appservices.fxaclient.CloseTabsResult
import mozilla.appservices.fxaclient.DeviceCapability
import mozilla.appservices.fxaclient.DeviceConfig
import mozilla.appservices.fxaclient.FxaClient
import mozilla.appservices.fxaclient.FxaConfig
import mozilla.appservices.fxaclient.FxaEvent
import mozilla.appservices.fxaclient.FxaException
import mozilla.appservices.fxaclient.FxaServer
import mozilla.appservices.fxaclient.FxaState
import mozilla.appservices.fxaclient.IncomingDeviceCommand
import mozilla.appservices.fxaclient.contentUrl
import mozilla.appservices.sync15.DeviceType
import mozilla.appservices.syncmanager.DeviceSettings
import mozilla.appservices.syncmanager.SyncAuthInfo
import mozilla.appservices.syncmanager.SyncReason
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import org.modafox.browser.R
import org.modafox.browser.profiles.ActiveProfile
import org.modafox.browser.profiles.ProfileRepository
import org.modafox.browser.profiles.WebProfiles
import org.modafox.browser.tabs.TabSessionManager
import org.modafox.browser.util.runQuietly
import java.util.concurrent.ConcurrentHashMap

object SyncAccountManager {

    internal const val CLIENT_ID = "a2270f727f45f648"
    internal const val REDIRECT_URI = "urn:ietf:wg:oauth:2.0:oob:oauth-redirect-webchannel"
    internal const val WEBCHANNEL_ID = "account_updates"
    internal const val SCOPE_PROFILE = "profile"
    internal const val SCOPE_SYNC = "https://identity.mozilla.com/apps/oldsync"
    internal const val SCOPE_SESSION = "https://identity.mozilla.com/tokens/session"
    private const val SERVICE_SYNC = "sync"
    private const val ENTRYPOINT_SETTINGS = "modafox-settings"
    private const val ENTRYPOINT_PAIRING = "modafox-pairing"
    private const val MAX_AVATAR_BYTES = 2 * 1024 * 1024
    private const val MAX_AVATAR_DIMENSION_PX = 192
    private const val AVATAR_CACHE_ENTRIES = 8
    private const val ACCOUNT_REFRESH_TTL_MS = 10 * 60 * 1000L
    private const val BOOKMARKS_DEBOUNCE_MS = 10_000L
    private const val TABS_DEBOUNCE_MS = 15_000L
    private const val TABS_AUTO_SYNC_COOLDOWN_MS = 45_000L
    private const val BROWSING_DEBOUNCE_MS = 30_000L
    private const val BROWSING_AUTO_SYNC_COOLDOWN_MS = 3 * 60 * 1000L

    private val AUTH_SCOPES = listOf(SCOPE_PROFILE, SCOPE_SYNC, SCOPE_SESSION)
    private val PAIRING_OAUTH_PARAMS = listOf(
        "state", "scope", "code_challenge", "code_challenge_method", "keys_jwk"
    )
    private val SUPPORTED_ENGINES = listOf("bookmarks", "history", "tabs", "passwords", "creditcards", "addresses")
    private val DEVICE_CAPABILITIES = setOf(DeviceCapability.SEND_TAB, DeviceCapability.CLOSE_TABS)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutex = Mutex()

    private val _uiState = MutableStateFlow(SyncUiState())
    val uiState: StateFlow<SyncUiState> = _uiState.asStateFlow()

    private val _summaryRevision = MutableStateFlow(0L)
    val summaryRevision: StateFlow<Long> = _summaryRevision.asStateFlow()

    private val _remoteDeviceTabs = MutableStateFlow<Pair<String, List<SyncedDeviceTabs>>>("" to emptyList())
    val remoteDeviceTabs: StateFlow<Pair<String, List<SyncedDeviceTabs>>> = _remoteDeviceTabs.asStateFlow()

    private val _closeTabsCapableDeviceIds = MutableStateFlow<Pair<String, Set<String>>>("" to emptySet())
    val closeTabsCapableDeviceIds: StateFlow<Pair<String, Set<String>>> = _closeTabsCapableDeviceIds.asStateFlow()

    private val _lastTabsSyncedAtMs = MutableStateFlow(0L)
    val lastTabsSyncedAtMs: StateFlow<Long> = _lastTabsSyncedAtMs.asStateFlow()

    private val _isTabsSyncing = MutableStateFlow(false)
    val isTabsSyncing: StateFlow<Boolean> = _isTabsSyncing.asStateFlow()

    private val _fallbackReceivedTabs = MutableSharedFlow<List<ReceivedTabNotification>>(extraBufferCapacity = 4)
    val fallbackReceivedTabs: SharedFlow<List<ReceivedTabNotification>> = _fallbackReceivedTabs.asSharedFlow()

    private val _remoteTabsCloseRequests = MutableSharedFlow<RemoteTabsCloseRequest>(extraBufferCapacity = 8)
    val remoteTabsCloseRequests: SharedFlow<RemoteTabsCloseRequest> = _remoteTabsCloseRequests.asSharedFlow()

    private val pendingRemoteCloseUrlsByProfile = ConcurrentHashMap<String, MutableSet<String>>()

    private val avatarCache = object : LruCache<String, Bitmap>(AVATAR_CACHE_ENTRIES) {}
    private val pendingDebouncedEnginesByProfile = ConcurrentHashMap<String, MutableSet<String>>()
    private val debouncedSyncJobsByProfile = ConcurrentHashMap<String, Job>()
    private val lastAutoSyncAtMsByProfileEngine = ConcurrentHashMap<String, Long>()
    private val lastCommandPollAtMsByProfile = ConcurrentHashMap<String, Long>()
    private val lastAccountRefreshAtMsByProfile = ConcurrentHashMap<String, Long>()
    private val foregroundLock = Any()
    private var startedActivities = 0
    @Volatile private var appInForeground = false
    private var foregroundAppContext: Context? = null
    private var foregroundPollJob: Job? = null
    private var foregroundNetworkCallback: ConnectivityManager.NetworkCallback? = null
    @Volatile private var wasOfflineInForeground = false
    @Volatile private var cachedCurrentDeviceId: String? = null

    @Volatile private var loadedProfileId: String? = null
    private var fxaClient: FxaClient? = null
    private var currentFxaState: FxaState = FxaState.Uninitialized

    fun activeSummary(context: Context): SyncProfileSummary =
        SyncStorage.loadProfileSummary(context, ActiveProfile.id(context))

    fun isSyncedTabsAvailable(context: Context): Boolean {
        val profileId = ActiveProfile.id(context)
        if (isTemporaryProfile(context, profileId)) return false
        val summary = SyncStorage.loadProfileSummary(context, profileId)
        if (!summary.isSignedIn || summary.hasAuthIssues) return false
        return SyncStorage.loadSyncPreferences(context, profileId).tabsEnabled
    }

    fun isSendTabAvailable(context: Context): Boolean {
        val profileId = ActiveProfile.id(context)
        if (isTemporaryProfile(context, profileId)) return false
        val summary = SyncStorage.loadProfileSummary(context, profileId)
        if (!summary.isSignedIn || summary.hasAuthIssues) return false
        return SyncStorage.loadSyncPreferences(context, profileId).sendTabEnabled
    }

    fun isDeviceCommandsAvailable(context: Context): Boolean {
        val profileId = ActiveProfile.id(context)
        if (isTemporaryProfile(context, profileId)) return false
        val summary = SyncStorage.loadProfileSummary(context, profileId)
        if (!summary.isSignedIn || summary.hasAuthIssues) return false
        val prefs = SyncStorage.loadSyncPreferences(context, profileId)
        return prefs.sendTabEnabled || prefs.tabsEnabled
    }

    fun drainPendingRemoteCloseRequests(): List<RemoteTabsCloseRequest> {
        val drained = mutableListOf<RemoteTabsCloseRequest>()
        for (profileId in pendingRemoteCloseUrlsByProfile.keys.toList()) {
            val urls = pendingRemoteCloseUrlsByProfile.remove(profileId)?.toList().orEmpty()
            if (urls.isNotEmpty()) {
                drained += RemoteTabsCloseRequest(profileId = profileId, urls = urls)
            }
        }
        return drained
    }

    fun cachedRemoteTabs(context: Context): List<SyncedDeviceTabs> {
        val profileId = ActiveProfile.id(context)
        val (loadedFor, live) = _remoteDeviceTabs.value
        if (loadedFor == profileId && live.isNotEmpty()) return live
        val cached = SyncStorage.loadCachedRemoteTabs(context, profileId)
        if (loadedFor != profileId) {
            _remoteDeviceTabs.value = profileId to cached
        }
        return cached
    }

    internal fun updateRemoteDeviceTabs(profileId: String, tabs: List<SyncedDeviceTabs>) {
        if (loadedProfileId == null || loadedProfileId == profileId) {
            _remoteDeviceTabs.value = profileId to tabs
            _lastTabsSyncedAtMs.value = System.currentTimeMillis()
        }
    }

    internal fun setTabsSyncing(syncing: Boolean) {
        _isTabsSyncing.value = syncing
    }

    internal fun currentDeviceIdOrNull(profileId: String): String? =
        if (loadedProfileId == profileId) cachedCurrentDeviceId else null

    fun profileSummary(context: Context, profileId: String): SyncProfileSummary =
        SyncStorage.loadProfileSummary(context, profileId)

    fun effectiveContentOrigin(context: Context, profileId: String = ActiveProfile.id(context)): String {
        val server = buildFxaServer(SyncStorage.loadServerConfig(context, profileId))
        return server.contentUrl().trimEnd('/')
    }

    fun isTemporaryProfile(context: Context, profileId: String): Boolean {
        if (profileId == WebProfiles.DEFAULT_ID) return false
        return ProfileRepository.get(context, profileId)?.temporary == true
    }

    private data class ProfileMeta(
        val name: String,
        val color: Int,
        val isDefault: Boolean,
        val isTemporary: Boolean
    )

    private fun resolveProfileInfo(context: Context, profileId: String): ProfileMeta {
        if (profileId == WebProfiles.DEFAULT_ID) {
            return ProfileMeta(
                name = context.getString(R.string.profiles_default_name),
                color = ProfileRepository.defaultColor,
                isDefault = true,
                isTemporary = false
            )
        }
        val profile = ProfileRepository.get(context, profileId)
        val name = profile?.name?.takeIf { it.isNotBlank() }
            ?: context.getString(R.string.profiles_default_name)
        return ProfileMeta(
            name = name,
            color = profile?.color ?: ProfileRepository.defaultColor,
            isDefault = false,
            isTemporary = profile?.temporary == true
        )
    }

    private fun buildFxaServer(config: SyncServerConfig): FxaServer {
        val custom = config.customFxaUrl.trim().trimEnd('/')
        return if (custom.isNotEmpty()) FxaServer.Custom(custom) else FxaServer.Release
    }

    private fun buildFxaConfig(config: SyncServerConfig): FxaConfig {
        val tokenOverride = config.customTokenServerUrl.trim().trimEnd('/').takeIf { it.isNotEmpty() }
        return FxaConfig(
            server = buildFxaServer(config),
            clientId = CLIENT_ID,
            redirectUri = REDIRECT_URI,
            tokenServerUrlOverride = tokenOverride
        )
    }

    private fun deviceTypeFor(context: Context): DeviceType =
        if (context.resources.configuration.smallestScreenWidthDp >= 600) {
            DeviceType.TABLET
        } else {
            DeviceType.MOBILE
        }

    private fun deviceConfigFor(context: Context, profileId: String): DeviceConfig =
        DeviceConfig(
            name = SyncStorage.getDeviceName(context, profileId),
            deviceType = deviceTypeFor(context),
            capabilities = DEVICE_CAPABILITIES.toList()
        )

    private fun createPersistCallback(appContext: Context, profileId: String): FxaClient.PersistCallback =
        object : FxaClient.PersistCallback {
            override fun persist(data: String) {
                SyncStorage.saveFxaJson(appContext, profileId, data)
            }
        }

    fun notifyProfileChanged() {
        bumpSummaryRevision()
        foregroundAppContext?.let { refreshForegroundPolling(it) }
    }

    fun onActivityStarted(context: Context) {
        val app = context.applicationContext
        val becameForeground = synchronized(foregroundLock) {
            foregroundAppContext = app
            startedActivities++
            if (startedActivities == 1 && !appInForeground) {
                appInForeground = true
                true
            } else {
                false
            }
        }
        if (becameForeground) {
            refreshForegroundPolling(app)
        }
    }

    fun onActivityStopped(changingConfigurations: Boolean) {
        val becameBackground = synchronized(foregroundLock) {
            if (startedActivities > 0) startedActivities--
            if (startedActivities == 0 && !changingConfigurations && appInForeground) {
                appInForeground = false
                true
            } else {
                false
            }
        }
        if (becameBackground) {
            stopForegroundPolling()
        }
    }

    internal fun refreshForegroundPolling(context: Context) {
        val app = context.applicationContext
        synchronized(foregroundLock) {
            foregroundAppContext = app
            if (!appInForeground || !isDeviceCommandsAvailable(app)) {
                stopForegroundPollingLocked(app)
                return
            }
            if (foregroundPollJob?.isActive == true) return
            registerNetworkCallbackLocked(app)
            foregroundPollJob = scope.launch {
                var idlePolls = 0
                while (appInForeground && isDeviceCommandsAvailable(app)) {
                    val gotTabs = pollAndDeliverIncomingTabs(app, throttleMs = 5_000L)
                    idlePolls = if (gotTabs) 0 else (idlePolls + 1).coerceAtMost(12)
                    val intervalMs = when {
                        isPowerSaveMode(app) -> 60_000L
                        idlePolls >= 12 -> 45_000L
                        else -> 15_000L
                    }
                    delay(intervalMs)
                }
                synchronized(foregroundLock) {
                    if (!appInForeground || !isDeviceCommandsAvailable(app)) {
                        unregisterNetworkCallbackLocked(app)
                    }
                }
            }
        }
    }

    private fun stopForegroundPolling() {
        synchronized(foregroundLock) {
            stopForegroundPollingLocked(foregroundAppContext)
        }
    }

    private fun stopForegroundPollingLocked(app: Context?) {
        foregroundPollJob?.cancel()
        foregroundPollJob = null
        wasOfflineInForeground = false
        if (app != null) {
            unregisterNetworkCallbackLocked(app)
        }
    }

    private fun registerNetworkCallbackLocked(app: Context) {
        if (foregroundNetworkCallback != null) return
        val cm = app.getSystemService(ConnectivityManager::class.java) ?: return
        wasOfflineInForeground = !isNetworkAvailable(app, requireUnmetered = false)
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                if (wasOfflineInForeground && appInForeground) {
                    wasOfflineInForeground = false
                    scope.launch {
                        delay(1_000L)
                        if (appInForeground && isDeviceCommandsAvailable(app)) {
                            pollAndDeliverIncomingTabs(app, throttleMs = 2_000L)
                        }
                    }
                }
            }

            override fun onLost(network: Network) {
                if (!isNetworkAvailable(app, requireUnmetered = false)) {
                    wasOfflineInForeground = true
                }
            }
        }
        runQuietly {
            cm.registerDefaultNetworkCallback(callback)
            foregroundNetworkCallback = callback
        }
    }

    private fun unregisterNetworkCallbackLocked(app: Context) {
        val cb = foregroundNetworkCallback ?: return
        foregroundNetworkCallback = null
        val cm = app.getSystemService(ConnectivityManager::class.java) ?: return
        runQuietly { cm.unregisterNetworkCallback(cb) }
    }

    private suspend fun pollAndDeliverIncomingTabs(app: Context, throttleMs: Long): Boolean {
        val received = pollIncomingCommands(app, throttleMs = throttleMs)
        if (received.isEmpty()) return false
        val posted = SendTabNotifications.showReceivedTabs(app, received)
        if (!posted) {
            _fallbackReceivedTabs.tryEmit(received)
        }
        return true
    }

    private fun bumpSummaryRevision() {
        _summaryRevision.update { it + 1L }
    }

    suspend fun switchActiveProfile(context: Context, profileId: String) {
        val app = context.applicationContext
        ActiveProfile.set(app, profileId)
        bumpSummaryRevision()
        loadForProfile(app, ActiveProfile.id(app), forceRefresh = false)
        refreshForegroundPolling(app)
    }

    suspend fun loadForActiveProfile(context: Context, forceRefresh: Boolean = false) {
        val app = context.applicationContext
        val profileId = ActiveProfile.id(app)
        loadForProfile(app, profileId, forceRefresh)
    }

    suspend fun loadForProfile(context: Context, profileId: String, forceRefresh: Boolean = false) {
        val app = context.applicationContext
        val profileMeta = resolveProfileInfo(app, profileId)
        val serverConfig = SyncStorage.loadServerConfig(app, profileId)
        val syncPrefs = SyncStorage.loadSyncPreferences(app, profileId)
        val deviceName = SyncStorage.getDeviceName(app, profileId)
        val cachedSummary = SyncStorage.loadProfileSummary(app, profileId)
        val cachedProfile = SyncStorage.loadCachedProfile(app, profileId)
        val lastSyncedAt = SyncStorage.getLastSyncedAt(app, profileId)

        if (profileMeta.isTemporary) {
            mutex.withLock {
                if (loadedProfileId != profileId) {
                    closeClientLocked()
                    loadedProfileId = profileId
                    cachedCurrentDeviceId = null
                    currentFxaState = FxaState.Disconnected
                }
            }
            _remoteDeviceTabs.value = profileId to emptyList()
            _closeTabsCapableDeviceIds.value = profileId to emptySet()
            _uiState.value = SyncUiState(
                profileId = profileId,
                profileName = profileMeta.name,
                profileColor = profileMeta.color,
                isDefaultProfile = profileMeta.isDefault,
                isTemporaryProfile = true,
                connectionState = SyncConnectionState.SIGNED_OUT,
                deviceName = deviceName,
                serverConfig = serverConfig
            )
            return
        }

        val initialConnection = when {
            !cachedSummary.isSignedIn -> SyncConnectionState.SIGNED_OUT
            cachedSummary.hasAuthIssues -> SyncConnectionState.AUTH_ISSUES
            else -> SyncConnectionState.CONNECTED
        }

        _uiState.update { prev ->
            if (prev.profileId == profileId) {
                prev.copy(
                    profileName = profileMeta.name,
                    profileColor = profileMeta.color,
                    isDefaultProfile = profileMeta.isDefault,
                    isTemporaryProfile = false,
                    deviceName = deviceName,
                    serverConfig = serverConfig,
                    syncPreferences = syncPrefs,
                    lastSyncedAtMs = maxOf(prev.lastSyncedAtMs, lastSyncedAt)
                )
            } else {
                SyncUiState(
                    profileId = profileId,
                    profileName = profileMeta.name,
                    profileColor = profileMeta.color,
                    isDefaultProfile = profileMeta.isDefault,
                    isTemporaryProfile = false,
                    connectionState = initialConnection,
                    accountProfile = cachedProfile,
                    deviceName = deviceName,
                    serverConfig = serverConfig,
                    syncPreferences = syncPrefs,
                    lastRefreshedAtMs = cachedSummary.lastRefreshedAtMs,
                    lastSyncedAtMs = lastSyncedAt
                )
            }
        }
        _remoteDeviceTabs.value = profileId to SyncStorage.loadCachedRemoteTabs(app, profileId)

        withContext(Dispatchers.IO) {
            mutex.withLock {
                SyncViaductClient.ensureInitialized()
                val needsInit = loadedProfileId != profileId || fxaClient == null
                if (needsInit) {
                    closeClientLocked()
                    loadedProfileId = profileId
                    val savedJson = SyncStorage.loadFxaJson(app, profileId)
                    val persist = createPersistCallback(app, profileId)
                    val client = if (savedJson != null) {
                        runCatching { FxaClient.fromJSONString(savedJson, persist) }
                            .getOrElse { FxaClient(buildFxaConfig(serverConfig), persist) }
                    } else {
                        FxaClient(buildFxaConfig(serverConfig), persist)
                    }
                    fxaClient = client
                    currentFxaState = runCatching {
                        client.processEvent(FxaEvent.Initialize(deviceConfigFor(app, profileId)))
                    }.getOrElse {
                        FxaState.Disconnected
                    }
                }

                val client = fxaClient ?: return@withLock
                val state = currentFxaState
                val mappedState = mapState(state)
                _uiState.update { it.copy(connectionState = mappedState, errorMessage = null) }

                val lastRefreshMs = lastAccountRefreshAtMsByProfile[profileId] ?: 0L
                val isStale = System.currentTimeMillis() - lastRefreshMs > ACCOUNT_REFRESH_TTL_MS
                val shouldRefresh = when (state) {
                    is FxaState.Connected -> forceRefresh || needsInit || isStale || _uiState.value.devices.isEmpty()
                    is FxaState.AuthIssues -> forceRefresh
                    else -> false
                }
                if (shouldRefresh) {
                    refreshLocked(app, profileId, client, ignoreCache = forceRefresh)
                }
            }
        }
    }

    suspend fun beginEmailSignIn(context: Context): Result<String> = withContext(Dispatchers.IO) {
        val app = context.applicationContext
        val profileId = ActiveProfile.id(app)
        if (isTemporaryProfile(app, profileId)) {
            return@withContext Result.failure(IllegalStateException(app.getString(R.string.sync_temp_profile_unsupported)))
        }
        loadForProfile(app, profileId, forceRefresh = false)
        mutex.withLock {
            val client = ensureClientLocked(app, profileId)
            runCatching {
                _uiState.update { it.copy(isBusy = true, errorMessage = null) }
                val nextState = client.processEvent(
                    FxaEvent.BeginOAuthFlow(
                        service = SERVICE_SYNC,
                        scopes = AUTH_SCOPES,
                        entrypoint = ENTRYPOINT_SETTINGS
                    )
                )
                currentFxaState = nextState
                val auth = nextState as? FxaState.Authenticating
                    ?: throw IllegalStateException("Unexpected FxA state: $nextState")
                _uiState.update { it.copy(connectionState = SyncConnectionState.SIGNING_IN, isBusy = false) }
                auth.oauthUrl
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        connectionState = mapState(currentFxaState),
                        errorMessage = formatError(app, err)
                    )
                }
            }
        }
    }

    suspend fun beginQrPairing(context: Context, scannedUrl: String): Result<String> = withContext(Dispatchers.IO) {
        val app = context.applicationContext
        val profileId = ActiveProfile.id(app)
        if (isTemporaryProfile(app, profileId)) {
            return@withContext Result.failure(IllegalStateException(app.getString(R.string.sync_temp_profile_unsupported)))
        }
        val trimmed = scannedUrl.trim()
        val parsed = trimmed.toHttpUrlOrNull()
        if (parsed == null || (!trimmed.contains("/pair") && !trimmed.contains("channel_id="))) {
            return@withContext Result.failure(IllegalArgumentException(app.getString(R.string.sync_qr_invalid_code)))
        }

        loadForProfile(app, profileId, forceRefresh = false)
        mutex.withLock {
            val client = ensureClientLocked(app, profileId)
            runCatching {
                _uiState.update { it.copy(isBusy = true, errorMessage = null) }
                val nextState = client.processEvent(
                    FxaEvent.BeginPairingFlow(
                        pairingUrl = trimmed,
                        service = SERVICE_SYNC,
                        scopes = AUTH_SCOPES,
                        entrypoint = ENTRYPOINT_PAIRING
                    )
                )
                currentFxaState = nextState
                val auth = nextState as? FxaState.Authenticating
                    ?: throw IllegalStateException("Unexpected FxA pairing state: $nextState")
                _uiState.update { it.copy(connectionState = SyncConnectionState.SIGNING_IN, isBusy = false) }
                auth.oauthUrl
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        connectionState = mapState(currentFxaState),
                        errorMessage = formatError(app, err)
                    )
                }
            }
        }
    }

    suspend fun completeOAuthFlow(context: Context, code: String, state: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            val app = context.applicationContext
            val profileId = loadedProfileId ?: ActiveProfile.id(app)
            mutex.withLock {
                val client = fxaClient
                    ?: return@withLock Result.failure(IllegalStateException("FxA client not initialized"))
                runCatching {
                    _uiState.update { it.copy(isBusy = true, errorMessage = null) }
                    val nextState = client.processEvent(FxaEvent.CompleteOAuthFlow(code = code, state = state))
                    currentFxaState = nextState
                    val mapped = mapState(nextState)
                    _uiState.update { it.copy(connectionState = mapped) }
                    if (nextState is FxaState.Connected) {
                        val desiredName = SyncStorage.getDeviceName(app, profileId)
                        runQuietly {
                            client.initializeDevice(desiredName, deviceTypeFor(app), DEVICE_CAPABILITIES)
                        }
                        runQuietly { client.ensureCapabilities(DEVICE_CAPABILITIES) }
                        runQuietly { client.setDeviceDisplayName(desiredName) }
                        refreshLocked(app, profileId, client, ignoreCache = true)
                        SyncWorker.reschedule(app, profileId)
                        refreshForegroundPolling(app)
                    } else {
                        _uiState.update { it.copy(isBusy = false) }
                    }
                    Unit
                }.onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            connectionState = mapState(currentFxaState),
                            errorMessage = formatError(app, err)
                        )
                    }
                }
            }
        }

    fun cancelAuthFlow() {
        scope.launch {
            mutex.withLock {
                val client = fxaClient ?: return@withLock
                if (currentFxaState is FxaState.Authenticating) {
                    currentFxaState = runCatching {
                        client.processEvent(FxaEvent.CancelOAuthFlow)
                    }.getOrDefault(FxaState.Disconnected)
                    _uiState.update {
                        it.copy(
                            connectionState = mapState(currentFxaState),
                            isBusy = false
                        )
                    }
                }
            }
        }
    }

    suspend fun handleWebChannelMessage(
        context: Context,
        rawMessage: JSONObject,
        onAuthCompleted: () -> Unit,
        onAuthFailed: (String) -> Unit
    ): JSONObject? = withContext(Dispatchers.IO) {
        val app = context.applicationContext
        val payload = rawMessage.optJSONObject("message") ?: return@withContext null
        val command = payload.optString("command", "")
        val messageId = payload.optString("messageId", "")

        when (command) {
            "fxaccounts:fxa_status" -> {
                val signedInJson = mutex.withLock {
                    runCatching { fxaClient?.getSignedInUserForWebChannel() }.getOrNull()
                }
                buildStatusResponse(messageId, signedInJson)
            }

            "fxaccounts:can_link_account" -> {
                val data = payload.optJSONObject("data")
                val ok = mutex.withLock {
                    val existing = _uiState.value.accountProfile
                    if (existing == null || currentFxaState !is FxaState.Connected) {
                        true
                    } else {
                        val uid = data?.optString("uid", "").orEmpty()
                        val email = data?.optString("email", "").orEmpty()
                        when {
                            uid.isNotEmpty() -> uid == existing.uid
                            email.isNotEmpty() -> email.equals(existing.email, ignoreCase = true)
                            else -> true
                        }
                    }
                }
                webChannelResponse(
                    command = "fxaccounts:can_link_account",
                    messageId = messageId,
                    data = JSONObject().put("ok", ok)
                )
            }

            "fxaccounts:login" -> {
                val dataStr = payload.optJSONObject("data")?.toString()
                if (dataStr != null) {
                    mutex.withLock {
                        runQuietly { fxaClient?.handleWebChannelLogin(dataStr) }
                    }
                }
                null
            }

            "fxaccounts:change_password" -> {
                val dataStr = payload.optJSONObject("data")?.toString()
                if (dataStr != null) {
                    mutex.withLock {
                        runQuietly { fxaClient?.handleWebChannelPasswordChange(dataStr) }
                    }
                }
                null
            }

            "fxaccounts:pair_oauth_start" -> {
                val profileId = loadedProfileId ?: ActiveProfile.id(app)
                val authUrl = mutex.withLock {
                    val client = ensureClientLocked(app, profileId)
                    runCatching {
                        val next = client.processEvent(
                            FxaEvent.BeginOAuthFlow(
                                service = SERVICE_SYNC,
                                scopes = AUTH_SCOPES,
                                entrypoint = ENTRYPOINT_PAIRING
                            )
                        )
                        currentFxaState = next
                        (next as? FxaState.Authenticating)?.oauthUrl
                    }.getOrNull()
                }
                val params = authUrl?.let(::extractPairingOAuthParams)
                if (params != null) {
                    webChannelResponse("fxaccounts:pair_oauth_start", messageId, params)
                } else {
                    webChannelResponse(
                        "fxaccounts:pair_oauth_start",
                        messageId,
                        JSONObject().put("error", JSONObject().put("message", "Failed to start pairing OAuth flow"))
                    )
                }
            }

            "fxaccounts:oauth_login" -> {
                val data = payload.optJSONObject("data")
                val code = data?.optString("code", "").orEmpty()
                val state = data?.optString("state", "").orEmpty()
                if (code.isNotEmpty() && state.isNotEmpty()) {
                    val result = completeOAuthFlow(app, code, state)
                    if (result.isSuccess) {
                        onAuthCompleted()
                    } else {
                        onAuthFailed(result.exceptionOrNull()?.message ?: app.getString(R.string.sync_error_generic))
                    }
                } else {
                    onAuthFailed(app.getString(R.string.sync_error_generic))
                }
                null
            }

            "fxaccounts:sync_preferences" -> {
                val connected = currentFxaState is FxaState.Connected
                JSONObject()
                    .put("id", WEBCHANNEL_ID)
                    .put("message", JSONObject().put("data", JSONObject().put("ok", connected)))
            }

            "fxaccounts:logout", "fxaccounts:delete" -> {
                val profileId = loadedProfileId ?: ActiveProfile.id(app)
                signOut(app, profileId)
                null
            }

            else -> {
                JSONObject()
                    .put("id", WEBCHANNEL_ID)
                    .put(
                        "message",
                        JSONObject().put(
                            "data",
                            JSONObject().put("error", "Unrecognized FxAccountsWebChannel command: $command")
                        )
                    )
            }
        }
    }

    suspend fun refreshAccount(context: Context): Result<Unit> = withContext(Dispatchers.IO) {
        val app = context.applicationContext
        val profileId = ActiveProfile.id(app)
        loadForProfile(app, profileId, forceRefresh = false)
        mutex.withLock {
            val client = fxaClient ?: return@withLock Result.failure(IllegalStateException("Not signed in"))
            runCatching {
                refreshLocked(app, profileId, client, ignoreCache = true)
            }.onFailure { err ->
                _uiState.update { it.copy(isBusy = false, errorMessage = formatError(app, err)) }
            }
        }
    }

    fun scheduleDebouncedSync(context: Context, engine: String) {
        val app = context.applicationContext
        val profileId = ActiveProfile.id(app)
        if (isTemporaryProfile(app, profileId)) return
        val summary = SyncStorage.loadProfileSummary(app, profileId)
        if (!summary.isSignedIn || summary.hasAuthIssues) return
        val prefs = SyncStorage.loadSyncPreferences(app, profileId)
        if (prefs.frequency == SyncFrequency.MANUAL) return
        if (engine !in prefs.enabledEngines()) return
        if (isPowerSaveMode(app)) return

        val engineSet = pendingDebouncedEnginesByProfile.computeIfAbsent(profileId) {
            ConcurrentHashMap.newKeySet()
        }
        engineSet.add(engine)

        val now = System.currentTimeMillis()
        val hasFastEngine = "bookmarks" in engineSet ||
            "passwords" in engineSet ||
            "creditcards" in engineSet ||
            "addresses" in engineSet
        val hasTabsOnly = !hasFastEngine && engineSet.size == 1 && "tabs" in engineSet
        val delayMs = when {
            hasFastEngine -> BOOKMARKS_DEBOUNCE_MS
            hasTabsOnly -> {
                val lastAt = lastAutoSyncAtMsByProfileEngine["$profileId:tabs"] ?: 0L
                val remaining = (TABS_AUTO_SYNC_COOLDOWN_MS - (now - lastAt)).coerceAtLeast(0L)
                maxOf(TABS_DEBOUNCE_MS, remaining)
            }
            else -> {
                val remainingCooldown = engineSet.maxOfOrNull { eng ->
                    val cooldown = if (eng == "tabs") TABS_AUTO_SYNC_COOLDOWN_MS else BROWSING_AUTO_SYNC_COOLDOWN_MS
                    val lastAt = lastAutoSyncAtMsByProfileEngine["$profileId:$eng"] ?: 0L
                    (cooldown - (now - lastAt)).coerceAtLeast(0L)
                } ?: 0L
                maxOf(BROWSING_DEBOUNCE_MS, remainingCooldown)
            }
        }

        synchronized(debouncedSyncJobsByProfile) {
            debouncedSyncJobsByProfile[profileId]?.cancel()
            debouncedSyncJobsByProfile[profileId] = scope.launch {
                delay(delayMs)
                val latestPrefs = SyncStorage.loadSyncPreferences(app, profileId)
                if (latestPrefs.frequency == SyncFrequency.MANUAL || isPowerSaveMode(app)) {
                    return@launch
                }
                if (!isNetworkAvailable(app, requireUnmetered = latestPrefs.wifiOnly)) {
                    return@launch
                }
                val enginesToSync = pendingDebouncedEnginesByProfile.remove(profileId)?.toList().orEmpty()
                if (enginesToSync.isNotEmpty()) {
                    val syncedAt = System.currentTimeMillis()
                    enginesToSync.forEach { eng ->
                        lastAutoSyncAtMsByProfileEngine["$profileId:$eng"] = syncedAt
                    }
                    SyncEngine.syncProfile(
                        context = app,
                        profileId = profileId,
                        reason = SyncReason.SCHEDULED,
                        onlyEngines = enginesToSync
                    )
                }
            }
        }
    }

    suspend fun syncNow(
        context: Context,
        reason: SyncReason = SyncReason.USER,
        onlyEngines: List<String>? = null
    ): SyncRunOutcome {
        val app = context.applicationContext
        val profileId = ActiveProfile.id(app)
        if (onlyEngines == null) {
            loadForProfile(app, profileId, forceRefresh = false)
        }
        val outcome = SyncEngine.syncProfile(app, profileId, reason, onlyEngines)
        if (onlyEngines == null && !outcome.authError) {
            refreshAccount(app)
        }
        return outcome
    }

    fun updateSyncPreferences(context: Context, prefs: SyncPreferences) {
        val app = context.applicationContext
        val profileId = ActiveProfile.id(app)
        SyncStorage.saveSyncPreferences(app, profileId, prefs)
        _uiState.update {
            if (it.profileId == profileId) it.copy(syncPreferences = prefs) else it
        }
        SyncWorker.reschedule(app, profileId)
        refreshForegroundPolling(app)
    }

    internal suspend fun obtainSyncCredentials(
        context: Context,
        profileId: String,
        enabledEngines: List<String>,
        clearTokenCache: Boolean
    ): SyncAuthCredentials? = withContext(Dispatchers.IO) {
        val app = context.applicationContext
        mutex.withLock {
            val client = ensureClientLocked(app, profileId)
            if (currentFxaState !is FxaState.Connected) return@withLock null
            runCatching {
                if (clearTokenCache) client.clearAccessTokenCache()
                val tokenInfo = client.getAccessToken(SCOPE_SYNC, false)
                val scopedKey = tokenInfo.key ?: return@runCatching null
                val tokenServerUrl = client.getTokenServerEndpointURL()
                val deviceId = client.getCurrentDeviceId()
                cachedCurrentDeviceId = deviceId
                val deviceName = SyncStorage.getDeviceName(app, profileId)
                SyncAuthCredentials(
                    authInfo = SyncAuthInfo(
                        kid = scopedKey.kid,
                        fxaAccessToken = tokenInfo.token,
                        syncKey = scopedKey.k,
                        tokenserverUrl = tokenServerUrl
                    ),
                    deviceSettings = DeviceSettings(
                        fxaDeviceId = deviceId,
                        name = deviceName,
                        kind = deviceTypeFor(app),
                        enabledEngines = enabledEngines
                    )
                )
            }.onFailure { err ->
                if (err is FxaException.Authentication) {
                    currentFxaState = FxaState.AuthIssues
                }
            }.getOrNull()
        }
    }

    internal suspend fun markSyncAuthIssues(context: Context, profileId: String) = withContext(Dispatchers.IO) {
        val app = context.applicationContext
        mutex.withLock {
            if (loadedProfileId == profileId) {
                currentFxaState = FxaState.AuthIssues
            }
            val cached = SyncStorage.loadCachedProfile(app, profileId)
            SyncStorage.saveProfileCache(app, profileId, cached, hasAuthIssues = true, refreshedAtMs = System.currentTimeMillis())
            bumpSummaryRevision()
            if (_uiState.value.profileId == profileId) {
                _uiState.update { it.copy(connectionState = SyncConnectionState.AUTH_ISSUES) }
            }
        }
    }

    internal fun setSyncingState(
        profileId: String,
        isSyncing: Boolean,
        lastSyncedAtMs: Long? = null,
        errorMessage: String? = null
    ) {
        if (lastSyncedAtMs != null) bumpSummaryRevision()
        _uiState.update { state ->
            if (state.profileId != profileId) return@update state
            state.copy(
                isSyncing = isSyncing,
                lastSyncedAtMs = lastSyncedAtMs ?: state.lastSyncedAtMs,
                errorMessage = if (isSyncing) null else errorMessage
            )
        }
    }

    suspend fun sendTabToDevice(
        context: Context,
        targetDeviceId: String,
        title: String,
        url: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val app = context.applicationContext
        val profileId = ActiveProfile.id(app)
        loadForProfile(app, profileId, forceRefresh = false)
        mutex.withLock {
            val client = fxaClient ?: return@withLock Result.failure(IllegalStateException("Not signed in"))
            if (currentFxaState !is FxaState.Connected) {
                return@withLock Result.failure(IllegalStateException(app.getString(R.string.sync_error_auth)))
            }
            runCatching {
                client.sendSingleTab(
                    targetDeviceId = targetDeviceId,
                    title = title.ifBlank { url },
                    url = url,
                    isPrivate = false
                )
                Unit
            }.onFailure { err ->
                if (err is FxaException.Authentication) {
                    currentFxaState = FxaState.AuthIssues
                }
            }
        }
    }

    suspend fun closeRemoteTab(
        context: Context,
        targetDeviceId: String,
        url: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val app = context.applicationContext
        val profileId = ActiveProfile.id(app)
        loadForProfile(app, profileId, forceRefresh = false)
        mutex.withLock {
            val client = fxaClient ?: return@withLock Result.failure(IllegalStateException("Not signed in"))
            if (currentFxaState !is FxaState.Connected) {
                return@withLock Result.failure(IllegalStateException(app.getString(R.string.sync_error_auth)))
            }
            runCatching {
                when (client.closeTabs(targetDeviceId, listOf(url))) {
                    is CloseTabsResult.Ok -> {
                        val (loadedProfile, currentDevices) = _remoteDeviceTabs.value
                        val base = if (loadedProfile == profileId) {
                            currentDevices
                        } else {
                            SyncStorage.loadCachedRemoteTabs(app, profileId)
                        }
                        val updated = removeRemoteTab(base, targetDeviceId, url)
                        SyncStorage.saveCachedRemoteTabs(app, profileId, updated)
                        _remoteDeviceTabs.value = profileId to updated
                        Unit
                    }
                    is CloseTabsResult.TabsNotClosed -> {
                        throw IllegalStateException("Remote device did not accept close tab command")
                    }
                }
            }.onFailure { err ->
                if (err is FxaException.Authentication) {
                    currentFxaState = FxaState.AuthIssues
                }
            }
        }
    }

    suspend fun pollIncomingCommands(
        context: Context,
        profileId: String = ActiveProfile.id(context),
        throttleMs: Long = 0L
    ): List<ReceivedTabNotification> = withContext(Dispatchers.IO) {
        val app = context.applicationContext
        if (isTemporaryProfile(app, profileId)) return@withContext emptyList()
        val summary = SyncStorage.loadProfileSummary(app, profileId)
        if (!summary.isSignedIn || summary.hasAuthIssues) return@withContext emptyList()
        val prefs = SyncStorage.loadSyncPreferences(app, profileId)
        if (!prefs.sendTabEnabled && !prefs.tabsEnabled) return@withContext emptyList()
        if (!isNetworkAvailable(app, requireUnmetered = false)) return@withContext emptyList()

        val now = System.currentTimeMillis()
        val lastPoll = lastCommandPollAtMsByProfile[profileId] ?: 0L
        if (throttleMs > 0L && now - lastPoll < throttleMs) {
            return@withContext emptyList()
        }
        lastCommandPollAtMsByProfile[profileId] = now

        val urlsToClose = mutableListOf<String>()
        val receivedTabs = mutex.withLock {
            val client = ensureClientLocked(app, profileId)
            if (currentFxaState !is FxaState.Connected) return@withLock emptyList()
            val commands = runCatching { client.pollDeviceCommands() }
                .onFailure { Log.w("ModaFoxSync", "pollDeviceCommands failed: ${it.message}") }
                .getOrDefault(emptyArray())
            if (commands.isNotEmpty()) {
                runQuietly { SyncStorage.saveFxaJson(app, profileId, client.toJSONString()) }
            }
            buildList {
                for (cmd in commands) {
                    when (cmd) {
                        is IncomingDeviceCommand.TabReceived -> if (prefs.sendTabEnabled) {
                            val senderName = cmd.sender?.displayName?.takeIf { it.isNotBlank() }
                            for (entry in cmd.payload.entries) {
                                val url = entry.url.trim()
                                if (isSyncableWebUrl(url)) {
                                    add(
                                        ReceivedTabNotification(
                                            senderName = senderName,
                                            title = entry.title.trim().ifBlank { url },
                                            url = url
                                        )
                                    )
                                }
                            }
                        }
                        is IncomingDeviceCommand.TabsClosed -> if (prefs.tabsEnabled) {
                            for (rawUrl in cmd.payload.urls) {
                                val url = rawUrl.trim()
                                if (isSyncableWebUrl(url)) {
                                    urlsToClose.add(url)
                                }
                            }
                        }
                    }
                }
            }
        }

        if (urlsToClose.isNotEmpty()) {
            val distinctUrls = urlsToClose.distinct()
            val bucket = pendingRemoteCloseUrlsByProfile.computeIfAbsent(profileId) {
                java.util.Collections.synchronizedSet(linkedSetOf())
            }
            bucket.addAll(distinctUrls)
            _remoteTabsCloseRequests.tryEmit(RemoteTabsCloseRequest(profileId = profileId, urls = distinctUrls))
            if (!appInForeground) {
                val removed = TabSessionManager.removeSavedTabsByUrl(app, profileId, distinctUrls.toSet())
                if (removed > 0) {
                    scheduleDebouncedSync(app, "tabs")
                }
            }
        }
        receivedTabs
    }

    suspend fun fetchSendTabTargets(context: Context, forceRefresh: Boolean = false): List<SyncDeviceInfo> {
        val app = context.applicationContext
        val profileId = ActiveProfile.id(app)
        loadForProfile(app, profileId, forceRefresh = forceRefresh)
        return _uiState.value.devices.filter { !it.isCurrentDevice && it.supportsSendTab }
    }

    suspend fun renameDevice(context: Context, newName: String): Result<Unit> = withContext(Dispatchers.IO) {
        val app = context.applicationContext
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Empty device name"))
        }
        val profileId = ActiveProfile.id(app)
        SyncStorage.setDeviceName(app, profileId, trimmed)
        _uiState.update { it.copy(deviceName = trimmed) }

        mutex.withLock {
            val client = fxaClient
            if (client == null || currentFxaState !is FxaState.Connected) {
                return@withLock Result.success(Unit)
            }
            runCatching {
                _uiState.update { it.copy(isBusy = true, errorMessage = null) }
                client.setDeviceDisplayName(trimmed)
                refreshLocked(app, profileId, client, ignoreCache = true)
            }.onFailure { err ->
                _uiState.update { it.copy(isBusy = false, errorMessage = formatError(app, err)) }
            }
        }
    }

    suspend fun manageAccountUrl(context: Context): String? = withContext(Dispatchers.IO) {
        mutex.withLock {
            runCatching { fxaClient?.getManageAccountURL(ENTRYPOINT_SETTINGS) }.getOrNull()
        }
    }

    suspend fun manageDevicesUrl(context: Context): String? = withContext(Dispatchers.IO) {
        mutex.withLock {
            runCatching { fxaClient?.getManageDevicesURL(ENTRYPOINT_SETTINGS) }.getOrNull()
                ?: runCatching { fxaClient?.getManageAccountURL(ENTRYPOINT_SETTINGS) }.getOrNull()
        }
    }

    suspend fun updateServerConfig(context: Context, config: SyncServerConfig): Result<Unit> =
        withContext(Dispatchers.IO) {
            val app = context.applicationContext
            val profileId = ActiveProfile.id(app)
            val normalized = SyncServerConfig(
                customFxaUrl = config.customFxaUrl.trim().trimEnd('/'),
                customTokenServerUrl = config.customTokenServerUrl.trim().trimEnd('/')
            )
            if (normalized.customFxaUrl.isNotEmpty() && normalized.customFxaUrl.toHttpUrlOrNull() == null) {
                return@withContext Result.failure(IllegalArgumentException(app.getString(R.string.sync_custom_server_invalid_url)))
            }
            if (normalized.customTokenServerUrl.isNotEmpty() && normalized.customTokenServerUrl.toHttpUrlOrNull() == null) {
                return@withContext Result.failure(IllegalArgumentException(app.getString(R.string.sync_custom_server_invalid_url)))
            }
            SyncStorage.saveServerConfig(app, profileId, normalized)
            mutex.withLock {
                if (currentFxaState !is FxaState.Connected) {
                    closeClientLocked()
                    loadedProfileId = null
                    currentFxaState = FxaState.Uninitialized
                }
            }
            _uiState.update { it.copy(serverConfig = normalized, errorMessage = null) }
            Result.success(Unit)
        }

    suspend fun signOut(context: Context, profileId: String = ActiveProfile.id(context)) =
        withContext(Dispatchers.IO) {
            val app = context.applicationContext
            mutex.withLock {
                _uiState.update { it.copy(isBusy = true, errorMessage = null) }
                if (loadedProfileId == profileId) {
                    val client = fxaClient
                    if (client != null) {
                        runQuietly { client.processEvent(FxaEvent.Disconnect) }
                        closeClientLocked()
                    }
                    currentFxaState = FxaState.Disconnected
                    loadedProfileId = null
                } else {
                    val savedJson = SyncStorage.loadFxaJson(app, profileId)
                    if (savedJson != null) {
                        SyncViaductClient.ensureInitialized()
                        runQuietly {
                            FxaClient.fromJSONString(savedJson).use { tempClient ->
                                tempClient.processEvent(FxaEvent.Disconnect)
                            }
                        }
                    }
                }
                SyncStorage.clearFxaJson(app, profileId)
                SyncEngine.resetProfileState(app, profileId)
                SyncWorker.reschedule(app, profileId)
                pendingDebouncedEnginesByProfile.remove(profileId)
                synchronized(debouncedSyncJobsByProfile) {
                    debouncedSyncJobsByProfile.remove(profileId)?.cancel()
                }
                lastAccountRefreshAtMsByProfile.remove(profileId)
                lastCommandPollAtMsByProfile.remove(profileId)
                lastAutoSyncAtMsByProfileEngine.keys.removeIf { it.startsWith("$profileId:") }
                pendingRemoteCloseUrlsByProfile.remove(profileId)
                cachedCurrentDeviceId = null
                _remoteDeviceTabs.value = "" to emptyList()
                _closeTabsCapableDeviceIds.value = "" to emptySet()
                _lastTabsSyncedAtMs.value = 0L
                bumpSummaryRevision()
                refreshForegroundPolling(app)
                if (_uiState.value.profileId == profileId) {
                    _uiState.update {
                        it.copy(
                            connectionState = SyncConnectionState.SIGNED_OUT,
                            accountProfile = null,
                            devices = emptyList(),
                            lastRefreshedAtMs = 0L,
                            lastSyncedAtMs = 0L,
                            isBusy = false,
                            isSyncing = false,
                            errorMessage = null
                        )
                    }
                }
            }
        }

    fun forgetProfile(context: Context, profileId: String) {
        val app = context.applicationContext
        scope.launch {
            signOut(app, profileId)
            SyncStorage.clearProfile(app, profileId)
            bumpSummaryRevision()
        }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun trimMemory() {
        synchronized(avatarCache) { avatarCache.evictAll() }
    }

    fun cachedAvatarBitmap(url: String?): Bitmap? =
        url?.takeIf { it.isNotBlank() }?.let { synchronized(avatarCache) { avatarCache.get(it) } }

    suspend fun fetchAvatarBitmap(context: Context, url: String?): Bitmap? {
        if (url.isNullOrBlank()) return null
        cachedAvatarBitmap(url)?.let { return it }
        val app = context.applicationContext
        return withContext(Dispatchers.IO) {
            val cacheFile = runCatching { SyncStorage.avatarCacheFile(app, url) }.getOrNull()
            if (cacheFile != null && cacheFile.isFile && cacheFile.length() in 1..MAX_AVATAR_BYTES) {
                val decoded = runCatching { decodeSampledBitmapFile(cacheFile.absolutePath) }.getOrNull()
                if (decoded != null) {
                    synchronized(avatarCache) { avatarCache.put(url, decoded) }
                    return@withContext decoded
                }
            }
            runCatching {
                val request = Request.Builder().url(url).get().build()
                SyncViaductClient.okHttpClient().newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@runCatching null
                    val body = response.body
                    val len = body.contentLength()
                    if (len > MAX_AVATAR_BYTES) return@runCatching null
                    val bytes = body.bytes()
                    if (bytes.size > MAX_AVATAR_BYTES) return@runCatching null
                    decodeSampledBitmapBytes(bytes)?.also { bmp ->
                        synchronized(avatarCache) { avatarCache.put(url, bmp) }
                        if (cacheFile != null) {
                            runQuietly { cacheFile.writeBytes(bytes) }
                        }
                    }
                }
            }.getOrNull()
        }
    }

    private fun decodeSampledBitmapFile(path: String): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        val opts = BitmapFactory.Options().apply {
            inSampleSize = computeSampleSize(bounds.outWidth, bounds.outHeight, MAX_AVATAR_DIMENSION_PX)
        }
        return BitmapFactory.decodeFile(path, opts)
    }

    private fun decodeSampledBitmapBytes(bytes: ByteArray): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        val opts = BitmapFactory.Options().apply {
            inSampleSize = computeSampleSize(bounds.outWidth, bounds.outHeight, MAX_AVATAR_DIMENSION_PX)
        }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
    }

    private fun computeSampleSize(width: Int, height: Int, maxDim: Int): Int {
        if (width <= 0 || height <= 0) return 1
        var sample = 1
        while ((width / sample) > maxDim * 2 || (height / sample) > maxDim * 2) {
            sample *= 2
        }
        return sample
    }

    internal fun isPowerSaveMode(context: Context): Boolean =
        runCatching { context.getSystemService(PowerManager::class.java)?.isPowerSaveMode == true }
            .getOrDefault(false)

    internal fun isNetworkAvailable(context: Context, requireUnmetered: Boolean): Boolean {
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return true
        val active = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(active) ?: return false
        if (!caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) return false
        if (requireUnmetered && !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)) {
            return false
        }
        return true
    }

    private fun ensureClientLocked(app: Context, profileId: String): FxaClient {
        fxaClient?.let {
            if (loadedProfileId == profileId) return it
        }
        closeClientLocked()
        SyncViaductClient.ensureInitialized()
        loadedProfileId = profileId
        val config = SyncStorage.loadServerConfig(app, profileId)
        val persist = createPersistCallback(app, profileId)
        val savedJson = SyncStorage.loadFxaJson(app, profileId)
        val client = if (savedJson != null) {
            runCatching { FxaClient.fromJSONString(savedJson, persist) }
                .getOrElse { FxaClient(buildFxaConfig(config), persist) }
        } else {
            FxaClient(buildFxaConfig(config), persist)
        }
        fxaClient = client
        currentFxaState = runCatching {
            client.processEvent(FxaEvent.Initialize(deviceConfigFor(app, profileId)))
        }.getOrDefault(FxaState.Disconnected)
        return client
    }

    private fun closeClientLocked() {
        runQuietly { fxaClient?.close() }
        fxaClient = null
    }

    private fun refreshLocked(app: Context, profileId: String, client: FxaClient, ignoreCache: Boolean) {
        _uiState.update { it.copy(isBusy = true, errorMessage = null) }
        val authState = runCatching {
            client.processEvent(FxaEvent.CheckAuthorizationStatus)
        }.getOrElse { currentFxaState }
        currentFxaState = authState

        val hasAuthIssues = authState is FxaState.AuthIssues
        var profile = _uiState.value.accountProfile
        var devices = _uiState.value.devices
        var errorMessage: String? = null

        if (authState is FxaState.Connected) {
            runCatching {
                val p = client.getProfile(ignoreCache)
                profile = SyncAccountProfile(
                    uid = p.uid,
                    email = p.email,
                    displayName = p.displayName?.takeIf { it.isNotBlank() },
                    avatarUrl = p.avatar.takeIf { it.isNotBlank() },
                    isDefaultAvatar = p.isDefaultAvatar
                )
            }.onFailure { err ->
                if (err is FxaException.Authentication) {
                    currentFxaState = FxaState.AuthIssues
                } else {
                    errorMessage = formatError(app, err)
                }
            }

            if (currentFxaState is FxaState.Connected) {
                runCatching {
                    var rawDevices = client.getDevices(ignoreCache)
                    val localDevice = rawDevices.firstOrNull { it.isCurrentDevice }
                    if (localDevice == null || !localDevice.capabilities.containsAll(DEVICE_CAPABILITIES)) {
                        runCatching {
                            client.ensureCapabilities(DEVICE_CAPABILITIES)
                        }.onFailure { Log.w("ModaFoxSync", "ensureCapabilities failed: ${it.message}") }
                        rawDevices = runCatching { client.getDevices(true) }.getOrDefault(rawDevices)
                    }
                    devices = rawDevices
                        .map { d ->
                            SyncDeviceInfo(
                                id = d.id,
                                displayName = d.displayName,
                                deviceType = d.deviceType,
                                isCurrentDevice = d.isCurrentDevice,
                                lastAccessTimeMs = d.lastAccessTime,
                                supportsSendTab = d.capabilities.contains(DeviceCapability.SEND_TAB),
                                supportsCloseTabs = d.capabilities.contains(DeviceCapability.CLOSE_TABS)
                            )
                        }
                        .sortedWith(
                            compareByDescending<SyncDeviceInfo> { it.isCurrentDevice }
                                .thenByDescending { it.lastAccessTimeMs ?: 0L }
                        )
                    _closeTabsCapableDeviceIds.value = profileId to devices
                        .filter { !it.isCurrentDevice && it.supportsCloseTabs }
                        .mapTo(mutableSetOf()) { it.id }
                    rawDevices.firstOrNull { it.isCurrentDevice }?.let { local ->
                        cachedCurrentDeviceId = local.id
                        local.displayName.takeIf { it.isNotBlank() }?.let { remoteName ->
                            SyncStorage.setDeviceName(app, profileId, remoteName)
                        }
                    }
                }.onFailure { err ->
                    if (err is FxaException.Authentication) {
                        currentFxaState = FxaState.AuthIssues
                    } else if (errorMessage == null) {
                        errorMessage = formatError(app, err)
                    }
                }
            }
        }

        val finalAuthIssues = currentFxaState is FxaState.AuthIssues || hasAuthIssues
        val now = System.currentTimeMillis()
        if (errorMessage == null) {
            lastAccountRefreshAtMsByProfile[profileId] = now
        }
        if (currentFxaState is FxaState.Connected || finalAuthIssues) {
            SyncStorage.saveProfileCache(app, profileId, profile, finalAuthIssues, now)
            bumpSummaryRevision()
        }

        _uiState.update {
            it.copy(
                connectionState = mapState(currentFxaState),
                accountProfile = profile,
                deviceName = SyncStorage.getDeviceName(app, profileId),
                devices = devices,
                lastRefreshedAtMs = if (errorMessage == null) now else it.lastRefreshedAtMs,
                isBusy = false,
                errorMessage = errorMessage
            )
        }
    }

    private fun buildStatusResponse(messageId: String, signedInUserJson: String?): JSONObject {
        val capabilities = JSONObject()
            .put("engines", JSONArray(SUPPORTED_ENGINES))
            .put("choose_what_to_sync", true)
            .put("pairingVersion", 2)
            .put("can_link_account_uid", true)
        val data = JSONObject()
            .put("capabilities", capabilities)
            .put("signedInUser", signedInUserJson?.let { runCatching { JSONObject(it) }.getOrNull() } ?: JSONObject.NULL)
        return webChannelResponse("fxaccounts:fxa_status", messageId, data)
    }

    private fun extractPairingOAuthParams(authUrl: String): JSONObject? {
        val uri = authUrl.toUri()
        val params = JSONObject()
        for (name in PAIRING_OAUTH_PARAMS) {
            val value = uri.getQueryParameter(name) ?: return null
            params.put(name, value)
        }
        return params
    }

    private fun webChannelResponse(command: String, messageId: String, data: JSONObject): JSONObject =
        JSONObject()
            .put("id", WEBCHANNEL_ID)
            .put(
                "message",
                JSONObject()
                    .put("messageId", messageId)
                    .put("command", command)
                    .put("data", data)
            )

    private fun mapState(state: FxaState): SyncConnectionState = when (state) {
        is FxaState.Connected -> SyncConnectionState.CONNECTED
        is FxaState.AuthIssues -> SyncConnectionState.AUTH_ISSUES
        is FxaState.Authenticating -> SyncConnectionState.SIGNING_IN
        else -> SyncConnectionState.SIGNED_OUT
    }

    private fun formatError(context: Context, error: Throwable): String = when (error) {
        is FxaException.Network -> context.getString(R.string.sync_error_network)
        is FxaException.Authentication -> context.getString(R.string.sync_error_auth)
        is FxaException.OriginMismatch -> context.getString(R.string.sync_error_origin_mismatch)
        else -> error.message?.takeIf { it.isNotBlank() } ?: context.getString(R.string.sync_error_generic)
    }
}
