package org.modafox.browser.sync

import android.content.Context
import mozilla.appservices.places.BookmarkRoot
import mozilla.appservices.places.PlacesReaderConnection
import mozilla.appservices.places.PlacesWriterConnection
import mozilla.appservices.places.uniffi.BookmarkItem
import org.modafox.browser.R
import org.modafox.browser.bookmarks.BookmarkManager
import org.modafox.browser.bookmarks.SyncLocalFolder
import org.modafox.browser.bookmarks.SyncRemoteBookmark
import org.modafox.browser.bookmarks.SyncRemoteFolder
import org.modafox.browser.util.runQuietly

internal object BookmarksSyncBridge {

    const val DESKTOP_CONTAINER_GUID = "modafox_desktop_root"

    private val FIREFOX_ROOT_GUIDS = setOf(
        BookmarkRoot.Root.id,
        BookmarkRoot.Menu.id,
        BookmarkRoot.Toolbar.id,
        BookmarkRoot.Unfiled.id,
        BookmarkRoot.Mobile.id
    )

    private val PROTECTED_GUIDS = FIREFOX_ROOT_GUIDS + DESKTOP_CONTAINER_GUID

    fun pushLocalChanges(context: Context, profileId: String, writer: PlacesWriterConnection) {
        val snapshot = BookmarkManager.getSyncSnapshotForProfile(context, profileId)

        // 1. Push deletions first so deleted items are not re-uploaded.
        if (snapshot.tombstones.isNotEmpty()) {
            val applied = mutableListOf<String>()
            for (guid in snapshot.tombstones) {
                if (guid in PROTECTED_GUIDS) {
                    applied.add(guid)
                    continue
                }
                runQuietly { writer.deleteBookmarkNode(guid) }
                applied.add(guid)
            }
            BookmarkManager.clearTombstones(context, profileId, applied)
        }

        // 2. Push folders top-down (parents before children).
        val folderGuidByLocalId = HashMap<Long, String>()
        val folderById = snapshot.folders.associateBy { it.id }
        snapshot.folders.forEach { folder ->
            folder.syncGuid?.takeIf { it.isNotBlank() }?.let { folderGuidByLocalId[folder.id] = it }
        }

        val orderedFolders = topoSortFolders(snapshot.folders)
        for (folder in orderedFolders) {
            val existingGuid = folder.syncGuid
            if (existingGuid == DESKTOP_CONTAINER_GUID) continue

            val parentGuid = resolvePlacesParentGuid(folder.parentId, folderGuidByLocalId, folderById)
            if (existingGuid.isNullOrBlank()) {
                val createdGuid = runCatching {
                    writer.createFolder(parentGUID = parentGuid, title = folder.name, position = null)
                }.getOrNull()
                if (!createdGuid.isNullOrBlank()) {
                    folderGuidByLocalId[folder.id] = createdGuid
                    BookmarkManager.markFolderSynced(context, folder.id, createdGuid)
                }
            } else if (folder.syncDirty && existingGuid !in FIREFOX_ROOT_GUIDS) {
                val ok = runCatching {
                    val existingNode = writer.getBookmark(existingGuid)
                    if (existingNode is BookmarkItem.Folder) {
                        writer.updateBookmark(
                            guid = existingGuid,
                            parentGuid = parentGuid,
                            position = null,
                            title = folder.name,
                            url = null
                        )
                    } else {
                        val recreated = writer.createFolder(parentGUID = parentGuid, title = folder.name, position = null)
                        folderGuidByLocalId[folder.id] = recreated
                        BookmarkManager.markFolderSynced(context, folder.id, recreated)
                        return@runCatching true
                    }
                    true
                }.getOrDefault(false)
                if (ok) {
                    BookmarkManager.markFolderSynced(context, folder.id, existingGuid)
                }
            }
        }

        // 3. Push bookmarks.
        for (bm in snapshot.bookmarks) {
            if (!isSyncableUrl(bm.url)) continue
            val parentGuid = resolvePlacesParentGuid(bm.folderId, folderGuidByLocalId, folderById)
            val existingGuid = bm.syncGuid
            if (existingGuid.isNullOrBlank()) {
                val matchedExisting = runCatching {
                    writer.getBookmarksWithURL(bm.url)
                        .filterIsInstance<BookmarkItem.Bookmark>()
                        .firstOrNull { it.b.parentGuid == parentGuid }
                        ?.b?.guid
                }.getOrNull()
                val guid = matchedExisting ?: runCatching {
                    writer.createBookmarkItem(
                        parentGUID = parentGuid,
                        url = bm.url,
                        title = bm.title.ifBlank { bm.url },
                        position = null
                    )
                }.getOrNull()
                if (!guid.isNullOrBlank()) {
                    BookmarkManager.markBookmarkSynced(context, bm.id, guid)
                }
            } else if (bm.syncDirty) {
                val ok = runCatching {
                    val existingNode = writer.getBookmark(existingGuid)
                    if (existingNode is BookmarkItem.Bookmark) {
                        writer.updateBookmark(
                            guid = existingGuid,
                            parentGuid = parentGuid,
                            position = null,
                            title = bm.title.ifBlank { bm.url },
                            url = bm.url
                        )
                    } else {
                        val recreated = writer.createBookmarkItem(
                            parentGUID = parentGuid,
                            url = bm.url,
                            title = bm.title.ifBlank { bm.url },
                            position = null
                        )
                        BookmarkManager.markBookmarkSynced(context, bm.id, recreated)
                        return@runCatching true
                    }
                    true
                }.getOrDefault(false)
                if (ok) {
                    BookmarkManager.markBookmarkSynced(context, bm.id, existingGuid)
                }
            }
        }
    }

