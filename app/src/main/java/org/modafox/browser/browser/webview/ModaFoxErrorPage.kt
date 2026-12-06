package org.modafox.browser.browser.webview

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.text.TextUtils
import android.util.Base64
import android.view.View
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.preference.PreferenceManager
import org.modafox.browser.R
import org.modafox.browser.browser.searchEngineFor
import org.modafox.browser.browser.searchQueryUrlFor
import org.modafox.browser.privacy.PrivacyPrefs
import org.modafox.browser.ui.theme.ModaFoxColors
import org.modafox.browser.ui.theme.ThemeMode
import org.modafox.browser.ui.theme.resolveModaFoxColors
import org.modafox.browser.util.LocaleHelper
import org.json.JSONObject
import org.mozilla.geckoview.WebRequestError

internal object ModaFoxErrorPage {

    private enum class Icon(val svg: String) {
        OFFLINE(
            "<circle cx=\"32\" cy=\"32\" r=\"28\" class=\"ill-bg\"/>" +
                "<path d=\"M32 45h.02\" class=\"ill-accent\"/>" +
                "<path d=\"M26 39a8.5 8.5 0 0 1 12 0\" class=\"ill-stroke\"/>" +
                "<path d=\"M20.5 33.2a16 16 0 0 1 8.5-4.3\" class=\"ill-stroke\"/>" +
                "<path d=\"M43.5 33.2a16 16 0 0 0-3.2-2.5\" class=\"ill-stroke\"/>" +
                "<path d=\"M15.5 27a23 23 0 0 1 6.7-4.2\" class=\"ill-stroke\"/>" +
                "<path d=\"M48.5 27a23 23 0 0 0-18-5.9\" class=\"ill-stroke\"/>" +
                "<path d=\"M17 17l30 30\" class=\"ill-accent\"/>"
        ),
        GLOBE(
            "<circle cx=\"32\" cy=\"32\" r=\"28\" class=\"ill-bg\"/>" +
                "<circle cx=\"32\" cy=\"32\" r=\"16\" class=\"ill-stroke\"/>" +
                "<ellipse cx=\"32\" cy=\"32\" rx=\"7.5\" ry=\"16\" class=\"ill-stroke\"/>" +
                "<path d=\"M16 32h32\" class=\"ill-stroke\"/>" +
                "<circle cx=\"45\" cy=\"45\" r=\"8\" class=\"ill-badge\"/>" +
                "<path d=\"M42 42l6 6M48 42l-6 6\" class=\"ill-badge-fg\"/>"
        ),
        CLOCK(
            "<circle cx=\"32\" cy=\"32\" r=\"28\" class=\"ill-bg\"/>" +
                "<circle cx=\"32\" cy=\"32\" r=\"16\" class=\"ill-stroke\"/>" +
                "<path d=\"M32 23v9l6 4\" class=\"ill-accent\"/>"
        ),
        LOCK(
            "<circle cx=\"32\" cy=\"32\" r=\"28\" class=\"ill-bg\"/>" +
                "<path d=\"M32 14l14 5.5V31c0 9.2-6 15.6-14 19-8-3.4-14-9.8-14-19V19.5L32 14z\" class=\"ill-fill ill-stroke\"/>" +
                "<path d=\"M32 24v8\" class=\"ill-accent\"/>" +
                "<circle cx=\"32\" cy=\"38\" r=\"1.4\" class=\"ill-accent-fill\"/>"
        ),
        WARNING(
            "<circle cx=\"32\" cy=\"32\" r=\"28\" class=\"ill-bg\"/>" +
                "<path d=\"M29.4 17.6L16.3 40.5A3 3 0 0 0 18.9 45h26.2a3 3 0 0 0 2.6-4.5L34.6 17.6a3 3 0 0 0-5.2 0z\" class=\"ill-fill ill-stroke\"/>" +
                "<path d=\"M32 26v7\" class=\"ill-accent\"/>" +
                "<circle cx=\"32\" cy=\"38.5\" r=\"1.4\" class=\"ill-accent-fill\"/>"
        ),
        LOOP(
            "<circle cx=\"32\" cy=\"32\" r=\"28\" class=\"ill-bg\"/>" +
                "<path d=\"M42 18l5 5-5 5\" class=\"ill-accent\"/>" +
                "<path d=\"M18 30v-1a6 6 0 0 1 6-6h23\" class=\"ill-stroke\"/>" +
                "<path d=\"M22 46l-5-5 5-5\" class=\"ill-accent\"/>" +
                "<path d=\"M46 34v1a6 6 0 0 1-6 6H17\" class=\"ill-stroke\"/>"
        ),
        LINK_OFF(
            "<circle cx=\"32\" cy=\"32\" r=\"28\" class=\"ill-bg\"/>" +
                "<path d=\"M35.5 28.5l5-5a6.5 6.5 0 0 0-9.2-9.2l-5 5\" class=\"ill-stroke\"/>" +
                "<path d=\"M28.5 35.5l-5 5a6.5 6.5 0 0 0 9.2 9.2l5-5\" class=\"ill-stroke\"/>" +
                "<path d=\"M20 20l24 24\" class=\"ill-accent\"/>"
        ),
        FILE(
            "<circle cx=\"32\" cy=\"32\" r=\"28\" class=\"ill-bg\"/>" +
                "<path d=\"M22 16h13l9 9v23a2 2 0 0 1-2 2H22a2 2 0 0 1-2-2V18a2 2 0 0 1 2-2z\" class=\"ill-fill ill-stroke\"/>" +
                "<path d=\"M35 16v9h9\" class=\"ill-stroke\"/>" +
                "<path d=\"M28 33l8 8M36 33l-8 8\" class=\"ill-accent\"/>"
        ),
        ERROR(
            "<circle cx=\"32\" cy=\"32\" r=\"28\" class=\"ill-bg\"/>" +
                "<circle cx=\"32\" cy=\"32\" r=\"16\" class=\"ill-fill ill-stroke\"/>" +
                "<path d=\"M32 24v9\" class=\"ill-accent\"/>" +
                "<circle cx=\"32\" cy=\"38.5\" r=\"1.4\" class=\"ill-accent-fill\"/>"
        )
    }

