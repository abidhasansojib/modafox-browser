package org.modafox.browser.history

import org.modafox.browser.R

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.addCallback
import androidx.activity.compose.setContent
import androidx.core.view.WindowCompat
import androidx.lifecycle.lifecycleScope
import androidx.preference.PreferenceManager
import androidx.compose.material3.SnackbarHostState
import org.modafox.browser.base.ClintActivity
import org.modafox.browser.ui.ClintSnackbarHost
import org.modafox.browser.ui.SnackbarHostActivity
import org.modafox.browser.ui.UNDO_SNACKBAR_TIMEOUT_MS
import org.modafox.browser.parental.ParentalControls
import org.modafox.browser.parental.ParentalGateHost
import org.modafox.browser.parental.ParentalGateRequest
import org.modafox.browser.ui.showClintSnackbar
import org.modafox.browser.ui.listscreen.ConfirmDialogConfig
import org.modafox.browser.ui.listscreen.ConfirmDialogHost
import org.modafox.browser.ui.rememberMaxContentWidth
import org.modafox.browser.ui.theme.ClintComposeTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class HistoryActivity : ClintActivity(), SnackbarHostActivity {

    override val snackbarHostState = SnackbarHostState()

    private lateinit var uiState: HistoryUiState
    private lateinit var prefs: android.content.SharedPreferences

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)

        onBackPressedDispatcher.addCallback(this) {
            when {
                uiState.isSearchMode -> { uiState.isSearchMode = false; uiState.searchQuery = "" }
                uiState.isInSelectionMode -> uiState.exitSelectionMode()
                else -> { isEnabled = false; onBackPressedDispatcher.onBackPressed() }
            }
        }

        uiState = HistoryUiState()
        prefs = PreferenceManager.getDefaultSharedPreferences(this)
        val theme = prefs.getString("app_theme", "system") ?: "system"
        val hideStatusBar = prefs.getBoolean("hide_status_bar", false)
        val hideSystemNavigation = prefs.getBoolean("hide_system_navigation", false)

        loadHistory()

        setContent {
            ClintComposeTheme(theme = theme) {
                val maxContentWidth = rememberMaxContentWidth(this)

                HistoryScreen(
                    state = uiState,
                    maxContentWidth = maxContentWidth,
                    onExit = { finish() },
                    onOpenItem = { item -> openHistoryItem(item) },
                    onDeleteItem = { item -> deleteItem(item) },
                    onDeleteSelectedClick = { showDeleteConfirm() },
                    onClearAllClick = { showClearAllConfirm() },
                    onDeleteBrowsingDataClick = {
                        startActivity(Intent(this, org.modafox.browser.privacy.DeleteBrowsingDataActivity::class.java))
                    }
                )

                ConfirmDialogHost(uiState.deleteConfirm, hideStatusBar, hideSystemNavigation) { uiState.deleteConfirm = null }
                ConfirmDialogHost(uiState.clearAllConfirm, hideStatusBar, hideSystemNavigation) { uiState.clearAllConfirm = null }
                ParentalGateHost(uiState.parentalGate, hideStatusBar, hideSystemNavigation) { uiState.parentalGate = null }
                ClintSnackbarHost(hostState = snackbarHostState)
            }
        }
    }

    override fun onRestart() {
        super.onRestart()
        loadHistory()
    }

    private fun loadHistory() {
        lifecycleScope.launch {
            val items = withContext(Dispatchers.IO) { SearchHistoryManager.getAll(this@HistoryActivity) }
            uiState.items = items
            uiState.isLoading = false
        }
    }

    private fun openHistoryItem(item: HistoryItem) {
        val url = if (item.query.startsWith("http")) {
            item.query
        } else {
            org.modafox.browser.browser.searchQueryUrlFor(prefs, org.modafox.browser.browser.searchEngineFor(prefs), Uri.encode(item.query))
        }
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
        intent.setPackage(packageName)
        startActivity(intent)
        finish()
    }

    private fun historyProtected(): Boolean = ParentalControls.isProtected(this, ParentalControls.AREA_HISTORY)

    private fun showHistoryGate(positiveLabel: String, action: () -> Unit) {
        uiState.parentalGate = ParentalGateRequest(
            title = getString(R.string.parental_history_title),
            message = getString(R.string.parental_history_message),
            positiveLabel = positiveLabel,
            onConfirm = action
        )
    }

    private fun deleteItem(item: HistoryItem) {
        if (historyProtected()) {
            showHistoryGate(getString(R.string.history_delete_selected)) { performDeleteItem(item) }
            return
        }
        performDeleteItem(item)
    }

    private fun performDeleteItem(item: HistoryItem) {
        uiState.items = uiState.items.filterNot { it.query == item.query }
        lifecycleScope.launch {
            withContext(Dispatchers.IO) { SearchHistoryManager.delete(this@HistoryActivity, item.query) }
            showClintSnackbar(
                message = getString(R.string.history_items_deleted),
                actionLabel = getString(R.string.action_undo),
                timeoutMs = UNDO_SNACKBAR_TIMEOUT_MS
            ) { restoreItem(item) }
        }
    }

    private fun restoreItem(item: HistoryItem) {
        lifecycleScope.launch {
            withContext(Dispatchers.IO) { SearchHistoryManager.restore(this@HistoryActivity, item) }
            if (uiState.items.none { it.query == item.query }) {
                uiState.items = (uiState.items + item).sortedByDescending { it.timestamp }
            }
        }
    }

    private fun showDeleteConfirm() {
        val count = uiState.selectedCount
        if (count == 0) return
        if (historyProtected()) {
            showHistoryGate(getString(R.string.history_delete_selected)) { deleteSelected() }
            return
        }
        uiState.deleteConfirm = ConfirmDialogConfig(
            title = getString(R.string.history_delete_confirm_title),
            message = getString(R.string.history_delete_confirm_message, count),
            negativeLabel = getString(R.string.action_cancel),
            positiveLabel = getString(R.string.history_delete_selected),
            onPositive = { deleteSelected() }
        )
    }

    private fun deleteSelected() {
        val toDelete = uiState.selectedKeys
        lifecycleScope.launch {
            withContext(Dispatchers.IO) {
                for (query in toDelete) SearchHistoryManager.delete(this@HistoryActivity, query)
            }
            uiState.items = uiState.items.filterNot { it.query in toDelete }
            uiState.exitSelectionMode()
            showClintSnackbar(getString(R.string.history_items_deleted))
        }
    }

    private fun showClearAllConfirm() {
        if (uiState.items.isEmpty()) return
        if (historyProtected()) {
            showHistoryGate(getString(R.string.history_clear_all)) { clearAllHistory() }
            return
        }
        uiState.clearAllConfirm = ConfirmDialogConfig(
            title = getString(R.string.history_clear_all),
            message = getString(R.string.history_clear_all_confirm_message),
            negativeLabel = getString(R.string.action_cancel),
            positiveLabel = getString(R.string.history_clear_all),
            onPositive = { clearAllHistory() }
        )
    }

    private fun clearAllHistory() {
        lifecycleScope.launch {
            withContext(Dispatchers.IO) { SearchHistoryManager.clear(this@HistoryActivity) }
            uiState.items = emptyList()
            uiState.exitSelectionMode()
            showClintSnackbar(getString(R.string.history_all_cleared))
        }
    }
}
