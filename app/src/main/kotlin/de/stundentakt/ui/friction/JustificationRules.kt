package de.stundentakt.ui.friction

/**
 * Regeln für den Weg "Begründen" (FRI-20, FRI-23). Reine Funktionen über den Text im Speicher;
 * nichts davon wird gespeichert oder protokolliert (FRI-21).
 */
object JustificationRules {
    const val MIN_WORDS = 15

    /** Zeichen = Unicode-Codepoints des Textes ohne führende/abschließende Leerzeichen. */
    fun characterCount(text: String): Int {
        val trimmed = text.trim()
        return trimmed.codePointCount(0, trimmed.length)
    }

    /** Wörter = durch Leerraum getrennte, nicht leere Abschnitte (kein Inhaltsurteil, FRI-23). */
    fun wordCount(text: String): Int = text.split(WHITESPACE).count { it.isNotEmpty() }

    fun isSufficient(text: String, minChars: Int): Boolean =
        characterCount(text) >= minChars && wordCount(text) >= MIN_WORDS

    private val WHITESPACE = Regex("\\s+")
}

/**
 * Zweite Schranke gegen Einfügen (FRI-22), falls es an der Textmenü- und Tastenkombinations-Sperre
 * vorbei über die Tastatur kommt (Zwischenablage-Vorschlag der Bildschirmtastatur wird als ein
 * einzelnes Einfügen übergeben): Eine einzelne Änderung, die mehr als [MAX_INSERT] Zeichen auf
 * einmal einfügt, wird verworfen. Tippen, Wischtastatur und Wortvorschläge der Tastatur liegen
 * deutlich darunter (Vorschläge sind zudem abgeschaltet).
 */
object PasteGuard {
    const val MAX_INSERT = 30

    fun accepts(oldText: String, newText: String): Boolean = insertedLength(oldText, newText) <= MAX_INSERT

    internal fun insertedLength(oldText: String, newText: String): Int {
        var prefix = 0
        val max = minOf(oldText.length, newText.length)
        while (prefix < max && oldText[prefix] == newText[prefix]) prefix++
        var suffix = 0
        while (suffix < max - prefix &&
            oldText[oldText.length - 1 - suffix] == newText[newText.length - 1 - suffix]
        ) {
            suffix++
        }
        return newText.length - prefix - suffix
    }
}
