package org.modafox.browser.browser.webview

class ModaFoxWebSettings(private val view: ModaFoxWebView) {

    var javaScriptEnabled: Boolean = true
        set(value) {
            field = value
            view.session.settings.allowJavascript = value
        }

    var mediaPlaybackRequiresUserGesture: Boolean = false

    var userAgentString: String = ModaFoxGecko.defaultUserAgent()
        set(value) {
            field = value
            view.applyDesktopMode(value.isNotEmpty() && !value.contains("Mobile", ignoreCase = true))
            view.applyUserAgentOverride(if (value.isEmpty() || value == ModaFoxGecko.nativeUserAgent()) null else value)
        }
}
