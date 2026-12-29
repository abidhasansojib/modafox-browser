package org.modafox.browser.browser.internal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.modafox.browser.browser.delegates.classifyNavigableAddress
import org.modafox.browser.browser.home.MODAFOX_HOME_URL
import org.modafox.browser.browser.webview.ModaFoxWebViewClient

class ModaFoxInternalPageTest {

    @Test
    fun classifiesInternalUrlsAndFolderIds() {
        assertEquals(ModaFoxInternalPageKind.HOME, internalPageKindFor(MODAFOX_HOME_URL))
        assertEquals(ModaFoxInternalPageKind.HOME, internalPageKindFor("modafox://home"))
        assertEquals(ModaFoxInternalPageKind.BOOKMARKS, internalPageKindFor("modafox://bookmarks"))
        assertEquals(ModaFoxInternalPageKind.BOOKMARKS, internalPageKindFor("modafox://bookmarks/folder/42"))
        assertEquals(ModaFoxInternalPageKind.HISTORY, internalPageKindFor("modafox://history"))
        assertEquals(ModaFoxInternalPageKind.DOWNLOADS, internalPageKindFor("modafox://downloads"))
        assertNull(internalPageKindFor("https://example.com"))
        assertNull(internalPageKindFor("modafox://unknown"))

        assertEquals(42L, parseBookmarksFolderId("modafox://bookmarks/folder/42"))
        assertEquals(42L, parseBookmarksFolderId("modafox://bookmarks/folder/42/"))
        assertNull(parseBookmarksFolderId("modafox://bookmarks"))
        assertNull(parseBookmarksFolderId("modafox://bookmarks/folder/notanumber"))
        assertEquals("modafox://bookmarks", modaFoxBookmarksFolderUrl(null))
        assertEquals("modafox://bookmarks/folder/7", modaFoxBookmarksFolderUrl(7L))
    }

    @Test
    fun distinguishesHomeFromLibraryPages() {
        assertTrue(isModaFoxInternalUrl(MODAFOX_HOME_URL))
        assertFalse(isModaFoxLibraryUrl(MODAFOX_HOME_URL))
        assertTrue(isModaFoxInternalUrl(MODAFOX_BOOKMARKS_URL))
        assertTrue(isModaFoxLibraryUrl(MODAFOX_BOOKMARKS_URL))
        assertTrue(isModaFoxLibraryUrl(MODAFOX_HISTORY_URL))
        assertTrue(isModaFoxLibraryUrl(MODAFOX_DOWNLOADS_URL))
        assertFalse(isModaFoxInternalUrl("https://mozilla.org"))
    }

    @Test
    fun normalizesAndClassifiesAddressBarInputs() {
        assertEquals(MODAFOX_BOOKMARKS_URL, normalizeModaFoxInternalUrl("MODAFOX://BOOKMARKS/"))
        assertEquals("modafox://bookmarks/folder/9", normalizeModaFoxInternalUrl("modafox://bookmarks/folder/9/"))
        assertEquals(MODAFOX_BOOKMARKS_URL, normalizeModaFoxInternalUrl("modafox://bookmarks/folder/bad"))
        assertEquals(MODAFOX_HISTORY_URL, classifyNavigableAddress("modafox://history"))
        assertEquals(MODAFOX_DOWNLOADS_URL, classifyNavigableAddress("modafox://downloads"))
        assertEquals(MODAFOX_HOME_URL, classifyNavigableAddress("modafox://home"))
    }

    @Test
    fun roundTripsGeckoBackingUris() {
        val urls = listOf(
            MODAFOX_BOOKMARKS_URL,
            "modafox://bookmarks/folder/5",
            MODAFOX_HISTORY_URL,
            MODAFOX_DOWNLOADS_URL
        )
        for (url in urls) {
            val backing = toInternalBackingUri(url)
            assertTrue("Expected backing URI for $url", backing != null && isInternalBackingUri(backing))
            assertEquals(url, fromInternalBackingUri(backing))
        }
        assertNull(toInternalBackingUri(MODAFOX_HOME_URL))
        assertNull(toInternalBackingUri("https://example.com"))
        assertNull(fromInternalBackingUri("data:text/html;charset=utf-8;base64,PGh0bWw+"))
    }

    @Test
    fun modafoxSchemeIsNotExposedAsDirectGeckoInternalScheme() {
        assertFalse(ModaFoxWebViewClient.isInternalScheme("modafox"))
        assertFalse(ModaFoxWebViewClient.isInternalScheme("MODAFOX"))
    }
}
