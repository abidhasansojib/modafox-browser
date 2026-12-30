package org.modafox.browser.passwords

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PersistableBundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import androidx.lifecycle.lifecycleScope
import androidx.preference.PreferenceManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import mozilla.appservices.syncmanager.SyncReason
import org.modafox.browser.R
import org.modafox.browser.base.ModaFoxActivity
import org.modafox.browser.browser.MainActivity
import org.modafox.browser.browser.webview.ModaFoxGecko
import org.modafox.browser.privacy.AuthGateResult
import org.modafox.browser.privacy.DeviceAuthGate
import org.modafox.browser.profiles.ActiveProfile
import org.modafox.browser.settings.SettingsActivity
import org.modafox.browser.sync.SyncAccountManager
import org.modafox.browser.sync.SyncStorage
import org.modafox.browser.ui.ModaFoxSnackbarHost
import org.modafox.browser.ui.SnackbarHostActivity
import org.modafox.browser.ui.listscreen.ConfirmDialogConfig
import org.modafox.browser.ui.listscreen.ConfirmDialogHost
import org.modafox.browser.ui.rememberMaxContentWidth
import org.modafox.browser.ui.showModaFoxSnackbar
import org.modafox.browser.ui.theme.ModaFoxComposeTheme
import java.io.ByteArrayOutputStream
import java.io.OutputStreamWriter
import java.nio.charset.StandardCharsets

class PasswordsActivity : ModaFoxActivity(), SnackbarHostActivity {

    override val snackbarHostState = SnackbarHostState()

    private var isUnlocked by mutableStateOf(false)
    private var authInProgress by mutableStateOf(false)
    private var isLoading by mutableStateOf(true)
    private var isTemporaryProfile by mutableStateOf(false)
    private var logins by mutableStateOf<List<SavedLogin>>(emptyList())
    private var neverSaveOrigins by mutableStateOf<List<String>>(emptyList())
    private var externalOnlyBanner by mutableStateOf(false)
    private var syncPasswordsEnabled by mutableStateOf(false)
    private var syncInProgress by mutableStateOf(false)
    private var confirmDialog by mutableStateOf<ConfirmDialogConfig?>(null)
    private var suppressRelockForPicker = false

