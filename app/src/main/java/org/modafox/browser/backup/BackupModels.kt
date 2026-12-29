package org.modafox.browser.backup

internal const val BACKUP_FORMAT_VERSION = 1
internal const val BACKUP_FILE_EXTENSION = "modafox"
internal const val BACKUP_MIME_TYPE = "application/octet-stream"
internal const val MIN_BACKUP_PASSWORD_LENGTH = 8
internal const val PREF_LAST_BACKUP_AT = "backup_last_export_at"

internal enum class BackupRestoreMode { MERGE, REPLACE }

internal data class BackupSelection(
    val bookmarks: Boolean = true,
    val favorites: Boolean = true,
    val settings: Boolean = true,
    val profilesAndPermissions: Boolean = true,
    val tabs: Boolean = true,
    val history: Boolean = false,
    val extensions: Boolean = true,
    val passwords: Boolean = false,
    val creditCards: Boolean = false,
    val addresses: Boolean = false
) {
    val hasAny: Boolean
        get() = bookmarks || favorites || settings || profilesAndPermissions ||
            tabs || history || extensions || passwords || creditCards || addresses

    val requiresEncryption: Boolean
        get() = passwords || creditCards
}

internal data class BackupCounts(
    val bookmarks: Int = 0,
    val bookmarkFolders: Int = 0,
    val favorites: Int = 0,
    val history: Int = 0,
    val tabs: Int = 0,
    val tabGroups: Int = 0,
    val profiles: Int = 0,
    val sitePermissions: Int = 0,
    val shortcuts: Int = 0,
    val extensions: Int = 0,
    val passwords: Int = 0,
    val creditCards: Int = 0,
    val addresses: Int = 0,
    val hasSettings: Boolean = false
) {
    val profilesAndPermissionsTotal: Int get() = profiles + sitePermissions + shortcuts
}

internal data class BackupExtensionEntry(
    val id: String,
    val name: String,
    val amoUrl: String?,
    val enabled: Boolean,
    val allowedInPrivate: Boolean
)

internal data class BackupPreview(
    val formatVersion: Int,
    val appVersion: String,
    val createdAtMillis: Long,
    val encrypted: Boolean,
    val counts: BackupCounts,
    val extensions: List<BackupExtensionEntry>,
    val zipBytes: ByteArray
)

internal sealed class BackupInspectResult {
    data class Ready(val preview: BackupPreview) : BackupInspectResult()
    object NeedsPassword : BackupInspectResult()
    object WrongPassword : BackupInspectResult()
    data class NewerVersion(val foundVersion: Int) : BackupInspectResult()
    data class Invalid(val reason: String? = null) : BackupInspectResult()
}

internal data class BackupRestoreResult(
    val bookmarksRestored: Int = 0,
    val favoritesRestored: Int = 0,
    val historyRestored: Int = 0,
    val tabsRestored: Int = 0,
    val profilesRestored: Int = 0,
    val permissionsRestored: Int = 0,
    val passwordsRestored: Int = 0,
    val creditCardsRestored: Int = 0,
    val addressesRestored: Int = 0,
    val settingsRestored: Boolean = false,
    val missingExtensions: List<BackupExtensionEntry> = emptyList(),
    val needsRestart: Boolean = false
)
