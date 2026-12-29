package org.modafox.browser.autofill

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AutofillUnitTest {

    @Test
    fun cardValidation_luhnAndNetworkDetection() {
        assertTrue(AutofillVaultStorage.isValidLuhn("4242 4242 4242 4242"))
        assertEquals("visa", AutofillVaultStorage.detectCardType("4242 4242 4242 4242"))
        assertEquals("Visa", AutofillVaultStorage.cardNetworkDisplayName("visa"))

        assertTrue(AutofillVaultStorage.isValidLuhn("5555-5555-5555-4444"))
        assertEquals("mastercard", AutofillVaultStorage.detectCardType("5555555555554444"))
        assertEquals("mastercard", AutofillVaultStorage.detectCardType("2221000000000009"))

        assertTrue(AutofillVaultStorage.isValidLuhn("378282246310005"))
        assertEquals("amex", AutofillVaultStorage.detectCardType("378282246310005"))
        assertEquals("3782 822463 10005", AutofillVaultStorage.formatCardNumberSpaced("378282246310005"))

        assertTrue(AutofillVaultStorage.isValidLuhn("6011111111111117"))
        assertEquals("discover", AutofillVaultStorage.detectCardType("6011111111111117"))

        assertFalse(AutofillVaultStorage.isValidLuhn("4242 4242 4242 4243"))
        assertFalse(AutofillVaultStorage.isValidLuhn("12345"))
    }

    @Test
    fun cardFormatting_maskingAndExpiry() {
        assertEquals("•••• 4242", AutofillVaultStorage.maskCardLast4("4242424242424242"))
        assertEquals("•••• 4242", AutofillVaultStorage.maskCardLast4("4242"))
        assertEquals("4242 4242 4242 4242", AutofillVaultStorage.formatCardNumberSpaced("4242424242424242"))

        assertEquals(2030L, AutofillVaultStorage.normalizeExpiryYear(30L))
        assertEquals(2030L, AutofillVaultStorage.normalizeExpiryYear(2030L))
        assertEquals("07/30", AutofillVaultStorage.formatExpiry(7L, 2030L))
        assertTrue(AutofillVaultStorage.isValidExpiry(12L, 2030L))
        assertFalse(AutofillVaultStorage.isValidExpiry(13L, 2030L))
        assertFalse(AutofillVaultStorage.isValidExpiry(0L, 2030L))
    }

    @Test
    fun addressDraft_hasContentAndSummary() {
        assertFalse(AddressDraft(name = "   ").hasContent())
        assertTrue(AddressDraft(name = "Ada Lovelace").hasContent())

        val saved = SavedAddress(
            guid = "addr-1",
            name = "Ada Lovelace",
            organization = "Analytical Engine Co",
            streetAddress = "12 St James Sq",
            addressLevel3 = "",
            addressLevel2 = "London",
            addressLevel1 = "",
            postalCode = "SW1Y 4LB",
            country = "GB",
            tel = "+44 20 7946 0000",
            email = "ada@example.com",
            timeCreated = 1L,
            timeLastUsed = 0L,
            timeLastModified = 1L,
            timesUsed = 0L
        )
        assertEquals("Ada Lovelace", saved.displayTitle)
        assertEquals("12 St James Sq, London, SW1Y 4LB, GB", saved.displaySummary)
        assertEquals(
            "Ada Lovelace\nAnalytical Engine Co\n12 St James Sq\nLondon, SW1Y 4LB\nGB\n+44 20 7946 0000\nada@example.com",
            saved.formattedForCopy
        )
    }
}
