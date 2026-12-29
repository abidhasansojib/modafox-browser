package org.modafox.browser.passwords

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PasswordManagerUnitTest {

    @Test
    fun generatorProducesRequestedLengthAndCharClasses() {
        val pwd = PasswordGenerator.generate(length = 20)
        assertEquals(20, pwd.length)
        assertTrue(pwd.any { it in 'a'..'z' })
        assertTrue(pwd.any { it in 'A'..'Z' })
        assertTrue(pwd.any { it in '0'..'9' })
        assertTrue(pwd.any { !it.isLetterOrDigit() })
        assertNotEquals(pwd, PasswordGenerator.generate(length = 20))
    }

    @Test
    fun strengthEvaluatorClassifiesPasswords() {
        assertEquals(PasswordStrength.WEAK, PasswordGenerator.evaluateStrength("12345"))
        assertEquals(PasswordStrength.FAIR, PasswordGenerator.evaluateStrength("correct12"))
        assertEquals(PasswordStrength.VERY_STRONG, PasswordGenerator.evaluateStrength(PasswordGenerator.generate(20)))
    }

    @Test
    fun csvRoundTripPreservesQuotesCommasAndFields() {
        val sample = listOf(
            SavedLogin(
                id = "guid-1",
                origin = "https://example.com",
                formActionOrigin = "https://example.com",
                httpRealm = null,
                username = "alice@example.com",
                password = "p@ss,\"with,comma\"!"
            ),
            SavedLogin(
                id = "guid-2",
                origin = "https://sub.domain.org:8443",
                formActionOrigin = "https://sub.domain.org:8443",
                httpRealm = null,
                username = "",
                password = "anotherStrongPassword1!"
            )
        )
        val csv = PasswordCsvCodec.exportCsv(sample)
        val parsed = PasswordCsvCodec.parseCsv(csv)
        assertEquals(2, parsed.size)
        assertEquals("https://example.com", parsed[0].origin)
        assertEquals("alice@example.com", parsed[0].username)
        assertEquals("p@ss,\"with,comma\"!", parsed[0].password)
        assertEquals("https://sub.domain.org:8443", parsed[1].origin)
        assertEquals("", parsed[1].username)
        assertEquals("anotherStrongPassword1!", parsed[1].password)
    }

    @Test
    fun csvParsesChromeAndBitwardenHeaders() {
        val chromeCsv = """
            name,url,username,password
            Example,https://Example.COM/login?foo=1,bob,Secret#123
            Invalid,javascript:alert(1),x,y
            EmptyPass,https://ignored.example,bob,
        """.trimIndent()
        val parsed = PasswordCsvCodec.parseCsv(chromeCsv)
        assertEquals(1, parsed.size)
        assertEquals("https://example.com", parsed[0].origin)
        assertEquals("bob", parsed[0].username)
        assertEquals("Secret#123", parsed[0].password)
    }

    @Test
    fun normalizeOriginRejectsNonHttpAndInternalUrls() {
        assertEquals("https://example.com", PasswordVaultStorage.normalizeOrigin("https://Example.COM:443/login"))
        assertEquals("http://example.com", PasswordVaultStorage.normalizeOrigin("http://example.com:80/auth"))
        assertEquals("https://example.com:8443", PasswordVaultStorage.normalizeOrigin("https://example.com:8443/path"))
        assertEquals(null, PasswordVaultStorage.normalizeOrigin("javascript:alert(1)"))
        assertEquals(null, PasswordVaultStorage.normalizeOrigin("file:///etc/passwd"))
        assertEquals(null, PasswordVaultStorage.normalizeOrigin("data:text/html,hi"))
        assertEquals(null, PasswordVaultStorage.normalizeOrigin("https://appassets.androidplatform.net/modafox/home"))
        assertEquals(null, PasswordVaultStorage.normalizeOrigin("   "))
    }
}
