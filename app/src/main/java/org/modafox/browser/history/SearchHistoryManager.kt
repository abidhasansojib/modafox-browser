package org.modafox.browser.history

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.modafox.browser.profiles.ActiveProfile
import java.net.URL

object SearchHistoryManager {

    private const val RECENT_LIMIT = 200

    private val _revision = MutableStateFlow(0L)
    val revision: StateFlow<Long> = _revision.asStateFlow()

    private fun bumpRevision() {
        _revision.update { it + 1L }
    }

    private val searchEngineHosts = setOf(
        "duckduckgo.com", "duck.com", "ddg.gg",
        "search.brave.com",
        "google.com",
        "ecosia.org"
    )

    fun isSearchEngineUrl(context: Context, url: String): Boolean {
        val host = runCatching { URL(url).host?.lowercase() }.getOrNull() ?: return false
        if (searchEngineHosts.any { host == it || host.endsWith(".$it") }) return true
        val prefs = androidx.preference.PreferenceManager.getDefaultSharedPreferences(context)
        return org.modafox.browser.browser.customSearchEngineHosts(prefs).any { host == it || host.endsWith(".$it") }
    }

    @Volatile private var db: SearchHistoryDatabase? = null

    private fun pid(context: Context): String = ActiveProfile.id(context)

    private const val IN_PROFILE = "${SearchHistoryDatabase.COL_PROFILE_ID} = ?"

    private fun db(context: Context): SearchHistoryDatabase {
        return db ?: synchronized(this) {
            db ?: SearchHistoryDatabase(context.applicationContext).also { db = it }
        }
    }

    fun add(context: Context, query: String, title: String = "") {
        val q = query.trim()
        if (q.isBlank()) return
        val writable = db(context).writableDatabase
        val values = ContentValues().apply {
            put(SearchHistoryDatabase.COL_QUERY, q)
            put(SearchHistoryDatabase.COL_TITLE, title.trim())
            put(SearchHistoryDatabase.COL_TIMESTAMP, System.currentTimeMillis())
            put(SearchHistoryDatabase.COL_PROFILE_ID, pid(context))
        }
        val rowId = writable.insertWithOnConflict(
            SearchHistoryDatabase.TABLE,
            null,
            values,
            SQLiteDatabase.CONFLICT_REPLACE
        )
        if (rowId != -1L) {
            bumpRevision()
            if (q.startsWith("http://", ignoreCase = true) || q.startsWith("https://", ignoreCase = true)) {
                org.modafox.browser.sync.SyncAccountManager.scheduleDebouncedSync(context, "history")
            }
        }
    }

    fun restore(context: Context, item: HistoryItem) {
        val writable = db(context).writableDatabase
        val values = ContentValues().apply {
            put(SearchHistoryDatabase.COL_QUERY, item.query)
            put(SearchHistoryDatabase.COL_TITLE, item.title)
            put(SearchHistoryDatabase.COL_TIMESTAMP, item.timestamp.takeIf { it > 0L } ?: System.currentTimeMillis())
            put(SearchHistoryDatabase.COL_PROFILE_ID, pid(context))
        }
        val rowId = writable.insertWithOnConflict(
            SearchHistoryDatabase.TABLE,
            null,
            values,
            SQLiteDatabase.CONFLICT_REPLACE
        )
        if (rowId != -1L) {
            bumpRevision()
            if (item.query.startsWith("http://", ignoreCase = true) || item.query.startsWith("https://", ignoreCase = true)) {
                org.modafox.browser.sync.SyncAccountManager.scheduleDebouncedSync(context, "history")
            }
        }
    }

    fun restoreAll(context: Context, items: List<HistoryItem>) {
        if (items.isEmpty()) return
        val writable = db(context).writableDatabase
        val profileId = pid(context)
        val fallbackTs = System.currentTimeMillis()
        var restored = false
        writable.beginTransaction()
        try {
            items.forEach { item ->
                val values = ContentValues().apply {
                    put(SearchHistoryDatabase.COL_QUERY, item.query)
                    put(SearchHistoryDatabase.COL_TITLE, item.title)
                    put(SearchHistoryDatabase.COL_TIMESTAMP, item.timestamp.takeIf { it > 0L } ?: fallbackTs)
                    put(SearchHistoryDatabase.COL_PROFILE_ID, profileId)
                }
                if (writable.insertWithOnConflict(
                        SearchHistoryDatabase.TABLE,
                        null,
                        values,
                        SQLiteDatabase.CONFLICT_REPLACE
                    ) != -1L
                ) {
                    restored = true
                }
            }
            writable.setTransactionSuccessful()
        } finally {
            writable.endTransaction()
        }
        if (restored) bumpRevision()
    }

