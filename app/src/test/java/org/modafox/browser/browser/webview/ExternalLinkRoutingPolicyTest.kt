package org.modafox.browser.browser.webview

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.modafox.browser.settings.sitepermissions.SitePermissionDatabase

class ExternalLinkRoutingPolicyTest {

    private val ownPkg = "org.modafox.browser"

    // ── Caller Package Extraction ──────────────────────────────────────────────────────────────

    @Test
    fun extractCallerPackage_respectsPriorityAndFiltersSelf() {
        assertEquals(
            "com.spotify.music",
            ExternalLinkRoutingPolicy.extractCallerPackage(
                ownPackage = ownPkg,
                launchedFromPackage = "com.spotify.music",
                referrerScheme = "android-app",
                referrerHost = "com.other.app",
                extraApplicationId = "com.extra.app"
            )
        )
        assertEquals(
            "com.discord",
            ExternalLinkRoutingPolicy.extractCallerPackage(
                ownPackage = ownPkg,
                launchedFromPackage = ownPkg,
                referrerScheme = "android-app",
                referrerHost = "com.discord",
                extraApplicationId = "com.extra.app"
            )
        )
        assertEquals(
            "com.github.android",
            ExternalLinkRoutingPolicy.extractCallerPackage(
                ownPackage = ownPkg,
                launchedFromPackage = null,
                referrerScheme = "https",
                referrerHost = "example.com",
                extraApplicationId = "com.github.android"
            )
        )
        assertNull(
            ExternalLinkRoutingPolicy.extractCallerPackage(
                ownPackage = ownPkg,
                launchedFromPackage = "ORG.MODAFOX.BROWSER",
                referrerScheme = "android-app",
                referrerHost = ownPkg,
                extraApplicationId = "   "
            )
        )
    }

    // ── Initial Path Matching (Bounce-Loop Prevention) ─────────────────────────────────────────

    @Test
    fun isSameInitialPath_normalizesWwwAndTrailingSlash() {
        assertTrue(
            ExternalLinkRoutingPolicy.isSameInitialPath(
                initialUrl = "https://www.example.com/oauth/authorize?client_id=123",
                targetHost = "example.com",
                targetPath = "/oauth/authorize/"
            )
        )
        assertFalse(
            ExternalLinkRoutingPolicy.isSameInitialPath(
                initialUrl = "https://example.com/oauth/authorize",
                targetHost = "example.com",
                targetPath = "/oauth/callback"
            )
        )
        assertFalse(
            ExternalLinkRoutingPolicy.isSameInitialPath(
                initialUrl = "https://accounts.example.com/login",
                targetHost = "app.example.com",
                targetPath = "/login"
            )
        )
        assertFalse(
            ExternalLinkRoutingPolicy.isSameInitialPath(
                initialUrl = null,
                targetHost = "example.com",
                targetPath = "/"
            )
        )
    }

    // ── OAuth / App-Link Caller Return Handoff ─────────────────────────────────────────────────

    @Test
    fun shouldReturnHttpAppLinkToCaller_allowsCrossSiteOAuthCallback() {
        // User signed in on accounts.google.com and got redirected to caller's App Link
        assertTrue(
            ExternalLinkRoutingPolicy.shouldReturnHttpAppLinkToCaller(
                currentHost = "accounts.google.com",
                targetHost = "open.spotify.com",
                initialExternalUrl = "https://accounts.google.com/o/oauth2/v2/auth",
                targetPath = "/callback",
                isRedirect = true,
                hasRecentUserInteraction = false
            )
        )
    }

    @Test
    fun shouldReturnHttpAppLinkToCaller_blocksInitialBounceRedirectLoop() {
        // Caller opened Custom Tab to https://example.com/auth, server redirects to www.example.com/auth/
        assertFalse(
            ExternalLinkRoutingPolicy.shouldReturnHttpAppLinkToCaller(
                currentHost = null,
                targetHost = "www.example.com",
                initialExternalUrl = "https://example.com/auth?foo=1",
                targetPath = "/auth/",
                isRedirect = true,
                hasRecentUserInteraction = true
            )
        )
    }

    @Test
    fun shouldReturnHttpAppLinkToCaller_allowsSameSiteRedirectCallbackAfterInteraction() {
        // Same domain OAuth flow: example.com/login -> user taps Allow -> redirect to example.com/callback
        assertTrue(
            ExternalLinkRoutingPolicy.shouldReturnHttpAppLinkToCaller(
                currentHost = "example.com",
                targetHost = "example.com",
                initialExternalUrl = "https://example.com/login",
                targetPath = "/callback",
                isRedirect = true,
                hasRecentUserInteraction = true
            )
        )
        // Cross-subdomain redirect return even without recent interaction flag
        assertTrue(
            ExternalLinkRoutingPolicy.shouldReturnHttpAppLinkToCaller(
                currentHost = "auth.example.com",
                targetHost = "app.example.com",
                initialExternalUrl = "https://auth.example.com/login",
                targetPath = "/callback",
                isRedirect = true,
                hasRecentUserInteraction = false
            )
        )
    }

