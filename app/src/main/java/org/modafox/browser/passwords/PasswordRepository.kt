package org.modafox.browser.passwords

import android.content.Context
import android.util.Log
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import mozilla.appservices.logins.Login
import mozilla.appservices.logins.LoginEntry
import mozilla.appservices.logins.LoginStore
import mozilla.appservices.logins.LoginsApiException
import mozilla.appservices.logins.createLoginStoreWithStaticKeyManager
import org.modafox.browser.profiles.ActiveProfile
import org.modafox.browser.profiles.ProfileRepository
import org.modafox.browser.profiles.WebProfiles
import org.modafox.browser.sync.SyncAccountManager
import org.modafox.browser.sync.SyncViaductClient
import org.modafox.browser.util.runQuietly
import org.mozilla.geckoview.Autocomplete

@Immutable
data class SavedLogin(
    val id: String,
    val origin: String,
    val formActionOrigin: String?,
    val httpRealm: String?,
    val username: String,
    val password: String,
    val usernameField: String = "",
    val passwordField: String = "",
    val timesUsed: Long = 0L,
    val timeCreated: Long = 0L,
    val timeLastUsed: Long = 0L,
    val timePasswordChanged: Long = 0L
) {
    val displayHost: String get() = PasswordVaultStorage.displayHost(origin)

    fun toGeckoLoginEntry(): Autocomplete.LoginEntry =
        Autocomplete.LoginEntry.Builder()
            .guid(id)
            .origin(origin)
            .formActionOrigin(formActionOrigin)
            .httpRealm(httpRealm)
            .username(username)
            .password(password)
            .build()
}

data class LoginDraft(
    val origin: String,
    val username: String,
    val password: String,
    val formActionOrigin: String? = origin,
    val httpRealm: String? = null,
    val usernameField: String = "",
    val passwordField: String = ""
)

object PasswordRepository {

    private const val TAG = "ModaFoxPasswords"
    private const val MAX_OPEN_VAULTS = 3

    private val trimScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val storeMutex = Mutex()
    private val openVaults = LinkedHashMap<String, LoginStore>(4, 0.75f, true)
    private val pinnedSyncCounts = HashMap<String, Int>()
    private val pendingWipeApps = HashMap<String, Context>()

    private val _revision = MutableStateFlow(0L)
    val revision: StateFlow<Long> = _revision.asStateFlow()

    fun isTemporaryProfile(context: Context, profileId: String = ActiveProfile.id(context)): Boolean {
        if (profileId == WebProfiles.DEFAULT_ID) return false
        return ProfileRepository.get(context.applicationContext, profileId)?.temporary == true
    }

    fun notifyChanged() {
        _revision.update { it + 1L }
    }

    suspend fun list(
        context: Context,
        profileId: String = ActiveProfile.id(context)
    ): List<SavedLogin> = withContext(Dispatchers.IO) {
        val app = context.applicationContext
        if (isTemporaryProfile(app, profileId)) return@withContext emptyList()
        storeMutex.withLock {
            runWithRecoveryLocked(app, profileId) { store ->
                store.list().map(::toSavedLogin)
            } ?: emptyList()
        }
    }

    suspend fun count(
        context: Context,
        profileId: String = ActiveProfile.id(context)
    ): Int = withContext(Dispatchers.IO) {
        val app = context.applicationContext
        if (isTemporaryProfile(app, profileId)) return@withContext 0
        storeMutex.withLock {
            runWithRecoveryLocked(app, profileId) { store ->
                store.count().toInt()
            } ?: 0
        }
    }

    suspend fun getByBaseDomain(
        context: Context,
        domain: String,
        profileId: String = ActiveProfile.id(context)
    ): List<SavedLogin> = withContext(Dispatchers.IO) {
        val app = context.applicationContext
        if (domain.isBlank() || isTemporaryProfile(app, profileId)) return@withContext emptyList()
        storeMutex.withLock {
            runWithRecoveryLocked(app, profileId) { store ->
                store.getByBaseDomain(domain).map(::toSavedLogin)
            } ?: emptyList()
        }
    }

