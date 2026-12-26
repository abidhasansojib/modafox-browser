package org.modafox.browser.sync

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import org.modafox.browser.R
import org.modafox.browser.browser.MainActivity
import org.modafox.browser.util.runQuietly
import java.util.concurrent.atomic.AtomicInteger

internal object SendTabNotifications {

    private const val CHANNEL_ID = "modafox_sync_received_tabs"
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
        var postedAny = false
        tabs.forEach { tab ->
            val id = nextNotificationId.incrementAndGet()
            val intent = MainActivity.createOpenUrlsIntent(
                app,
                listOf(tab.url),
                MainActivity.OPEN_TARGET_NEW_TAB
            )
            val pendingIntent = PendingIntent.getActivity(
                app,
                id,
                intent,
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
                .setContentIntent(pendingIntent)
                .build()
            runQuietly {
                manager.notify(id, notification)
                postedAny = true
            }
        }
        return postedAny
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