    @Test
    fun shouldReturnHttpAppLinkToCaller_blocksNormalSameSiteBrowsing() {
        assertFalse(
            ExternalLinkRoutingPolicy.shouldReturnHttpAppLinkToCaller(
                currentHost = "example.com",
                targetHost = "example.com",
                initialExternalUrl = null,
                targetPath = "/docs",
                isRedirect = false,
                hasRecentUserInteraction = true
            )
        )
    }

    // ── Custom Scheme & Intent Scheme Trigger Gating ───────────────────────────────────────────

    @Test
    fun shouldAllowExternalSchemeTrigger_enforcesInteractionAndDeclineCooldown() {
        // Unsolicited background JS attempt is blocked
        assertFalse(
            ExternalLinkRoutingPolicy.shouldAllowExternalSchemeTrigger(
                hasUserGesture = false,
                isRedirect = false,
                isCustomTab = false,
                hasRecentUserInteraction = false,
                isDeclined = false
            )
        )
        // Custom Tab or OAuth redirect is allowed when not declined
        assertTrue(
            ExternalLinkRoutingPolicy.shouldAllowExternalSchemeTrigger(
                hasUserGesture = false,
                isRedirect = true,
                isCustomTab = false,
                hasRecentUserInteraction = false,
                isDeclined = false
            )
        )
        assertTrue(
            ExternalLinkRoutingPolicy.shouldAllowExternalSchemeTrigger(
                hasUserGesture = false,
                isRedirect = false,
                isCustomTab = true,
                hasRecentUserInteraction = false,
                isDeclined = false
            )
        )
        // Declined target suppresses non-gesture retries
        assertFalse(
            ExternalLinkRoutingPolicy.shouldAllowExternalSchemeTrigger(
                hasUserGesture = false,
                isRedirect = true,
                isCustomTab = true,
                hasRecentUserInteraction = true,
                isDeclined = true
            )
        )
        // Explicit user tap overrides decline cooldown
        assertTrue(
            ExternalLinkRoutingPolicy.shouldAllowExternalSchemeTrigger(
                hasUserGesture = true,
                isRedirect = false,
                isCustomTab = false,
                hasRecentUserInteraction = false,
                isDeclined = true
            )
        )
    }

    // ── Prompt Mode Resolution ─────────────────────────────────────────────────────────────────

    @Test
    fun resolveExternalPromptMode_handlesStayOpenAndAskRules() {
        // Stay on web when fallback URL exists or app matches current site's own app
        assertEquals(
            SitePermissionDatabase.STATE_STAY,
            ExternalLinkRoutingPolicy.resolveExternalPromptMode(
                storedMode = SitePermissionDatabase.STATE_STAY,
                hasStayFallback = true,
                matchesPageHostApp = false,
                forcePrompt = false,
                matchCount = 1
            )
        )
        assertEquals(
            SitePermissionDatabase.STATE_STAY,
            ExternalLinkRoutingPolicy.resolveExternalPromptMode(
                storedMode = SitePermissionDatabase.STATE_STAY,
                hasStayFallback = false,
                matchesPageHostApp = true,
                forcePrompt = false,
                matchCount = 1
            )
        )
        // Third-party custom scheme (no fallback, different app) prompts instead of silently breaking
        assertEquals(
            SitePermissionDatabase.STATE_ASK,
            ExternalLinkRoutingPolicy.resolveExternalPromptMode(
                storedMode = SitePermissionDatabase.STATE_STAY,
                hasStayFallback = false,
                matchesPageHostApp = false,
                forcePrompt = false,
                matchCount = 1
            )
        )
        // Auto-open only with single match and no forced prompt
        assertEquals(
            SitePermissionDatabase.STATE_OPEN,
            ExternalLinkRoutingPolicy.resolveExternalPromptMode(
                storedMode = SitePermissionDatabase.STATE_OPEN,
                hasStayFallback = false,
                matchesPageHostApp = false,
                forcePrompt = false,
                matchCount = 1
            )
        )
        assertEquals(
            SitePermissionDatabase.STATE_ASK,
            ExternalLinkRoutingPolicy.resolveExternalPromptMode(
                storedMode = SitePermissionDatabase.STATE_OPEN,
                hasStayFallback = false,
                matchesPageHostApp = false,
                forcePrompt = true,
                matchCount = 1
            )
        )
        assertEquals(
            SitePermissionDatabase.STATE_ASK,
            ExternalLinkRoutingPolicy.resolveExternalPromptMode(
                storedMode = SitePermissionDatabase.STATE_OPEN,
                hasStayFallback = false,
                matchesPageHostApp = false,
                forcePrompt = false,
                matchCount = 2
            )
        )
    }

