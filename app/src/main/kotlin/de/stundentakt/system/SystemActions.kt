package de.stundentakt.system

/**
 * Systemaktionen, die nur der Bedienungshilfen-Dienst ausführen kann (zum Startbildschirm
 * wechseln). Der Dienst trägt sich beim Verbinden ein und beim Trennen wieder aus; Plan 06
 * nutzt [goHome] für die Zurück-Taste im Overlay und für die Rückfallebene ohne
 * Overlay-Berechtigung (ENF-18).
 */
class SystemActions {
    @Volatile
    private var home: (() -> Boolean)? = null

    internal fun attach(goHome: () -> Boolean) {
        home = goHome
    }

    internal fun detach() {
        home = null
    }

    /** `false`, wenn der Dienst nicht verbunden ist oder das System die Aktion ablehnt. */
    fun goHome(): Boolean = home?.invoke() ?: false
}
