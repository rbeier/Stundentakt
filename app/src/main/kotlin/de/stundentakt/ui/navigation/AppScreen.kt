package de.stundentakt.ui.navigation

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import de.stundentakt.domain.PlanId

/**
 * Die drei Bildschirme von Plan 08 (UI-03: keine untere Navigationsleiste).
 * Plan 09 kann denselben Zustandshalter für Onboarding / Einstellungen erweitern.
 */
sealed interface AppScreen {
    data object Overview : AppScreen
    data class Editor(val planId: PlanId?, val fromExternalEntry: Boolean = false) : AppScreen
    data object AppPicker : AppScreen
}

/**
 * Bewusst leichter Zustandshalter statt einer Navigationsbibliothek (siehe offene Punkte in
 * docs/plans/08-planverwaltung-ui.md): bei drei Zielen spart das eine Abhängigkeit und hält
 * den Editor-Zustand beim Öffnen/Schließen der App-Auswahl stabil.
 */
@Stable
class AppNavigator(initial: AppScreen = AppScreen.Overview) {
    var current: AppScreen by mutableStateOf(initial)
        private set

    private var editorBeforePicker: AppScreen.Editor? = null

    fun openOverview() {
        editorBeforePicker = null
        current = AppScreen.Overview
    }

    fun openNewPlan() {
        editorBeforePicker = null
        current = AppScreen.Editor(planId = null, fromExternalEntry = false)
    }

    fun openEditPlan(planId: PlanId, fromExternalEntry: Boolean = false) {
        editorBeforePicker = null
        current = AppScreen.Editor(planId = planId, fromExternalEntry = fromExternalEntry)
    }

    fun openAppPicker() {
        val currentEditor = current as? AppScreen.Editor ?: return
        editorBeforePicker = currentEditor
        current = AppScreen.AppPicker
    }

    fun closeAppPicker() {
        current = editorBeforePicker ?: AppScreen.Overview
        editorBeforePicker = null
    }

    /** Liefert true, wenn die Zurück-Taste innerhalb der App verarbeitet wurde. */
    fun navigateBack(): Boolean = when (current) {
        AppScreen.Overview -> false
        is AppScreen.Editor -> {
            openOverview()
            true
        }
        AppScreen.AppPicker -> {
            closeAppPicker()
            true
        }
    }
}