    fun pullRemoteTree(context: Context, profileId: String, reader: PlacesReaderConnection) {
        val remoteFolders = mutableListOf<SyncRemoteFolder>()
        val remoteBookmarks = mutableListOf<SyncRemoteBookmark>()

        // Mobile root maps directly to ModaFox root (parentGuid = null).
        val mobileTree = runCatching {
            reader.getBookmarksTree(BookmarkRoot.Mobile.id, recursive = true)
        }.getOrNull() as? BookmarkItem.Folder
        mobileTree?.f?.childNodes.orEmpty().forEach { child ->
            collectNode(child, parentGuid = null, remoteFolders, remoteBookmarks)
        }

        // Desktop roots sit neatly inside a single "Desktop Bookmarks" folder when non-empty.
        val desktopRoots = listOf(
            BookmarkRoot.Toolbar.id to context.getString(R.string.sync_bookmarks_folder_toolbar),
            BookmarkRoot.Menu.id to context.getString(R.string.sync_bookmarks_folder_menu),
            BookmarkRoot.Unfiled.id to context.getString(R.string.sync_bookmarks_folder_other)
        )
        val nonEmptyDesktop = mutableListOf<Triple<String, String, BookmarkItem.Folder>>()
        for ((rootGuid, displayName) in desktopRoots) {
            val tree = runCatching { reader.getBookmarksTree(rootGuid, recursive = true) }
                .getOrNull() as? BookmarkItem.Folder ?: continue
            if (!tree.f.childNodes.isNullOrEmpty()) {
                nonEmptyDesktop.add(Triple(rootGuid, displayName, tree))
            }
        }

        if (nonEmptyDesktop.isNotEmpty()) {
            remoteFolders.add(
                SyncRemoteFolder(
                    guid = DESKTOP_CONTAINER_GUID,
                    name = context.getString(R.string.sync_bookmarks_folder_desktop),
                    parentGuid = null,
                    dateAddedMs = 0L
                )
            )
            for ((rootGuid, displayName, tree) in nonEmptyDesktop) {
                remoteFolders.add(
                    SyncRemoteFolder(
                        guid = rootGuid,
                        name = displayName,
                        parentGuid = DESKTOP_CONTAINER_GUID,
                        dateAddedMs = tree.f.dateAdded
                    )
                )
                tree.f.childNodes.orEmpty().forEach { child ->
                    collectNode(child, parentGuid = rootGuid, remoteFolders, remoteBookmarks)
                }
            }
        }

        BookmarkManager.applySyncedTree(context, profileId, remoteFolders, remoteBookmarks)
    }

    private fun collectNode(
        node: BookmarkItem,
        parentGuid: String?,
        outFolders: MutableList<SyncRemoteFolder>,
        outBookmarks: MutableList<SyncRemoteBookmark>
    ) {
        when (node) {
            is BookmarkItem.Folder -> {
                val f = node.f
                outFolders.add(
                    SyncRemoteFolder(
                        guid = f.guid,
                        name = f.title.orEmpty().ifBlank { "Folder" },
                        parentGuid = parentGuid,
                        dateAddedMs = f.dateAdded
                    )
                )
                f.childNodes.orEmpty().forEach { child ->
                    collectNode(child, parentGuid = f.guid, outFolders, outBookmarks)
                }
            }
            is BookmarkItem.Bookmark -> {
                val b = node.b
                if (b.url.isNotBlank()) {
                    outBookmarks.add(
                        SyncRemoteBookmark(
                            guid = b.guid,
                            url = b.url,
                            title = b.title.orEmpty().ifBlank { b.url },
                            parentGuid = parentGuid,
                            dateAddedMs = b.dateAdded
                        )
                    )
                }
            }
            is BookmarkItem.Separator -> Unit
        }
    }

    private fun resolvePlacesParentGuid(
        localParentId: Long?,
        guidByLocalId: Map<Long, String>,
        folderById: Map<Long, SyncLocalFolder>
    ): String {
        if (localParentId == null) return BookmarkRoot.Mobile.id
        val guid = guidByLocalId[localParentId]
        if (guid == DESKTOP_CONTAINER_GUID) return BookmarkRoot.Unfiled.id
        if (!guid.isNullOrBlank()) return guid
        val parentFolder = folderById[localParentId]
        return if (parentFolder?.syncGuid == DESKTOP_CONTAINER_GUID) {
            BookmarkRoot.Unfiled.id
        } else {
            BookmarkRoot.Mobile.id
        }
    }

    private fun topoSortFolders(folders: List<SyncLocalFolder>): List<SyncLocalFolder> {
        val byId = folders.associateBy { it.id }
        val visited = HashSet<Long>()
        val result = ArrayList<SyncLocalFolder>(folders.size)
        fun visit(folder: SyncLocalFolder, stack: MutableSet<Long>) {
            if (!visited.add(folder.id)) return
            stack.add(folder.id)
            val parent = folder.parentId?.let { byId[it] }
            if (parent != null && parent.id !in stack) {
                visit(parent, stack)
            }
            stack.remove(folder.id)
            result.add(folder)
        }
        val stack = HashSet<Long>()
        folders.forEach { visit(it, stack) }
        return result
    }

    private fun isSyncableUrl(url: String): Boolean {
        val trimmed = url.trim()
        return isSyncableWebUrl(trimmed) ||
            trimmed.startsWith("javascript:", ignoreCase = true) ||
            trimmed.startsWith("about:", ignoreCase = true)
    }
}
