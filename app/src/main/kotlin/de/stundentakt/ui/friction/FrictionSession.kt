package de.stundentakt.ui.friction

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import de.stundentakt.domain.Clock

/**
 * Zustand des Reibungsbildschirms ohne Android-Typen: Countdown mit fester Wartezeit (FRI-10 bis
 * FRI-12). Der Countdown rechnet mit der **monotonen** Uhr; er läuft nur, solange Vordergrund
 * ([setForeground]) und Bildschirm an ([setScreenOn]) beides erlauben, und beginnt nach jeder
 * Unterbrechung wieder bei der vollen Wartezeit - nie bei einem Zwischenwert.
 */
class FrictionSession(
    private val clock: Clock,
    val waitSeconds: Int = FIXED_WAIT_SECONDS,
) {
    private var foreground = false
    private var screenOn = true
    private var waitStartedAt by mutableStateOf<Long?>(null)
    private var now by mutableLongStateOf(clock.monotonicMillis())

    private val running get() = foreground && screenOn

    fun setForeground(value: Boolean) = update { foreground = value }

    fun setScreenOn(value: Boolean) = update { screenOn = value }

    private fun update(change: () -> Unit) {
        val wasRunning = running
        change()
        if (wasRunning != running) {
            // Rücksetzen, nicht pausieren (FRI-12): beim Wiederanlaufen beginnt die volle Zeit.
            waitStartedAt = if (running) clock.monotonicMillis() else null
        }
        tick()
    }

    /** Aktualisiert den beobachtbaren Zeitstand; wird vom Bildschirm regelmäßig aufgerufen. */
    fun tick() {
        now = clock.monotonicMillis()
    }

    val totalMillis: Long get() = waitSeconds * 1000L

    val remainingMillis: Long
        get() {
            val start = waitStartedAt ?: return totalMillis
            return (totalMillis - (now - start)).coerceIn(0, totalMillis)
        }

    val remainingSeconds: Int get() = ((remainingMillis + 999) / 1000).toInt()

    /** 0..1, für den linearen Fortschritt. */
    val progress: Float get() = if (totalMillis == 0L) 1f else 1f - remainingMillis.toFloat() / totalMillis

    /** Die Wartezeit ist erst durch, wenn der Countdown ununterbrochen abgelaufen ist. */
    fun waitCompleted(): Boolean {
        tick()
        return waitStartedAt != null && remainingMillis == 0L
    }

    companion object {
        const val FIXED_WAIT_SECONDS = 60
    }
}
