package de.stundentakt.ui.friction

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import de.stundentakt.domain.Clock

/**
 * Zustand des Reibungsbildschirms ohne Android-Typen: Wahl des Weges und der Countdown (FRI-10 bis
 * FRI-12). Der Countdown rechnet mit der **monotonen** Uhr; er läuft nur, solange Bildschirm
 * ([setForeground] und [setScreenOn]) beides erlauben, und beginnt nach jeder Unterbrechung wieder
 * bei der vollen Wartezeit - nie bei einem Zwischenwert.
 *
 * Der Begründungstext gehört bewusst nicht hierher.
 */
class FrictionSession(
    private val clock: Clock,
    val waitSeconds: Int,
    val minChars: Int,
) {
    enum class Path { CHOOSE, WAIT, JUSTIFY }

    var path by mutableStateOf(Path.CHOOSE)
        private set

    private var foreground = false
    private var screenOn = true
    private var waitStartedAt: Long? = null
    private var now by mutableLongStateOf(clock.monotonicMillis())

    private val running get() = foreground && screenOn

    fun chooseWait() {
        path = Path.WAIT
        waitStartedAt = if (running) clock.monotonicMillis() else null
        tick()
    }

    fun chooseJustify() {
        path = Path.JUSTIFY
        waitStartedAt = null
    }

    fun setForeground(value: Boolean) = update { foreground = value }

    fun setScreenOn(value: Boolean) = update { screenOn = value }

    private fun update(change: () -> Unit) {
        val wasRunning = running
        change()
        if (wasRunning != running) {
            // Rücksetzen, nicht pausieren (FRI-12): beim Wiederanlaufen beginnt die volle Zeit.
            waitStartedAt = if (running && path == Path.WAIT) clock.monotonicMillis() else null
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

    /** Der Wartezeit-Weg ist erst durch, wenn der Countdown ununterbrochen abgelaufen ist. */
    fun waitCompleted(): Boolean {
        tick()
        return path == Path.WAIT && waitStartedAt != null && remainingMillis == 0L
    }
}
