package org.modafox.browser.browser.delegates
import org.modafox.browser.browser.MainActivity

import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import org.modafox.browser.browser.webview.ModaFoxWebView
import androidx.core.app.NotificationCompat
import androidx.preference.PreferenceManager
import org.modafox.browser.R
import org.modafox.browser.settings.sitepermissions.SitePermissionDatabase
import org.modafox.browser.settings.sitepermissions.SitePermissionManager
import org.modafox.browser.settings.sitepermissions.SitePermissionActivity

internal const val WEB_NOTIFICATION_CHANNEL_ID = "modafox_web_notifications"

internal fun MainActivity.createWebNotificationChannel() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val channel = NotificationChannel(
            WEB_NOTIFICATION_CHANNEL_ID,
            getString(R.string.web_notification_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = getString(R.string.web_notification_channel_desc)
        }
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }
}

internal fun MainActivity.showWebNotificationPermissionFromBridge(
    webView: ModaFoxWebView,
    callbackId: String,
    rawOrigin: String,
    isIncognito: Boolean = false
) {
    val safeId = callbackId.replace("'", "")

    if (!isIncognito) {
        val stored = SitePermissionManager.getState(this, rawOrigin, SitePermissionDatabase.TYPE_NOTIFICATION)
        if (stored == SitePermissionDatabase.STATE_ALLOW) {
            webView.evaluateJavascript("window._ModaFoxResolvePermission('$safeId','granted')", null)
            return
        }
        if (stored == SitePermissionDatabase.STATE_DENY) {
            webView.evaluateJavascript("window._ModaFoxResolvePermission('$safeId','denied')", null)
            return
        }

        val globalDefault = PreferenceManager.getDefaultSharedPreferences(this)
            .getString("site_perm_default_${SitePermissionDatabase.TYPE_NOTIFICATION}", SitePermissionActivity.PREF_VALUE_ASK) ?: SitePermissionActivity.PREF_VALUE_ASK
        when (globalDefault) {
            SitePermissionActivity.PREF_VALUE_ALLOW -> {
                webView.evaluateJavascript("window._ModaFoxResolvePermission('$safeId','granted')", null)
                return
            }
            SitePermissionActivity.PREF_VALUE_DENY -> {
                webView.evaluateJavascript("window._ModaFoxResolvePermission('$safeId','denied')", null)
                return
            }
            else -> {}
        }
    }

    val displayOrigin = rawOrigin.ifEmpty { getString(R.string.notification_web_request_origin_unknown) }
    uiState.webPermissionDialogRequest = org.modafox.browser.ui.WebPermissionDialogRequest(
        title = getString(R.string.notification_web_request_title),
        message = getString(R.string.notification_web_request_message, displayOrigin),
        isIncognito = isIncognito,
        onAllow = { remember ->
            if (remember && !isIncognito) SitePermissionManager.setState(this, rawOrigin, SitePermissionDatabase.TYPE_NOTIFICATION, SitePermissionDatabase.STATE_ALLOW)
            webView.evaluateJavascript("window._ModaFoxResolvePermission('$safeId','granted')", null)
        },
        onDeny = { remember ->
            if (remember && !isIncognito) SitePermissionManager.setState(this, rawOrigin, SitePermissionDatabase.TYPE_NOTIFICATION, SitePermissionDatabase.STATE_DENY)
            webView.evaluateJavascript("window._ModaFoxResolvePermission('$safeId','denied')", null)
        }
    )
}

internal fun MainActivity.requestNativeWebNotificationPermission(
    rawOrigin: String,
    isIncognito: Boolean,
    onResult: (Boolean) -> Unit
) {
    var answered = false
    fun finish(granted: Boolean) {
        if (answered) return
        answered = true
        onResult(granted)
    }

    fun proceedWithSitePrompt() {
        if (!isIncognito) {
            val stored = SitePermissionManager.getState(this, rawOrigin, SitePermissionDatabase.TYPE_NOTIFICATION)
            if (stored == SitePermissionDatabase.STATE_ALLOW) {
                finish(true)
                return
            }
            if (stored == SitePermissionDatabase.STATE_DENY) {
                finish(false)
                return
            }
            val globalDefault = PreferenceManager.getDefaultSharedPreferences(this)
                .getString("site_perm_default_${SitePermissionDatabase.TYPE_NOTIFICATION}", SitePermissionActivity.PREF_VALUE_ASK)
                ?: SitePermissionActivity.PREF_VALUE_ASK
            when (globalDefault) {
                SitePermissionActivity.PREF_VALUE_ALLOW -> {
                    finish(true)
                    return
                }
                SitePermissionActivity.PREF_VALUE_DENY -> {
                    finish(false)
                    return
                }
                else -> {}
            }
        }

        val displayOrigin = rawOrigin.ifEmpty { getString(R.string.notification_web_request_origin_unknown) }
        uiState.webPermissionDialogRequest = org.modafox.browser.ui.WebPermissionDialogRequest(
            title = getString(R.string.notification_web_request_title),
            message = getString(R.string.notification_web_request_message, displayOrigin),
            isIncognito = isIncognito,
            onAllow = { remember ->
                if (remember && !isIncognito) {
                    SitePermissionManager.setState(this, rawOrigin, SitePermissionDatabase.TYPE_NOTIFICATION, SitePermissionDatabase.STATE_ALLOW)
                }
                finish(true)
            },
            onDeny = { remember ->
                if (remember && !isIncognito) {
                    SitePermissionManager.setState(this, rawOrigin, SitePermissionDatabase.TYPE_NOTIFICATION, SitePermissionDatabase.STATE_DENY)
                }
                finish(false)
            }
        )
    }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        androidx.core.content.ContextCompat.checkSelfPermission(this, android.Manifest.permission.POST_NOTIFICATIONS) !=
        android.content.pm.PackageManager.PERMISSION_GRANTED
    ) {
        requestGeckoAndroidPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS)) { granted ->
            if (granted) proceedWithSitePrompt() else finish(false)
        }
    } else {
        proceedWithSitePrompt()
    }
}

internal fun MainActivity.postWebNotification(title: String, body: String, tag: String, origin: String) {
    val displayTitle = if (origin.isNotEmpty()) "$origin: $title" else title
    val builder = NotificationCompat.Builder(this, WEB_NOTIFICATION_CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_notification_24)
        .setContentTitle(displayTitle)
        .setAutoCancel(true)
    if (body.isNotEmpty()) builder.setContentText(body)
    val notifId = if (tag.isNotEmpty()) (origin + tag).hashCode() else System.currentTimeMillis().toInt()
    getSystemService(NotificationManager::class.java).notify(notifId, builder.build())
}