    private class Spec(
        val code: String,
        val icon: Icon,
        val title: Int,
        val message: Int,
        val messageHasHost: Boolean = true,
        val tips: List<Int> = emptyList(),
        val danger: Boolean = false,
        val proceed: Boolean = false,
        val offline: Boolean = false,
        val autoRetry: Boolean = false,
        val searchFallback: Boolean = false
    )

    private class ThemeStyle(val palette: String, val colorScheme: String)

    private val connectionTips = listOf(R.string.error_page_tip_connection, R.string.error_page_tip_later)

    private fun offlineSpec(code: String) = Spec(
        code, Icon.OFFLINE, R.string.error_page_offline_title, R.string.error_page_offline_message,
        messageHasHost = false,
        tips = listOf(R.string.error_page_tip_airplane, R.string.error_page_tip_connection),
        offline = true,
        autoRetry = true
    )

    fun isOfflineNow(context: Context): Boolean = isDeviceOffline(context)

    fun shouldAutoRetryOnNetwork(context: Context, error: WebRequestError): Boolean =
        specFor(error, strictCertificates = false, deviceOffline = error.code == WebRequestError.ERROR_UNKNOWN_HOST && isDeviceOffline(context)).autoRetry

    private fun isDeviceOffline(context: Context): Boolean {
        val manager = context.getSystemService(ConnectivityManager::class.java) ?: return false
        return runCatching {
            val capabilities = manager.activeNetwork?.let { manager.getNetworkCapabilities(it) }
            capabilities == null || !capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        }.getOrDefault(false)
    }

    private fun specFor(error: WebRequestError, strictCertificates: Boolean, deviceOffline: Boolean): Spec {
        if (deviceOffline && error.code == WebRequestError.ERROR_UNKNOWN_HOST) return offlineSpec("ERROR_UNKNOWN_HOST")
        return specForCode(error, strictCertificates)
    }

