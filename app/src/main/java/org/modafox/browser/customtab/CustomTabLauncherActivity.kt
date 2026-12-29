package org.modafox.browser.customtab

import android.app.Activity
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Browser
import org.modafox.browser.browser.MainActivity
import org.modafox.browser.util.runQuietly

class CustomTabLauncherActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val source = intent
        val data = source.data
        val scheme = data?.scheme?.lowercase()
        if (source.action == Intent.ACTION_VIEW && (scheme == "http" || scheme == "https")) {
            val isCustomTab = source.hasExtra(EXTRA_CUSTOM_TAB_SESSION)
            val callerPackage = extractCallerPackage(source)
            val target = if (isCustomTab) {
                Intent(Intent.ACTION_VIEW, data).setClass(this, CustomTabActivity::class.java)
            } else {
                Intent(Intent.ACTION_VIEW, data)
                    .setClass(this, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }.apply {
                putExtra(MainActivity.EXTRA_INTERNAL_TOKEN, MainActivity.INTERNAL_LAUNCH_TOKEN)
                if (callerPackage != null) putExtra(MainActivity.EXTRA_CALLING_PACKAGE, callerPackage)
            }
            runQuietly { startActivity(target) }
        }
        finish()
    }

    private fun extractCallerPackage(source: Intent): String? {
        val launchedFrom = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            launchedFromPackage
        } else {
            null
        }
        val ref = referrer
        return org.modafox.browser.browser.webview.ExternalLinkRoutingPolicy.extractCallerPackage(
            ownPackage = packageName,
            launchedFromPackage = launchedFrom,
            referrerScheme = ref?.scheme,
            referrerHost = ref?.host,
            extraApplicationId = source.getStringExtra(Browser.EXTRA_APPLICATION_ID)
        )
    }

    private companion object {
        const val EXTRA_CUSTOM_TAB_SESSION = "android.support.customtabs.extra.SESSION"
    }
}
