package org.modafox.browser.autofill

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PersistableBundle
import android.view.WindowManager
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
import org.modafox.browser.privacy.AuthGateResult
import org.modafox.browser.privacy.DeviceAuthGate
import org.modafox.browser.profiles.ActiveProfile
import org.modafox.browser.sync.SyncAccountManager
import org.modafox.browser.sync.SyncStorage
import org.modafox.browser.ui.ModaFoxSnackbarHost
import org.modafox.browser.ui.SnackbarHostActivity
import org.modafox.browser.ui.rememberMaxContentWidth
import org.modafox.browser.ui.showModaFoxSnackbar
import org.modafox.browser.ui.theme.ModaFoxComposeTheme
import org.modafox.browser.util.runQuietly

class PaymentMethodsActivity : ModaFoxActivity(), SnackbarHostActivity {

    companion object {
        private const val SENSITIVE_CLIPBOARD_CLEAR_MS = 60_000L
    }

    override val snackbarHostState = SnackbarHostState()
    private val clipboardHandler = Handler(Looper.getMainLooper())
    private var pendingClipboardClear: Runnable? = null

    private var isUnlocked by mutableStateOf(false)
    private var authInProgress by mutableStateOf(false)
    private var isLoading by mutableStateOf(true)
    private var isTemporaryProfile by mutableStateOf(false)
    private var cards by mutableStateOf<List<SavedCreditCard>>(emptyList())
    private var syncCardsEnabled by mutableStateOf(false)
    private var isSyncing by mutableStateOf(false)

    private var activeProfileId: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        WindowCompat.setDecorFitsSystemWindows(window, false)

        val prefs = PreferenceManager.getDefaultSharedPreferences(this)
        val theme = prefs.getString("app_theme", "system") ?: "system"
        val hideStatusBar = prefs.getBoolean("hide_status_bar", false)
        val hideSystemNavigation = prefs.getBoolean("hide_system_navigation", false)
        activeProfileId = ActiveProfile.id(this)
        isTemporaryProfile = AutofillRepository.isTemporaryProfile(this, activeProfileId)

        if (!DeviceAuthGate.isAuthenticationAvailable(this) || isTemporaryProfile) {
            isUnlocked = true
        }

        lifecycleScope.launch {
            AutofillRepository.cardsRevision.collect {
                if (isUnlocked && !isTemporaryProfile) {
                    reloadCards()
                }
            }
        }