    private fun specForCode(error: WebRequestError, strictCertificates: Boolean): Spec = when (error.code) {
        WebRequestError.ERROR_OFFLINE -> offlineSpec("ERROR_OFFLINE")
        WebRequestError.ERROR_UNKNOWN_HOST -> Spec(
            "ERROR_UNKNOWN_HOST", Icon.GLOBE, R.string.error_page_dns_title, R.string.error_page_dns_message,
            tips = listOf(R.string.error_page_tip_spelling, R.string.error_page_tip_connection, R.string.error_page_tip_secure_dns),
            autoRetry = true,
            searchFallback = true
        )
        WebRequestError.ERROR_CONNECTION_REFUSED -> Spec(
            "ERROR_CONNECTION_REFUSED", Icon.GLOBE, R.string.error_page_connection_title, R.string.error_page_refused_message,
            tips = connectionTips,
            autoRetry = true,
            searchFallback = true
        )
        WebRequestError.ERROR_NET_RESET -> Spec(
            "ERROR_NET_RESET", Icon.GLOBE, R.string.error_page_connection_title, R.string.error_page_reset_message,
            tips = connectionTips,
            autoRetry = true,
            searchFallback = true
        )
        WebRequestError.ERROR_NET_INTERRUPT -> Spec(
            "ERROR_NET_INTERRUPT", Icon.GLOBE, R.string.error_page_connection_title, R.string.error_page_interrupted_message,
            tips = connectionTips,
            autoRetry = true,
            searchFallback = true
        )
        WebRequestError.ERROR_UNKNOWN_SOCKET_TYPE -> Spec(
            "ERROR_UNKNOWN_SOCKET_TYPE", Icon.GLOBE, R.string.error_page_connection_title, R.string.error_page_message,
            tips = connectionTips,
            autoRetry = true
        )
        WebRequestError.ERROR_NET_TIMEOUT -> Spec(
            "ERROR_NET_TIMEOUT", Icon.CLOCK, R.string.error_page_timeout_title, R.string.error_page_timeout_message,
            tips = connectionTips,
            autoRetry = true,
            searchFallback = true
        )
        WebRequestError.ERROR_REDIRECT_LOOP -> Spec(
            "ERROR_REDIRECT_LOOP", Icon.LOOP, R.string.error_page_redirect_title, R.string.error_page_redirect_message,
            tips = listOf(R.string.error_page_tip_cookies)
        )
        WebRequestError.ERROR_PROXY_CONNECTION_REFUSED -> Spec(
            "ERROR_PROXY_CONNECTION_REFUSED", Icon.GLOBE, R.string.error_page_proxy_title, R.string.error_page_proxy_message,
            messageHasHost = false,
            tips = listOf(R.string.error_page_tip_proxy)
        )
        WebRequestError.ERROR_UNKNOWN_PROXY_HOST -> Spec(
            "ERROR_UNKNOWN_PROXY_HOST", Icon.GLOBE, R.string.error_page_proxy_title, R.string.error_page_proxy_message,
            messageHasHost = false,
            tips = listOf(R.string.error_page_tip_proxy)
        )
        WebRequestError.ERROR_SECURITY_BAD_CERT -> Spec(
            "ERROR_SECURITY_BAD_CERT", Icon.LOCK, R.string.error_page_cert_title,
            if (strictCertificates) R.string.error_page_cert_strict_message else R.string.error_page_cert_message,
            danger = true,
            proceed = !strictCertificates
        )
        WebRequestError.ERROR_SECURITY_SSL -> Spec(
            "ERROR_SECURITY_SSL", Icon.LOCK, R.string.error_page_ssl_title, R.string.error_page_ssl_message,
            danger = true
        )
        WebRequestError.ERROR_BAD_HSTS_CERT -> Spec(
            "ERROR_BAD_HSTS_CERT", Icon.LOCK, R.string.error_page_ssl_title, R.string.error_page_hsts_message,
            danger = true
        )
        WebRequestError.ERROR_HTTPS_ONLY -> Spec(
            "ERROR_HTTPS_ONLY", Icon.LOCK, R.string.error_page_https_only_title, R.string.error_page_https_only_message
        )
        WebRequestError.ERROR_SAFEBROWSING_MALWARE_URI -> Spec(
            "ERROR_SAFEBROWSING_MALWARE_URI", Icon.WARNING, R.string.error_page_malware_title, R.string.error_page_malware_message,
            danger = true
        )
        WebRequestError.ERROR_SAFEBROWSING_UNWANTED_URI -> Spec(
            "ERROR_SAFEBROWSING_UNWANTED_URI", Icon.WARNING, R.string.error_page_malware_title, R.string.error_page_unwanted_message,
            danger = true
        )
        WebRequestError.ERROR_SAFEBROWSING_HARMFUL_URI -> Spec(
            "ERROR_SAFEBROWSING_HARMFUL_URI", Icon.WARNING, R.string.error_page_malware_title, R.string.error_page_harmful_message,
            danger = true
        )
        WebRequestError.ERROR_SAFEBROWSING_PHISHING_URI -> Spec(
            "ERROR_SAFEBROWSING_PHISHING_URI", Icon.WARNING, R.string.error_page_phishing_title, R.string.error_page_phishing_message,
            danger = true
        )
        WebRequestError.ERROR_HARMFULADDON_URI -> Spec(
            "ERROR_HARMFULADDON_URI", Icon.WARNING, R.string.error_page_harmful_addon_title, R.string.error_page_harmful_addon_message,
            messageHasHost = false,
            danger = true
        )
        WebRequestError.ERROR_CORRUPTED_CONTENT -> Spec(
            "ERROR_CORRUPTED_CONTENT", Icon.ERROR, R.string.error_page_content_title, R.string.error_page_content_message
        )
        WebRequestError.ERROR_INVALID_CONTENT_ENCODING -> Spec(
            "ERROR_INVALID_CONTENT_ENCODING", Icon.ERROR, R.string.error_page_content_title, R.string.error_page_content_message
        )
        WebRequestError.ERROR_UNSAFE_CONTENT_TYPE -> Spec(
            "ERROR_UNSAFE_CONTENT_TYPE", Icon.ERROR, R.string.error_page_content_title, R.string.error_page_unsafe_type_message
        )
        WebRequestError.ERROR_CONTENT_CRASHED -> Spec(
            "ERROR_CONTENT_CRASHED", Icon.ERROR, R.string.error_page_crashed_title, R.string.error_page_crashed_message,
            messageHasHost = false
        )
        WebRequestError.ERROR_MALFORMED_URI -> Spec(
            "ERROR_MALFORMED_URI", Icon.LINK_OFF, R.string.error_page_invalid_address_title, R.string.error_page_invalid_address_message,
            messageHasHost = false
        )
        WebRequestError.ERROR_UNKNOWN_PROTOCOL -> Spec(
            "ERROR_UNKNOWN_PROTOCOL", Icon.LINK_OFF, R.string.error_page_protocol_title, R.string.error_page_protocol_message,
            messageHasHost = false
        )
        WebRequestError.ERROR_DATA_URI_TOO_LONG -> Spec(
            "ERROR_DATA_URI_TOO_LONG", Icon.LINK_OFF, R.string.error_page_too_long_title, R.string.error_page_too_long_message,
            messageHasHost = false
        )
        WebRequestError.ERROR_FILE_NOT_FOUND -> Spec(
            "ERROR_FILE_NOT_FOUND", Icon.FILE, R.string.error_page_file_title, R.string.error_page_file_message,
            messageHasHost = false
        )
        WebRequestError.ERROR_FILE_ACCESS_DENIED -> Spec(
            "ERROR_FILE_ACCESS_DENIED", Icon.FILE, R.string.error_page_file_denied_title, R.string.error_page_file_denied_message,
            messageHasHost = false
        )
        WebRequestError.ERROR_PORT_BLOCKED -> Spec(
            "ERROR_PORT_BLOCKED", Icon.WARNING, R.string.error_page_port_title, R.string.error_page_port_message,
            messageHasHost = false
        )
        WebRequestError.ERROR_LOCAL_NETWORK_ACCESS_DENIED -> Spec(
            "ERROR_LOCAL_NETWORK_ACCESS_DENIED", Icon.WARNING, R.string.error_page_local_network_title, R.string.error_page_local_network_message
        )
        else -> Spec(
            "ERROR_UNKNOWN", Icon.ERROR, R.string.error_page_title, R.string.error_page_message
        )
    }

