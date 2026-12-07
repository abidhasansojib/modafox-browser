package org.modafox.browser.browser.webview

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.text.TextUtils
import android.util.Base64
import android.view.View
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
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
            "<path d=\"M2 8.82a15 15 0 0 1 4.17-2.65\" class=\"ill-stroke\"/>" +
                "<path d=\"M10.66 5c4.01-.36 8.14.9 11.34 3.76\" class=\"ill-stroke\"/>" +
                "<path d=\"M16.85 11.25a10 10 0 0 1 2.22 1.68\" class=\"ill-stroke\"/>" +
                "<path d=\"M5 12.86a10 10 0 0 1 5.17-2.69\" class=\"ill-stroke\"/>" +
                "<path d=\"M8.5 16.43a5 5 0 0 1 7 0\" class=\"ill-stroke\"/>" +
                "<path d=\"M12 20h.01\" class=\"ill-accent\"/>" +
                "<path d=\"M2 2l20 20\" class=\"ill-accent\"/>"
        ),
        GLOBE(
            "<circle cx=\"12\" cy=\"12\" r=\"9\" class=\"ill-stroke\"/>" +
                "<ellipse cx=\"12\" cy=\"12\" rx=\"4\" ry=\"9\" class=\"ill-stroke\"/>" +
                "<path d=\"M3 12h18\" class=\"ill-stroke\"/>" +
                "<circle cx=\"18.5\" cy=\"18.5\" r=\"4.5\" class=\"ill-badge\"/>" +
                "<path d=\"M17 17l3 3M20 17l-3 3\" class=\"ill-badge-fg\"/>"
        ),
        CLOCK(
            "<circle cx=\"12\" cy=\"12\" r=\"9\" class=\"ill-fill ill-stroke\"/>" +
                "<path d=\"M12 7v5l3.5 2.2\" class=\"ill-accent\"/>"
        ),
        LOCK(
            "<path d=\"M12 3l7.5 3v5.8c0 4.9-3.2 8.5-7.5 10.2-4.3-1.7-7.5-5.3-7.5-10.2V6L12 3z\" class=\"ill-fill ill-stroke\"/>" +
                "<path d=\"M12 8.8v4.2\" class=\"ill-accent\"/>" +
                "<circle cx=\"12\" cy=\"15.8\" r=\"1\" class=\"ill-accent-fill\"/>"
        ),
        WARNING(
            "<path d=\"M10.3 4.3L2.8 17.4A2 2 0 0 0 4.5 20.4h15a2 2 0 0 0 1.7-3L13.7 4.3a2 2 0 0 0-3.4 0z\" class=\"ill-fill ill-stroke\"/>" +
                "<path d=\"M12 9.5v4.3\" class=\"ill-accent\"/>" +
                "<circle cx=\"12\" cy=\"16.8\" r=\"1\" class=\"ill-accent-fill\"/>"
        ),
        LOOP(
            "<path d=\"M17 4l3 3-3 3\" class=\"ill-accent\"/>" +
                "<path d=\"M4 11V10a3 3 0 0 1 3-3h13\" class=\"ill-stroke\"/>" +
                "<path d=\"M7 20l-3-3 3-3\" class=\"ill-accent\"/>" +
                "<path d=\"M20 13v1a3 3 0 0 1-3 3H4\" class=\"ill-stroke\"/>"
        ),
        LINK_OFF(
            "<path d=\"M14.2 9.8l2.8-2.8a3.8 3.8 0 0 0-5.4-5.4L8.8 4.4\" class=\"ill-stroke\"/>" +
                "<path d=\"M9.8 14.2L7 17a3.8 3.8 0 0 0 5.4 5.4l2.8-2.8\" class=\"ill-stroke\"/>" +
                "<path d=\"M4 4l16 16\" class=\"ill-accent\"/>"
        ),
        FILE(
            "<path d=\"M6 3h8l5 5v12a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2z\" class=\"ill-fill ill-stroke\"/>" +
                "<path d=\"M14 3v5h5\" class=\"ill-stroke\"/>" +
                "<path d=\"M9.5 13l5 5M14.5 13l-5 5\" class=\"ill-accent\"/>"
        ),
        ERROR(
            "<circle cx=\"12\" cy=\"12\" r=\"9\" class=\"ill-fill ill-stroke\"/>" +
                "<path d=\"M12 8v4.6\" class=\"ill-accent\"/>" +
                "<circle cx=\"12\" cy=\"16\" r=\"1\" class=\"ill-accent-fill\"/>"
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

        val retryIcon = "<svg class=\"btn-ico\" viewBox=\"0 0 24 24\" aria-hidden=\"true\"><path d=\"M21 12a9 9 0 1 1-2.64-6.36\"/><path d=\"M21 3v6h-6\"/></svg>"
        val searchIcon = "<svg class=\"btn-ico\" viewBox=\"0 0 24 24\" aria-hidden=\"true\"><circle cx=\"11\" cy=\"11\" r=\"7\"/><path d=\"m20 20-3.5-3.5\"/></svg>"
        val backIcon = "<svg class=\"btn-ico ico-flip\" viewBox=\"0 0 24 24\" aria-hidden=\"true\"><path d=\"M19 12H5\"/><path d=\"m12 19-7-7 7-7\"/></svg>"

        val retry = "<a id=\"retry\" class=\"btn ${if (spec.danger) "secondary" else "primary"}\" href=\"${enc(uri)}\">$retryIcon<span>${enc(context.getString(R.string.error_page_retry))}</span></a>"
        val searchFallbackBtn = if (spec.searchFallback && (uri.startsWith("http://") || uri.startsWith("https://"))) {
            val searchUrl = searchQueryUrlFor(prefs, searchEngineFor(prefs, isPrivate), Uri.encode(searchFallbackQuery(uri)))
            "<a id=\"search\" class=\"btn secondary\" href=\"${enc(searchUrl)}\">$searchIcon<span>${enc(context.getString(R.string.error_page_search_web))}</span></a>"
        } else ""
        val back = "<button id=\"back\" class=\"btn ${if (spec.danger) "primary" else "secondary"}\" hidden>$backIcon<span>${enc(context.getString(R.string.error_page_back))}</span></button>"
        val actions = if (spec.danger) back + retry else retry + searchFallbackBtn + back

        val autoRetryNote = if (spec.offline) {
            "<p class=\"auto-retry\"><span class=\"dot\" aria-hidden=\"true\"></span><span>${enc(context.getString(R.string.error_page_auto_retry_waiting))}</span></p>"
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
            "<div class=\"illustration\"><svg viewBox=\"0 0 24 24\" aria-hidden=\"true\">${spec.icon.svg}</svg></div>" +
            "<h1>${enc(title)}</h1>" +
            "<p class=\"msg\">${enc(message)}</p>" +
            autoRetryNote +
            tips +
            "<div class=\"actions\">$actions</div>" +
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
        val onError = if (colors.colorError.luminance() > 0.45f) Color(0xFF1C1B1F) else Color.White
        return "--bg:${css(colors.background)};" +
            "--panel:${css(colors.cardBackground)};" +
            "--stroke:${css(colors.popupStroke)};" +
            "--fg:${css(colors.onSurface)};" +
            "--fg2:${css(colors.secondaryText)};" +
            "--primary:${css(colors.primary)};" +
            "--on-primary:${css(colors.onPrimary)};" +
            "--secondary-bg:${css(colors.surfaceVariant)};" +
            "--error:${css(colors.colorError)};" +
            "--on-error:${css(onError)};" +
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
            "main{width:100%;max-width:480px;margin:0 auto;padding-top:min(11vh,84px)}" +
            ".illustration{width:52px;height:52px;border-radius:16px;background:var(--ill-bg);display:grid;place-items:center;margin-bottom:20px}" +
            ".illustration svg{width:28px;height:28px;display:block}" +
            ".ill-fill{fill:var(--ill-fill)}" +
            ".ill-stroke{fill:none;stroke:var(--fg);stroke-width:1.9;stroke-linecap:round;stroke-linejoin:round}" +
            ".ill-accent{fill:none;stroke:var(--primary);stroke-width:2.1;stroke-linecap:round;stroke-linejoin:round}" +
            ".ill-accent-fill{fill:var(--primary)}" +
            ".ill-badge{fill:var(--primary)}" +
            ".ill-badge-fg{fill:none;stroke:var(--on-primary);stroke-width:2;stroke-linecap:round}" +
            "body.danger .illustration{background:var(--ill-danger-bg)}" +
            "body.danger .ill-fill{fill:var(--ill-danger-fill)}" +
            "body.danger .ill-stroke{stroke:var(--error)}" +
            "body.danger .ill-accent{stroke:var(--error)}" +
            "body.danger .ill-accent-fill{fill:var(--error)}" +
            "body.danger .ill-badge{fill:var(--error)}" +
            "body.danger .ill-badge-fg{stroke:var(--on-error)}" +
            "h1{font-size:1.45rem;line-height:1.25;font-weight:600;letter-spacing:-.02em;margin:0 0 10px;overflow-wrap:anywhere}" +
            ".msg{margin:0 0 16px;color:var(--fg2);font-size:.94rem;line-height:1.55;overflow-wrap:anywhere}" +
            ".auto-retry{display:flex;align-items:center;gap:8px;margin:-4px 0 18px;color:var(--fg2);font-size:.84rem;line-height:1.4}" +
            ".dot{width:7px;height:7px;border-radius:999px;background:var(--primary);flex-shrink:0;animation:pulse 1.8s ease-in-out infinite}" +
            "@keyframes pulse{0%,100%{opacity:1}50%{opacity:.3}}" +
            ".tips{margin:0 0 24px;color:var(--fg2);font-size:.9rem}" +
            ".tips p{margin:0 0 6px;color:var(--fg2);font-weight:500}" +
            ".tips ul{margin:0;padding-inline-start:18px;display:flex;flex-direction:column;gap:5px}" +
            ".tips li{line-height:1.45}" +
            ".actions{display:flex;flex-wrap:wrap;gap:10px;margin-top:4px}" +
            ".btn{font:inherit;font-size:.9rem;font-weight:600;min-height:44px;padding:0 20px;border:0;border-radius:999px;" +
            "cursor:pointer;-webkit-tap-highlight-color:transparent;display:inline-flex;align-items:center;justify-content:center;gap:7px;" +
            "text-decoration:none;transition:opacity .12s ease,transform .1s ease}" +
            ".btn[hidden]{display:none}" +
            ".btn:active{opacity:.85;transform:scale(.98)}" +
            ".btn-ico{width:17px;height:17px;flex-shrink:0;fill:none;stroke:currentColor;stroke-width:2;stroke-linecap:round;stroke-linejoin:round}" +
            "[dir=\"rtl\"] .ico-flip{transform:scaleX(-1)}" +
            ".primary{background:var(--primary);color:var(--on-primary)}" +
            "body.danger .primary{background:var(--error);color:var(--on-error)}" +
            ".secondary{background:var(--secondary-bg);color:var(--fg)}" +
            ".btn:focus-visible,summary:focus-visible{outline:2px solid var(--primary);outline-offset:2px}" +
            ".advanced{margin-top:24px}" +
            ".advanced summary{list-style:none;cursor:pointer;display:inline-flex;align-items:center;gap:6px;" +
            "padding:8px 0;color:var(--fg2);font-size:.88rem;font-weight:500;-webkit-tap-highlight-color:transparent}" +
            ".advanced summary::-webkit-details-marker{display:none}" +
            ".chev{width:16px;height:16px;fill:none;stroke:currentColor;stroke-width:2;stroke-linecap:round;stroke-linejoin:round;transition:transform .18s ease}" +
            ".advanced[open] .chev{transform:rotate(180deg)}" +
            ".advanced-panel{margin-top:8px;padding:14px 16px;border-radius:16px;background:var(--panel);border:1px solid var(--stroke);" +
            "display:flex;flex-direction:column;gap:8px}" +
            ".code{margin:0;font-family:ui-monospace,SFMono-Regular,Menlo,monospace;font-size:.8rem;font-weight:600;color:var(--fg)}" +
            ".url{margin:0;font-family:ui-monospace,SFMono-Regular,Menlo,monospace;font-size:.76rem;line-height:1.45;color:var(--fg2);word-break:break-all}" +
            ".proceed{margin-top:6px;align-self:flex-start;background:var(--error-bg);color:var(--on-error-bg);min-height:40px;font-size:.86rem}" +
            "@media (min-width:600px){main{max-width:520px;padding-top:min(14vh,112px)}h1{font-size:1.65rem}}" +
            "@media (max-height:480px){main{padding-top:12px}.illustration{width:44px;height:44px;border-radius:14px;margin-bottom:14px}.illustration svg{width:24px;height:24px}}" +
            "@media (prefers-reduced-motion:reduce){.btn,.chev{transition:none}.dot{animation:none}}"
}