    fun getAll(context: Context): List<HistoryItem> = query(context, null)

    fun getRecent(context: Context): List<HistoryItem> = query(context, RECENT_LIMIT)

    private fun query(context: Context, limit: Int?): List<HistoryItem> {
        val cursor = db(context).readableDatabase.query(
            SearchHistoryDatabase.TABLE,
            arrayOf(SearchHistoryDatabase.COL_QUERY, SearchHistoryDatabase.COL_TITLE, SearchHistoryDatabase.COL_TIMESTAMP),
            IN_PROFILE, arrayOf(pid(context)), null, null,
            "${SearchHistoryDatabase.COL_TIMESTAMP} DESC",
            limit?.toString()
        )
        val list = mutableListOf<HistoryItem>()
        cursor.use { while (it.moveToNext()) list.add(HistoryItem(it.getString(0), it.getString(1), it.getLong(2))) }
        return list
    }

    fun search(context: Context, prefix: String): List<HistoryItem> {
        val p = prefix.trim()
        if (p.isBlank()) return getRecent(context)
        val cursor = db(context).readableDatabase.query(
            SearchHistoryDatabase.TABLE,
            arrayOf(SearchHistoryDatabase.COL_QUERY, SearchHistoryDatabase.COL_TITLE, SearchHistoryDatabase.COL_TIMESTAMP),
            "(${SearchHistoryDatabase.COL_QUERY} LIKE ? OR ${SearchHistoryDatabase.COL_TITLE} LIKE ?) AND $IN_PROFILE",
            arrayOf("%$p%", "%$p%", pid(context)),
            null, null,
            "${SearchHistoryDatabase.COL_TIMESTAMP} DESC",
            RECENT_LIMIT.toString()
        )
        val list = mutableListOf<HistoryItem>()
        cursor.use { while (it.moveToNext()) list.add(HistoryItem(it.getString(0), it.getString(1), it.getLong(2))) }
        return list
    }

    fun delete(context: Context, query: String) {
        val profileId = pid(context)
        val deleted = db(context).writableDatabase.delete(
            SearchHistoryDatabase.TABLE,
            "${SearchHistoryDatabase.COL_QUERY} = ? AND $IN_PROFILE",
            arrayOf(query, profileId)
        )
        if (deleted > 0) {
            org.modafox.browser.sync.SyncStorage.recordDeletedHistoryUrl(context, profileId, query)
            org.modafox.browser.sync.SyncAccountManager.scheduleDebouncedSync(context, "history")
            bumpRevision()
        }
    }

    fun getSince(context: Context, since: Long): List<HistoryItem> {
        val cursor = db(context).readableDatabase.query(
            SearchHistoryDatabase.TABLE,
            arrayOf(SearchHistoryDatabase.COL_QUERY, SearchHistoryDatabase.COL_TITLE, SearchHistoryDatabase.COL_TIMESTAMP),
            "${SearchHistoryDatabase.COL_TIMESTAMP} >= ? AND $IN_PROFILE",
            arrayOf(since.toString(), pid(context)),
            null, null,
            "${SearchHistoryDatabase.COL_TIMESTAMP} DESC"
        )
        val list = mutableListOf<HistoryItem>()
        cursor.use { while (it.moveToNext()) list.add(HistoryItem(it.getString(0), it.getString(1), it.getLong(2))) }
        return list
    }

    fun deleteSince(context: Context, since: Long) {
        val profileId = pid(context)
        val toDelete = getSince(context, since).map { it.query }
        val deleted = db(context).writableDatabase.delete(
            SearchHistoryDatabase.TABLE,
            "${SearchHistoryDatabase.COL_TIMESTAMP} >= ? AND $IN_PROFILE",
            arrayOf(since.toString(), profileId)
        )
        if (deleted > 0) {
            org.modafox.browser.sync.SyncStorage.recordDeletedHistoryUrls(context, profileId, toDelete)
            org.modafox.browser.sync.SyncAccountManager.scheduleDebouncedSync(context, "history")
            bumpRevision()
        }
    }

