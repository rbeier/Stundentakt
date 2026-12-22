package de.stundentakt.ui.navigation

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import de.stundentakt.domain.PlanId

/**
 * Die Bildschirme der App (UI-03: keine untere Navigationsleiste).
 */
sealed interface AppScreen {
    data object Overview : AppScreen
    data class Editor(val planId: PlanId?, val fromExternalEntry: Boolean = false) : AppScreen
    data object AppPicker : AppScreen
    data class Onboarding(val fromSettings: Boolean = false) : AppScreen
    data object Settings : AppScreen
    data object Privacy : AppScreen
}

/**
 * Bewusst leichter Zustandshalter statt einer Navigationsbibliothek (siehe offene Punkte in
 * docs/plans/08-planverwaltung-ui.md): hält den Editor-Zustand beim Öffnen/Schließen der
 * App-Auswahl stabil und unterstützt Onboarding, Einstellungen und Datenschutz (Plan 09).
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

    fun openOnboarding(fromSettings: Boolean = false) {
        editorBeforePicker = null
        current = AppScreen.Onboarding(fromSettings = fromSettings)
    }

    fun openSettings() {
        editorBeforePicker = null
        current = AppScreen.Settings
    }

    fun openPrivacy() {
        editorBeforePicker = null
        current = AppScreen.Privacy
    }

    /** Liefert true, wenn die Zurück-Taste innerhalb der App verarbeitet wurde. */
    fun navigateBack(): Boolean = when (val screen = current) {
        AppScreen.Overview -> false
        is AppScreen.Editor -> {
            openOverview()
            true
        }
        AppScreen.AppPicker -> {
            closeAppPicker()
            true
        }
        AppScreen.Settings -> {
            openOverview()
            true
        }
        AppScreen.Privacy -> {
            openSettings()
            true
        }
        is AppScreen.Onboarding -> {
            if (screen.fromSettings) {
                openSettings()
                true
            } else {
                false
            }
        }
    }
}