        setContent {
            ModaFoxComposeTheme(theme = theme) {
                val maxContentWidth = rememberMaxContentWidth(this@PaymentMethodsActivity)
                PaymentMethodsScreen(
                    isUnlocked = isUnlocked,
                    authInProgress = authInProgress,
                    isLoading = isLoading,
                    isTemporaryProfile = isTemporaryProfile,
                    cards = cards,
                    syncCardsEnabled = syncCardsEnabled,
                    isSyncing = isSyncing,
                    maxContentWidth = maxContentWidth,
                    hideStatusBar = hideStatusBar,
                    hideSystemNavigation = hideSystemNavigation,
                    onBack = { finish() },
                    onUnlockClick = { promptUnlock() },
                    onSyncNowClick = { syncNow() },
                    onCopyCardNumber = { number ->
                        copyCardNumber(number)
                        showModaFoxSnackbar(
                            message = getString(R.string.autofill_card_copied_number),
                            icon = Icons.Rounded.ContentCopy
                        )
                    },
                    onAddCard = { draft ->
                        lifecycleScope.launch {
                            val result = AutofillRepository.addCreditCard(applicationContext, draft, activeProfileId)
                            if (result.isSuccess) {
                                showModaFoxSnackbar(
                                    message = getString(R.string.autofill_card_saved),
                                    icon = Icons.Rounded.CheckCircle
                                )
                            } else {
                                showModaFoxSnackbar(
                                    message = getString(R.string.autofill_card_invalid_error),
                                    icon = Icons.Rounded.ErrorOutline
                                )
                            }
                        }
                    },
                    onUpdateCard = { guid, draft ->
                        lifecycleScope.launch {
                            val result = AutofillRepository.updateCreditCard(applicationContext, guid, draft, activeProfileId)
                            if (result.isSuccess) {
                                showModaFoxSnackbar(
                                    message = getString(R.string.autofill_card_updated),
                                    icon = Icons.Rounded.CheckCircle
                                )
                            } else {
                                showModaFoxSnackbar(
                                    message = getString(R.string.autofill_card_invalid_error),
                                    icon = Icons.Rounded.ErrorOutline
                                )
                            }
                        }
                    },
                    onDeleteCard = { card ->
                        lifecycleScope.launch {
                            if (AutofillRepository.deleteCreditCard(applicationContext, card.guid, activeProfileId)) {
                                showModaFoxSnackbar(
                                    message = getString(R.string.autofill_card_deleted),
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
            cards = emptyList()
        }
        refreshSyncState()
        if (!isUnlocked && !isTemporaryProfile) {
            promptUnlock()
        } else if (!isTemporaryProfile) {
            lifecycleScope.launch { reloadCards() }
        } else {
            isLoading = false
        }
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations && !authInProgress && DeviceAuthGate.isAuthenticationAvailable(this)) {
            isUnlocked = false
            cards = emptyList()
        }
    }

    override fun onDestroy() {
        pendingClipboardClear?.let { clipboardHandler.removeCallbacks(it) }
        pendingClipboardClear = null
        super.onDestroy()
    }

    private fun refreshSyncState() {
        val summary = SyncAccountManager.activeSummary(this)
        val syncPrefs = SyncStorage.loadSyncPreferences(this, activeProfileId)
        syncCardsEnabled = summary.isSignedIn && !summary.hasAuthIssues && syncPrefs.creditCardsEnabled && !isTemporaryProfile
    }

    private fun promptUnlock() {
        if (authInProgress || isUnlocked) return
        if (!DeviceAuthGate.isAuthenticationAvailable(this)) {
            isUnlocked = true
            lifecycleScope.launch { reloadCards() }
            return
        }
        authInProgress = true
        lifecycleScope.launch {
            val result = DeviceAuthGate.authenticate(
                activity = this@PaymentMethodsActivity,
                title = getString(R.string.autofill_cards_unlock_title),
                subtitle = getString(R.string.autofill_cards_unlock_subtitle)
            )
            authInProgress = false
            when (result) {
                is AuthGateResult.Success,
                is AuthGateResult.NotAvailable -> {
                    isUnlocked = true
                    reloadCards()
                }
                else -> {
                    isLoading = false
                }
            }
        }
    }

    private suspend fun reloadCards() {
        isLoading = true
        cards = AutofillRepository.listCreditCards(applicationContext, activeProfileId)
        isLoading = false
    }

    private fun syncNow() {
        if (isSyncing || isTemporaryProfile) return
        isSyncing = true
        lifecycleScope.launch {
            val outcome = SyncAccountManager.syncNow(
                context = applicationContext,
                reason = SyncReason.USER,
                onlyEngines = listOf("creditcards")
            )
            isSyncing = false
            if (outcome.succeeded) {
                reloadCards()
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

    private fun copyCardNumber(number: String) {
        val cm = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
        val clip = ClipData.newPlainText(getString(R.string.autofill_card_field_number), number)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            clip.description.extras = PersistableBundle().apply {
                putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
            }
        }
        cm.setPrimaryClip(clip)
        pendingClipboardClear?.let { clipboardHandler.removeCallbacks(it) }
        val copiedAtMs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            cm.primaryClipDescription?.timestamp ?: 0L
        } else 0L
        val clearTask = Runnable {
            runQuietly {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    val currentStamp = cm.primaryClipDescription?.timestamp ?: 0L
                    if (copiedAtMs == 0L || currentStamp == copiedAtMs) {
                        cm.clearPrimaryClip()
                    }
                } else {
                    cm.setPrimaryClip(ClipData.newPlainText("", ""))
                }
            }
        }
        pendingClipboardClear = clearTask
        clipboardHandler.postDelayed(clearTask, SENSITIVE_CLIPBOARD_CLEAR_MS)
    }
}