    private val importCsvLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        suppressRelockForPicker = false
        if (uri != null) importCsvFromUri(uri)
    }

    private val exportCsvLauncher = registerForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        suppressRelockForPicker = false
        if (uri != null) exportCsvToUri(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        WindowCompat.setDecorFitsSystemWindows(window, false)

        val prefs = PreferenceManager.getDefaultSharedPreferences(this)
        val theme = prefs.getString("app_theme", "system") ?: "system"
        val hideStatusBar = prefs.getBoolean("hide_status_bar", false)
        val hideSystemNavigation = prefs.getBoolean("hide_system_navigation", false)

        refreshBannerAndSyncState()
        val requiresAuth = DeviceAuthGate.isAuthenticationAvailable(this)
        isUnlocked = !requiresAuth
        if (isUnlocked) {
            loadVault()
        } else {
            promptUnlock()
        }

        lifecycleScope.launch {
            PasswordRepository.revision.drop(1).collect {
                if (isUnlocked) loadVault()
            }
        }

        setContent {
            ModaFoxComposeTheme(theme = theme) {
                val maxContentWidth = rememberMaxContentWidth(this)

                PasswordsScreen(
                    isUnlocked = isUnlocked,
                    authInProgress = authInProgress,
                    isLoading = isLoading,
                    isTemporaryProfile = isTemporaryProfile,
                    logins = logins,
                    neverSaveOrigins = neverSaveOrigins,
                    showExternalAutofillBanner = externalOnlyBanner,
                    syncPasswordsEnabled = syncPasswordsEnabled,
                    isSyncing = syncInProgress,
                    maxContentWidth = maxContentWidth,
                    hideStatusBar = hideStatusBar,
                    hideSystemNavigation = hideSystemNavigation,
                    onBack = { finish() },
                    onUnlockClick = { promptUnlock() },
                    onSyncNowClick = { syncPasswordsNow() },
                    onSwitchToBuiltIn = {
                        PasswordPrefs.setMode(this, PasswordAutofillMode.BUILT_IN)
                        ModaFoxGecko.applyPasswordPrefs(this)
                        refreshBannerAndSyncState()
                        showModaFoxSnackbar(
                            message = getString(R.string.passwords_switched_to_builtin),
                            icon = Icons.Rounded.CheckCircle
                        )
                    },
                    onOpenAutofillSettings = {
                        startActivity(
                            Intent(this, SettingsActivity::class.java)
                                .putExtra(SettingsActivity.EXTRA_OPEN_FRAGMENT, "passwords")
                        )
                    },
                    onCopyUsername = { username ->
                        copyText(getString(R.string.passwords_field_username), username, sensitive = false)
                        showModaFoxSnackbar(
                            message = getString(R.string.passwords_copied_username),
                            icon = Icons.Rounded.ContentCopy
                        )
                    },
                    onCopyPassword = { password ->
                        copyText(getString(R.string.passwords_field_password), password, sensitive = true)
                        showModaFoxSnackbar(
                            message = getString(R.string.passwords_copied_password),
                            icon = Icons.Rounded.ContentCopy
                        )
                    },
                    onOpenSite = { url ->
                        val safeUrl = PasswordVaultStorage.normalizeOrigin(url)
                        if (safeUrl != null) {
                            startActivity(
                                MainActivity.createOpenUrlsIntent(this, listOf(safeUrl), MainActivity.OPEN_TARGET_NEW_TAB)
                            )
                            finish()
                        }
                    },
                    onAddLogin = { draft -> saveLogin(null, draft) },
                    onUpdateLogin = { id, draft -> saveLogin(id, draft) },
                    onDeleteLogin = { login -> confirmDeleteLogin(login) },
                    onRemoveNeverSave = { origin ->
                        PasswordRepository.removeNeverSaveOrigin(this, origin)
                        neverSaveOrigins = PasswordRepository.listNeverSaveOrigins(this)
                    },
                    onImportCsvClick = {
                        suppressRelockForPicker = true
                        runCatching {
                            importCsvLauncher.launch(arrayOf("text/csv", "text/comma-separated-values", "text/plain", "*/*"))
                        }.onFailure {
                            suppressRelockForPicker = false
                            showModaFoxSnackbar(
                                message = getString(R.string.passwords_import_empty_or_failed),
                                icon = Icons.Rounded.ErrorOutline
                            )
                        }
                    },
                    onExportCsvClick = {
                        confirmDialog = ConfirmDialogConfig(
                            title = getString(R.string.passwords_export_warning_title),
                            message = getString(R.string.passwords_export_warning_message),
                            positiveLabel = getString(R.string.passwords_export_action),
                            onPositive = { launchExportWithReauth() },
                            negativeLabel = getString(R.string.action_cancel)
                        )
                    }
                )

                ConfirmDialogHost(confirmDialog, hideStatusBar, hideSystemNavigation) { confirmDialog = null }
                ModaFoxSnackbarHost(hostState = snackbarHostState)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        refreshBannerAndSyncState()
        if (isUnlocked) loadVault()
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations &&
            !suppressRelockForPicker &&
            !authInProgress &&
            DeviceAuthGate.isAuthenticationAvailable(this)
        ) {
            isUnlocked = false
            logins = emptyList()
        }
    }

    private fun refreshBannerAndSyncState() {
        val profileId = ActiveProfile.id(this)
        isTemporaryProfile = PasswordRepository.isTemporaryProfile(this, profileId)
        externalOnlyBanner = PasswordPrefs.effectiveExternalActive(this) &&
            !PasswordPrefs.effectiveBuiltInActive(this)
        val syncSummary = SyncAccountManager.activeSummary(this)
        syncPasswordsEnabled = !isTemporaryProfile &&
            syncSummary.isSignedIn &&
            !syncSummary.hasAuthIssues &&
            SyncStorage.loadSyncPreferences(this, syncSummary.profileId).passwordsEnabled
    }

    private fun promptUnlock() {
        if (authInProgress || isUnlocked) return
        authInProgress = true
        lifecycleScope.launch {
            try {
                val result = DeviceAuthGate.authenticate(
                    activity = this@PasswordsActivity,
                    title = getString(R.string.passwords_auth_title),
                    subtitle = getString(R.string.passwords_auth_subtitle)
                )
                if (result is AuthGateResult.Success || result is AuthGateResult.NotAvailable) {
                    isUnlocked = true
                    loadVault()
                }
            } finally {
                authInProgress = false
            }
        }
    }

    private fun loadVault() {
        lifecycleScope.launch {
            val loadedLogins = withContext(Dispatchers.IO) { PasswordRepository.list(applicationContext) }
            val loadedExceptions = withContext(Dispatchers.IO) { PasswordRepository.listNeverSaveOrigins(applicationContext) }
            logins = loadedLogins
            neverSaveOrigins = loadedExceptions
            isLoading = false
        }
    }

    private fun saveLogin(existingId: String?, draft: LoginDraft) {
        lifecycleScope.launch {
            val result = if (existingId == null) {
                PasswordRepository.addOrUpdate(applicationContext, draft)
            } else {
                PasswordRepository.update(applicationContext, existingId, draft)
            }
            if (result.isSuccess) {
                loadVault()
                showModaFoxSnackbar(
                    message = getString(
                        if (existingId == null) R.string.passwords_saved_snackbar
                        else R.string.passwords_updated_snackbar
                    ),
                    icon = Icons.Rounded.CheckCircle
                )
            } else {
                showModaFoxSnackbar(
                    message = getString(R.string.passwords_invalid_entry_error),
                    icon = Icons.Rounded.ErrorOutline
                )
            }
        }
    }

    private fun confirmDeleteLogin(login: SavedLogin) {
        confirmDialog = ConfirmDialogConfig(
            title = getString(R.string.passwords_delete_confirm_title),
            message = getString(R.string.passwords_delete_confirm_message, login.displayHost),
            positiveLabel = getString(R.string.action_delete),
            onPositive = {
                lifecycleScope.launch {
                    val deleted = PasswordRepository.delete(applicationContext, login.id)
                    if (deleted) {
                        loadVault()
                        showModaFoxSnackbar(
                            message = getString(R.string.passwords_deleted_snackbar),
                            icon = Icons.Rounded.CheckCircle
                        )
                    }
                }
            },
            negativeLabel = getString(R.string.action_cancel)
        )
    }

    private fun syncPasswordsNow() {
        if (syncInProgress) return
        syncInProgress = true
        showModaFoxSnackbar(
            message = getString(R.string.sync_status_syncing),
            icon = Icons.Rounded.Sync
        )
        lifecycleScope.launch {
            try {
                val outcome = SyncAccountManager.syncNow(
                    context = applicationContext,
                    reason = SyncReason.USER,
                    onlyEngines = listOf("passwords")
                )
                loadVault()
                if (outcome.succeeded) {
                    showModaFoxSnackbar(
                        message = getString(R.string.sync_completed_snackbar),
                        icon = Icons.Rounded.CheckCircle
                    )
                } else {
                    showModaFoxSnackbar(
                        message = outcome.errorMessage ?: getString(R.string.sync_error_generic),
                        icon = Icons.Rounded.ErrorOutline
                    )
                }
            } finally {
                syncInProgress = false
            }
        }
    }

    private fun launchExportWithReauth() {
        if (authInProgress || !isUnlocked) return
        lifecycleScope.launch {
            if (DeviceAuthGate.isAuthenticationAvailable(this@PasswordsActivity)) {
                authInProgress = true
                val authResult = try {
                    DeviceAuthGate.authenticate(
                        activity = this@PasswordsActivity,
                        title = getString(R.string.passwords_export_warning_title),
                        subtitle = getString(R.string.passwords_auth_subtitle)
                    )
                } finally {
                    authInProgress = false
                }
                if (authResult !is AuthGateResult.Success && authResult !is AuthGateResult.NotAvailable) {
                    return@launch
                }
            }
            suppressRelockForPicker = true
            runCatching {
                exportCsvLauncher.launch("modafox-passwords.csv")
            }.onFailure {
                suppressRelockForPicker = false
                showModaFoxSnackbar(
                    message = getString(R.string.passwords_export_failed),
                    icon = Icons.Rounded.ErrorOutline
                )
            }
        }
    }

    private fun importCsvFromUri(uri: Uri) {
        lifecycleScope.launch {
            val count = withContext(Dispatchers.IO) {
                runCatching {
                    val bytes = contentResolver.openInputStream(uri)?.use { stream ->
                        val out = ByteArrayOutputStream()
                        val buf = ByteArray(8192)
                        var total = 0
                        while (true) {
                            val read = stream.read(buf)
                            if (read <= 0) break
                            total += read
                            if (total > PasswordCsvCodec.MAX_IMPORT_BYTES) return@runCatching -1
                            out.write(buf, 0, read)
                        }
                        out.toByteArray()
                    } ?: return@runCatching -1
                    val text = String(bytes, StandardCharsets.UTF_8)
                    val drafts = PasswordCsvCodec.parseCsv(text)
                    PasswordRepository.importDrafts(applicationContext, drafts)
                }.getOrDefault(-1)
            }
            if (count > 0) {
                loadVault()
                showModaFoxSnackbar(
                    message = getString(R.string.passwords_import_success, count),
                    icon = Icons.Rounded.CheckCircle
                )
            } else {
                showModaFoxSnackbar(
                    message = getString(R.string.passwords_import_empty_or_failed),
                    icon = Icons.Rounded.ErrorOutline
                )
            }
        }
    }

    private fun exportCsvToUri(uri: Uri) {
        if (!isUnlocked) return
        lifecycleScope.launch {
            val exported = withContext(Dispatchers.IO) {
                runCatching {
                    val all = PasswordRepository.list(applicationContext)
                    val csv = PasswordCsvCodec.exportCsv(all)
                    contentResolver.openOutputStream(uri, "wt")?.use { stream ->
                        OutputStreamWriter(stream, StandardCharsets.UTF_8).use { writer ->
                            writer.write(csv)
                        }
                    } ?: return@runCatching -1
                    all.size
                }.getOrDefault(-1)
            }
            if (exported >= 0) {
                showModaFoxSnackbar(
                    message = getString(R.string.passwords_export_success, exported),
                    icon = Icons.Rounded.CheckCircle
                )
            } else {
                showModaFoxSnackbar(
                    message = getString(R.string.passwords_export_failed),
                    icon = Icons.Rounded.ErrorOutline
                )
            }
        }
    }

    private fun copyText(label: String, text: String, sensitive: Boolean) {
        copySensitiveText(applicationContext, label, text, sensitive)
    }

    companion object {
        private const val PASSWORD_CLIPBOARD_TTL_MS = 60_000L
        private val clipboardHandler = Handler(Looper.getMainLooper())
        private var pendingClipboardClear: Runnable? = null

        internal fun copySensitiveText(
            context: android.content.Context,
            label: String,
            text: String,
            sensitive: Boolean = true
        ) {
            val app = context.applicationContext
            val clipboard = app.getSystemService(ClipboardManager::class.java) ?: return
            val clip = ClipData.newPlainText(label, text)
            if (sensitive) {
                val extras = PersistableBundle()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    extras.putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
                } else {
                    extras.putBoolean("android.content.extra.IS_SENSITIVE", true)
                }
                clip.description.extras = extras
            }
            clipboard.setPrimaryClip(clip)
            if (sensitive) {
                val copiedTimestamp = runCatching { clipboard.primaryClipDescription?.timestamp }.getOrNull()
                schedulePasswordClipboardClear(app, copiedTimestamp)
            }
        }

        private fun schedulePasswordClipboardClear(app: android.content.Context, stamp: Long?) {
            pendingClipboardClear?.let { clipboardHandler.removeCallbacks(it) }
            val task = Runnable {
                pendingClipboardClear = null
                org.modafox.browser.util.runQuietly {
                    val cm = app.getSystemService(ClipboardManager::class.java) ?: return@runQuietly
                    val currentStamp = cm.primaryClipDescription?.timestamp
                    if (stamp == null || currentStamp == stamp) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                            cm.clearPrimaryClip()
                        } else {
                            cm.setPrimaryClip(ClipData.newPlainText("", ""))
                        }
                    }
                }
            }
            pendingClipboardClear = task
            clipboardHandler.postDelayed(task, PASSWORD_CLIPBOARD_TTL_MS)
        }
    }
}
