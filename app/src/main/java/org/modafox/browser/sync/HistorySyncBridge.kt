package org.modafox.browser.sync

import android.content.Context
import mozilla.appservices.places.PlacesReaderConnection
import mozilla.appservices.places.PlacesWriterConnection
import mozilla.appservices.places.uniffi.VisitObservation
import mozilla.appservices.places.uniffi.VisitType
import org.modafox.browser.history.HistoryItem
import org.modafox.browser.history.SearchHistoryManager
import org.modafox.browser.util.runQuietly
import java.util.concurrent.TimeUnit

internal object HistorySyncBridge {

    private const val INITIAL_PUSH_LIMIT = 500
    private const val PULL_MAX_ITEMS = 1000
    private val INITIAL_PULL_WINDOW_MS = TimeUnit.DAYS.toMillis(90)
    private val INCREMENTAL_OVERLAP_MS = TimeUnit.HOURS.toMillis(24)

    private val EXCLUDED_VISIT_TYPES = listOf(
        VisitType.EMBED,
        VisitType.REDIRECT_PERMANENT,
        VisitType.REDIRECT_TEMPORARY,
        VisitType.FRAMED_LINK
    )

    fun pushLocalChanges(context: Context, profileId: String, writer: PlacesWriterConnection) {
        val pendingDeletes = SyncStorage.consumeDeletedHistoryUrls(context, profileId)
        for (url in pendingDeletes) {
            runQuietly { writer.deleteVisitsFor(url) }
        }

        val lastPushAt = SyncStorage.getLastHistoryPushAt(context, profileId)
        val localItems = SearchHistoryManager.getAllForProfile(
            context = context,
            profileId = profileId,
            limit = if (lastPushAt == 0L) INITIAL_PUSH_LIMIT else null
        )

        var maxPushedTs = lastPushAt
        for (item in localItems) {
            val url = item.query.trim()
            if (!isHttpUrl(url)) continue
            if (lastPushAt > 0L && item.timestamp <= lastPushAt) continue
            val ts = item.timestamp.takeIf { it > 0L } ?: System.currentTimeMillis()
            runQuietly {
                writer.noteObservation(
                    VisitObservation(
                        url = url,
                        title = item.title.trim().takeIf { it.isNotEmpty() },
                        visitType = VisitType.LINK,
                        at = ts
                    )
                )
            }
            if (ts > maxPushedTs) maxPushedTs = ts
        }

        if (maxPushedTs > lastPushAt) {
            SyncStorage.setLastHistoryPushAt(context, profileId, maxPushedTs)
        } else if (lastPushAt == 0L) {
            SyncStorage.setLastHistoryPushAt(context, profileId, System.currentTimeMillis())
        }
    }

    fun pullRemoteHistory(context: Context, profileId: String, reader: PlacesReaderConnection) {
        val now = System.currentTimeMillis()
        val lastSyncedAt = SyncStorage.getLastSyncedAt(context, profileId)
        val startMs = if (lastSyncedAt > 0L) {
            (lastSyncedAt - INCREMENTAL_OVERLAP_MS).coerceAtLeast(0L)
        } else {
            (now - INITIAL_PULL_WINDOW_MS).coerceAtLeast(0L)
        }
        val rawVisits = runCatching {
            reader.getVisitInfos(
                start = startMs,
                end = now + TimeUnit.DAYS.toMillis(1),
                excludeTypes = EXCLUDED_VISIT_TYPES
            )
        }.getOrDefault(emptyList())

        if (rawVisits.isEmpty()) return

        // Collapse multiple visits per URL to the latest visit with best available title.
        val latestByUrl = LinkedHashMap<String, HistoryItem>()
        rawVisits
            .asSequence()
            .filter { !it.isHidden && isHttpUrl(it.url) }
            .sortedByDescending { it.timestamp }
            .forEach { visit ->
                val url = visit.url.trim()
                val title = visit.title.orEmpty().trim()
                val clampedTs = visit.timestamp.coerceAtMost(now)
                val prev = latestByUrl[url]
                if (prev == null) {
                    if (latestByUrl.size < PULL_MAX_ITEMS) {
                        latestByUrl[url] = HistoryItem(query = url, title = title, timestamp = clampedTs)
                    }
                } else if (prev.title.isBlank() && title.isNotBlank()) {
                    latestByUrl[url] = prev.copy(title = title)
                }
            }

        if (latestByUrl.isNotEmpty()) {
            SearchHistoryManager.mergeSyncedVisits(context, profileId, latestByUrl.values.toList())
            val maxPulledTs = (latestByUrl.values.maxOfOrNull { it.timestamp } ?: 0L).coerceAtMost(now)
            val currentPushTs = SyncStorage.getLastHistoryPushAt(context, profileId)
            if (maxPulledTs > currentPushTs) {
                SyncStorage.setLastHistoryPushAt(context, profileId, maxPulledTs)
            }
        }
    }

    private fun isHttpUrl(url: String): Boolean = isSyncableWebUrl(url)
}
