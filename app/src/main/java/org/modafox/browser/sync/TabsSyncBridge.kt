package org.modafox.browser.sync

import android.content.Context
import mozilla.appservices.remotetabs.RemoteTabRecord
import mozilla.appservices.remotetabs.TabsStore
import org.modafox.browser.tabs.TabSessionManager
import org.modafox.browser.util.runQuietly

internal object TabsSyncBridge {

    private const val MAX_LOCAL_TABS_TO_SYNC = 150

    fun pushLocalTabs(context: Context, profileId: String, tabsStore: TabsStore) {
        val savedTabs = runCatching { TabSessionManager.load(context) }.getOrDefault(emptyList())
        val records = savedTabs
            .asSequence()
            .filter { it.profileId == profileId }
            .filter { tab -> isSyncableWebUrl(tab.url) }
            .take(MAX_LOCAL_TABS_TO_SYNC)
            .mapIndexed { idx, tab ->
                val url = tab.url.trim()
                val title = tab.title.trim().ifBlank { url }
                RemoteTabRecord(
                    title = title,
                    urlHistory = listOf(url),
                    icon = null,
                    lastUsed = tab.lastActiveAt.takeIf { it > 0L } ?: System.currentTimeMillis(),
                    inactive = false,
                    pinned = tab.isPinned,
                    index = idx.toUInt()
                )
            }
            .toList()

        runQuietly { tabsStore.setLocalTabs(records) }
    }

    fun pullRemoteTabs(
        context: Context,
        profileId: String,
        currentDeviceId: String?,
        tabsStore: TabsStore
    ): List<SyncedDeviceTabs> {
        val rawClients = runCatching { tabsStore.getAll() }.getOrDefault(emptyList())
        val mapped = rawClients
            .asSequence()
            .filter { client -> currentDeviceId.isNullOrBlank() || client.clientId != currentDeviceId }
            .mapNotNull { client ->
                val tabs = client.remoteTabs
                    .asSequence()
                    .mapNotNull { rec ->
                        val url = rec.urlHistory.firstOrNull()?.trim().orEmpty()
                        if (!isSyncableWebUrl(url)) {
                            return@mapNotNull null
                        }
                        SyncedTabItem(
                            title = rec.title.trim().ifBlank { url },
                            url = url,
                            iconUrl = rec.icon?.takeIf { it.isNotBlank() },
                            lastUsedMs = rec.lastUsed
                        )
                    }
                    .sortedByDescending { it.lastUsedMs }
                    .toList()
                if (tabs.isEmpty()) return@mapNotNull null
                SyncedDeviceTabs(
                    clientId = client.clientId,
                    clientName = client.clientName.trim().ifBlank { client.clientId },
                    deviceType = client.deviceType,
                    lastModifiedMs = client.lastModified,
                    tabs = tabs
                )
            }
            .sortedByDescending { it.lastModifiedMs }
            .toList()

        SyncStorage.saveCachedRemoteTabs(context, profileId, mapped)
        SyncAccountManager.updateRemoteDeviceTabs(profileId, mapped)
        return mapped
    }
}
