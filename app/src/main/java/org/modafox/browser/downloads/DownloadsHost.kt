package org.modafox.browser.downloads

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.provider.Settings
import android.view.WindowManager
import android.webkit.MimeTypeMap
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.core.content.FileProvider
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.preference.PreferenceManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.modafox.browser.R
import org.modafox.browser.profiles.ActiveProfile
import org.modafox.browser.settings.SettingsActivity
import org.modafox.browser.settings.downloads.DownloadSettingsKeys
import org.modafox.browser.ui.SnackbarHostActivity
import org.modafox.browser.ui.listscreen.ConfirmDialogConfig
import org.modafox.browser.ui.listscreen.ConfirmDialogHost
import org.modafox.browser.ui.showModaFoxSnackbar

@Composable
internal fun <T> DownloadsPageContent(
    host: T,
    uiState: DownloadsUiState,
    maxContentWidth: Dp?,
    hideStatusBar: Boolean,
    hideSystemNavigation: Boolean,
    embeddedInTab: Boolean,
    onExit: () -> Unit,
    pendingOpenDownloadId: Int? = null,
    onPendingOpenDownloadConsumed: (() -> Unit)? = null,
    onOpenDownloadItem: ((DownloadItem) -> Unit)? = null,
    onUpdateLinkInBrowser: ((DownloadItem) -> Unit)? = null
) where T : Activity, T : LifecycleOwner, T : SnackbarHostActivity {
    val context = LocalContext.current
    val prefs = remember { PreferenceManager.getDefaultSharedPreferences(context) }
    val scope = rememberCoroutineScope()
    val everyItem by ModaFoxDownloadManager.downloadsFlow.collectAsState()
    val mainActivity = host as? org.modafox.browser.browser.MainActivity
    val activeTabProfileId = mainActivity?.uiState?.activeTabId?.let { id ->
        org.modafox.browser.profiles.WebProfiles.profileOfTab(id)
    }
    val activeTabIncognito = mainActivity?.uiState?.isIncognito == true
    var activeProfileId by remember { mutableStateOf(ActiveProfile.id(context)) }
    val effectiveProfileId = if (embeddedInTab && !activeTabProfileId.isNullOrBlank()) activeTabProfileId else activeProfileId
    val allowIncognitoDownloads = embeddedInTab && activeTabIncognito &&
        !org.modafox.browser.privacy.PrivacyGuard.isIncognitoLocked(true)
    val allItems = remember(everyItem, effectiveProfileId, allowIncognitoDownloads) {
        if (allowIncognitoDownloads) {
            everyItem.filter { it.isIncognito || it.profileId == effectiveProfileId }
        } else {
            everyItem.filter { !it.isIncognito && it.profileId == effectiveProfileId }
        }
    }

    var pendingApkItem by remember { mutableStateOf<DownloadItem?>(null) }

    fun launchApkInstall(item: DownloadItem) {
        val uri = when {
            item.file != null -> FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", item.file)
            item.contentUri != null -> Uri.parse(item.contentUri)
            else -> return
        }
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
        } catch (_: Exception) {}
    }

    val installPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        val item = pendingApkItem ?: return@rememberLauncherForActivityResult
        pendingApkItem = null
        if (context.packageManager.canRequestPackageInstalls()) launchApkInstall(item)
    }

    LaunchedEffect(Unit) {
        uiState.libraryViewMode = LibraryViewModeStore.load(prefs)
        DownloadAppearance.read(prefs).let {
            uiState.appearance = it
            uiState.sortKey = it.sortKey
            uiState.sortOrder = it.sortOrder
        }
        ModaFoxDownloadManager.resumeTimeoutPaused(context)
    }

    DisposableEffect(host) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                activeProfileId = ActiveProfile.id(context)
                uiState.appearance = DownloadAppearance.read(prefs)
                ModaFoxDownloadManager.resumeTimeoutPaused(context)
            }
        }
        host.lifecycle.addObserver(observer)
        onDispose { host.lifecycle.removeObserver(observer) }
    }

    var acquiredKeepScreenOn by remember { mutableStateOf(false) }
    fun shouldKeepScreenOnForVideo(): Boolean {
        val state = (host as? org.modafox.browser.browser.MainActivity)?.uiState ?: return false
        return state.isFullscreen || (state.video.active && !state.video.paused)
    }
    LaunchedEffect(allItems, embeddedInTab) {
        val keepScreenOnEnabled = prefs.getBoolean(DownloadSettingsKeys.PREF_KEEP_SCREEN_ON, DownloadSettingsKeys.DEFAULT_KEEP_SCREEN_ON)
        val hasPendingDownloads = allItems.any { it.status in DownloadStatus.NOT_FINISHED }
        if (keepScreenOnEnabled && hasPendingDownloads) {
            host.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            acquiredKeepScreenOn = true
        } else if (acquiredKeepScreenOn || !embeddedInTab) {
            if (!shouldKeepScreenOnForVideo()) {
                host.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
            acquiredKeepScreenOn = false
        }
    }
    DisposableEffect(host, embeddedInTab) {
        onDispose {
            if (acquiredKeepScreenOn) {
                if (!shouldKeepScreenOnForVideo()) {
                    host.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
                acquiredKeepScreenOn = false
            }
        }
    }

    val hasActiveDownloads = remember(allItems) { allItems.any { it.status in DownloadStatus.NOT_FINISHED } }
    var tick by remember { mutableStateOf(0L) }
    LaunchedEffect(hasActiveDownloads) {
        if (!hasActiveDownloads) return@LaunchedEffect
        while (true) {
            delay(1000)
            tick++
        }
    }

    fun pathFor(item: DownloadItem): String = when {
        item.file != null -> item.file.absolutePath
        item.contentUri != null -> {
            val uri = Uri.parse(item.contentUri)
            val seg = uri.lastPathSegment ?: item.contentUri
            when {
                seg.startsWith("primary:") -> "/storage/emulated/0/${seg.removePrefix("primary:")}"
                seg.contains(":") -> { val p = seg.split(":", limit = 2); "/storage/${p[0]}/${p[1]}" }
                else -> item.contentUri
            }
        }
        else -> item.filename
    }

    fun fileStillExists(item: DownloadItem): Boolean = when {
        item.file != null -> item.file.exists()
        item.contentUri != null -> runCatching {
            DocumentFile.fromSingleUri(context, Uri.parse(item.contentUri))?.exists() == true
        }.getOrDefault(false)
        else -> false
    }

    fun openFile(item: DownloadItem) {
        val ext = item.filename.substringAfterLast('.').lowercase()
        val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "*/*"
        val uri = when {
            item.file != null -> FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", item.file)
            item.contentUri != null -> Uri.parse(item.contentUri)
            else -> return
        }
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mime)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            })
        } catch (_: Exception) {}
    }

    fun handleApkOpen(item: DownloadItem) {
        if (context.packageManager.canRequestPackageInstalls()) {
            launchApkInstall(item)
        } else {
            uiState.confirmDialogConfig = ConfirmDialogConfig(
                title = context.getString(R.string.install_apk_permission_title),
                message = context.getString(R.string.install_apk_permission_message),
                positiveLabel = context.getString(R.string.action_open_settings),
                onPositive = {
                    pendingApkItem = item
                    installPermissionLauncher.launch(
                        Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
                    )
                },
                negativeLabel = context.getString(R.string.action_cancel)
            )
        }
    }

    fun handleOpenItem(item: DownloadItem) {
        if (onOpenDownloadItem != null) {
            onOpenDownloadItem(item)
            return
        }
        if (item.status != DownloadStatus.COMPLETE) return
        scope.launch {
            val exists = withContext(Dispatchers.IO) { fileStillExists(item) }
            if (!exists) {
                Toast.makeText(context, context.getString(R.string.download_file_missing), Toast.LENGTH_SHORT).show()
                return@launch
            }
            val ext = when {
                item.file != null -> item.file.extension.lowercase()
                item.contentUri != null -> item.filename.substringAfterLast('.').lowercase()
                else -> return@launch
            }
            if (ext == "apk") handleApkOpen(item) else openFile(item)
        }
    }

    LaunchedEffect(pendingOpenDownloadId) {
        val id = pendingOpenDownloadId ?: return@LaunchedEffect
        onPendingOpenDownloadConsumed?.invoke()
        ModaFoxDownloadManager.findItem(id)?.let(::handleOpenItem)
    }

    fun shareFile(item: DownloadItem) {
        val uri = when {
            item.file != null -> FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", item.file)
            item.contentUri != null -> Uri.parse(item.contentUri)
            else -> return
        }
        val ext = item.filename.substringAfterLast('.').lowercase()
        val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "*/*"
        try {
            context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                type = mime
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }, item.filename))
        } catch (_: Exception) {}
    }

    fun showOpenFolderError(path: String) {
        uiState.confirmDialogConfig = ConfirmDialogConfig(
            title = context.getString(R.string.open_folder_error_title),
            message = context.getString(R.string.open_folder_error_message, path),
            positiveLabel = context.getString(R.string.action_ok)
        )
    }

    fun openFolder(item: DownloadItem) {
        when {
            item.file != null -> {
                val parent = item.file.parentFile ?: return
                val standardDownloads = android.os.Environment
                    .getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS)
                val isStandardDownloads = try {
                    parent.canonicalPath == standardDownloads.canonicalPath
                } catch (_: Exception) { false }

                if (isStandardDownloads) {
                    try {
                        context.startActivity(Intent(android.app.DownloadManager.ACTION_VIEW_DOWNLOADS))
                        return
                    } catch (_: Exception) {}
                }

                val externalRoot = android.os.Environment.getExternalStorageDirectory().absolutePath
                val relative = parent.absolutePath.removePrefix(externalRoot).trimStart('/')
                val docUri = Uri.parse(
                    "content://com.android.externalstorage.documents/document/primary:" +
                        Uri.encode(relative, "/")
                )
                try {
                    context.startActivity(Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(docUri, "vnd.android.document/directory")
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    })
                } catch (_: Exception) {
                    try {
                        context.startActivity(Intent(android.app.DownloadManager.ACTION_VIEW_DOWNLOADS))
                    } catch (_: Exception) {
                        showOpenFolderError(parent.absolutePath)
                    }
                }
            }
            item.contentUri != null -> {
                val treeUri = Uri.parse(item.contentUri)
                try {
                    val docUri = DocumentsContract.buildDocumentUriUsingTree(
                        treeUri,
                        DocumentsContract.getTreeDocumentId(treeUri)
                    )
                    context.startActivity(Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(docUri, "vnd.android.document/directory")
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    })
                } catch (_: Exception) {
                    try {
                        context.startActivity(Intent(android.app.DownloadManager.ACTION_VIEW_DOWNLOADS))
                    } catch (_: Exception) {
                        showOpenFolderError(treeUri.path ?: treeUri.toString())
                    }
                }
            }
            else -> return
        }
    }

    fun redownload(item: DownloadItem) {
        if (item.status !in DownloadStatus.REDOWNLOADABLE) return
        ModaFoxDownloadManager.redownloadItem(context, item)
        host.showModaFoxSnackbar(context.getString(R.string.toast_downloading, item.filename))
    }

    fun multiRedownload(items: List<DownloadItem>) {
        val targets = items.filter { it.status in DownloadStatus.REDOWNLOADABLE }
        if (targets.isEmpty()) return
        targets.forEach { item -> ModaFoxDownloadManager.redownloadItem(context, item) }
        uiState.exitSelectionMode()
        if (targets.size == 1) {
            host.showModaFoxSnackbar(context.getString(R.string.toast_downloading, targets.first().filename))
        }
    }

    fun copyToClipboard(label: String, text: String, toastMessage: String) {
        val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
        clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            Toast.makeText(context, toastMessage, Toast.LENGTH_SHORT).show()
        }
    }

    fun executeDelete(toRemove: List<DownloadItem>, deleteFromStorage: Boolean) {
        val count = toRemove.size
        if (count == 0) return
        uiState.deleteProgress = DeleteProgress(0, count)
        host.lifecycleScope.launch {
            withContext(Dispatchers.Default) {
                toRemove.forEachIndexed { index, item ->
                    ModaFoxDownloadManager.remove(context, item.id, deleteFromStorage)
                    val done = index + 1
                    withContext(Dispatchers.Main) { uiState.deleteProgress = DeleteProgress(done, count) }
                }
            }
            uiState.deleteProgress = null
            uiState.exitSelectionMode()
            Toast.makeText(context, context.getString(R.string.downloads_items_removed), Toast.LENGTH_SHORT).show()
        }
    }

    fun defaultOpenBrowserForRefreshLink(item: DownloadItem) {
        if (onUpdateLinkInBrowser != null) {
            onUpdateLinkInBrowser(item)
            return
        }
        val intent = Intent(context, org.modafox.browser.browser.MainActivity::class.java).apply {
            putExtra(org.modafox.browser.browser.MainActivity.EXTRA_INTERNAL_TOKEN, org.modafox.browser.browser.MainActivity.INTERNAL_LAUNCH_TOKEN)
            putExtra(org.modafox.browser.browser.MainActivity.EXTRA_REFRESH_LINK_MODE, true)
            putExtra(org.modafox.browser.browser.MainActivity.EXTRA_REFRESH_LINK_DOWNLOAD_ID, item.id)
            putExtra(org.modafox.browser.browser.MainActivity.EXTRA_REFRESH_LINK_FILENAME, item.filename)
            putExtra(org.modafox.browser.browser.MainActivity.EXTRA_REFRESH_LINK_ORIGINAL_URL, item.url)
            putExtra(org.modafox.browser.browser.MainActivity.EXTRA_REFRESH_LINK_ORIGINAL_REFERER, item.referer)
            putExtra(org.modafox.browser.browser.MainActivity.EXTRA_REFRESH_LINK_PAGE_URL, item.pageUrl.ifBlank { item.streamPageUrl })
        }
        context.startActivity(intent)
    }

    fun submitManualDownload(submission: ManualDownloadSubmission, onDismiss: () -> Unit, onRename: () -> Unit) {
        val ua = submission.userAgent.ifBlank { org.modafox.browser.browser.webview.ModaFoxGecko.defaultUserAgent() }
        performManualDownload(
            context = context,
            uiState = uiState,
            submission = submission,
            userAgent = ua,
            onDismiss = {
                host.showModaFoxSnackbar(
                    message = context.getString(
                        if (submission.startPaused) R.string.download_added_paused else R.string.toast_downloading,
                        submission.filename
                    )
                )
                onDismiss()
            },
            onRename = onRename
        )
    }

    CompositionLocalProvider(LocalDownloadAppearance provides uiState.appearance) {
        DownloadsScreen(
            state = uiState,
            allItems = allItems,
            tick = tick,
            maxContentWidth = maxContentWidth,
            hideStatusBar = hideStatusBar,
            hideSystemNavigation = hideSystemNavigation,
            onExit = onExit,
            onOpenItem = { item -> handleOpenItem(item) },
            onDownloadSettingsClick = {
                context.startActivity(
                    Intent(context, SettingsActivity::class.java)
                        .putExtra(SettingsActivity.EXTRA_OPEN_FRAGMENT, "download_settings")
                )
            },
            onPause = { id -> ModaFoxDownloadManager.pauseByUser(context, id) },
            onResume = { id -> ModaFoxDownloadManager.resume(context, id) },
            onRetry = { id -> ModaFoxDownloadManager.retryFailed(context, id) },
            itemActions = DownloadItemActions(
                onOpen = { item -> handleOpenItem(item) },
                onShare = { item -> shareFile(item) },
                onOpenFolder = { item -> openFolder(item) },
                onRename = { item -> uiState.renameItem = item },
                onRedownload = { item -> redownload(item) },
                onChangeSettings = { item -> uiState.changeSettingsItem = item },
                onUpdateLink = { item -> uiState.updateLinkItem = item },
                onUpdateLinkInBrowser = { item -> defaultOpenBrowserForRefreshLink(item) },
                onRemove = { item -> uiState.deleteConfirmItems = listOf(item) },
                onCopyLink = { item ->
                    copyToClipboard(
                        context.getString(R.string.download_dialog_link_clip_label),
                        item.mega?.link?.takeIf { it.isNotBlank() } ?: item.url,
                        context.getString(R.string.download_menu_link_copied)
                    )
                },
                onCopyFilename = { item ->
                    copyToClipboard(
                        context.getString(R.string.download_menu_copy_filename),
                        item.filename,
                        context.getString(R.string.download_menu_filename_copied)
                    )
                },
                onCopyPath = { item ->
                    copyToClipboard(
                        context.getString(R.string.download_menu_copy_path),
                        pathFor(item),
                        context.getString(R.string.download_menu_path_copied)
                    )
                },
                onProperties = { item -> uiState.propertiesItem = item }
            ),
            onAddClick = { uiState.manualDownloadDialogOpen = true },
            onDeleteSelectedClick = { items -> uiState.deleteConfirmItems = items },
            onDeleteConfirmed = { items, deleteFromStorage -> executeDelete(items, deleteFromStorage) },
            onMultiRedownload = { items -> multiRedownload(items) },
            onMultiCopyLink = { items ->
                copyToClipboard("", items.joinToString("\n") { it.url }, context.getString(R.string.download_menu_link_copied))
            },
            onMultiCopyFilename = { items ->
                copyToClipboard("", items.joinToString("\n") { it.filename }, context.getString(R.string.download_menu_filename_copied))
            },
            onMultiCopyPath = { items ->
                copyToClipboard("", items.joinToString("\n") { pathFor(it) }, context.getString(R.string.download_menu_path_copied))
            },
            onSubmitManualDownload = { submission, onDismiss, onRename -> submitManualDownload(submission, onDismiss, onRename) },
            embeddedInTab = embeddedInTab
        )
    }

    ConfirmDialogHost(uiState.confirmDialogConfig, hideStatusBar, hideSystemNavigation) { uiState.confirmDialogConfig = null }
    uiState.conflictDialogRequest?.let { req ->
        DownloadConflictDialog(req, hideStatusBar, hideSystemNavigation) { uiState.conflictDialogRequest = null }
    }
}
