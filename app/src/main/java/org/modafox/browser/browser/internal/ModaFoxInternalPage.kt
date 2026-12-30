package org.modafox.browser.browser.internal

import android.content.Context
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.ui.graphics.vector.ImageVector
import org.modafox.browser.R
import org.modafox.browser.browser.home.MODAFOX_HOME_URL
import org.modafox.browser.browser.home.isModaFoxHomeUrl

internal const val MODAFOX_INTERNAL_SCHEME = "modafox"
internal const val MODAFOX_BOOKMARKS_URL = "modafox://bookmarks"
internal const val MODAFOX_HISTORY_URL = "modafox://history"
internal const val MODAFOX_DOWNLOADS_URL = "modafox://downloads"
private const val MODAFOX_HOME_ALIAS_URL = "modafox://home"
private const val BOOKMARKS_FOLDER_PREFIX = "$MODAFOX_BOOKMARKS_URL/folder/"
private const val INTERNAL_BACKING_PREFIX = "data:text/html;charset=utf-8,#modafox/"

internal enum class ModaFoxInternalPageKind {
    HOME,
    BOOKMARKS,
    HISTORY,
    DOWNLOADS;

    val isLibrary: Boolean
        get() = this != HOME
}

internal fun opensLibraryPagesInTabs(context: Context): Boolean =
    context.resources.configuration.smallestScreenWidthDp >= 600

internal fun defaultUrlForInternalPage(kind: ModaFoxInternalPageKind): String = when (kind) {
    ModaFoxInternalPageKind.HOME -> MODAFOX_HOME_URL
    ModaFoxInternalPageKind.BOOKMARKS -> MODAFOX_BOOKMARKS_URL
    ModaFoxInternalPageKind.HISTORY -> MODAFOX_HISTORY_URL
    ModaFoxInternalPageKind.DOWNLOADS -> MODAFOX_DOWNLOADS_URL
}

internal fun modaFoxBookmarksFolderUrl(folderId: Long?): String =
    if (folderId == null) MODAFOX_BOOKMARKS_URL else "$BOOKMARKS_FOLDER_PREFIX$folderId"

internal fun parseBookmarksFolderId(url: String?): Long? {
    if (url.isNullOrBlank()) return null
    val normalized = url.substringBefore('#').substringBefore('?').trimEnd('/')
    if (!normalized.startsWith(BOOKMARKS_FOLDER_PREFIX, ignoreCase = true)) return null
    val rawId = normalized.substring(BOOKMARKS_FOLDER_PREFIX.length)
    return rawId.toLongOrNull()
}

internal fun internalPageKindFor(url: String?): ModaFoxInternalPageKind? {
    if (url.isNullOrBlank()) return null
    if (isModaFoxHomeUrl(url)) return ModaFoxInternalPageKind.HOME
    val clean = url.substringBefore('#').substringBefore('?').trimEnd('/').lowercase()
    return when {
        clean == MODAFOX_HOME_ALIAS_URL -> ModaFoxInternalPageKind.HOME
        clean == MODAFOX_BOOKMARKS_URL || clean.startsWith(BOOKMARKS_FOLDER_PREFIX) -> ModaFoxInternalPageKind.BOOKMARKS
        clean == MODAFOX_HISTORY_URL -> ModaFoxInternalPageKind.HISTORY
        clean == MODAFOX_DOWNLOADS_URL -> ModaFoxInternalPageKind.DOWNLOADS
        else -> null
    }
}

internal fun isModaFoxInternalUrl(url: String?): Boolean = internalPageKindFor(url) != null

internal fun isModaFoxLibraryUrl(url: String?): Boolean = internalPageKindFor(url)?.isLibrary == true

internal fun normalizeModaFoxInternalUrl(input: String): String? {
    val clean = input.trim().substringBefore('#').substringBefore('?').trimEnd('/')
    val lower = clean.lowercase()
    return when {
        lower == MODAFOX_HOME_ALIAS_URL -> MODAFOX_HOME_URL
        lower == MODAFOX_BOOKMARKS_URL -> MODAFOX_BOOKMARKS_URL
        lower.startsWith(BOOKMARKS_FOLDER_PREFIX) -> {
            val id = clean.substring(BOOKMARKS_FOLDER_PREFIX.length).toLongOrNull()
            modaFoxBookmarksFolderUrl(id)
        }
        lower == MODAFOX_HISTORY_URL -> MODAFOX_HISTORY_URL
        lower == MODAFOX_DOWNLOADS_URL -> MODAFOX_DOWNLOADS_URL
        else -> null
    }
}

internal fun toInternalBackingUri(url: String?): String? {
    if (url.isNullOrBlank()) return null
    val normalized = normalizeModaFoxInternalUrl(url) ?: return null
    val kind = internalPageKindFor(normalized) ?: return null
    if (!kind.isLibrary) return null
    val suffix = normalized.removePrefix("$MODAFOX_INTERNAL_SCHEME://")
    return INTERNAL_BACKING_PREFIX + suffix
}

internal fun fromInternalBackingUri(raw: String?): String? {
    if (raw.isNullOrBlank()) return null
    if (!raw.startsWith(INTERNAL_BACKING_PREFIX, ignoreCase = true)) return null
    val suffix = raw.substring(INTERNAL_BACKING_PREFIX.length)
    return normalizeModaFoxInternalUrl("$MODAFOX_INTERNAL_SCHEME://$suffix")
}

internal fun isInternalBackingUri(raw: String?): Boolean = fromInternalBackingUri(raw) != null

internal fun internalPageTitle(context: Context, kind: ModaFoxInternalPageKind): String = when (kind) {
    ModaFoxInternalPageKind.HOME -> context.getString(R.string.new_tab)
    ModaFoxInternalPageKind.BOOKMARKS -> context.getString(R.string.bookmarks_title)
    ModaFoxInternalPageKind.HISTORY -> context.getString(R.string.history_title)
    ModaFoxInternalPageKind.DOWNLOADS -> context.getString(R.string.downloads_title)
}

internal fun internalPageTitleForUrl(context: Context, url: String?): String? =
    internalPageKindFor(url)?.let { internalPageTitle(context, it) }

internal fun internalPageIcon(kind: ModaFoxInternalPageKind): ImageVector = when (kind) {
    ModaFoxInternalPageKind.HOME -> Icons.Outlined.Home
    ModaFoxInternalPageKind.BOOKMARKS -> Icons.Filled.Bookmarks
    ModaFoxInternalPageKind.HISTORY -> Icons.Filled.History
    ModaFoxInternalPageKind.DOWNLOADS -> Icons.Filled.Download
}
