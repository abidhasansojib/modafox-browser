package org.modafox.browser.bookmarks

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.modafox.browser.profiles.ActiveProfile
import org.json.JSONArray
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import org.modafox.browser.util.runQuietly

internal data class SyncLocalFolder(
    val id: Long,
    val name: String,
    val parentId: Long?,
    val createdAt: Long,
    val syncGuid: String?,
    val syncDirty: Boolean
)

internal data class SyncLocalBookmark(
    val id: Long,
    val url: String,
    val title: String,
    val addedAt: Long,
    val folderId: Long?,
    val syncGuid: String?,
    val syncDirty: Boolean
)

internal data class SyncRemoteFolder(
    val guid: String,
    val name: String,
    val parentGuid: String?,
    val dateAddedMs: Long
)

internal data class SyncRemoteBookmark(
    val guid: String,
    val url: String,
    val title: String,
    val parentGuid: String?,
    val dateAddedMs: Long
)

internal data class BookmarkSyncSnapshot(
    val folders: List<SyncLocalFolder>,
    val bookmarks: List<SyncLocalBookmark>,
    val tombstones: List<String>
)

object BookmarkManager {

    private const val LEGACY_PREFS_NAME = "modafox_bookmarks"
    private const val LEGACY_KEY = "bookmarks"

    private val PROTECTED_SYNC_GUIDS = setOf(
        "root________",
        "menu________",
        "toolbar_____",
        "unfiled_____",
        "mobile______",
        "modafox_desktop_root"
    )

    private val _revision = MutableStateFlow(0L)
    val revision: StateFlow<Long> = _revision.asStateFlow()

    private fun bumpRevision() {
        _revision.update { it + 1L }
    }

    private val BOOKMARK_COLUMNS = arrayOf(
        BookmarkDatabase.COL_ID, BookmarkDatabase.COL_URL, BookmarkDatabase.COL_TITLE,
        BookmarkDatabase.COL_FAVICON_URL, BookmarkDatabase.COL_LAST_VISIT,
        BookmarkDatabase.COL_ADDED_AT, BookmarkDatabase.COL_BOOKMARK_FOLDER_ID
    )

    private val FOLDER_COLUMNS = arrayOf(
        BookmarkDatabase.COL_FOLDER_ID, BookmarkDatabase.COL_FOLDER_NAME,
        BookmarkDatabase.COL_FOLDER_PARENT_ID, BookmarkDatabase.COL_FOLDER_CREATED_AT
    )

    @Volatile private var db: BookmarkDatabase? = null
    private val urlSetCache = ConcurrentHashMap<String, Set<String>>()

    private fun pid(context: Context): String = ActiveProfile.id(context)

    private const val IN_PROFILE = "${BookmarkDatabase.COL_PROFILE_ID} = ?"

    private fun db(context: Context): BookmarkDatabase {
        return db ?: synchronized(this) {
            db ?: BookmarkDatabase(context.applicationContext).also {
                db = it
                migrateLegacyPrefs(context, it)
            }
        }
    }

    private fun invalidateUrlCache(profileId: String) {
        urlSetCache.remove(profileId)
    }

    private fun loadUrlSet(context: Context, profileId: String): Set<String> {
        val cursor = db(context).readableDatabase.query(
            BookmarkDatabase.TABLE,
            arrayOf(BookmarkDatabase.COL_URL),
            IN_PROFILE,
            arrayOf(profileId),
            null, null, null
        )
        val urls = HashSet<String>()
        cursor.use { while (it.moveToNext()) urls.add(it.getString(0)) }
        urlSetCache[profileId] = urls
        return urls
    }

