package org.modafox.browser.browser.delegates

import org.modafox.browser.browser.MainActivity
import org.modafox.browser.extensions.ModaFoxExtensions

internal fun MainActivity.setupExtensions() {
    ModaFoxExtensions.tabOpenerOwner = this
    ModaFoxExtensions.tabOpener = { url, active, isPrivate ->
        runCatching {
            val openerId = tabManager.activeTab?.id
            val resolvedUrl = if (url == "about:blank") getHomepageUrl(isPrivate) else url
            if (active) {
                openNewTab(
                    isIncognito = isPrivate,
                    url = resolvedUrl,
                    openerTabId = openerId,
                    profileId = org.modafox.browser.profiles.WebProfiles.DEFAULT_ID
                )
                tabManager.activeTab?.webView?.session
            } else {
                val tab = openNewTabInBackground(
                    url = resolvedUrl,
                    openerTabId = openerId,
                    isIncognitoOverride = isPrivate
                )
                tab.webView.session
            }
        }.getOrNull()
    }
    ModaFoxExtensions.tabCloser = { session ->
        val index = tabManager.tabs.indexOfFirst { it.webView.session === session }
        if (index != -1) {
            onTabClosed(index)
            true
        } else {
            false
        }
    }
    ModaFoxExtensions.tabUpdater = { session, details ->
        val tab = tabManager.tabs.firstOrNull { it.webView.session === session }
        if (tab == null) {
            false
        } else {
            details.url?.takeIf { it.isNotBlank() }?.let { newUrl ->
                tab.webView.loadUrl(newUrl)
            }
            details.muted?.let { wantMuted ->
                if (tab.webView.audioState.muted != wantMuted) tab.webView.setAudioMuted(wantMuted)
            }
            details.pinned?.let { wantPinned ->
                if (tab.isPinned != wantPinned) {
                    tabManager.setPinned(listOf(tab.id), wantPinned)
                    onTabGroupsChanged()
                }
            }
            if (details.active == true && tabManager.activeTab?.id != tab.id) {
                focusTabById(tab.id)
            }
            true
        }
    }
}

internal fun MainActivity.teardownExtensions() {
    if (ModaFoxExtensions.tabOpenerOwner === this) {
        ModaFoxExtensions.tabOpener = null
        ModaFoxExtensions.tabCloser = null
        ModaFoxExtensions.tabUpdater = null
        ModaFoxExtensions.tabOpenerOwner = null
    }
}
