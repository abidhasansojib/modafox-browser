package org.modafox.browser.bookmarks

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import mozilla.appservices.syncmanager.SyncReason
import org.modafox.browser.R
import org.modafox.browser.sync.SyncAccountManager
import org.modafox.browser.sync.SyncStorage
import org.modafox.browser.ui.SnackbarHostActivity
import org.modafox.browser.ui.listscreen.ConfirmDialogConfig
import org.modafox.browser.ui.listscreen.ConfirmDialogHost
import org.modafox.browser.ui.showModaFoxSnackbar

@Composable
internal fun <T> BookmarksPageContent(
    host: T,
    uiState: BookmarksUiState,
    maxContentWidth: Dp?,
    hideStatusBar: Boolean,
    hideSystemNavigation: Boolean,
    embeddedInTab: Boolean,
    onExit: () -> Unit,
    onOpenUrls: (urls: List<String>, target: String, background: Boolean) -> Unit,
    folderIdFromUrl: Long? = null,
    handleFolderBackLocally: Boolean = !embeddedInTab,
    onFolderNavigate: ((Long?) -> Unit)? = null
) where T : LifecycleOwner, T : SnackbarHostActivity {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val scope = rememberCoroutineScope()
    var syncInProgress by remember { mutableStateOf(false) }

    fun loadBookmarks() {
        scope.launch {
            val bookmarks = withContext(Dispatchers.IO) { BookmarkManager.getAll(context) }
            val folders = withContext(Dispatchers.IO) { BookmarkManager.getAllFoldersFlat(context) }
            uiState.allBookmarks = bookmarks
            uiState.allFolders = folders
            uiState.isLoading = false
        }
    }

    LaunchedEffect(Unit) {
        loadBookmarks()
        BookmarkManager.revision.drop(1).collect { loadBookmarks() }
    }

    if (embeddedInTab) {
        LaunchedEffect(folderIdFromUrl) {
            if (uiState.currentFolderId != folderIdFromUrl) {
                uiState.currentFolderId = folderIdFromUrl
            }
        }
    }

    fun computeSyncEnabled(): Boolean {
        val syncSummary = SyncAccountManager.activeSummary(context)
        return syncSummary.isSignedIn &&
            !syncSummary.hasAuthIssues &&
            SyncStorage.loadSyncPreferences(context, syncSummary.profileId).bookmarksEnabled
    }

    var syncBookmarksEnabled by remember { mutableStateOf(computeSyncEnabled()) }

    DisposableEffect(host) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                syncBookmarksEnabled = computeSyncEnabled()
                loadBookmarks()
            }
        }
        host.lifecycle.addObserver(observer)
        onDispose { host.lifecycle.removeObserver(observer) }
    }

    fun normalizeBookmarkUrl(url: String): String {
        val trimmed = url.trim()
        return when {
            trimmed.startsWith("http://", ignoreCase = true) ||
                trimmed.startsWith("https://", ignoreCase = true) ||
                isBookmarkletUrl(trimmed) -> trimmed
            else -> "https://$trimmed"
        }
    }

    fun syncBookmarksNow() {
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
                    onlyEngines = listOf("bookmarks")
                )
                loadBookmarks()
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

    fun createFolder(name: String) {
        val parentId = uiState.currentFolderId
        host.lifecycleScope.launch {
            val newId = withContext(Dispatchers.IO) { BookmarkManager.createFolder(appContext, name, parentId) }
            val updated = uiState.allFolders + BookmarkFolder(
                id = newId, name = name, parentId = parentId, createdAt = System.currentTimeMillis()
            )
            uiState.allFolders = updated
            if (uiState.moveDialogOpen) {
                val excluded = when (val pending = uiState.pendingMoveKey) {
                    is BookmarkEntryKey.Folder -> setOf(pending.id) + collectDescendantIds(updated, setOf(pending.id))
                    is BookmarkEntryKey.Item -> emptySet()
                    null -> uiState.selectedFolderIds + collectDescendantIds(updated, uiState.selectedFolderIds)
                }
                uiState.moveDialogTree = buildFolderTree(updated, excluded)
            }
        }
    }

    fun addBookmark(title: String, url: String) {
        val folderId = uiState.currentFolderId
        val normalizedUrl = normalizeBookmarkUrl(url)
        val bookmark = Bookmark(
            url = normalizedUrl,
            title = title.ifBlank { normalizedUrl },
            addedAt = System.currentTimeMillis(),
            folderId = folderId
        )
        host.lifecycleScope.launch {
            val added = withContext(Dispatchers.IO) { BookmarkManager.add(appContext, bookmark) }
            if (!added) {
                Toast.makeText(context, context.getString(R.string.bookmarks_edit_duplicate_url), Toast.LENGTH_SHORT).show()
                return@launch
            }
            if (uiState.allBookmarks.none { it.url == normalizedUrl }) {
                uiState.allBookmarks = uiState.allBookmarks + bookmark
            }
        }
    }

    fun editBookmark(bookmark: Bookmark, newTitle: String, newUrl: String) {
        val normalizedUrl = normalizeBookmarkUrl(newUrl)
        val resolvedTitle = newTitle.ifBlank { normalizedUrl }
        host.lifecycleScope.launch {
            val updated = withContext(Dispatchers.IO) {
                BookmarkManager.updateBookmark(appContext, bookmark.url, resolvedTitle, normalizedUrl)
            }
            if (!updated) {
                Toast.makeText(context, context.getString(R.string.bookmarks_edit_duplicate_url), Toast.LENGTH_SHORT).show()
                return@launch
            }
            uiState.allBookmarks = uiState.allBookmarks.map {
                if (it.url == bookmark.url) it.copy(title = resolvedTitle, url = normalizedUrl) else it
            }
            if (uiState.isInSelectionMode) uiState.exitSelectionMode()
        }
    }

    fun copyBookmarkLink(bookmark: Bookmark) {
        val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
        clipboard.setPrimaryClip(ClipData.newPlainText(bookmark.title.ifBlank { bookmark.url }, bookmark.url))
        Toast.makeText(context, context.getString(R.string.bookmarks_link_copied), Toast.LENGTH_SHORT).show()
    }

    fun shareBookmark(bookmark: Bookmark) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, bookmark.title)
            putExtra(Intent.EXTRA_TEXT, bookmark.url)
        }
        context.startActivity(Intent.createChooser(intent, context.getString(R.string.bookmarks_share)))
    }

    fun deleteSingleBookmark(bookmark: Bookmark) {
        scope.launch {
            withContext(Dispatchers.IO) { BookmarkManager.remove(appContext, bookmark.url) }
            uiState.allBookmarks = uiState.allBookmarks.filterNot { it.url == bookmark.url }
            Toast.makeText(context, context.getString(R.string.bookmarks_item_deleted), Toast.LENGTH_SHORT).show()
        }
    }

    fun deleteEntries(
        selectedFolderIds: Set<Long>,
        selectedUrls: Set<String>,
        exitSelection: Boolean = false
    ) {
        val descendantIds = collectDescendantIds(uiState.allFolders, selectedFolderIds)
        val removedFolderIds = selectedFolderIds + descendantIds
        val removedUrls = selectedUrls + uiState.allBookmarks
            .filter { it.folderId != null && it.folderId in removedFolderIds }
            .map { it.url }

        host.lifecycleScope.launch {
            withContext(Dispatchers.IO) {
                selectedFolderIds.forEach { BookmarkManager.deleteFolderRecursive(appContext, it) }
                selectedUrls.forEach { BookmarkManager.remove(appContext, it) }
            }
            uiState.allFolders = uiState.allFolders.filterNot { it.id in removedFolderIds }
            uiState.allBookmarks = uiState.allBookmarks.filterNot { it.url in removedUrls }
            val openFolderId = uiState.currentFolderId
            if (openFolderId != null && openFolderId in removedFolderIds) {
                uiState.currentFolderId = null
                onFolderNavigate?.invoke(null)
            }
            if (exitSelection) uiState.exitSelectionMode()
            Toast.makeText(context, context.getString(R.string.bookmarks_items_deleted), Toast.LENGTH_SHORT).show()
        }
    }

    fun showDeleteConfirm() {
        val count = uiState.selectedCount
        if (count == 0) return
        val hasFolders = uiState.selectedFolderIds.isNotEmpty()
        uiState.deleteConfirm = ConfirmDialogConfig(
            title = context.getString(R.string.bookmarks_delete_confirm_title),
            message = if (hasFolders) {
                context.getString(R.string.bookmarks_delete_confirm_message_folders, count)
            } else {
                context.getString(R.string.bookmarks_delete_confirm_message, count)
            },
            negativeLabel = context.getString(R.string.action_cancel),
            positiveLabel = context.getString(R.string.bookmarks_delete_selected),
            onPositive = { deleteEntries(uiState.selectedFolderIds, uiState.selectedItemUrls, exitSelection = true) }
        )
    }

    fun showDeleteSingleFolderConfirm(folder: BookmarkFolder) {
        uiState.deleteConfirm = ConfirmDialogConfig(
            title = context.getString(R.string.bookmarks_delete_confirm_title),
            message = context.getString(R.string.bookmarks_delete_confirm_message_folders, 1),
            negativeLabel = context.getString(R.string.action_cancel),
            positiveLabel = context.getString(R.string.bookmarks_delete_selected),
            onPositive = { deleteEntries(setOf(folder.id), emptySet()) }
        )
    }

    fun renameFolder(folder: BookmarkFolder, newName: String) {
        host.lifecycleScope.launch {
            withContext(Dispatchers.IO) { BookmarkManager.renameFolder(appContext, folder.id, newName) }
            uiState.allFolders = uiState.allFolders.map { if (it.id == folder.id) it.copy(name = newName) else it }
            uiState.exitSelectionMode()
        }
    }

    fun moveSelected(targetFolderId: Long?) {
        val pending = uiState.pendingMoveKey
        val selectedFolderIds = if (pending is BookmarkEntryKey.Folder) setOf(pending.id) else if (pending == null) uiState.selectedFolderIds else emptySet()
        val selectedUrls = if (pending is BookmarkEntryKey.Item) setOf(pending.url) else if (pending == null) uiState.selectedItemUrls else emptySet()
        host.lifecycleScope.launch {
            withContext(Dispatchers.IO) {
                selectedFolderIds.forEach { BookmarkManager.moveFolder(appContext, it, targetFolderId) }
                selectedUrls.forEach { BookmarkManager.moveBookmark(appContext, it, targetFolderId) }
            }
            uiState.allFolders = uiState.allFolders.map {
                if (it.id in selectedFolderIds) it.copy(parentId = targetFolderId) else it
            }
            uiState.allBookmarks = uiState.allBookmarks.map {
                if (it.url in selectedUrls) it.copy(folderId = targetFolderId) else it
            }
            uiState.pendingMoveKey = null
            uiState.moveDialogOpen = false
            if (pending == null) uiState.exitSelectionMode()
        }
    }

    fun handleImportResult(result: Result<Int>) {
        result.onSuccess { count ->
            loadBookmarks()
            Toast.makeText(context, context.getString(R.string.bookmarks_import_success, count), Toast.LENGTH_SHORT).show()
        }.onFailure {
            Toast.makeText(context, context.getString(R.string.bookmarks_import_error), Toast.LENGTH_SHORT).show()
        }
    }

    fun handleExportResult(result: Result<Unit>) {
        result.onSuccess {
            Toast.makeText(context, context.getString(R.string.bookmarks_export_success), Toast.LENGTH_SHORT).show()
        }.onFailure {
            Toast.makeText(context, context.getString(R.string.bookmarks_export_error), Toast.LENGTH_SHORT).show()
        }
    }

    fun importHtml(uri: Uri) {
        val rootFolderId = uiState.currentFolderId
        host.lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        BookmarksHtmlFormat.import(appContext, input.bufferedReader().readText(), rootFolderId)
                    } ?: throw IllegalStateException("Unable to open input stream")
                }
            }
            handleImportResult(result)
        }
    }

    fun importSqlite(uri: Uri) {
        host.lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        BookmarksSqliteFormat.import(appContext, input)
                    } ?: throw IllegalStateException("Unable to open input stream")
                }
            }
            handleImportResult(result)
        }
    }

    fun exportHtml(uri: Uri) {
        host.lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val html = BookmarksHtmlFormat.export(
                        BookmarkManager.getAllFoldersFlat(appContext),
                        BookmarkManager.getAll(appContext)
                    )
                    context.contentResolver.openOutputStream(uri)?.use { out -> out.write(html.toByteArray(Charsets.UTF_8)) }
                        ?: throw IllegalStateException("Unable to open output stream")
                }
            }
            handleExportResult(result)
        }
    }

    fun exportSqlite(uri: Uri) {
        host.lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { out -> BookmarksSqliteFormat.export(appContext, out) }
                        ?: throw IllegalStateException("Unable to open output stream")
                }
            }
            handleExportResult(result)
        }
    }

    BookmarksScreen(
        state = uiState,
        maxContentWidth = maxContentWidth,
        hideStatusBar = hideStatusBar,
        hideSystemNavigation = hideSystemNavigation,
        onExit = onExit,
        onOpenItem = { item -> onOpenUrls(listOf(item.url), org.modafox.browser.browser.MainActivity.OPEN_TARGET_CURRENT, false) },
        onOpenInNewTab = { item -> onOpenUrls(listOf(item.url), org.modafox.browser.browser.MainActivity.OPEN_TARGET_NEW_TAB, false) },
        onOpenInIncognito = { item -> onOpenUrls(listOf(item.url), org.modafox.browser.browser.MainActivity.OPEN_TARGET_INCOGNITO, false) },
        onOpenUrlsInNewTabs = { urls -> onOpenUrls(urls, org.modafox.browser.browser.MainActivity.OPEN_TARGET_NEW_TAB, false) },
        onOpenUrlsInIncognitoTabs = { urls -> onOpenUrls(urls, org.modafox.browser.browser.MainActivity.OPEN_TARGET_INCOGNITO, false) },
        onDeleteSelectedClick = { showDeleteConfirm() },
        onDeleteBookmark = { item -> deleteSingleBookmark(item) },
        onDeleteFolder = { folder -> showDeleteSingleFolderConfirm(folder) },
        onCreateFolder = { name -> createFolder(name) },
        onAddBookmark = { title, url -> addBookmark(title, url) },
        onEditBookmark = { item, title, url -> editBookmark(item, title, url) },
        onCopyLink = { item -> copyBookmarkLink(item) },
        onShareBookmark = { item -> shareBookmark(item) },
        onRenameFolder = { folder, name -> renameFolder(folder, name) },
        onMoveConfirm = { targetFolderId -> moveSelected(targetFolderId) },
        onImportHtml = { uri -> importHtml(uri) },
        onImportSqlite = { uri -> importSqlite(uri) },
        onExportHtml = { uri -> exportHtml(uri) },
        onExportSqlite = { uri -> exportSqlite(uri) },
        onSyncNowClick = if (syncBookmarksEnabled) ({ syncBookmarksNow() }) else null,
        embeddedInTab = embeddedInTab,
        handleFolderBackLocally = handleFolderBackLocally,
        onFolderNavigate = if (embeddedInTab && onFolderNavigate != null) {
            { folderId ->
                uiState.currentFolderId = folderId
                onFolderNavigate(folderId)
            }
        } else null,
        onMiddleClickItem = if (embeddedInTab) {
            { item ->
                if (!isBookmarkletUrl(item.url)) {
                    onOpenUrls(listOf(item.url), org.modafox.browser.browser.MainActivity.OPEN_TARGET_NEW_TAB, true)
                }
            }
        } else null
    )

    ConfirmDialogHost(uiState.deleteConfirm, hideStatusBar, hideSystemNavigation) { uiState.deleteConfirm = null }
}
