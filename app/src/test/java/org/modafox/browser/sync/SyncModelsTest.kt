package org.modafox.browser.sync

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.modafox.browser.profiles.resolveProfileDisplayName

class SyncModelsTest {

    @Test
    fun syncPreferences_enabledEngines_reflectsToggles() {
        assertEquals(
            listOf("bookmarks", "history", "tabs", "passwords", "creditcards", "addresses"),
            SyncPreferences().enabledEngines()
        )
        assertEquals(
            listOf("bookmarks"),
            SyncPreferences(
                bookmarksEnabled = true,
                historyEnabled = false,
                tabsEnabled = false,
                passwordsEnabled = false,
                creditCardsEnabled = false,
                addressesEnabled = false
            ).enabledEngines()
        )
        assertEquals(
            listOf("history", "tabs", "passwords", "creditcards", "addresses"),
            SyncPreferences(
                bookmarksEnabled = false,
                historyEnabled = true,
                tabsEnabled = true,
                passwordsEnabled = true,
                creditCardsEnabled = true,
                addressesEnabled = true
            ).enabledEngines()
        )
        assertEquals(
            emptyList<String>(),
            SyncPreferences(
                bookmarksEnabled = false,
                historyEnabled = false,
                tabsEnabled = false,
                passwordsEnabled = false,
                creditCardsEnabled = false,
                addressesEnabled = false
            ).enabledEngines()
        )
    }

    @Test
    fun syncFrequency_fromName_defaultsToHours1() {
        assertEquals(SyncFrequency.MANUAL, SyncFrequency.fromName("MANUAL"))
        assertEquals(SyncFrequency.MINUTES_15, SyncFrequency.fromName("MINUTES_15"))
        assertEquals(SyncFrequency.HOURS_6, SyncFrequency.fromName("HOURS_6"))
        assertEquals(SyncFrequency.HOURS_1, SyncFrequency.fromName("UNKNOWN"))
        assertEquals(SyncFrequency.HOURS_1, SyncFrequency.fromName(null))
    }

    @Test
    fun syncServerConfig_isCustom_detectsOverrides() {
        assertFalse(SyncServerConfig().isCustom)
        assertFalse(SyncServerConfig("   ", "").isCustom)
        assertTrue(SyncServerConfig("https://fxa.example.com", "").isCustom)
        assertTrue(SyncServerConfig("", "https://token.example.com/1.0/sync/1.5").isCustom)
    }

    @Test
    fun syncProfileSummary_labelAndLatestActivity() {
        val withName = SyncProfileSummary(
            profileId = "default",
            isSignedIn = true,
            hasAuthIssues = false,
            email = "alice@example.com",
            displayName = "Alice",
            avatarUrl = null,
            lastRefreshedAtMs = 100L,
            lastSyncedAtMs = 250L
        )
        assertEquals("Alice", withName.label)
        assertEquals(250L, withName.latestActivityMs)

        val emailOnly = withName.copy(displayName = "  ", lastSyncedAtMs = 50L)
        assertEquals("alice@example.com", emailOnly.label)
        assertEquals(100L, emailOnly.latestActivityMs)
    }

    @Test
    fun syncProfileSummary_customAvatarUrl_filtersDefaultAndSignedOut() {
        val base = SyncProfileSummary(
            profileId = "default",
            isSignedIn = true,
            hasAuthIssues = false,
            email = "alice@example.com",
            displayName = "Alice",
            avatarUrl = "https://profile.accounts.firefox.com/v1/avatar/abc",
            lastRefreshedAtMs = 1L,
            isDefaultAvatar = false
        )
        assertEquals("https://profile.accounts.firefox.com/v1/avatar/abc", base.customAvatarUrl)
        assertNull(base.copy(isDefaultAvatar = true).customAvatarUrl)
        assertNull(base.copy(isSignedIn = false).customAvatarUrl)
        assertNull(base.copy(avatarUrl = "  ").customAvatarUrl)
    }

    @Test
    fun resolveProfileDisplayName_usesAccountNameForDefaultOnly() {
        val signedIn = SyncProfileSummary(
            profileId = "default",
            isSignedIn = true,
            hasAuthIssues = false,
            email = "alice@example.com",
            displayName = "Alice",
            avatarUrl = null,
            lastRefreshedAtMs = 1L
        )
        assertEquals("Alice", resolveProfileDisplayName("Default", null, signedIn))
        assertEquals("Work", resolveProfileDisplayName("Default", "Work", signedIn))
        assertEquals("Default", resolveProfileDisplayName("Default", null, signedIn.copy(displayName = null)))
        assertEquals("Default", resolveProfileDisplayName("Default", null, signedIn.copy(isSignedIn = false)))
    }

    @Test
    fun isSyncableWebUrl_excludesInternalAssetAndNonHttpUrls() {
        assertTrue(isSyncableWebUrl("https://example.com/page"))
        assertTrue(isSyncableWebUrl("http://news.ycombinator.com"))
        assertFalse(isSyncableWebUrl("https://appassets.androidplatform.net/modafox/home"))
        assertFalse(isSyncableWebUrl("https://appassets.androidplatform.net/assets/newtab.html"))
        assertFalse(isSyncableWebUrl("about:blank"))
        assertFalse(isSyncableWebUrl("file:///sdcard/test.html"))
        assertFalse(isSyncableWebUrl("  "))
    }
}
