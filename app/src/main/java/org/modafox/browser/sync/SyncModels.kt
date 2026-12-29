package org.modafox.browser.sync

import androidx.compose.runtime.Immutable
import mozilla.appservices.sync15.DeviceType
import org.modafox.browser.browser.home.MODAFOX_HOME_HOST
import org.modafox.browser.browser.home.isModaFoxHomeUrl
import org.modafox.browser.profiles.ProfileRepository

enum class SyncConnectionState {
    SIGNED_OUT,
    SIGNING_IN,
    CONNECTED,
    AUTH_ISSUES
}

enum class SyncFrequency(val intervalMinutes: Long) {
    MANUAL(0L),
    MINUTES_15(15L),
    HOURS_1(60L),
    HOURS_6(360L);

    companion object {
        fun fromName(name: String?): SyncFrequency =
            entries.firstOrNull { it.name == name } ?: HOURS_1
    }
}

@Immutable
data class SyncPreferences(
    val bookmarksEnabled: Boolean = true,
    val historyEnabled: Boolean = true,
    val tabsEnabled: Boolean = true,
    val passwordsEnabled: Boolean = true,
    val creditCardsEnabled: Boolean = true,
    val addressesEnabled: Boolean = true,
    val sendTabEnabled: Boolean = true,
    val frequency: SyncFrequency = SyncFrequency.HOURS_1,
    val wifiOnly: Boolean = false
) {
    fun enabledEngines(): List<String> = buildList {
        if (bookmarksEnabled) add("bookmarks")
        if (historyEnabled) add("history")
        if (tabsEnabled) add("tabs")
        if (passwordsEnabled) add("passwords")
        if (creditCardsEnabled) add("creditcards")
        if (addressesEnabled) add("addresses")
    }
}

@Immutable
data class SyncedTabItem(
    val title: String,
    val url: String,
    val iconUrl: String?,
    val lastUsedMs: Long
)

@Immutable
data class SyncedDeviceTabs(
    val clientId: String,
    val clientName: String,
    val deviceType: DeviceType,
    val lastModifiedMs: Long,
    val tabs: List<SyncedTabItem>
)

@Immutable
data class ReceivedTabNotification(
    val senderName: String?,
    val title: String,
    val url: String
)

@Immutable
data class RemoteTabsCloseRequest(
    val profileId: String,
    val urls: List<String>
)

@Immutable
data class SyncAccountProfile(
    val uid: String,
    val email: String,
    val displayName: String?,
    val avatarUrl: String?,
    val isDefaultAvatar: Boolean
) {
    val label: String get() = displayName?.takeIf { it.isNotBlank() } ?: email
}

@Immutable
data class SyncDeviceInfo(
    val id: String,
    val displayName: String,
    val deviceType: DeviceType,
    val isCurrentDevice: Boolean,
    val lastAccessTimeMs: Long?,
    val supportsSendTab: Boolean,
    val supportsCloseTabs: Boolean = false
)

@Immutable
data class SyncServerConfig(
    val customFxaUrl: String = "",
    val customTokenServerUrl: String = ""
) {
    val isCustom: Boolean
        get() = customFxaUrl.isNotBlank() || customTokenServerUrl.isNotBlank()
}

@Immutable
data class SyncProfileSummary(
    val profileId: String,
    val isSignedIn: Boolean,
    val hasAuthIssues: Boolean,
    val email: String?,
    val displayName: String?,
    val avatarUrl: String?,
    val lastRefreshedAtMs: Long,
    val lastSyncedAtMs: Long = 0L,
    val isDefaultAvatar: Boolean = false
) {
    val label: String? get() = displayName?.takeIf { it.isNotBlank() } ?: email?.takeIf { it.isNotBlank() }
    val customAvatarUrl: String?
        get() = avatarUrl?.takeIf { isSignedIn && !isDefaultAvatar && it.isNotBlank() }
    val latestActivityMs: Long get() = maxOf(lastSyncedAtMs, lastRefreshedAtMs)
}

@Immutable
data class SyncUiState(
    val profileId: String = "",
    val profileName: String = "",
    val profileColor: Int = ProfileRepository.defaultColor,
    val isDefaultProfile: Boolean = true,
    val isTemporaryProfile: Boolean = false,
    val connectionState: SyncConnectionState = SyncConnectionState.SIGNED_OUT,
    val accountProfile: SyncAccountProfile? = null,
    val deviceName: String = "",
    val devices: List<SyncDeviceInfo> = emptyList(),
    val serverConfig: SyncServerConfig = SyncServerConfig(),
    val syncPreferences: SyncPreferences = SyncPreferences(),
    val lastRefreshedAtMs: Long = 0L,
    val lastSyncedAtMs: Long = 0L,
    val isBusy: Boolean = false,
    val isSyncing: Boolean = false,
    val errorMessage: String? = null
)

internal fun isSyncableWebUrl(url: String): Boolean {
    val trimmed = url.trim()
    val withoutScheme = when {
        trimmed.startsWith("http://", ignoreCase = true) -> trimmed.substring(7)
        trimmed.startsWith("https://", ignoreCase = true) -> trimmed.substring(8)
        else -> return false
    }
    if (withoutScheme.isEmpty()) return false
    val authority = withoutScheme.substringBefore('/').substringBefore('?').substringBefore('#')
    val host = authority.substringAfterLast('@').substringBefore(':').lowercase()
    if (host.isEmpty() || host == MODAFOX_HOME_HOST) return false
    return !isModaFoxHomeUrl(trimmed)
}

internal fun filterSyncedDevices(
    devices: List<SyncedDeviceTabs>,
    query: String
): List<SyncedDeviceTabs> {
    val needle = query.trim()
    if (needle.isEmpty()) return devices
    return devices.mapNotNull { device ->
        if (device.clientName.contains(needle, ignoreCase = true)) {
            device
        } else {
            val matchedTabs = device.tabs.filter { tab ->
                tab.title.contains(needle, ignoreCase = true) ||
                    tab.url.contains(needle, ignoreCase = true)
            }
            if (matchedTabs.isEmpty()) null else device.copy(tabs = matchedTabs)
        }
    }
}

internal fun removeRemoteTab(
    devices: List<SyncedDeviceTabs>,
    clientId: String,
    url: String
): List<SyncedDeviceTabs> {
    val normalizedTarget = url.trim()
    return devices.mapNotNull { device ->
        if (device.clientId != clientId) {
            device
        } else {
            val remaining = device.tabs.filterNot { it.url.trim() == normalizedTarget }
            if (remaining.isEmpty()) null else device.copy(tabs = remaining)
        }
    }
}
