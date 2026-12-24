package de.stundentakt.ui.settings

import de.stundentakt.data.Settings
import de.stundentakt.data.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * ViewModel für den Einstellungsbildschirm (UI-60, PRIV-24).
 *
 * Schreibzugriffe laufen über [gatedSettingsRepository]; „Alle Daten löschen“ umgeht das Tor
 * bewusst (PRIV-24).
 */
class SettingsViewModel(
    settingsRepository: SettingsRepository,
    private val gatedSettingsRepository: SettingsRepository,
    private val onWipeAllData: suspend () -> Unit,
    private val scope: CoroutineScope,
) {
    val settings: StateFlow<Settings> = settingsRepository.observe()
        .stateIn(scope, SharingStarted.Eagerly, Settings())

    fun setWarningsEnabled(enabled: Boolean) {
        if (enabled == settings.value.warningsEnabled) return
        scope.launch {
            gatedSettingsRepository.update { current -> current.copy(warningsEnabled = enabled) }
        }
    }

    /** PRIV-24: setzt Datenbank, Einstellungen und lokale Flags ohne Wartezeit zurück. */
    fun wipeAllData(onCompleted: () -> Unit) {
        scope.launch {
            onWipeAllData()
            onCompleted()
        }
    }
}
