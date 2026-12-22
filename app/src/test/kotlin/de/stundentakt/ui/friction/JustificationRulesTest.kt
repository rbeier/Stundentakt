package de.stundentakt.ui.friction

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** FRI-20, FRI-22, FRI-23 */
class JustificationRulesTest {
    /** Text mit genau [chars] Zeichen aus [words] Wörtern (Wörter durch je ein Leerzeichen getrennt). */
    private fun text(chars: Int, words: Int): String {
        require(chars >= words * 2 - 1)
        val separators = words - 1
        val letters = chars - separators
        val base = letters / words
        val extra = letters % words
        return (0 until words).joinToString(" ") { "x".repeat(base + if (it < extra) 1 else 0) }
    }

    @Test
    fun helperBuildsExactShapes() {
        val t = text(120, 15)
        assertEquals(120, t.length)
        assertEquals(15, JustificationRules.wordCount(t))
    }

    @Test
    fun `119 Zeichen mit genug Woertern reichen nicht, 120 reichen`() {
        assertFalse(JustificationRules.isSufficient(text(119, 15), 120))
        assertTrue(JustificationRules.isSufficient(text(120, 15), 120))
    }

    @Test
    fun `120 Zeichen mit 3 Woertern reichen nicht`() {
        assertFalse(JustificationRules.isSufficient(text(120, 3), 120))
    }

    @Test
    fun `14 Woerter reichen nicht, 15 reichen`() {
        assertFalse(JustificationRules.isSufficient(text(200, 14), 120))
        assertTrue(JustificationRules.isSufficient(text(200, 15), 120))
    }

    @Test
    fun `Mindestlaenge ist einstellbar`() {
        assertTrue(JustificationRules.isSufficient(text(60, 15), 60))
        assertFalse(JustificationRules.isSufficient(text(499, 15), 500))
    }

    @Test
    fun `Woerter werden an beliebigem Leerraum getrennt, leere Abschnitte zaehlen nicht`() {
        assertEquals(3, JustificationRules.wordCount("  a \t b\n\n c  "))
        assertEquals(0, JustificationRules.wordCount("   \n "))
        assertEquals(0, JustificationRules.wordCount(""))
    }

    @Test
    fun `Leerzeichen am Rand zaehlen nicht als Zeichen`() {
        assertEquals(3, JustificationRules.characterCount("   abc   "))
        assertFalse(JustificationRules.isSufficient(" ".repeat(200) + text(100, 15), 120))
    }

    @Test
    fun `Zeichen sind Codepoints, nicht UTF-16-Einheiten`() {
        assertEquals(2, JustificationRules.characterCount("😀😀"))
    }

    @Test
    fun `Inhalt wird nicht bewertet - beliebige Zeichen zaehlen`() {
        assertTrue(JustificationRules.isSufficient("a ".repeat(60).trim(), 60))
    }
}