    suspend fun findLoginToUpdate(
        context: Context,
        draft: LoginDraft,
        profileId: String = ActiveProfile.id(context)
    ): SavedLogin? = withContext(Dispatchers.IO) {
        val app = context.applicationContext
        if (isTemporaryProfile(app, profileId)) return@withContext null
        val entry = toAppServicesEntry(draft) ?: return@withContext null
        storeMutex.withLock {
            runWithRecoveryLocked(app, profileId) { store ->
                store.findLoginToUpdate(entry)?.let(::toSavedLogin)
            }
        }
    }

    suspend fun addOrUpdate(
        context: Context,
        draft: LoginDraft,
        profileId: String = ActiveProfile.id(context)
    ): Result<SavedLogin> = withContext(Dispatchers.IO) {
        val app = context.applicationContext
        if (isTemporaryProfile(app, profileId)) {
            return@withContext Result.failure(IllegalStateException("Temporary profiles cannot save passwords"))
        }
        val entry = toAppServicesEntry(draft)
            ?: return@withContext Result.failure(IllegalArgumentException("Invalid origin or empty password"))
        val saved = storeMutex.withLock {
            runCatching {
                val store = ensureVaultLocked(app, profileId)
                    ?: throw IllegalStateException("Password vault key unavailable")
                toSavedLogin(store.addOrUpdate(entry))
            }
        }
        if (saved.isSuccess) {
            notifyChanged()
            SyncAccountManager.scheduleDebouncedSync(app, "passwords")
        }
        saved
    }

    suspend fun update(
        context: Context,
        id: String,
        draft: LoginDraft,
        profileId: String = ActiveProfile.id(context)
    ): Result<SavedLogin> = withContext(Dispatchers.IO) {
        val app = context.applicationContext
        if (isTemporaryProfile(app, profileId)) {
            return@withContext Result.failure(IllegalStateException("Temporary profiles cannot update passwords"))
        }
        val entry = toAppServicesEntry(draft)
            ?: return@withContext Result.failure(IllegalArgumentException("Invalid origin or empty password"))
        val saved = storeMutex.withLock {
            runCatching {
                val store = ensureVaultLocked(app, profileId)
                    ?: throw IllegalStateException("Password vault key unavailable")
                toSavedLogin(store.update(id, entry))
            }
        }
        if (saved.isSuccess) {
            notifyChanged()
            SyncAccountManager.scheduleDebouncedSync(app, "passwords")
        }
        saved
    }

    suspend fun delete(
        context: Context,
        id: String,
        profileId: String = ActiveProfile.id(context)
    ): Boolean = withContext(Dispatchers.IO) {
        val app = context.applicationContext
        if (isTemporaryProfile(app, profileId)) return@withContext false
        val deleted = storeMutex.withLock {
            runCatching {
                val store = ensureVaultLocked(app, profileId) ?: return@runCatching false
                store.delete(id)
            }.getOrDefault(false)
        }
        if (deleted) {
            notifyChanged()
            SyncAccountManager.scheduleDebouncedSync(app, "passwords")
        }
        deleted
    }

    suspend fun deleteMany(
        context: Context,
        ids: List<String>,
        profileId: String = ActiveProfile.id(context)
    ): Int = withContext(Dispatchers.IO) {
        val app = context.applicationContext
        if (ids.isEmpty() || isTemporaryProfile(app, profileId)) return@withContext 0
        val count = storeMutex.withLock {
            runCatching {
                val store = ensureVaultLocked(app, profileId) ?: return@runCatching 0
                store.deleteMany(ids).count { it }
            }.getOrDefault(0)
        }
        if (count > 0) {
            notifyChanged()
            SyncAccountManager.scheduleDebouncedSync(app, "passwords")
        }
        count
    }

    suspend fun touch(
        context: Context,
        id: String,
        profileId: String = ActiveProfile.id(context)
    ) = withContext(Dispatchers.IO) {
        val app = context.applicationContext
        if (id.isBlank() || isTemporaryProfile(app, profileId)) return@withContext
        storeMutex.withLock {
            runQuietly {
                val store = ensureVaultLocked(app, profileId) ?: return@runQuietly
                store.touch(id)
            }
        }
    }

