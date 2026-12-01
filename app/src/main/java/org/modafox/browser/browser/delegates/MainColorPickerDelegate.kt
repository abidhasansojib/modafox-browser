package org.modafox.browser.browser.delegates

import android.webkit.JavascriptInterface
import org.modafox.browser.browser.webview.ModaFoxWebView
import org.modafox.browser.browser.MainActivity
import org.modafox.browser.browser.dialogs.ColorPickerRequest
import java.lang.ref.WeakReference

class ColorPickerBridge(private val activity: MainActivity, private val webView: ModaFoxWebView) {

    @JavascriptInterface
    fun onColorOpen(id: String, value: String) {
        activity.runOnUiThread {
            if (activity.tabManager.activeTab?.webView !== webView) return@runOnUiThread
            activity.uiState.colorPickerRequest = ColorPickerRequest(id, value, WeakReference(webView))
        }
    }
}