    private fun migrateLegacyPrefs(context: Context, database: BookmarkDatabase) {
        val prefs = context.getSharedPreferences(LEGACY_PREFS_NAME, Context.MODE_PRIVATE)
        if (!prefs.contains(LEGACY_KEY)) return
        val json = prefs.getString(LEGACY_KEY, null) ?: return
        val writable = database.writableDatabase
        runQuietly {
            val array = JSONArray(json)
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val values = ContentValues().apply {
                    put(BookmarkDatabase.COL_URL, obj.getString("url"))
                    put(BookmarkDatabase.COL_TITLE, obj.optString("title", ""))
                    put(BookmarkDatabase.COL_FAVICON_URL, obj.optString("faviconUrl", ""))
                    put(BookmarkDatabase.COL_ADDED_AT, obj.optLong("addedAt", System.currentTimeMillis()))
                    put(BookmarkDatabase.COL_LAST_VISIT, obj.optLong("lastVisit", 0L))
                }
                writable.insertWithOnConflict(BookmarkDatabase.TABLE, null, values, SQLiteDatabase.CONFLICT_IGNORE)
            }
        }
        prefs.edit().remove(LEGACY_KEY).apply()
    }

    private fun readBookmark(cursor: Cursor): Bookmark {
        return Bookmark(
            id = cursor.getLong(0),
            url = cursor.getString(1),
            title = cursor.getString(2),
            faviconUrl = cursor.getString(3),
            lastVisit = cursor.getLong(4),
            addedAt = cursor.getLong(5),
            folderId = if (cursor.isNull(6)) null else cursor.getLong(6)
        )
    }

    private fun readFolder(cursor: Cursor): BookmarkFolder {
        return BookmarkFolder(
            id = cursor.getLong(0),
            name = cursor.getString(1),
            parentId = if (cursor.isNull(2)) null else cursor.getLong(2),
            createdAt = cursor.getLong(3)
        )
    }

    fun getAll(context: Context, profileId: String = pid(context)): MutableList<Bookmark> {
        val cursor = db(context).readableDatabase.query(
            BookmarkDatabase.TABLE, BOOKMARK_COLUMNS,
            IN_PROFILE, arrayOf(profileId), null, null,
            "${BookmarkDatabase.COL_ADDED_AT} DESC"
        )
        val list = mutableListOf<Bookmark>()
        cursor.use { while (it.moveToNext()) list.add(readBookmark(it)) }
        return list
    }

    fun getAllFoldersFlat(context: Context, profileId: String = pid(context)): List<BookmarkFolder> {
        val cursor = db(context).readableDatabase.query(
            BookmarkDatabase.FOLDER_TABLE, FOLDER_COLUMNS,
            "${BookmarkDatabase.COL_FOLDER_PROFILE_ID} = ?", arrayOf(profileId), null, null,
            "${BookmarkDatabase.COL_FOLDER_NAME} COLLATE NOCASE ASC"
        )
        val list = mutableListOf<BookmarkFolder>()
        cursor.use { while (it.moveToNext()) list.add(readFolder(it)) }
        return list
    }

    fun createFolder(context: Context, name: String, parentId: Long?): Long {
        val values = ContentValues().apply {
            put(BookmarkDatabase.COL_FOLDER_NAME, name)
            if (parentId == null) putNull(BookmarkDatabase.COL_FOLDER_PARENT_ID) else put(BookmarkDatabase.COL_FOLDER_PARENT_ID, parentId)
            put(BookmarkDatabase.COL_FOLDER_CREATED_AT, System.currentTimeMillis())
            put(BookmarkDatabase.COL_FOLDER_PROFILE_ID, pid(context))
        }
        val id = db(context).writableDatabase.insert(BookmarkDatabase.FOLDER_TABLE, null, values)
        if (id != -1L) {
            bumpRevision()
            org.modafox.browser.sync.SyncAccountManager.scheduleDebouncedSync(context, "bookmarks")
        }
        return id
    }

    fun renameFolder(context: Context, folderId: Long, name: String) {
        val values = ContentValues().apply {
            put(BookmarkDatabase.COL_FOLDER_NAME, name)
            put(BookmarkDatabase.COL_SYNC_DIRTY, 1)
        }
        db(context).writableDatabase.update(
            BookmarkDatabase.FOLDER_TABLE, values,
            "${BookmarkDatabase.COL_FOLDER_ID} = ?", arrayOf(folderId.toString())
        )
        bumpRevision()
        org.modafox.browser.sync.SyncAccountManager.scheduleDebouncedSync(context, "bookmarks")
    }

    fun moveFolder(context: Context, folderId: Long, targetParentId: Long?) {
        if (targetParentId == folderId) return
        val values = ContentValues().apply {
            if (targetParentId == null) putNull(BookmarkDatabase.COL_FOLDER_PARENT_ID) else put(BookmarkDatabase.COL_FOLDER_PARENT_ID, targetParentId)
            put(BookmarkDatabase.COL_SYNC_DIRTY, 1)
        }
        db(context).writableDatabase.update(
            BookmarkDatabase.FOLDER_TABLE, values,
            "${BookmarkDatabase.COL_FOLDER_ID} = ?", arrayOf(folderId.toString())
        )
        bumpRevision()
        org.modafox.browser.sync.SyncAccountManager.scheduleDebouncedSync(context, "bookmarks")
    }

    fun deleteFolderRecursive(context: Context, folderId: Long) {
        val profileId = pid(context)
        val writable = db(context).writableDatabase
        writable.beginTransaction()
        try {
            deleteFolderInternal(writable, folderId, profileId)
            writable.setTransactionSuccessful()
        } finally {
            writable.endTransaction()
        }
        invalidateUrlCache(profileId)
        bumpRevision()
        org.modafox.browser.sync.SyncAccountManager.scheduleDebouncedSync(context, "bookmarks")
    }

    private fun recordTombstone(writable: SQLiteDatabase, guid: String?, kind: String, profileId: String) {
        if (guid.isNullOrBlank() || guid in PROTECTED_SYNC_GUIDS) return
        val values = ContentValues().apply {
            put(BookmarkDatabase.COL_SYNC_GUID, guid)
            put(BookmarkDatabase.COL_TOMB_KIND, kind)
            put(BookmarkDatabase.COL_PROFILE_ID, profileId)
        }
        writable.insertWithOnConflict(
            BookmarkDatabase.TOMBSTONE_TABLE,
            null,
            values,
            SQLiteDatabase.CONFLICT_REPLACE
        )
    }

    private fun deleteFolderInternal(writable: SQLiteDatabase, folderId: Long, profileId: String) {
        val childCursor = writable.query(
            BookmarkDatabase.FOLDER_TABLE, arrayOf(BookmarkDatabase.COL_FOLDER_ID),
            "${BookmarkDatabase.COL_FOLDER_PARENT_ID} = ?", arrayOf(folderId.toString()),
            null, null, null
        )
        val childIds = mutableListOf<Long>()
        childCursor.use { while (it.moveToNext()) childIds.add(it.getLong(0)) }
        childIds.forEach { deleteFolderInternal(writable, it, profileId) }

        writable.query(
            BookmarkDatabase.TABLE,
            arrayOf(BookmarkDatabase.COL_SYNC_GUID),
            "${BookmarkDatabase.COL_BOOKMARK_FOLDER_ID} = ?",
            arrayOf(folderId.toString()),
            null, null, null
        ).use { cursor ->
            while (cursor.moveToNext()) {
                recordTombstone(writable, cursor.getString(0), "bookmark", profileId)
            }
        }
        writable.query(
            BookmarkDatabase.FOLDER_TABLE,
            arrayOf(BookmarkDatabase.COL_SYNC_GUID),
            "${BookmarkDatabase.COL_FOLDER_ID} = ?",
            arrayOf(folderId.toString()),
            null, null, null
        ).use { cursor ->
            if (cursor.moveToFirst()) {
                recordTombstone(writable, cursor.getString(0), "folder", profileId)
            }
        }

        writable.delete(BookmarkDatabase.TABLE, "${BookmarkDatabase.COL_BOOKMARK_FOLDER_ID} = ?", arrayOf(folderId.toString()))
        writable.delete(BookmarkDatabase.FOLDER_TABLE, "${BookmarkDatabase.COL_FOLDER_ID} = ?", arrayOf(folderId.toString()))
    }

    fun moveBookmark(context: Context, url: String, targetFolderId: Long?) {
        val values = ContentValues().apply {
            if (targetFolderId == null) putNull(BookmarkDatabase.COL_BOOKMARK_FOLDER_ID) else put(BookmarkDatabase.COL_BOOKMARK_FOLDER_ID, targetFolderId)
            put(BookmarkDatabase.COL_SYNC_DIRTY, 1)
        }
        db(context).writableDatabase.update(
            BookmarkDatabase.TABLE, values,
            "${BookmarkDatabase.COL_URL} = ? AND $IN_PROFILE", arrayOf(url, pid(context))
        )
        bumpRevision()
        org.modafox.browser.sync.SyncAccountManager.scheduleDebouncedSync(context, "bookmarks")
    }

    fun updateBookmark(context: Context, oldUrl: String, newTitle: String, newUrl: String): Boolean {
        val profileId = pid(context)
        val values = ContentValues().apply {
            put(BookmarkDatabase.COL_TITLE, newTitle)
            put(BookmarkDatabase.COL_URL, newUrl)
            put(BookmarkDatabase.COL_SYNC_DIRTY, 1)
        }
        return runCatching {
            val updated = db(context).writableDatabase.update(
                BookmarkDatabase.TABLE, values,
                "${BookmarkDatabase.COL_URL} = ? AND $IN_PROFILE", arrayOf(oldUrl, profileId)
            ) > 0
            if (updated) {
                invalidateUrlCache(profileId)
                bumpRevision()
                org.modafox.browser.sync.SyncAccountManager.scheduleDebouncedSync(context, "bookmarks")
            }
            updated
        }.getOrDefault(false)
    }

    fun add(context: Context, bookmark: Bookmark): Boolean {
        val profileId = pid(context)
        val values = ContentValues().apply {
            put(BookmarkDatabase.COL_URL, bookmark.url)
            put(BookmarkDatabase.COL_TITLE, bookmark.title)
            put(BookmarkDatabase.COL_FAVICON_URL, bookmark.faviconUrl)
            put(BookmarkDatabase.COL_ADDED_AT, System.currentTimeMillis())
            put(BookmarkDatabase.COL_PROFILE_ID, profileId)
            put(BookmarkDatabase.COL_LAST_VISIT, bookmark.lastVisit)
            if (bookmark.folderId == null) putNull(BookmarkDatabase.COL_BOOKMARK_FOLDER_ID) else put(BookmarkDatabase.COL_BOOKMARK_FOLDER_ID, bookmark.folderId)
        }
        val rowId = db(context).writableDatabase.insertWithOnConflict(
            BookmarkDatabase.TABLE, null, values, SQLiteDatabase.CONFLICT_IGNORE
        )
        if (rowId == -1L) return false
        invalidateUrlCache(profileId)
        bumpRevision()
        org.modafox.browser.sync.SyncAccountManager.scheduleDebouncedSync(context, "bookmarks")
        return true
    }

    fun remove(context: Context, url: String) {
        val profileId = pid(context)
        val writable = db(context).writableDatabase
        writable.query(
            BookmarkDatabase.TABLE,
            arrayOf(BookmarkDatabase.COL_SYNC_GUID),
            "${BookmarkDatabase.COL_URL} = ? AND $IN_PROFILE",
            arrayOf(url, profileId),
            null, null, null
        ).use { cursor ->
            if (cursor.moveToFirst()) {
                recordTombstone(writable, cursor.getString(0), "bookmark", profileId)
            }
        }
        writable.delete(
            BookmarkDatabase.TABLE,
            "${BookmarkDatabase.COL_URL} = ? AND $IN_PROFILE",
            arrayOf(url, profileId)
        )
        invalidateUrlCache(profileId)
        bumpRevision()
        org.modafox.browser.sync.SyncAccountManager.scheduleDebouncedSync(context, "bookmarks")
    }

    fun updateLastVisit(context: Context, url: String) {
        val values = ContentValues().apply {
            put(BookmarkDatabase.COL_LAST_VISIT, System.currentTimeMillis())
        }
        db(context).writableDatabase.update(
            BookmarkDatabase.TABLE,
            values,
            "${BookmarkDatabase.COL_URL} = ? AND $IN_PROFILE",
            arrayOf(url, pid(context))
        )
    }

    fun search(context: Context, query: String): List<Bookmark> {
        val q = query.trim()
        if (q.isBlank()) return getAll(context)
        val cursor = db(context).readableDatabase.query(
            BookmarkDatabase.TABLE, BOOKMARK_COLUMNS,
            "(${BookmarkDatabase.COL_URL} LIKE ? OR ${BookmarkDatabase.COL_TITLE} LIKE ?) AND $IN_PROFILE",
            arrayOf("%$q%", "%$q%", pid(context)),
            null, null,
            "${BookmarkDatabase.COL_ADDED_AT} DESC"
        )
        val list = mutableListOf<Bookmark>()
        cursor.use { while (it.moveToNext()) list.add(readBookmark(it)) }
        return list
    }

    fun isBookmarkedCached(context: Context, url: String): Boolean? =
        urlSetCache[pid(context)]?.contains(url)

    fun isBookmarked(context: Context, url: String): Boolean {
        val profileId = pid(context)
        val cached = urlSetCache[profileId] ?: loadUrlSet(context, profileId)
        return url in cached
    }

    fun restoreBookmark(context: Context, bookmark: Bookmark) {
        val profileId = pid(context)
        val values = ContentValues().apply {
            put(BookmarkDatabase.COL_URL, bookmark.url)
            put(BookmarkDatabase.COL_TITLE, bookmark.title)
            put(BookmarkDatabase.COL_FAVICON_URL, bookmark.faviconUrl)
            put(BookmarkDatabase.COL_ADDED_AT, if (bookmark.addedAt > 0) bookmark.addedAt else System.currentTimeMillis())
            put(BookmarkDatabase.COL_PROFILE_ID, profileId)
            put(BookmarkDatabase.COL_LAST_VISIT, bookmark.lastVisit)
            if (bookmark.folderId == null) putNull(BookmarkDatabase.COL_BOOKMARK_FOLDER_ID) else put(BookmarkDatabase.COL_BOOKMARK_FOLDER_ID, bookmark.folderId)
        }
        db(context).writableDatabase.insertWithOnConflict(
            BookmarkDatabase.TABLE, null, values, SQLiteDatabase.CONFLICT_IGNORE
        )
        invalidateUrlCache(profileId)
    }

    fun removeProfile(context: Context, profileId: String) {
        val writable = db(context).writableDatabase
        writable.delete(BookmarkDatabase.TABLE, IN_PROFILE, arrayOf(profileId))
        writable.delete(BookmarkDatabase.FOLDER_TABLE, "${BookmarkDatabase.COL_FOLDER_PROFILE_ID} = ?", arrayOf(profileId))
        writable.delete(BookmarkDatabase.TOMBSTONE_TABLE, IN_PROFILE, arrayOf(profileId))
        invalidateUrlCache(profileId)
        bumpRevision()
    }

    internal fun clearSyncMetadataForProfile(context: Context, profileId: String) {
        val writable = db(context).writableDatabase
        writable.beginTransaction()
        try {
            val reset = ContentValues().apply {
                putNull(BookmarkDatabase.COL_SYNC_GUID)
                put(BookmarkDatabase.COL_SYNC_DIRTY, 0)
            }
            writable.update(BookmarkDatabase.TABLE, reset, IN_PROFILE, arrayOf(profileId))
            writable.update(
                BookmarkDatabase.FOLDER_TABLE,
                reset,
                "${BookmarkDatabase.COL_FOLDER_PROFILE_ID} = ?",
                arrayOf(profileId)
            )
            writable.delete(BookmarkDatabase.TOMBSTONE_TABLE, IN_PROFILE, arrayOf(profileId))
            writable.setTransactionSuccessful()
        } finally {
            writable.endTransaction()
        }
    }

    internal fun getSyncSnapshotForProfile(context: Context, profileId: String): BookmarkSyncSnapshot {
        val readable = db(context).readableDatabase
        val folders = mutableListOf<SyncLocalFolder>()
        readable.query(
            BookmarkDatabase.FOLDER_TABLE,
            arrayOf(
                BookmarkDatabase.COL_FOLDER_ID,
                BookmarkDatabase.COL_FOLDER_NAME,
                BookmarkDatabase.COL_FOLDER_PARENT_ID,
                BookmarkDatabase.COL_FOLDER_CREATED_AT,
                BookmarkDatabase.COL_SYNC_GUID,
                BookmarkDatabase.COL_SYNC_DIRTY
            ),
            "${BookmarkDatabase.COL_FOLDER_PROFILE_ID} = ?",
            arrayOf(profileId),
            null, null,
            "${BookmarkDatabase.COL_FOLDER_ID} ASC"
        ).use { c ->
            while (c.moveToNext()) {
                folders.add(
                    SyncLocalFolder(
                        id = c.getLong(0),
                        name = c.getString(1),
                        parentId = if (c.isNull(2)) null else c.getLong(2),
                        createdAt = c.getLong(3),
                        syncGuid = c.getString(4),
                        syncDirty = c.getInt(5) != 0
                    )
                )
            }
        }

        val bookmarks = mutableListOf<SyncLocalBookmark>()
        readable.query(
            BookmarkDatabase.TABLE,
            arrayOf(
                BookmarkDatabase.COL_ID,
                BookmarkDatabase.COL_URL,
                BookmarkDatabase.COL_TITLE,
                BookmarkDatabase.COL_ADDED_AT,
                BookmarkDatabase.COL_BOOKMARK_FOLDER_ID,
                BookmarkDatabase.COL_SYNC_GUID,
                BookmarkDatabase.COL_SYNC_DIRTY
            ),
            IN_PROFILE,
            arrayOf(profileId),
            null, null,
            "${BookmarkDatabase.COL_ID} ASC"
        ).use { c ->
            while (c.moveToNext()) {
                bookmarks.add(
                    SyncLocalBookmark(
                        id = c.getLong(0),
                        url = c.getString(1),
                        title = c.getString(2),
                        addedAt = c.getLong(3),
                        folderId = if (c.isNull(4)) null else c.getLong(4),
                        syncGuid = c.getString(5),
                        syncDirty = c.getInt(6) != 0
                    )
                )
            }
        }

        val tombstones = mutableListOf<String>()
        readable.query(
            BookmarkDatabase.TOMBSTONE_TABLE,
            arrayOf(BookmarkDatabase.COL_SYNC_GUID),
            IN_PROFILE,
            arrayOf(profileId),
            null, null, null
        ).use { c ->
            while (c.moveToNext()) {
                c.getString(0)?.takeIf { it.isNotBlank() }?.let(tombstones::add)
            }
        }

        return BookmarkSyncSnapshot(folders, bookmarks, tombstones)
    }

    internal fun markSyncedBatch(
        context: Context,
        folderUpdates: List<Pair<Long, String>>,
        bookmarkUpdates: List<Pair<Long, String>>
    ) {
        if (folderUpdates.isEmpty() && bookmarkUpdates.isEmpty()) return
        val writable = db(context).writableDatabase
        writable.beginTransaction()
        try {
            for ((folderId, guid) in folderUpdates) {
                val values = ContentValues().apply {
                    put(BookmarkDatabase.COL_SYNC_GUID, guid)
                    put(BookmarkDatabase.COL_SYNC_DIRTY, 0)
                }
                writable.update(
                    BookmarkDatabase.FOLDER_TABLE,
                    values,
                    "${BookmarkDatabase.COL_FOLDER_ID} = ?",
                    arrayOf(folderId.toString())
                )
            }
            for ((bookmarkId, guid) in bookmarkUpdates) {
                val values = ContentValues().apply {
                    put(BookmarkDatabase.COL_SYNC_GUID, guid)
                    put(BookmarkDatabase.COL_SYNC_DIRTY, 0)
                }
                writable.update(
                    BookmarkDatabase.TABLE,
                    values,
                    "${BookmarkDatabase.COL_ID} = ?",
                    arrayOf(bookmarkId.toString())
                )
            }
            writable.setTransactionSuccessful()
        } finally {
            writable.endTransaction()
        }
    }

    internal fun clearTombstones(context: Context, profileId: String, guids: Collection<String>) {
        if (guids.isEmpty()) return
        val writable = db(context).writableDatabase
        writable.beginTransaction()
        try {
            guids.forEach { guid ->
                writable.delete(
                    BookmarkDatabase.TOMBSTONE_TABLE,
                    "${BookmarkDatabase.COL_SYNC_GUID} = ? AND $IN_PROFILE",
                    arrayOf(guid, profileId)
                )
            }
            writable.setTransactionSuccessful()
        } finally {
            writable.endTransaction()
        }
    }

    internal fun applySyncedTree(
        context: Context,
        profileId: String,
        remoteFolders: List<SyncRemoteFolder>,
        remoteBookmarks: List<SyncRemoteBookmark>
    ) {
        data class ExistingFolderRow(
            val id: Long,
            val name: String,
            val parentId: Long?,
            val syncDirty: Boolean
        )
        data class ExistingBookmarkRow(
            val id: Long,
            val url: String,
            val title: String,
            val folderId: Long?,
            val syncGuid: String?,
            val syncDirty: Boolean
        )

        var changed = 0
        val writable = db(context).writableDatabase
        writable.beginTransaction()
        try {
            val folderIdByGuid = HashMap<String, Long>()
            val existingFolderById = HashMap<Long, ExistingFolderRow>()
            writable.query(
                BookmarkDatabase.FOLDER_TABLE,
                arrayOf(
                    BookmarkDatabase.COL_FOLDER_ID,
                    BookmarkDatabase.COL_FOLDER_NAME,
                    BookmarkDatabase.COL_FOLDER_PARENT_ID,
                    BookmarkDatabase.COL_SYNC_GUID,
                    BookmarkDatabase.COL_SYNC_DIRTY
                ),
                "${BookmarkDatabase.COL_FOLDER_PROFILE_ID} = ? AND ${BookmarkDatabase.COL_SYNC_GUID} IS NOT NULL",
                arrayOf(profileId),
                null, null, null
            ).use { c ->
                while (c.moveToNext()) {
                    val id = c.getLong(0)
                    val name = c.getString(1)
                    val parentId = if (c.isNull(2)) null else c.getLong(2)
                    val guid = c.getString(3)
                    val dirty = c.getInt(4) != 0
                    if (!guid.isNullOrBlank()) {
                        folderIdByGuid[guid] = id
                        existingFolderById[id] = ExistingFolderRow(id, name, parentId, dirty)
                    }
                }
            }

            val remoteFolderGuids = remoteFolders.mapTo(HashSet()) { it.guid }
            for (folder in remoteFolders) {
                val parentLocalId = folder.parentGuid?.let { folderIdByGuid[it] }
                val existingId = folderIdByGuid[folder.guid]
                if (existingId != null) {
                    val prev = existingFolderById[existingId]
                    if (prev == null || prev.name != folder.name || prev.parentId != parentLocalId || prev.syncDirty) {
                        val values = ContentValues().apply {
                            put(BookmarkDatabase.COL_FOLDER_NAME, folder.name)
                            if (parentLocalId == null) putNull(BookmarkDatabase.COL_FOLDER_PARENT_ID)
                            else put(BookmarkDatabase.COL_FOLDER_PARENT_ID, parentLocalId)
                            put(BookmarkDatabase.COL_SYNC_GUID, folder.guid)
                            put(BookmarkDatabase.COL_SYNC_DIRTY, 0)
                        }
                        writable.update(
                            BookmarkDatabase.FOLDER_TABLE,
                            values,
                            "${BookmarkDatabase.COL_FOLDER_ID} = ?",
                            arrayOf(existingId.toString())
                        )
                        existingFolderById[existingId] = ExistingFolderRow(existingId, folder.name, parentLocalId, false)
                        changed++
                    }
                } else {
                    val values = ContentValues().apply {
                        put(BookmarkDatabase.COL_FOLDER_NAME, folder.name)
                        if (parentLocalId == null) putNull(BookmarkDatabase.COL_FOLDER_PARENT_ID)
                        else put(BookmarkDatabase.COL_FOLDER_PARENT_ID, parentLocalId)
                        put(BookmarkDatabase.COL_FOLDER_PROFILE_ID, profileId)
                        put(BookmarkDatabase.COL_SYNC_GUID, folder.guid)
                        put(BookmarkDatabase.COL_SYNC_DIRTY, 0)
                        put(
                            BookmarkDatabase.COL_FOLDER_CREATED_AT,
                            folder.dateAddedMs.takeIf { it > 0L } ?: System.currentTimeMillis()
                        )
                    }
                    val newId = writable.insert(BookmarkDatabase.FOLDER_TABLE, null, values)
                    if (newId != -1L) {
                        folderIdByGuid[folder.guid] = newId
                        existingFolderById[newId] = ExistingFolderRow(newId, folder.name, parentLocalId, false)
                        changed++
                    }
                }
            }

            // Ensure parent links for any folder whose parent arrived later in the list.
            for (folder in remoteFolders) {
                val localId = folderIdByGuid[folder.guid] ?: continue
                val parentLocalId = folder.parentGuid?.let { folderIdByGuid[it] }
                val prev = existingFolderById[localId]
                if (prev != null && prev.parentId == parentLocalId) continue
                val values = ContentValues().apply {
                    if (parentLocalId == null) putNull(BookmarkDatabase.COL_FOLDER_PARENT_ID)
                    else put(BookmarkDatabase.COL_FOLDER_PARENT_ID, parentLocalId)
                }
                writable.update(
                    BookmarkDatabase.FOLDER_TABLE,
                    values,
                    "${BookmarkDatabase.COL_FOLDER_ID} = ?",
                    arrayOf(localId.toString())
                )
                if (prev != null) {
                    existingFolderById[localId] = prev.copy(parentId = parentLocalId)
                }
                changed++
            }

            val existingIdByGuid = HashMap<String, Long>()
            val existingIdByUrl = HashMap<String, Long>()
            val existingBookmarkById = HashMap<Long, ExistingBookmarkRow>()
            writable.query(
                BookmarkDatabase.TABLE,
                arrayOf(
                    BookmarkDatabase.COL_ID,
                    BookmarkDatabase.COL_URL,
                    BookmarkDatabase.COL_TITLE,
                    BookmarkDatabase.COL_BOOKMARK_FOLDER_ID,
                    BookmarkDatabase.COL_SYNC_GUID,
                    BookmarkDatabase.COL_SYNC_DIRTY
                ),
                IN_PROFILE,
                arrayOf(profileId),
                null, null, null
            ).use { c ->
                while (c.moveToNext()) {
                    val id = c.getLong(0)
                    val url = c.getString(1)
                    val title = c.getString(2)
                    val folderId = if (c.isNull(3)) null else c.getLong(3)
                    val guid = c.getString(4)
                    val dirty = c.getInt(5) != 0
                    existingIdByUrl[url] = id
                    if (!guid.isNullOrBlank()) existingIdByGuid[guid] = id
                    existingBookmarkById[id] = ExistingBookmarkRow(id, url, title, folderId, guid, dirty)
                }
            }

            val seenRemoteGuids = HashSet<String>()
            val seenUrls = HashSet<String>()
            for (bm in remoteBookmarks) {
                seenRemoteGuids.add(bm.guid)
                if (!seenUrls.add(bm.url)) continue
                val folderLocalId = bm.parentGuid?.let { folderIdByGuid[it] }
                val resolvedTitle = bm.title.ifBlank { bm.url }
                val byGuid = existingIdByGuid[bm.guid]
                val byUrl = existingIdByUrl[bm.url]
                val targetId = byGuid ?: byUrl
                if (targetId != null) {
                    if (byGuid != null && byUrl != null && byGuid != byUrl) {
                        writable.delete(BookmarkDatabase.TABLE, "${BookmarkDatabase.COL_ID} = ?", arrayOf(byUrl.toString()))
                        existingBookmarkById.remove(byUrl)
                        changed++
                    }
                    val prev = existingBookmarkById[targetId]
                    if (prev == null ||
                        prev.url != bm.url ||
                        prev.title != resolvedTitle ||
                        prev.folderId != folderLocalId ||
                        prev.syncGuid != bm.guid ||
                        prev.syncDirty
                    ) {
                        val values = ContentValues().apply {
                            put(BookmarkDatabase.COL_URL, bm.url)
                            put(BookmarkDatabase.COL_TITLE, resolvedTitle)
                            if (folderLocalId == null) putNull(BookmarkDatabase.COL_BOOKMARK_FOLDER_ID)
                            else put(BookmarkDatabase.COL_BOOKMARK_FOLDER_ID, folderLocalId)
                            put(BookmarkDatabase.COL_SYNC_GUID, bm.guid)
                            put(BookmarkDatabase.COL_SYNC_DIRTY, 0)
                        }
                        writable.update(
                            BookmarkDatabase.TABLE,
                            values,
                            "${BookmarkDatabase.COL_ID} = ?",
                            arrayOf(targetId.toString())
                        )
                        existingBookmarkById[targetId] = ExistingBookmarkRow(
                            targetId, bm.url, resolvedTitle, folderLocalId, bm.guid, false
                        )
                        changed++
                    }
                    existingIdByUrl[bm.url] = targetId
                    existingIdByGuid[bm.guid] = targetId
                } else {
                    val values = ContentValues().apply {
                        put(BookmarkDatabase.COL_URL, bm.url)
                        put(BookmarkDatabase.COL_TITLE, resolvedTitle)
                        if (folderLocalId == null) putNull(BookmarkDatabase.COL_BOOKMARK_FOLDER_ID)
                        else put(BookmarkDatabase.COL_BOOKMARK_FOLDER_ID, folderLocalId)
                        put(BookmarkDatabase.COL_SYNC_GUID, bm.guid)
                        put(BookmarkDatabase.COL_SYNC_DIRTY, 0)
                        put(BookmarkDatabase.COL_PROFILE_ID, profileId)
                        put(BookmarkDatabase.COL_FAVICON_URL, "")
                        put(BookmarkDatabase.COL_LAST_VISIT, 0L)
                        put(
                            BookmarkDatabase.COL_ADDED_AT,
                            bm.dateAddedMs.takeIf { it > 0L } ?: System.currentTimeMillis()
                        )
                    }
                    val inserted = writable.insertWithOnConflict(
                        BookmarkDatabase.TABLE,
                        null,
                        values,
                        SQLiteDatabase.CONFLICT_IGNORE
                    )
                    if (inserted != -1L) {
                        existingIdByUrl[bm.url] = inserted
                        existingIdByGuid[bm.guid] = inserted
                        existingBookmarkById[inserted] = ExistingBookmarkRow(
                            inserted, bm.url, resolvedTitle, folderLocalId, bm.guid, false
                        )
                        changed++
                    }
                }
            }

            // Delete synced bookmarks that were deleted remotely (leave unsynced local ones intact).
            for ((guid, localId) in existingIdByGuid) {
                if (guid !in seenRemoteGuids) {
                    changed += writable.delete(
                        BookmarkDatabase.TABLE,
                        "${BookmarkDatabase.COL_ID} = ? AND ${BookmarkDatabase.COL_SYNC_DIRTY} = 0",
                        arrayOf(localId.toString())
                    )
                }
            }

            // Delete synced folders that were deleted remotely (reparent any unsynced local children to root first).
            for ((guid, localId) in folderIdByGuid) {
                if (guid !in remoteFolderGuids) {
                    val localIdArg = arrayOf(localId.toString())
                    val resetBookmarkFolder = ContentValues().apply {
                        putNull(BookmarkDatabase.COL_BOOKMARK_FOLDER_ID)
                    }
                    changed += writable.update(
                        BookmarkDatabase.TABLE,
                        resetBookmarkFolder,
                        "${BookmarkDatabase.COL_BOOKMARK_FOLDER_ID} = ?",
                        localIdArg
                    )
                    val resetSubfolderParent = ContentValues().apply {
                        putNull(BookmarkDatabase.COL_FOLDER_PARENT_ID)
                    }
                    changed += writable.update(
                        BookmarkDatabase.FOLDER_TABLE,
                        resetSubfolderParent,
                        "${BookmarkDatabase.COL_FOLDER_PARENT_ID} = ?",
                        localIdArg
                    )
                    changed += writable.delete(
                        BookmarkDatabase.FOLDER_TABLE,
                        "${BookmarkDatabase.COL_FOLDER_ID} = ? AND ${BookmarkDatabase.COL_SYNC_DIRTY} = 0",
                        localIdArg
                    )
                }
            }

            writable.setTransactionSuccessful()
        } finally {
            writable.endTransaction()
        }
        if (changed > 0) {
            invalidateUrlCache(profileId)
            bumpRevision()
        }
    }

    fun checkpointAndGetDatabaseFile(context: Context): File {
        db(context).writableDatabase.execSQL("PRAGMA wal_checkpoint(FULL)")
        return context.getDatabasePath(BookmarkDatabase.DB_NAME)
    }
}
