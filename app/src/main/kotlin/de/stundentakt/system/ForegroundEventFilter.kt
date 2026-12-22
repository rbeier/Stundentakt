package de.stundentakt.system

import de.stundentakt.domain.PackageName

/** Ergebnis der Ereignisfilterung für ein `TYPE_WINDOW_STATE_CHANGED`-Ereignis. */
sealed interface ForegroundDecision {
    /** Systemfenster oder eigenes Overlay: das Ereignis wird ignoriert, die Sitzung läuft weiter. */
    data object Ignore : ForegroundDecision

    /** Echter Vordergrundwechsel. `pkg == null` für die eigene App (wird nie blockiert, ENF-30). */
    data class Forward(val pkg: PackageName?) : ForegroundDecision
}

/**
 * Ereignisfilter (ENF-03). Er sieht nur Paketname und Klassenname des Ereignisses:
 * ohne `canRetrieveWindowContent` liefert das System weder Fensterliste noch Fenstertyp,
 * deshalb sind Paketname und Klasse die einzigen Merkmale. Ein Systemfenster, das als
 * Vordergrundwechsel durchrutscht, beendet die Sitzung zu früh; ein echter Wechsel, der
 * gefiltert wird, lässt Verbrauch zu lange weiterlaufen. Die Kriterien sind deshalb
 * bewusst eng (nur bekannte Systempakete und Fensterklassen) und gerätespezifisch heikel.
 *
 * Kriterien, in dieser Reihenfolge:
 * 1. Kein Paketname: ignorieren.
 * 2. Eigenes Paket: nur Activities (Klassenname endet auf `Activity`) zählen, und zwar als
 *    `Forward(null)` ("keine überwachte App", ENF-30). Alles andere aus dem eigenen Paket
 *    (insbesondere das Overlay-Fenster aus Plan 06) wird ignoriert, sonst würde das
 *    Einblenden des Overlays den Vordergrundwechsel auslösen, der es wieder entfernt (ENF-16).
 * 3. Eingabemethoden: Paket in [inputMethodPackages] oder Klasse beginnt mit
 *    `android.inputmethodservice.`.
 * 4. Systempakete in [IGNORED_SYSTEM_PACKAGES]: Statusleiste, Benachrichtigungsschublade,
 *    Lautstärkeregler und Navigationsleiste (`com.android.systemui`), Systemdialoge (`android`),
 *    Berechtigungsdialoge, Auswahldialog "Teilen mit".
 * 5. Alles andere ist ein echter Wechsel, auch der Launcher (beendet die Sitzung korrekt).
 */
class ForegroundEventFilter(
    private val ownPackage: String,
    private val inputMethodPackages: () -> Set<String>,
) {
    fun evaluate(packageName: CharSequence?, className: CharSequence?): ForegroundDecision {
        val pkg = packageName?.toString()?.takeIf { it.isNotBlank() } ?: return ForegroundDecision.Ignore
        val cls = className?.toString().orEmpty()
        return when {
            pkg == ownPackage ->
                if (cls.endsWith("Activity")) ForegroundDecision.Forward(null) else ForegroundDecision.Ignore
            cls.startsWith(INPUT_METHOD_CLASS_PREFIX) || pkg in inputMethodPackages() -> ForegroundDecision.Ignore
            pkg in IGNORED_SYSTEM_PACKAGES -> ForegroundDecision.Ignore
            else -> ForegroundDecision.Forward(PackageName(pkg))
        }
    }

    companion object {
        const val INPUT_METHOD_CLASS_PREFIX = "android.inputmethodservice."

        val IGNORED_SYSTEM_PACKAGES: Set<String> = setOf(
            "com.android.systemui",
            "android",
            "com.google.android.permissioncontroller",
            "com.android.permissioncontroller",
            "com.android.intentresolver",
        )
    }
}
