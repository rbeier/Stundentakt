package de.stundentakt.ui.friction

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** FRI-22: zweite Schranke gegen Einfügen über die Tastatur. */
class PasteGuardTest {
    @Test
    fun typingSingleCharactersIsAccepted() {
        assertTrue(PasteGuard.accepts("", "a"))
        assertTrue(PasteGuard.accepts("abc", "abcd"))
        assertTrue(PasteGuard.accepts("abcd", "abc")) // Löschen
    }

    @Test
    fun aWholeWordAtOnceIsAccepted() {
        assertTrue(PasteGuard.accepts("Das ist ", "Das ist Donaudampfschifffahrt"))
    }

    @Test
    fun largeInsertionIsRejected() {
        assertFalse(PasteGuard.accepts("", "x".repeat(PasteGuard.MAX_INSERT + 1)))
        assertTrue(PasteGuard.accepts("", "x".repeat(PasteGuard.MAX_INSERT)))
    }

    @Test
    fun insertionInTheMiddleIsMeasuredOnTheInsertedPartOnly() {
        val old = "a".repeat(100) + "b".repeat(100)
        val new = "a".repeat(100) + "Q".repeat(31) + "b".repeat(100)
        assertEquals(31, PasteGuard.insertedLength(old, new))
        assertFalse(PasteGuard.accepts(old, new))
    }

    @Test
    fun replacingASelectionWithPastedTextIsRejectedEvenIfLengthStaysEqual() {
        val old = "a".repeat(60)
        val new = "b".repeat(60)
        assertFalse(PasteGuard.accepts(old, new))
    }
}
