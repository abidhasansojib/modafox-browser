package org.modafox.browser.downloads

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import androidx.preference.PreferenceManager
import org.modafox.browser.R
import org.modafox.browser.base.ModaFoxActivity
import org.modafox.browser.ui.ConfirmDialogHostActivity
import org.modafox.browser.ui.ModaFoxSnackbarHost
import org.modafox.browser.ui.OverlayHostActivity
import org.modafox.browser.ui.SnackbarHostActivity
import org.modafox.browser.ui.listscreen.ConfirmDialogHost
import org.modafox.browser.ui.rememberMaxContentWidth
import org.modafox.browser.ui.showModaFoxSnackbar
import org.modafox.browser.ui.theme.ModaFoxComposeTheme

open class DownloadsActivity : ModaFoxActivity(), OverlayHostActivity, SnackbarHostActivity, ConfirmDialogHostActivity {

    protected open val isDownloadReceiver: Boolean get() = false

    override var overlayContent by mutableStateOf<(@Composable () -> Unit)?>(null)

    override val snackbarHostState = SnackbarHostState()

    override var confirmDialogConfig: org.modafox.browser.ui.listscreen.ConfirmDialogConfig?
        get() = uiState.confirmDialogConfig
        set(value) { uiState.confirmDialogConfig = value }

    companion object {
        const val EXTRA_OPEN_ID = "open_download_id"

        fun open(context: android.content.Context) {
            if (context is org.modafox.browser.browser.MainActivity &&
                org.modafox.browser.browser.internal.opensLibraryPagesInTabs(context)
            ) {
                context.onMenuDownloads()
                return
            }
            context.startActivity(
                Intent(context, DownloadsActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
                }
            )
        }
    }

    internal lateinit var uiState: DownloadsUiState
    private var pendingOpenDownloadId by mutableStateOf<Int?>(null)

    private fun submitReceiverManualDownload(submission: ManualDownloadSubmission, onDismiss: () -> Unit, onRename: () -> Unit) {
        val ua = submission.userAgent.ifBlank { org.modafox.browser.browser.webview.ModaFoxGecko.defaultUserAgent() }
        performManualDownload(
            submission = submission,
            userAgent = ua,
            onDismiss = {
                if (isDownloadReceiver) {
                    Toast.makeText(
                        this,
                        getString(if (submission.startPaused) R.string.download_added_paused else R.string.toast_downloading, submission.filename),
                        Toast.LENGTH_SHORT
                    ).show()
                    onDismiss()
                    finish()
                    return@performManualDownload
                }
                showModaFoxSnackbar(
                    message = getString(
                        if (submission.startPaused) R.string.download_added_paused else R.string.toast_downloading,
                        submission.filename
                    )
                )
                onDismiss()
            },
            onRename = onRename
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)

        uiState = DownloadsUiState()
        val prefs = PreferenceManager.getDefaultSharedPreferences(this)
        if (!isDownloadReceiver) handleOpenIntent(intent)
        handleDownloaderIntent(intent)

        val theme = prefs.getString("app_theme", "system") ?: "system"
        val hideStatusBar = prefs.getBoolean("hide_status_bar", false)
        val hideSystemNavigation = prefs.getBoolean("hide_system_navigation", false)

        if (isDownloadReceiver) {
            setContent {
                ModaFoxComposeTheme(theme = theme) {
                    Box {
                        if (uiState.manualDownloadDialogOpen) {
                            androidx.compose.runtime.key(uiState.manualDownloadPrefillUrl, uiState.manualDownloadSession) {
                                DownloadManualDialog(
                                    hideStatusBar = hideStatusBar, hideSystemNavigation = hideSystemNavigation,
                                    prefillUrl = uiState.manualDownloadPrefillUrl,
                                    session = uiState.manualDownloadSession,
                                    autoFetch = false,
                                    onDismiss = { finish() },
                                    onSubmit = { submission, onDismiss, onRename -> submitReceiverManualDownload(submission, onDismiss, onRename) }
                                )
                            }
                        }
                        ConfirmDialogHost(uiState.confirmDialogConfig, hideStatusBar, hideSystemNavigation) { uiState.confirmDialogConfig = null }
                        uiState.conflictDialogRequest?.let { req ->
                            DownloadConflictDialog(req, hideStatusBar, hideSystemNavigation) { uiState.conflictDialogRequest = null }
                        }
                        overlayContent?.invoke()
                    }
                }
            }
            return
        }

        setContent {
            ModaFoxComposeTheme(theme = theme) {
                val maxContentWidth = rememberMaxContentWidth(this)
                Box {
                    DownloadsPageContent(
                        host = this@DownloadsActivity,
                        uiState = uiState,
                        maxContentWidth = maxContentWidth,
                        hideStatusBar = hideStatusBar,
                        hideSystemNavigation = hideSystemNavigation,
                        embeddedInTab = false,
                        onExit = { finish() },
                        pendingOpenDownloadId = pendingOpenDownloadId,
                        onPendingOpenDownloadConsumed = { pendingOpenDownloadId = null }
                    )
                    overlayContent?.invoke()
                    ModaFoxSnackbarHost(hostState = snackbarHostState)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (!isDownloadReceiver) handleOpenIntent(intent)
        handleDownloaderIntent(intent)
    }

    private fun handleDownloaderIntent(intent: Intent?) {
        val incoming = parseIncomingDownload(intent) ?: return
        uiState.manualDownloadPrefillUrl = incoming.url
        uiState.manualDownloadSession = incoming.session
        uiState.manualDownloadDialogOpen = true
    }

    private fun handleOpenIntent(intent: Intent?) {
        val id = intent?.getIntExtra(EXTRA_OPEN_ID, -1) ?: return
        if (id != -1) pendingOpenDownloadId = id
    }
}
