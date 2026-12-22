package de.stundentakt.enforcement.overlay

import android.view.View
import android.view.WindowManager

/**
 * Schmale Sicht auf den `WindowManager` (die Android-Klasse, die Fenster über allen Apps
 * verwaltet): nur Hinzufügen, Ändern, Entfernen. Dadurch lässt sich im Test mit einem Zähler
 * prüfen, dass kein Fenster übrig bleibt.
 */
interface WindowHost {
    /** Wirft bei fehlender Berechtigung (`SecurityException`) oder ungültigem Fenster (`BadTokenException`). */
    fun add(view: View, params: WindowManager.LayoutParams)
    fun remove(view: View)
}

class AndroidWindowHost(private val windowManager: WindowManager) : WindowHost {
    override fun add(view: View, params: WindowManager.LayoutParams) = windowManager.addView(view, params)
    override fun remove(view: View) = windowManager.removeView(view)
}