    fun clear(context: Context) {
        val profileId = pid(context)
        val toDelete = getAllForProfile(context, profileId).map { it.query }
        val deleted = db(context).writableDatabase.delete(SearchHistoryDatabase.TABLE, IN_PROFILE, arrayOf(profileId))
        if (deleted > 0) {
            org.modafox.browser.sync.SyncStorage.recordDeletedHistoryUrls(context, profileId, toDelete)
            org.modafox.browser.sync.SyncAccountManager.scheduleDebouncedSync(context, "history")
            bumpRevision()
        }
    }

    internal fun getAllForProfile(context: Context, profileId: String, limit: Int? = null): List<HistoryItem> {
        val cursor = db(context).readableDatabase.query(
            SearchHistoryDatabase.TABLE,
            arrayOf(SearchHistoryDatabase.COL_QUERY, SearchHistoryDatabase.COL_TITLE, SearchHistoryDatabase.COL_TIMESTAMP),
            IN_PROFILE,
            arrayOf(profileId),
            null, null,
            "${SearchHistoryDatabase.COL_TIMESTAMP} DESC",
            limit?.toString()
        )
        val list = mutableListOf<HistoryItem>()
        cursor.use { while (it.moveToNext()) list.add(HistoryItem(it.getString(0), it.getString(1), it.getLong(2))) }
        return list
    }

    internal fun mergeSyncedVisits(context: Context, profileId: String, visits: List<HistoryItem>): Int {
        if (visits.isEmpty()) return 0
        val writable = db(context).writableDatabase
        var changed = 0
        writable.beginTransaction()
        try {
            val existing = HashMap<String, Pair<String, Long>>()
            writable.query(
                SearchHistoryDatabase.TABLE,
                arrayOf(SearchHistoryDatabase.COL_QUERY, SearchHistoryDatabase.COL_TITLE, SearchHistoryDatabase.COL_TIMESTAMP),
                IN_PROFILE,
                arrayOf(profileId),
                null, null, null
            ).use { c ->
                while (c.moveToNext()) {
                    existing[c.getString(0)] = c.getString(1) to c.getLong(2)
                }
            }
            for (visit in visits) {
                val url = visit.query.trim()
                if (url.isBlank()) continue
                val title = visit.title.trim()
                val ts = visit.timestamp.takeIf { it > 0L } ?: System.currentTimeMillis()
                val prev = existing[url]
                if (prev == null) {
                    val values = ContentValues().apply {
                        put(SearchHistoryDatabase.COL_QUERY, url)
                        put(SearchHistoryDatabase.COL_TITLE, title)
                        put(SearchHistoryDatabase.COL_TIMESTAMP, ts)
                        put(SearchHistoryDatabase.COL_PROFILE_ID, profileId)
                    }
                    if (writable.insertWithOnConflict(
                            SearchHistoryDatabase.TABLE,
                            null,
                            values,
                            SQLiteDatabase.CONFLICT_REPLACE
                        ) != -1L
                    ) {
                        existing[url] = title to ts
                        changed++
                    }
                } else {
                    val mergedTitle = if (title.isNotBlank() && (prev.first.isBlank() || ts >= prev.second)) title else prev.first
                    val mergedTs = maxOf(prev.second, ts)
                    if (mergedTitle != prev.first || mergedTs != prev.second) {
                        val values = ContentValues().apply {
                            put(SearchHistoryDatabase.COL_TITLE, mergedTitle)
                            put(SearchHistoryDatabase.COL_TIMESTAMP, mergedTs)
                        }
                        writable.update(
                            SearchHistoryDatabase.TABLE,
                            values,
                            "${SearchHistoryDatabase.COL_QUERY} = ? AND $IN_PROFILE",
                            arrayOf(url, profileId)
                        )
                        existing[url] = mergedTitle to mergedTs
                        changed++
                    }
                }
            }
            writable.setTransactionSuccessful()
        } finally {
            writable.endTransaction()
        }
        if (changed > 0) bumpRevision()
        return changed
    }

    fun clearAllProfiles(context: Context) {
        val deleted = db(context).writableDatabase.delete(SearchHistoryDatabase.TABLE, "1", null)
        if (deleted > 0) bumpRevision()
    }

    fun removeProfile(context: Context, profileId: String) {
        val deleted = db(context).writableDatabase.delete(SearchHistoryDatabase.TABLE, IN_PROFILE, arrayOf(profileId))
        if (deleted > 0) bumpRevision()
    }
}
