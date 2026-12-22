package de.stundentakt.enforcement.overlay

import android.view.View
import android.view.WindowManager

/** Zählt Fenster am WindowManager (Fake statt Mock, ADR-0013). Falsche Nutzung ist ein Fehler. */
class FakeWindowHost : WindowHost {
    val views = mutableListOf<View>()
    val paramsOf = mutableMapOf<View, WindowManager.LayoutParams>()
    var addCount = 0
        private set
    var removeCount = 0
        private set

    /** Simuliert den entzogenen Berechtigungsstatus zum Zeitpunkt des Hinzufügens. */
    var failWithSecurityException = false

    override fun add(view: View, params: WindowManager.LayoutParams) {
        if (failWithSecurityException) throw SecurityException("overlay permission revoked")
        check(view !in views) { "Fenster doppelt hinzugefügt" }
        views += view
        paramsOf[view] = params
        addCount++
    }

    override fun remove(view: View) {
        check(views.remove(view)) { "Fenster nicht vorhanden" }
        removeCount++
    }

    val blockParams get() = paramsOf.values.filter { it.height == WindowManager.LayoutParams.MATCH_PARENT }
    val warningParams get() = paramsOf.values.filter { it.height == WindowManager.LayoutParams.WRAP_CONTENT }
}

class FakeCallState(var active: Boolean = false) : CallStateSource {
    private var listener: ((Boolean) -> Unit)? = null
    var startCount = 0
        private set
    val isListening get() = listener != null

    override val isCallActive get() = active

    override fun start(onChange: (Boolean) -> Unit) {
        if (listener == null) startCount++
        listener = onChange
    }

    override fun stop() {
        listener = null
    }

    fun changeTo(value: Boolean) {
        active = value
        listener?.invoke(value)
    }
}
