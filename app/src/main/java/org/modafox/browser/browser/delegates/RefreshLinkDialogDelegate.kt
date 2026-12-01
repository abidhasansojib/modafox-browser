package org.modafox.browser.browser.delegates

import android.widget.Toast
import org.modafox.browser.R
import org.modafox.browser.browser.MainActivity
import org.modafox.browser.browser.dialogs.RefreshLinkDialogRequest
import org.modafox.browser.downloads.ModaFoxDownloadManager

internal fun MainActivity.showRefreshLinkDownloadDialog(
    url: String,
    filename: String,
    userAgent: String,
    referer: String,
    cookies: String,
    session: MainActivity.RefreshLinkSession,
    pageUrl: String = referer
) {
    uiState.refreshLinkDialogRequest = RefreshLinkDialogRequest(
        existingFilename = session.filename,
        onUpdateExisting = {
            ModaFoxDownloadManager.updateDownloadUrl(session.downloadId, url, referer, cookies, pageUrl)
            Toast.makeText(this, getString(R.string.refresh_link_updated_toast, session.filename), Toast.LENGTH_SHORT).show()
            refreshLinkSession = null
        },
        onAddNew = { showDownloadDialog(url, filename, userAgent, referer, cookies, pageUrl = pageUrl) }
    )
}