    // ── HTTP App-Link Gates & Fallback Sanitization ────────────────────────────────────────────

    @Test
    fun shouldAllowHttpAppLinkNavigation_enforcesSameSiteCooldownAndForce() {
        assertTrue(
            ExternalLinkRoutingPolicy.shouldAllowHttpAppLinkNavigation(
                force = true,
                hasUserGesture = false,
                isDirectNavigation = false,
                hasRecentUserInteraction = false,
                isSameSite = true,
                inCooldown = true
            )
        )
        assertFalse(
            ExternalLinkRoutingPolicy.shouldAllowHttpAppLinkNavigation(
                force = false,
                hasUserGesture = true,
                isDirectNavigation = false,
                hasRecentUserInteraction = true,
                isSameSite = true,
                inCooldown = false
            )
        )
        assertTrue(
            ExternalLinkRoutingPolicy.shouldAllowHttpAppLinkNavigation(
                force = false,
                hasUserGesture = false,
                isDirectNavigation = true,
                hasRecentUserInteraction = false,
                isSameSite = true,
                inCooldown = false
            )
        )
        assertFalse(
            ExternalLinkRoutingPolicy.shouldAllowHttpAppLinkNavigation(
                force = false,
                hasUserGesture = true,
                isDirectNavigation = false,
                hasRecentUserInteraction = true,
                isSameSite = false,
                inCooldown = true
            )
        )
    }

    @Test
    fun canAutoOpenHttpAppLink_requiresOpenSingleMatchAndExplicitTrigger() {
        assertTrue(ExternalLinkRoutingPolicy.canAutoOpenHttpAppLink(SitePermissionDatabase.STATE_OPEN, 1, true, false))
        assertTrue(ExternalLinkRoutingPolicy.canAutoOpenHttpAppLink(SitePermissionDatabase.STATE_OPEN, 1, false, true))
        assertFalse(ExternalLinkRoutingPolicy.canAutoOpenHttpAppLink(SitePermissionDatabase.STATE_OPEN, 1, false, false))
        assertFalse(ExternalLinkRoutingPolicy.canAutoOpenHttpAppLink(SitePermissionDatabase.STATE_OPEN, 2, true, false))
        assertFalse(ExternalLinkRoutingPolicy.canAutoOpenHttpAppLink(SitePermissionDatabase.STATE_ASK, 1, true, false))
    }

    @Test
    fun extractValidHttpFallbackUrl_rejectsNonHttpSchemes() {
        assertEquals("https://example.com/fallback", ExternalLinkRoutingPolicy.extractValidHttpFallbackUrl("  https://example.com/fallback  "))
        assertEquals("http://example.com", ExternalLinkRoutingPolicy.extractValidHttpFallbackUrl("http://example.com"))
        assertNull(ExternalLinkRoutingPolicy.extractValidHttpFallbackUrl("javascript:alert(1)"))
        assertNull(ExternalLinkRoutingPolicy.extractValidHttpFallbackUrl("intent://evil/#Intent;end"))
        assertNull(ExternalLinkRoutingPolicy.extractValidHttpFallbackUrl("file:///etc/hosts"))
        assertNull(ExternalLinkRoutingPolicy.extractValidHttpFallbackUrl("   "))
        assertNull(ExternalLinkRoutingPolicy.extractValidHttpFallbackUrl(null))
    }

    @Test
    fun isInternalScheme_identifiesInternalAndExternalSchemes() {
        assertTrue(ModaFoxWebViewClient.isInternalScheme("about"))
        assertTrue(ModaFoxWebViewClient.isInternalScheme("DATA"))
        assertTrue(ModaFoxWebViewClient.isInternalScheme("moz-extension"))
        assertTrue(ModaFoxWebViewClient.isInternalScheme("javascript"))
        assertFalse(ModaFoxWebViewClient.isInternalScheme("https"))
        assertFalse(ModaFoxWebViewClient.isInternalScheme("intent"))
        assertFalse(ModaFoxWebViewClient.isInternalScheme("myapp"))
        assertFalse(ModaFoxWebViewClient.isInternalScheme(null))
    }
}
