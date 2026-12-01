package org.modafox.browser.browser.delegates

import android.webkit.JavascriptInterface
import org.modafox.browser.browser.webview.ModaFoxWebView
import org.modafox.browser.browser.MainActivity
import org.modafox.browser.browser.dialogs.DateTimePickerRequest
import org.modafox.browser.browser.dialogs.DateTimePickerType
import java.lang.ref.WeakReference

class DateTimePickerBridge(private val activity: MainActivity, private val webView: ModaFoxWebView) {

    @JavascriptInterface
    fun onDateTimeOpen(id: String, type: String, value: String) {
        activity.runOnUiThread {
            if (activity.tabManager.activeTab?.webView !== webView) return@runOnUiThread
            val pickerType = DateTimePickerType.fromInputType(type) ?: return@runOnUiThread
            activity.uiState.dateTimePickerRequest = DateTimePickerRequest(id, pickerType, value, WeakReference(webView))
        }
    }
}
