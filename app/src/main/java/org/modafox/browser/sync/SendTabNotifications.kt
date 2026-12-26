package org.modafox.browser.sync

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import org.modafox.browser.R
import org.modafox.browser.browser.MainActivity
import org.modafox.browser.browser.ShareActionReceiver
import org.modafox.browser.util.runQuietly
import java.util.concurrent.atomic.AtomicInteger

internal object SendTabNotifications {

    private const val CHANNEL_ID = "modafox_sync_received_tabs"
    private const val GROUP_KEY = "org.modafox.browser.SYNC_RECEIVED_TABS"
    private const val SUMMARY_NOTIFICATION_ID = 41999
    private val nextNotificationId = AtomicInteger(42000)

    fun showReceivedTabs(context: Context, tabs: List<ReceivedTabNotification>): Boolean {
        if (tabs.isEmpty()) return false
        val app = context.applicationContext
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(app, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }
        val manager = NotificationManagerCompat.from(app)
        if (!manager.areNotificationsEnabled()) return false
        ensureChannel(app)
        var postedCount = 0
        tabs.forEach { tab ->
            val id = nextNotificationId.incrementAndGet()
            val openIntent = MainActivity.createOpenUrlsIntent(
                app,
                listOf(tab.url),
                MainActivity.OPEN_TARGET_NEW_TAB
            )
            val openPendingIntent = PendingIntent.getActivity(
                app,
                id * 3,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val incognitoIntent = MainActivity.createOpenUrlsIntent(
                app,
                listOf(tab.url),
                MainActivity.OPEN_TARGET_INCOGNITO
            )
            val incognitoPendingIntent = PendingIntent.getActivity(
                app,
                id * 3 + 1,
                incognitoIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val copyIntent = Intent(app, ShareActionReceiver::class.java).apply {
                action = ShareActionReceiver.ACTION_COPY_LINK
                putExtra(ShareActionReceiver.EXTRA_URL, tab.url)
                putExtra(ShareActionReceiver.EXTRA_NOTIFICATION_ID, id)
            }
            val copyPendingIntent = PendingIntent.getBroadcast(
                app,
                id * 3 + 2,
                copyIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val title = if (!tab.senderName.isNullOrBlank()) {
                app.getString(R.string.sync_tab_received_from, tab.senderName)
            } else {
                app.getString(R.string.sync_tab_received_title)
            }
            val body = tab.title.ifBlank { tab.url }
            val notification = NotificationCompat.Builder(app, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification_24)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText("$body\n${tab.url}"))
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_RECOMMENDATION)
                .setGroup(GROUP_KEY)
                .setContentIntent(openPendingIntent)
                .addAction(0, app.getString(R.string.address_bar_copy_link), copyPendingIntent)
                .addAction(0, app.getString(R.string.link_open_incognito), incognitoPendingIntent)
                .build()
            runQuietly {
                manager.notify(id, notification)
                postedCount++
            }
        }
        if (postedCount > 1) {
            val openAllIntent = MainActivity.createOpenUrlsIntent(
                app,
                tabs.map { it.url },
                MainActivity.OPEN_TARGET_NEW_TAB
            )
            val openAllPendingIntent = PendingIntent.getActivity(
                app,
                SUMMARY_NOTIFICATION_ID,
                openAllIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val summary = NotificationCompat.Builder(app, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification_24)
                .setContentTitle(app.getString(R.string.sync_received_tabs_channel_name))
                .setContentText(
                    app.resources.getQuantityString(R.plurals.sync_device_tab_count, postedCount, postedCount)
                )
                .setGroup(GROUP_KEY)
                .setGroupSummary(true)
                .setAutoCancel(true)
                .setContentIntent(openAllPendingIntent)
                .build()
            runQuietly { manager.notify(SUMMARY_NOTIFICATION_ID, summary) }
        }
        return postedCount > 0
    }

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.sync_received_tabs_channel_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.sync_received_tabs_channel_desc)
        }
        manager.createNotificationChannel(channel)
    }
}
