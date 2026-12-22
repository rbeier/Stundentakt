package de.stundentakt.ui.settings

import android.content.res.Resources
import de.stundentakt.R
import de.stundentakt.data.Settings
import de.stundentakt.data.SettingsRepository
import de.stundentakt.ui.friction.FrictionCoordinator
import de.stundentakt.ui.friction.FrictionRequest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * ViewModel für den Einstellungsbildschirm (UI-60, UI-61, FRI-04, FRI-05, FRI-15, FRI-20, PRIV-24).
 *
 * Alle Schreibzugriffe laufen über [gatedSettingsRepository] und [frictionCoordinator].
 * Das Erhöhen der Wartezeit bleibt dank `SettingsChangePolicy` reibungsfrei (FRI-05);
 * „Alle Daten löschen“ umgeht das Tor bewusst (PRIV-24).
 */
class SettingsViewModel(
    settingsRepository: SettingsRepository,
    private val gatedSettingsRepository: SettingsRepository,
    private val frictionCoordinator: FrictionCoordinator,
    private val onWipeAllData: suspend () -> Unit,
    private val resources: Resources,
    private val scope: CoroutineScope,
) {
    val settings: StateFlow<Settings> = settingsRepository.observe()
        .stateIn(scope, SharingStarted.Eagerly, Settings())

    fun setFrictionWaitSeconds(seconds: Int) {
        val clamped = seconds.coerceIn(MIN_WAIT_SECONDS, MAX_WAIT_SECONDS)
        if (clamped == settings.value.frictionWaitSeconds) return
        val description = resources.getString(R.string.friction_desc_settings_wait)
        scope.launch {
            frictionCoordinator.guarded(FrictionRequest(planId = null, description = description)) {
                gatedSettingsRepository.update { current -> current.copy(frictionWaitSeconds = clamped) }
            }
        }
    }

    fun setMinJustificationChars(chars: Int) {
        val clamped = chars.coerceIn(MIN_JUSTIFICATION_CHARS, MAX_JUSTIFICATION_CHARS)
        if (clamped == settings.value.minJustificationChars) return
        val description = resources.getString(R.string.friction_desc_settings_min_chars)
        scope.launch {
            frictionCoordinator.guarded(FrictionRequest(planId = null, description = description)) {
                gatedSettingsRepository.update { current -> current.copy(minJustificationChars = clamped) }
            }
        }
    }

    fun setUnlockWindowSeconds(seconds: Int) {
        val clamped = seconds.coerceIn(MIN_UNLOCK_WINDOW_SECONDS, MAX_UNLOCK_WINDOW_SECONDS)
        if (clamped == settings.value.unlockWindowSeconds) return
        val description = resources.getString(R.string.friction_desc_settings_unlock_window)
        scope.launch {
            frictionCoordinator.guarded(FrictionRequest(planId = null, description = description)) {
                gatedSettingsRepository.update { current -> current.copy(unlockWindowSeconds = clamped) }
            }
        }
    }

    fun setWarningsEnabled(enabled: Boolean) {
        if (enabled == settings.value.warningsEnabled) return
        scope.launch {
            gatedSettingsRepository.update { current -> current.copy(warningsEnabled = enabled) }
        }
    }

    /** PRIV-24: setzt Datenbank, Einstellungen und lokale Flags ohne Reibungstor zurück. */
    fun wipeAllData(onCompleted: () -> Unit) {
        scope.launch {
            onWipeAllData()
            onCompleted()
        }
    }

    companion object {
        const val MIN_WAIT_SECONDS = 30
        const val MAX_WAIT_SECONDS = 600
        const val WAIT_STEP_SECONDS = 30

        const val MIN_JUSTIFICATION_CHARS = 60
        const val MAX_JUSTIFICATION_CHARS = 500
        const val JUSTIFICATION_STEP_CHARS = 20

        const val MIN_UNLOCK_WINDOW_SECONDS = 60
        const val MAX_UNLOCK_WINDOW_SECONDS = 900
        const val UNLOCK_WINDOW_STEP_SECONDS = 60
    }
}