    private fun searchFallbackQuery(uri: String): String {
        val parsed = runCatching { Uri.parse(uri) }.getOrNull() ?: return uri
        val hostPart = parsed.host?.removePrefix("www.")?.takeIf { it.isNotBlank() }
        val pathPart = parsed.path?.trim('/')?.takeIf { it.isNotBlank() && it.length <= 40 }
            ?.replace('-', ' ')?.replace('_', ' ')?.replace('/', ' ')
        return listOfNotNull(hostPart, pathPart).joinToString(" ").ifBlank { uri }
    }

    fun build(context: Context, uri: String, error: WebRequestError, isPrivate: Boolean = false): String {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        val spec = specFor(
            error,
            prefs.getBoolean(PrivacyPrefs.STRICT_CERTIFICATES, PrivacyPrefs.DEFAULT_STRICT_CERTIFICATES),
            error.code == WebRequestError.ERROR_UNKNOWN_HOST && isDeviceOffline(context)
        )
        val host = runCatching { Uri.parse(uri).host }.getOrNull().orEmpty().ifEmpty { uri }
        val title = context.getString(spec.title)
        val message = if (spec.messageHasHost) context.getString(spec.message, host) else context.getString(spec.message)
        val locale = LocaleHelper.resolveEffectiveLocale(context)
        val dir = if (TextUtils.getLayoutDirectionFromLocale(locale) == View.LAYOUT_DIRECTION_RTL) "rtl" else "ltr"
        val theme = themeStyle(context)

        val retry = "<a id=\"retry\" class=\"btn ${if (spec.danger) "secondary" else "primary"}\" href=\"${enc(uri)}\">${enc(context.getString(R.string.error_page_retry))}</a>"
        val searchFallbackBtn = if (spec.searchFallback && (uri.startsWith("http://") || uri.startsWith("https://"))) {
            val searchUrl = searchQueryUrlFor(prefs, searchEngineFor(prefs, isPrivate), Uri.encode(searchFallbackQuery(uri)))
            "<a id=\"search\" class=\"btn secondary\" href=\"${enc(searchUrl)}\">${enc(context.getString(R.string.error_page_search_web))}</a>"
        } else ""
        val back = "<button id=\"back\" class=\"btn ${if (spec.danger) "primary" else "secondary"}\" hidden>${enc(context.getString(R.string.error_page_back))}</button>"
        val actions = if (spec.danger) back + retry else retry + searchFallbackBtn + back
        val autoRetryNote = if (spec.offline) {
            "<p class=\"auto-retry-note\">${enc(context.getString(R.string.error_page_auto_retry_waiting))}</p>"
        } else ""

        val tips = if (spec.tips.isEmpty()) "" else {
            "<section class=\"tips\">" +
                "<p>${enc(context.getString(R.string.error_page_tips_title))}</p>" +
                "<ul>" +
                spec.tips.joinToString("") { "<li>${enc(context.getString(it))}</li>" } +
                "</ul></section>"
        }

        val proceed = if (spec.proceed) {
            "<button id=\"proceed\" class=\"btn proceed\" hidden>${enc(context.getString(R.string.error_page_proceed))}</button>"
        } else ""

        val chevron = "<svg class=\"chev\" viewBox=\"0 0 24 24\" aria-hidden=\"true\"><path d=\"m6 9 6 6 6-6\"/></svg>"
        val bodyClass = if (spec.danger) " class=\"danger\"" else ""

        val html = "<!doctype html><html lang=\"${enc(locale.toLanguageTag())}\" dir=\"$dir\"><head><meta charset=\"utf-8\">" +
            "<meta name=\"viewport\" content=\"width=device-width,initial-scale=1,viewport-fit=cover\">" +
            "<meta name=\"color-scheme\" content=\"${theme.colorScheme}\">" +
            "<title>${enc(title)}</title><style>${theme.palette}$STYLE</style></head><body$bodyClass><main>" +
            "<div class=\"illustration\"><svg viewBox=\"0 0 64 64\" aria-hidden=\"true\">${spec.icon.svg}</svg></div>" +
            "<h1>${enc(title)}</h1>" +
            "<p class=\"msg\">${enc(message)}</p>" +
            tips +
            "<div class=\"actions\">$actions</div>" +
            autoRetryNote +
            "<details class=\"advanced\">" +
            "<summary><span>${enc(context.getString(R.string.error_page_details))}</span>$chevron</summary>" +
            "<div class=\"advanced-panel\">" +
            "<p class=\"code\">${enc(context.getString(R.string.error_page_error_code, spec.code))}</p>" +
            "<p class=\"url\">${enc(uri)}</p>" +
            proceed +
            "</div></details>" +
            "</main><script>${script(uri, spec.offline)}</script>" +
            "</body></html>"
        return ModaFoxWebView.ERROR_PAGE_PREFIX + Base64.encodeToString(html.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
    }

    private fun themeStyle(context: Context): ThemeStyle {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        val theme = prefs.getString("app_theme", ThemeMode.SYSTEM) ?: ThemeMode.SYSTEM
        val accent = prefs.getString("accent_color", "material_you") ?: "material_you"
        val intensity = prefs.getString("surface_intensity", "soft_tint") ?: "soft_tint"
        val palette = when (theme) {
            ThemeMode.LIGHT -> ":root{${cssVars(resolveModaFoxColors(context, true, accent, intensity))}}"
            ThemeMode.DARK -> ":root{${cssVars(resolveModaFoxColors(context, false, accent, intensity))}}"
            else -> ":root{${cssVars(resolveModaFoxColors(context, true, accent, intensity))}}" +
                "@media (prefers-color-scheme:dark){:root{${cssVars(resolveModaFoxColors(context, false, accent, intensity))}}}"
        }
        val colorScheme = when (theme) {
            ThemeMode.LIGHT -> "light"
            ThemeMode.DARK -> "dark"
            else -> "light dark"
        }
        return ThemeStyle(palette, colorScheme)
    }

    private fun enc(value: String): String = TextUtils.htmlEncode(value)

    private fun css(color: Color, alphaOverride: Float? = null): String {
        val argb = color.toArgb()
        val alpha = alphaOverride ?: (((argb ushr 24) and 0xFF) / 255f)
        return "rgba(${(argb shr 16) and 0xFF},${(argb shr 8) and 0xFF},${argb and 0xFF},${"%.3f".format(java.util.Locale.US, alpha)})"
    }

    private fun cssVars(colors: ModaFoxColors): String {
        val softFill = if (colors.isLight) 0.11f else 0.16f
        val innerFill = if (colors.isLight) 0.08f else 0.12f
        return "--bg:${css(colors.background)};" +
            "--panel:${css(colors.cardBackground)};" +
            "--fg:${css(colors.onSurface)};" +
            "--fg2:${css(colors.secondaryText)};" +
            "--primary:${css(colors.primary)};" +
            "--on-primary:${css(colors.onPrimary)};" +
            "--secondary-bg:${css(colors.surfaceVariant)};" +
            "--divider:${css(colors.divider)};" +
            "--error:${css(colors.colorError)};" +
            "--error-bg:${css(colors.colorErrorContainer)};" +
            "--on-error-bg:${css(colors.colorOnErrorContainer)};" +
            "--ill-bg:${css(colors.primary, softFill)};" +
            "--ill-fill:${css(colors.primary, innerFill)};" +
            "--ill-danger-bg:${css(colors.colorError, softFill)};" +
            "--ill-danger-fill:${css(colors.colorError, innerFill)};"
    }

    private fun script(uri: String, autoRetryOnline: Boolean): String {
        val target = JSONObject.quote(uri).replace("<", "\\u003c")
        val onlineHook = if (autoRetryOnline) {
            "window.addEventListener('online',function(){location.replace(u)});"
        } else ""
        return "var u=$target;" +
            "document.getElementById('retry').onclick=function(e){e.preventDefault();location.replace(u)};" +
            "var b=document.getElementById('back');" +
            "if(history.length>1){b.hidden=false;b.onclick=function(){history.back()}}" +
            "var p=document.getElementById('proceed');" +
            "if(p){p.hidden=false;p.onclick=function(){document.addCertException(false).then(function(){location.replace(u)})}}" +
            onlineHook
    }

    private const val STYLE =
        "*{box-sizing:border-box}" +
            "html{-webkit-text-size-adjust:100%;text-size-adjust:100%}" +
            "html,body{margin:0;min-height:100%;background:var(--bg);color:var(--fg)}" +
            "body{min-height:100dvh;font-family:system-ui,-apple-system,Roboto,\"Noto Sans\",sans-serif;font-size:1rem;line-height:1.55;" +
            "padding:max(24px,env(safe-area-inset-top)) max(24px,env(safe-area-inset-right)) max(32px,env(safe-area-inset-bottom)) max(24px,env(safe-area-inset-left))}" +
            "body.danger::before{content:\"\";position:fixed;inset:0 0 auto 0;height:4px;background:var(--error);z-index:1}" +
            "main{width:100%;max-width:500px;margin:0 auto;padding-top:min(10vh,76px)}" +
            ".illustration{width:68px;height:68px;margin-bottom:22px}" +
            ".illustration svg{width:100%;height:100%;display:block}" +
            ".ill-bg{fill:var(--ill-bg)}" +
            ".ill-fill{fill:var(--ill-fill)}" +
            ".ill-stroke{fill:none;stroke:var(--fg);stroke-width:2.2;stroke-linecap:round;stroke-linejoin:round}" +
            ".ill-accent{fill:none;stroke:var(--primary);stroke-width:2.4;stroke-linecap:round;stroke-linejoin:round}" +
            ".ill-accent-fill{fill:var(--primary)}" +
            ".ill-badge{fill:var(--primary)}" +
            ".ill-badge-fg{fill:none;stroke:var(--on-primary);stroke-width:2.2;stroke-linecap:round}" +
            "body.danger .ill-bg{fill:var(--ill-danger-bg)}" +
            "body.danger .ill-fill{fill:var(--ill-danger-fill)}" +
            "body.danger .ill-stroke{stroke:var(--error)}" +
            "body.danger .ill-accent{stroke:var(--error)}" +
            "body.danger .ill-accent-fill{fill:var(--error)}" +
            "body.danger .ill-badge{fill:var(--error)}" +
            "h1{font-size:1.55rem;line-height:1.25;font-weight:700;letter-spacing:-.02em;margin:0 0 12px;overflow-wrap:anywhere}" +
            ".msg{margin:0 0 20px;color:var(--fg2);font-size:.96rem;line-height:1.6;overflow-wrap:anywhere}" +
            ".tips{margin:0 0 28px;color:var(--fg2);font-size:.94rem}" +
            ".tips p{margin:0 0 8px;color:var(--fg);font-weight:600}" +
            ".tips ul{margin:0;padding-inline-start:20px;display:flex;flex-direction:column;gap:6px}" +
            ".tips li{line-height:1.5}" +
            ".actions{display:flex;flex-direction:column;gap:10px}" +
            ".auto-retry-note{margin:12px 0 0;color:var(--fg2);font-size:.86rem;line-height:1.4}" +
            ".btn{font:inherit;font-size:.94rem;font-weight:600;min-height:46px;padding:0 20px;border:0;border-radius:8px;" +
            "cursor:pointer;-webkit-tap-highlight-color:transparent;display:inline-flex;align-items:center;justify-content:center;" +
            "text-decoration:none;transition:opacity .12s ease,transform .1s ease}" +
            ".btn[hidden]{display:none}" +
            ".btn:active{opacity:.86;transform:scale(.99)}" +
            ".primary{background:var(--primary);color:var(--on-primary)}" +
            "body.danger .primary{background:var(--error);color:var(--on-primary)}" +
            ".secondary{background:var(--secondary-bg);color:var(--fg)}" +
            ".btn:focus-visible,summary:focus-visible{outline:2px solid var(--primary);outline-offset:2px}" +
            ".advanced{margin-top:20px;border-top:1px solid var(--divider);padding-top:6px}" +
            ".advanced summary{list-style:none;cursor:pointer;display:flex;align-items:center;justify-content:space-between;" +
            "padding:12px 2px;color:var(--fg2);font-size:.92rem;font-weight:600;-webkit-tap-highlight-color:transparent}" +
            ".advanced summary::-webkit-details-marker{display:none}" +
            ".chev{width:18px;height:18px;fill:none;stroke:currentColor;stroke-width:2;stroke-linecap:round;stroke-linejoin:round;transition:transform .18s ease}" +
            ".advanced[open] .chev{transform:rotate(180deg)}" +
            ".advanced-panel{margin-top:4px;padding:16px;border-radius:8px;background:var(--panel);border:1px solid var(--divider);" +
            "display:flex;flex-direction:column;gap:10px}" +
            ".code{margin:0;font-family:ui-monospace,SFMono-Regular,Menlo,monospace;font-size:.82rem;color:var(--fg)}" +
            ".url{margin:0;font-family:ui-monospace,SFMono-Regular,Menlo,monospace;font-size:.78rem;line-height:1.45;color:var(--fg2);word-break:break-all}" +
            ".proceed{margin-top:6px;background:var(--error-bg);color:var(--on-error-bg);min-height:42px;font-size:.88rem}" +
            "@media (min-width:520px){.actions{flex-direction:row}.actions .btn{min-width:140px}}" +
            "@media (min-width:840px){main{max-width:560px;padding-top:min(14vh,120px)}h1{font-size:1.85rem}.illustration{width:76px;height:76px}}" +
            "@media (max-height:480px){main{padding-top:8px}.illustration{width:52px;height:52px;margin-bottom:14px}}" +
            "@media (prefers-reduced-motion:reduce){.btn,.chev{transition:none}}"
}
