package org.modafox.browser.autofill

import android.content.ClipData
import android.content.ClipboardManager
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import androidx.lifecycle.lifecycleScope
import androidx.preference.PreferenceManager
import kotlinx.coroutines.launch
import mozilla.appservices.syncmanager.SyncReason
import org.modafox.browser.R
import org.modafox.browser.base.ModaFoxActivity
import org.modafox.browser.profiles.ActiveProfile
import org.modafox.browser.sync.SyncAccountManager
import org.modafox.browser.sync.SyncStorage
import org.modafox.browser.ui.ModaFoxSnackbarHost
import org.modafox.browser.ui.SnackbarHostActivity
import org.modafox.browser.ui.rememberMaxContentWidth
import org.modafox.browser.ui.showModaFoxSnackbar
import org.modafox.browser.ui.theme.ModaFoxComposeTheme

class AddressesActivity : ModaFoxActivity(), SnackbarHostActivity {

    override val snackbarHostState = SnackbarHostState()

    private var isLoading by mutableStateOf(true)
    private var isTemporaryProfile by mutableStateOf(false)
    private var addresses by mutableStateOf<List<SavedAddress>>(emptyList())
    private var syncAddressesEnabled by mutableStateOf(false)
    private var isSyncing by mutableStateOf(false)

    private var activeProfileId: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
        WindowCompat.setDecorFitsSystemWindows(window, false)

        val prefs = PreferenceManager.getDefaultSharedPreferences(this)
        val theme = prefs.getString("app_theme", "system") ?: "system"
        val hideStatusBar = prefs.getBoolean("hide_status_bar", false)
        val hideSystemNavigation = prefs.getBoolean("hide_system_navigation", false)
        activeProfileId = ActiveProfile.id(this)
        isTemporaryProfile = AutofillRepository.isTemporaryProfile(this, activeProfileId)

        lifecycleScope.launch {
            AutofillRepository.addressesRevision.collect {
                if (!isTemporaryProfile) {
                    reloadAddresses()
                }
            }
        }

        setContent {
            ModaFoxComposeTheme(theme = theme) {
                val maxContentWidth = rememberMaxContentWidth(this@AddressesActivity)
                AddressesScreen(
                    isLoading = isLoading,
                    isTemporaryProfile = isTemporaryProfile,
                    addresses = addresses,
                    syncAddressesEnabled = syncAddressesEnabled,
                    isSyncing = isSyncing,
                    maxContentWidth = maxContentWidth,
                    hideStatusBar = hideStatusBar,
                    hideSystemNavigation = hideSystemNavigation,
                    onBack = { finish() },
                    onSyncNowClick = { syncNow() },
                    onCopyText = { label, text, isFullAddress ->
                        org.modafox.browser.passwords.PasswordsActivity.copySensitiveText(
                            context = applicationContext,
                            label = label,
                            text = text,
                            sensitive = true
                        )
                        showModaFoxSnackbar(
                            message = getString(
                                if (isFullAddress) R.string.autofill_address_copied
                                else R.string.about_copied
                            ),
                            icon = Icons.Rounded.ContentCopy
                        )
                    },
                    onAddAddress = { draft ->
                        lifecycleScope.launch {
                            val result = AutofillRepository.addAddress(applicationContext, draft, activeProfileId)
                            if (result.isSuccess) {
                                showModaFoxSnackbar(
                                    message = getString(R.string.autofill_address_saved),
                                    icon = Icons.Rounded.CheckCircle
                                )
                            } else {
                                showModaFoxSnackbar(
                                    message = getString(R.string.autofill_address_invalid_error),
                                    icon = Icons.Rounded.ErrorOutline
                                )
                            }
                        }
                    },
                    onUpdateAddress = { guid, draft ->
                        lifecycleScope.launch {
                            val result = AutofillRepository.updateAddress(applicationContext, guid, draft, activeProfileId)
                            if (result.isSuccess) {
                                showModaFoxSnackbar(
                                    message = getString(R.string.autofill_address_updated),
                                    icon = Icons.Rounded.CheckCircle
                                )
                            } else {
                                showModaFoxSnackbar(
                                    message = getString(R.string.autofill_address_invalid_error),
                                    icon = Icons.Rounded.ErrorOutline
                                )
                            }
                        }
                    },
                    onDeleteAddress = { address ->
                        lifecycleScope.launch {
                            if (AutofillRepository.deleteAddress(applicationContext, address.guid, activeProfileId)) {
                                showModaFoxSnackbar(
                                    message = getString(R.string.autofill_address_deleted),
                                    icon = Icons.Rounded.Delete
                                )
                            }
                        }
                    }
                )
                ModaFoxSnackbarHost(hostState = snackbarHostState)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        val currentProfile = ActiveProfile.id(this)
        if (currentProfile != activeProfileId) {
            activeProfileId = currentProfile
            isTemporaryProfile = AutofillRepository.isTemporaryProfile(this, activeProfileId)
            addresses = emptyList()
        }
        refreshSyncState()
        if (!isTemporaryProfile) {
            lifecycleScope.launch { reloadAddresses() }
        } else {
            isLoading = false
        }
    }

    private fun refreshSyncState() {
        val summary = SyncAccountManager.activeSummary(this)
        val syncPrefs = SyncStorage.loadSyncPreferences(this, activeProfileId)
        syncAddressesEnabled = summary.isSignedIn && !summary.hasAuthIssues && syncPrefs.addressesEnabled && !isTemporaryProfile
    }

    private suspend fun reloadAddresses() {
        isLoading = true
        addresses = AutofillRepository.listAddresses(applicationContext, activeProfileId)
        isLoading = false
    }

    private fun syncNow() {
        if (isSyncing || isTemporaryProfile) return
        isSyncing = true
        lifecycleScope.launch {
            val outcome = SyncAccountManager.syncNow(
                context = applicationContext,
                reason = SyncReason.USER,
                onlyEngines = listOf("addresses")
            )
            isSyncing = false
            if (outcome.succeeded) {
                reloadAddresses()
                showModaFoxSnackbar(
                    message = getString(R.string.sync_completed_snackbar),
                    icon = Icons.Rounded.Sync
                )
            } else {
                showModaFoxSnackbar(
                    message = outcome.errorMessage ?: getString(R.string.sync_error_generic),
                    icon = Icons.Rounded.ErrorOutline
                )
            }
        }
    }
}
