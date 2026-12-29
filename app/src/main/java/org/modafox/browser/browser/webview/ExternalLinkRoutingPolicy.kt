package org.modafox.browser.browser.webview

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.modafox.browser.settings.sitepermissions.SitePermissionDatabase
import java.net.URI

/**
 * Pure-Kotlin routing decisions for Custom Tab caller extraction, OAuth / app-link
 * return handoff, custom/intent scheme triggers, fallback validation, and prompt mode
 * resolution. Kept Android-free so every edge case is covered by fast JVM unit tests.
 */
internal object ExternalLinkRoutingPolicy {

    fun extractCallerPackage(
        ownPackage: String,
        launchedFromPackage: String?,
        referrerScheme: String?,
        referrerHost: String?,
        extraApplicationId: String?
    ): String? {
        fun valid(candidate: String?): String? =
            candidate?.trim()?.takeIf { it.isNotEmpty() && !it.equals(ownPackage, ignoreCase = true) }

        valid(launchedFromPackage)?.let { return it }
        if (referrerScheme.equals("android-app", ignoreCase = true)) {
            valid(referrerHost)?.let { return it }
        }
        return valid(extraApplicationId)
    }

    fun parseHostAndPath(rawUrl: String?): Pair<String, String>? {
        if (rawUrl.isNullOrBlank()) return null
        val parsed = runCatching { URI(rawUrl.trim()) }.getOrNull() ?: return null
        val host = parsed.host?.lowercase()?.removePrefix("www.")?.takeIf { it.isNotEmpty() } ?: return null
        val path = (parsed.rawPath ?: "").trimEnd('/')
        return host to path
    }

    fun isSameInitialPath(initialUrl: String?, targetHost: String?, targetPath: String?): Boolean {
        val (initialHost, initialPath) = parseHostAndPath(initialUrl) ?: return false
        val normalizedTargetHost = targetHost?.lowercase()?.removePrefix("www.")?.takeIf { it.isNotEmpty() }
            ?: return false
        if (initialHost != normalizedTargetHost) return false
        return initialPath == targetPath.orEmpty().trimEnd('/')
    }

    fun registeredDomain(host: String): String {
        val normalized = host.trim().lowercase().trimEnd('.')
        if (normalized.isEmpty()) return ""
        val okHttpDomain = runCatching {
            "https://$normalized".toHttpUrlOrNull()?.topPrivateDomain()
        }.getOrNull()
        if (!okHttpDomain.isNullOrBlank()) return okHttpDomain
        val parts = normalized.split('.').filter { it.isNotEmpty() }
        return if (parts.size >= 2) "${parts[parts.size - 2]}.${parts[parts.size - 1]}" else normalized
    }

    fun isSameSite(currentHost: String?, targetHost: String?): Boolean {
        if (currentHost.isNullOrBlank() || targetHost.isNullOrBlank()) return false
        return registeredDomain(currentHost).equals(registeredDomain(targetHost), ignoreCase = true)
    }

    /**
     * Decides whether an HTTP(S) navigation handled by the calling app (e.g. an OAuth callback
     * App Link) should immediately hand off back to that caller without prompting or bouncing
     * on the initial URL that originally opened the Custom Tab / browser.
     */
    fun shouldReturnHttpAppLinkToCaller(
        currentHost: String?,
        targetHost: String?,
        initialExternalUrl: String?,
        targetPath: String?,
        isRedirect: Boolean,
        hasRecentUserInteraction: Boolean
    ): Boolean {
        val sameSite = isSameSite(currentHost, targetHost)
        val isCrossSiteReturn = !currentHost.isNullOrBlank() && !sameSite
        val isRedirectReturn = isRedirect &&
            !isSameInitialPath(initialExternalUrl, targetHost, targetPath) &&
            (hasRecentUserInteraction || (!currentHost.isNullOrBlank() && !currentHost.equals(targetHost, ignoreCase = true)))
        return isCrossSiteReturn || isRedirectReturn
    }

    fun shouldAllowExternalSchemeTrigger(
        hasUserGesture: Boolean,
        isRedirect: Boolean,
        isCustomTab: Boolean,
        hasRecentUserInteraction: Boolean,
        isDeclined: Boolean
    ): Boolean {
        val allowedTrigger = hasUserGesture || isRedirect || isCustomTab || hasRecentUserInteraction
        if (!allowedTrigger) return false
        if (!hasUserGesture && isDeclined) return false
        return true
    }

    fun resolveExternalPromptMode(
        storedMode: String,
        hasStayFallback: Boolean,
        matchesPageHostApp: Boolean,
        forcePrompt: Boolean,
        matchCount: Int
    ): String = when {
        storedMode == SitePermissionDatabase.STATE_STAY && hasStayFallback -> SitePermissionDatabase.STATE_STAY
        storedMode == SitePermissionDatabase.STATE_STAY && matchesPageHostApp -> SitePermissionDatabase.STATE_STAY
        storedMode == SitePermissionDatabase.STATE_STAY -> SitePermissionDatabase.STATE_ASK
        storedMode == SitePermissionDatabase.STATE_OPEN && !forcePrompt && matchCount == 1 -> SitePermissionDatabase.STATE_OPEN
        else -> SitePermissionDatabase.STATE_ASK
    }

    fun shouldAllowHttpAppLinkNavigation(
        force: Boolean,
        hasUserGesture: Boolean,
        isDirectNavigation: Boolean,
        hasRecentUserInteraction: Boolean,
        isSameSite: Boolean,
        inCooldown: Boolean
    ): Boolean {
        if (force) return true
        val allowedTrigger = hasUserGesture || isDirectNavigation || hasRecentUserInteraction
        if (!allowedTrigger) return false
        if (!isDirectNavigation && isSameSite) return false
        if (inCooldown) return false
        return true
    }

    fun canAutoOpenHttpAppLink(
        mode: String,
        matchCount: Int,
        hasUserGesture: Boolean,
        isDirectNavigation: Boolean
    ): Boolean = mode == SitePermissionDatabase.STATE_OPEN &&
        matchCount == 1 &&
        (hasUserGesture || isDirectNavigation)

    fun extractValidHttpFallbackUrl(rawUrl: String?): String? {
        val trimmed = rawUrl?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        val scheme = runCatching { URI(trimmed).scheme?.lowercase() }.getOrNull()
        return if (scheme == "http" || scheme == "https") trimmed else null
    }
}