    suspend fun importDrafts(
        context: Context,
        drafts: List<LoginDraft>,
        profileId: String = ActiveProfile.id(context)
    ): Int = withContext(Dispatchers.IO) {
        val app = context.applicationContext
        if (drafts.isEmpty() || isTemporaryProfile(app, profileId)) return@withContext 0
        var imported = 0
        storeMutex.withLock {
            val store = ensureVaultLocked(app, profileId) ?: return@withLock
            for (draft in drafts) {
                val entry = toAppServicesEntry(draft) ?: continue
                if (runCatching { store.addOrUpdate(entry) }.isSuccess) {
                    imported++
                }
            }
        }
        if (imported > 0) {
            notifyChanged()
            SyncAccountManager.scheduleDebouncedSync(app, "passwords")
        }
        imported
    }

    fun isNeverSaveOrigin(
        context: Context,
        rawOrigin: String,
        profileId: String = ActiveProfile.id(context)
    ): Boolean {
        val normalized = PasswordVaultStorage.normalizeOrigin(rawOrigin) ?: return false
        return normalized in PasswordVaultStorage.loadNeverSaveOrigins(context, profileId)
    }

    fun addNeverSaveOrigin(
        context: Context,
        rawOrigin: String,
        profileId: String = ActiveProfile.id(context)
    ) {
        if (isTemporaryProfile(context, profileId)) return
        if (PasswordVaultStorage.addNeverSaveOrigin(context, profileId, rawOrigin)) {
            notifyChanged()
        }
    }

    fun removeNeverSaveOrigin(
        context: Context,
        rawOrigin: String,
        profileId: String = ActiveProfile.id(context)
    ) {
        PasswordVaultStorage.removeNeverSaveOrigin(context, profileId, rawOrigin)
        notifyChanged()
    }

    fun listNeverSaveOrigins(
        context: Context,
        profileId: String = ActiveProfile.id(context)
    ): List<String> =
        PasswordVaultStorage.loadNeverSaveOrigins(context, profileId).sorted()

    /**
     * Opens and pins [profileId]'s [LoginStore] for an active SyncManager run and registers it
     * with SyncManager (local DB encryption is handled internally by the store's EncryptorDecryptor).
     * Call [endSync] in a finally block whenever this returns true.
     */
    internal suspend fun beginSync(context: Context, profileId: String): Boolean =
        withContext(Dispatchers.IO) {
            val app = context.applicationContext
            if (isTemporaryProfile(app, profileId)) return@withContext false
            storeMutex.withLock {
                runCatching {
                    val store = ensureVaultLocked(app, profileId) ?: return@runCatching false
                    store.registerWithSyncManager()
                    pinnedSyncCounts[profileId] = (pinnedSyncCounts[profileId] ?: 0) + 1
                    true
                }.onFailure { err ->
                    Log.w(TAG, "beginSync failed: ${err.message}")
                }.getOrDefault(false)
            }
        }

    internal suspend fun endSync(profileId: String) = withContext(Dispatchers.IO) {
        var wiped = false
        storeMutex.withLock {
            val current = pinnedSyncCounts[profileId] ?: 0
            if (current <= 1) {
                pinnedSyncCounts.remove(profileId)
                pendingWipeApps.remove(profileId)?.let { app ->
                    closeVaultLocked(profileId)
                    PasswordVaultStorage.clearProfile(app, profileId)
                    wiped = true
                }
            } else {
                pinnedSyncCounts[profileId] = current - 1
            }
        }
        if (wiped) notifyChanged()
    }

    internal suspend fun resetSyncState(context: Context, profileId: String) =
        withContext(Dispatchers.IO) {
            val app = context.applicationContext
            storeMutex.withLock {
                runQuietly {
                    val dbFile = PasswordVaultStorage.loginsDbFile(app, profileId)
                    if (dbFile.exists()) {
                        val store = ensureVaultLocked(app, profileId) ?: return@runQuietly
                        store.reset()
                    }
                }
            }
        }

    fun wipeProfile(context: Context, profileId: String) {
        val app = context.applicationContext
        trimScope.launch {
            wipeProfileNow(app, profileId)
        }
    }

