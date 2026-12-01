package org.modafox.browser.browser.delegates

import android.app.ActivityManager
import org.modafox.browser.browser.MainActivity

internal const val MAX_LIVE_BACKGROUND_TABS = 6
internal const val BACKGROUND_TRIM_KEEP_LIVE = 2
private const val GIB = 1024L * 1024L * 1024L

private var cachedLiveTabBudget = -1

internal fun MainActivity.liveBackgroundTabBudget(): Int {
    if (cachedLiveTabBudget < 0) {
        val manager = getSystemService(ActivityManager::class.java)
        val memory = ActivityManager.MemoryInfo()
        manager?.getMemoryInfo(memory)
        cachedLiveTabBudget = when {
            manager == null -> MAX_LIVE_BACKGROUND_TABS
            manager.isLowRamDevice -> 1
            memory.totalMem < 3 * GIB -> 2
            memory.totalMem < 5 * GIB -> 4
            else -> MAX_LIVE_BACKGROUND_TABS
        }
    }
    return cachedLiveTabBudget
}

internal fun MainActivity.trimBackgroundTabs(keepLive: Int = MAX_LIVE_BACKGROUND_TABS) {
    val activeId = tabManager.activeTab?.id
    tabManager.tabs
        .filter { it.id != activeId && it.webView.canHibernate() }
        .sortedWith(compareByDescending<org.modafox.browser.tabs.BrowserTab> { it.isPinned }.thenByDescending { it.lastActiveAt })
        .drop(minOf(keepLive, liveBackgroundTabBudget()))
        .forEach { it.webView.hibernate() }
}

internal fun MainActivity.hibernateActiveTabIfHidden() {
    if (lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED)) return
    tabManager.activeTab?.webView?.hibernate(force = true)
}

internal fun MainActivity.suspendInactiveTabs() {
    val setting = org.modafox.browser.tabs.TabSuspendPolicy.normalize(
        prefs.getString(org.modafox.browser.tabs.TabSuspendPolicy.PREF_SUSPEND_INACTIVE_TABS, null)
    )
    if (setting == org.modafox.browser.tabs.TabSuspendPolicy.NEVER) return
    tabManager.touchActive()
    val activeId = tabManager.activeTab?.id ?: return
    val threshold = org.modafox.browser.tabs.TabSuspendPolicy.thresholdMillis(setting)
    val now = System.currentTimeMillis()
    var count = 0
    tabManager.tabs.forEach { tab ->
        if (tab.id != activeId &&
            !tab.isIncognito &&
            !tab.isRefreshLinkTab &&
            !tabManager.isGhostTab(tab) &&
            now - tab.lastActiveAt >= threshold &&
            tab.webView.suspendTab()
        ) {
            count++
        }
    }
    if (count > 0) uiState.tabsRevision++
}

internal fun MainActivity.suspendTabs(tabIds: List<String>): Int {
    val activeId = tabManager.activeTab?.id
    val idSet = tabIds.toSet()
    var count = 0
    tabManager.tabs.forEach { tab ->
        if (tab.id in idSet && tab.id != activeId && !tabManager.isGhostTab(tab) && tab.webView.suspendTab()) {
            count++
        }
    }
    if (count > 0) uiState.tabsRevision++
    return count
}

internal fun MainActivity.suspendBackgroundTabs(): Int {
    val activeId = tabManager.activeTab?.id
    val candidates = tabManager.tabs
        .filter { it.id != activeId && !it.isIncognito && !it.isRefreshLinkTab && !tabManager.isGhostTab(it) }
        .map { it.id }
    return suspendTabs(candidates)
}
