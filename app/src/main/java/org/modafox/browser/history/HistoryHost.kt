package org.modafox.browser.history

import android.content.Intent
import android.net.Uri
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.preference.PreferenceManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import mozilla.appservices.syncmanager.SyncReason
import org.modafox.browser.R
import org.modafox.browser.privacy.BrowsingDataCleaner
import org.modafox.browser.profiles.ActiveProfile
import org.modafox.browser.sync.SyncAccountManager
import org.modafox.browser.sync.SyncStorage
import org.modafox.browser.tabs.ClosedTab
import org.modafox.browser.tabs.TabSessionManager
import org.modafox.browser.ui.SnackbarHostActivity
import org.modafox.browser.ui.UNDO_SNACKBAR_TIMEOUT_MS
import org.modafox.browser.ui.listscreen.ConfirmDialogConfig
import org.modafox.browser.ui.listscreen.ConfirmDialogHost
import org.modafox.browser.ui.showModaFoxSnackbar

@Composable
internal fun <T> HistoryPageContent(
    host: T,
    uiState: HistoryUiState,
    maxContentWidth: Dp?,
    hideStatusBar: Boolean,
    hideSystemNavigation: Boolean,
    embeddedInTab: Boolean,
    onExit: () -> Unit,
    onOpenUrls: (urls: List<String>, target: String, background: Boolean) -> Unit
) where T : LifecycleOwner, T : SnackbarHostActivity {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val prefs = remember { PreferenceManager.getDefaultSharedPreferences(context) }
    val scope = rememberCoroutineScope()
    var syncInProgress by remember { mutableStateOf(false) }

    fun loadHistory() {
        scope.launch {
            val items = withContext(Dispatchers.IO) { SearchHistoryManager.getAll(context) }
            uiState.items = items
            uiState.isLoading = false
        }
    }

    LaunchedEffect(Unit) {
        loadHistory()
        SearchHistoryManager.revision.drop(1).collect { loadHistory() }
    }

    fun computeSyncEnabled(): Boolean {
        val syncSummary = SyncAccountManager.activeSummary(context)
        return syncSummary.isSignedIn &&
            !syncSummary.hasAuthIssues &&
            SyncStorage.loadSyncPreferences(context, syncSummary.profileId).historyEnabled
    }

    var syncHistoryEnabled by remember { mutableStateOf(computeSyncEnabled()) }

    DisposableEffect(host) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                syncHistoryEnabled = computeSyncEnabled()
                loadHistory()
                if (BrowsingDataCleaner.consumeDeletedSnackbarPending()) {
                    host.showModaFoxSnackbar(
                        message = context.getString(R.string.delete_data_done),
                        timeoutMs = UNDO_SNACKBAR_TIMEOUT_MS,
                        icon = Icons.Rounded.DeleteSweep
                    )
                }
            }
        }
        host.lifecycle.addObserver(observer)
        onDispose { host.lifecycle.removeObserver(observer) }
    }

    fun resolveHistoryUrl(item: HistoryItem): String =
        if (item.query.startsWith("http")) {
            item.query
        } else {
            org.modafox.browser.browser.searchQueryUrlFor(
                prefs,
                org.modafox.browser.browser.searchEngineFor(prefs),
                Uri.encode(item.query)
            )
        }

    fun openHistoryItems(items: List<HistoryItem>, target: String, background: Boolean = false) {
        val urls = items.map(::resolveHistoryUrl).filter { it.isNotBlank() }.distinct()
        if (urls.isEmpty()) return
        onOpenUrls(urls, target, background)
    }

    fun syncHistoryNow() {
        if (syncInProgress) return
        syncInProgress = true
        host.showModaFoxSnackbar(
            message = context.getString(R.string.sync_status_syncing),
            icon = Icons.Rounded.Sync
        )
        host.lifecycleScope.launch {
            try {
                val outcome = SyncAccountManager.syncNow(
                    context = appContext,
                    reason = SyncReason.USER,
                    onlyEngines = listOf("history")
                )
                loadHistory()
                if (outcome.succeeded) {
                    host.showModaFoxSnackbar(
                        message = context.getString(R.string.sync_completed_snackbar),
                        icon = Icons.Rounded.CheckCircle
                    )
                } else {
                    host.showModaFoxSnackbar(
                        message = outcome.errorMessage ?: context.getString(R.string.sync_error_generic),
                        icon = Icons.Rounded.ErrorOutline
                    )
                }
            } finally {
                syncInProgress = false
            }
        }
    }

    fun restoreItems(items: List<HistoryItem>, removedClosed: List<ClosedTab>) {
        host.lifecycleScope.launch {
            withContext(Dispatchers.IO) {
                SearchHistoryManager.restoreAll(context, items)
                if (removedClosed.isNotEmpty()) {
                    TabSessionManager.addClosed(context, removedClosed)
                }
            }
            val existingQueries = uiState.items.mapTo(HashSet()) { it.query }
            val toAdd = items.filter { it.query !in existingQueries }
            if (toAdd.isNotEmpty()) {
                uiState.items = (uiState.items + toAdd).sortedByDescending { it.timestamp }
            }
        }
    }

    fun deleteItem(item: HistoryItem) {
        uiState.items = uiState.items.filterNot { it.query == item.query }
        host.lifecycleScope.launch {
            val removedClosed = withContext(Dispatchers.IO) {
                SearchHistoryManager.delete(context, item.query)
                TabSessionManager.deleteClosedMatching(context, setOf(item.query), ActiveProfile.id(context))
            }
            host.showModaFoxSnackbar(
                message = context.getString(R.string.history_items_deleted),
                actionLabel = context.getString(R.string.action_undo),
                timeoutMs = UNDO_SNACKBAR_TIMEOUT_MS,
                icon = Icons.Rounded.History,
                actionIcon = Icons.AutoMirrored.Filled.Undo
            ) { restoreItems(listOf(item), removedClosed) }
        }
    }

    fun deleteSelected() {
        val toDelete = uiState.selectedKeys
        val removedItems = uiState.items.filter { it.query in toDelete }
        if (removedItems.isEmpty()) return
        uiState.items = uiState.items.filterNot { it.query in toDelete }
        uiState.exitSelectionMode()
        host.lifecycleScope.launch {
            val removedClosed = withContext(Dispatchers.IO) {
                for (query in toDelete) SearchHistoryManager.delete(context, query)
                TabSessionManager.deleteClosedMatching(context, toDelete, ActiveProfile.id(context))
            }
            host.showModaFoxSnackbar(
                message = context.getString(R.string.history_items_deleted),
                actionLabel = context.getString(R.string.action_undo),
                timeoutMs = UNDO_SNACKBAR_TIMEOUT_MS,
                icon = Icons.Rounded.History,
                actionIcon = Icons.AutoMirrored.Filled.Undo
            ) { restoreItems(removedItems, removedClosed) }
        }
    }

    fun showDeleteConfirm() {
        val count = uiState.selectedCount
        if (count == 0) return
        uiState.deleteConfirm = ConfirmDialogConfig(
            title = context.getString(R.string.history_delete_confirm_title),
            message = context.getString(R.string.history_delete_confirm_message, count),
            negativeLabel = context.getString(R.string.action_cancel),
            positiveLabel = context.getString(R.string.history_delete_selected),
            onPositive = { deleteSelected() }
        )
    }

    fun clearAllHistory() {
        val snapshotItems = uiState.items
        if (snapshotItems.isEmpty()) return
        uiState.items = emptyList()
        uiState.exitSelectionMode()
        host.lifecycleScope.launch {
            val removedClosed = withContext(Dispatchers.IO) {
                SearchHistoryManager.clear(context)
                TabSessionManager.clearClosedForProfile(context, ActiveProfile.id(context))
            }
            BrowsingDataCleaner.markDataCleared()
            host.showModaFoxSnackbar(
                message = context.getString(R.string.history_all_cleared),
                actionLabel = context.getString(R.string.action_undo),
                timeoutMs = UNDO_SNACKBAR_TIMEOUT_MS,
                icon = Icons.Rounded.History,
                actionIcon = Icons.AutoMirrored.Filled.Undo
            ) { restoreItems(snapshotItems, removedClosed) }
        }
    }

    fun showClearAllConfirm() {
        if (uiState.items.isEmpty()) return
        uiState.clearAllConfirm = ConfirmDialogConfig(
            title = context.getString(R.string.history_clear_all),
            message = context.getString(R.string.history_clear_all_confirm_message),
            negativeLabel = context.getString(R.string.action_cancel),
            positiveLabel = context.getString(R.string.history_clear_all),
            onPositive = { clearAllHistory() }
        )
    }

    HistoryScreen(
        state = uiState,
        maxContentWidth = maxContentWidth,
        onExit = onExit,
        onOpenItem = { item -> openHistoryItems(listOf(item), org.modafox.browser.browser.MainActivity.OPEN_TARGET_CURRENT) },
        onOpenInNewTab = { item -> openHistoryItems(listOf(item), org.modafox.browser.browser.MainActivity.OPEN_TARGET_NEW_TAB) },
        onOpenInIncognito = { item -> openHistoryItems(listOf(item), org.modafox.browser.browser.MainActivity.OPEN_TARGET_INCOGNITO) },
        onOpenSelectedInNewTabs = { items -> openHistoryItems(items, org.modafox.browser.browser.MainActivity.OPEN_TARGET_NEW_TAB) },
        onOpenSelectedInIncognitoTabs = { items -> openHistoryItems(items, org.modafox.browser.browser.MainActivity.OPEN_TARGET_INCOGNITO) },
        onDeleteItem = { item -> deleteItem(item) },
        onDeleteSelectedClick = { showDeleteConfirm() },
        onClearAllClick = { showClearAllConfirm() },
        onDeleteBrowsingDataClick = {
            context.startActivity(Intent(context, org.modafox.browser.privacy.DeleteBrowsingDataActivity::class.java))
        },
        onSyncNowClick = if (syncHistoryEnabled) ({ syncHistoryNow() }) else null,
        embeddedInTab = embeddedInTab,
        onMiddleClickItem = if (embeddedInTab) {
            { item -> openHistoryItems(listOf(item), org.modafox.browser.browser.MainActivity.OPEN_TARGET_NEW_TAB, background = true) }
        } else null
    )

    ConfirmDialogHost(uiState.deleteConfirm, hideStatusBar, hideSystemNavigation) { uiState.deleteConfirm = null }
    ConfirmDialogHost(uiState.clearAllConfirm, hideStatusBar, hideSystemNavigation) { uiState.clearAllConfirm = null }
}