    internal suspend fun wipeProfileNow(context: Context, profileId: String) = withContext(Dispatchers.IO) {
        val app = context.applicationContext
        var wiped = false
        storeMutex.withLock {
            if ((pinnedSyncCounts[profileId] ?: 0) > 0) {
                pendingWipeApps[profileId] = app
            } else {
                pendingWipeApps.remove(profileId)
                closeVaultLocked(profileId)
                PasswordVaultStorage.clearProfile(app, profileId)
                wiped = true
            }
        }
        if (wiped) notifyChanged()
    }

    fun trimMemory() {
        trimScope.launch {
            if (storeMutex.tryLock()) {
                try {
                    val closable = openVaults.keys.filter { (pinnedSyncCounts[it] ?: 0) == 0 }
                    closable.forEach(::closeVaultLocked)
                } finally {
                    storeMutex.unlock()
                }
            }
        }
    }

    private fun <T> runWithRecoveryLocked(
        app: Context,
        profileId: String,
        block: (LoginStore) -> T
    ): T? {
        val store = ensureVaultLocked(app, profileId) ?: return null
        return try {
            block(store)
        } catch (err: LoginsApiException) {
            if (err is LoginsApiException.InvalidKey || err is LoginsApiException.DecryptionFailed) {
                Log.w(TAG, "Vault decryption error, purging undecryptable records: ${err.message}")
                runCatching {
                    store.deleteUndecryptableRecordsForRemoteReplacement()
                    block(store)
                }.getOrNull()
            } else {
                Log.w(TAG, "LoginsApiException: ${err.message}")
                null
            }
        } catch (err: Throwable) {
            Log.w(TAG, "Vault operation failed: ${err.message}")
            null
        }
    }

    private fun ensureVaultLocked(app: Context, profileId: String): LoginStore? {
        openVaults[profileId]?.let { return it }
        evictUnpinnedIfNeededLocked()
        SyncViaductClient.ensureInitialized()
        val keyResult = PasswordVaultStorage.getOrCreateVaultKey(app, profileId) ?: return null
        val dbFile = PasswordVaultStorage.loginsDbFile(app, profileId)
        val created = createLoginStoreWithStaticKeyManager(dbFile.absolutePath, keyResult.key)
        if (keyResult.regenerated) {
            runQuietly { created.deleteUndecryptableRecordsForRemoteReplacement() }
        }
        return created.also { openVaults[profileId] = it }
    }

    private fun evictUnpinnedIfNeededLocked() {
        while (openVaults.size >= MAX_OPEN_VAULTS) {
            val lruProfile = openVaults.keys.firstOrNull { (pinnedSyncCounts[it] ?: 0) == 0 } ?: break
            closeVaultLocked(lruProfile)
        }
    }

    private fun closeVaultLocked(profileId: String) {
        val removed = openVaults.remove(profileId) ?: return
        runQuietly { removed.close() }
    }

    private fun toAppServicesEntry(draft: LoginDraft): LoginEntry? {
        val origin = PasswordVaultStorage.normalizeOrigin(draft.origin) ?: return null
        val password = draft.password
        if (password.isEmpty()) return null
        val httpRealm = draft.httpRealm?.takeIf { it.isNotBlank() }
        val formActionOrigin = if (httpRealm != null) {
            null
        } else {
            draft.formActionOrigin?.let(PasswordVaultStorage::normalizeOrigin) ?: origin
        }
        return LoginEntry(
            origin = origin,
            httpRealm = httpRealm,
            formActionOrigin = formActionOrigin,
            usernameField = draft.usernameField,
            passwordField = draft.passwordField,
            password = password,
            username = draft.username.trim()
        )
    }

    private fun toSavedLogin(login: Login): SavedLogin = SavedLogin(
        id = login.id,
        origin = login.origin,
        formActionOrigin = login.formActionOrigin,
        httpRealm = login.httpRealm,
        username = login.username,
        password = login.password,
        usernameField = login.usernameField,
        passwordField = login.passwordField,
        timesUsed = login.timesUsed,
        timeCreated = login.timeCreated,
        timeLastUsed = login.timeLastUsed,
        timePasswordChanged = login.timePasswordChanged
    )
}
