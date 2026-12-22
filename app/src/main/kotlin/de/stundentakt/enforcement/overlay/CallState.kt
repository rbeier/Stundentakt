package de.stundentakt.enforcement.overlay

import android.media.AudioManager
import java.util.concurrent.Executor

/**
 * Meldet, ob ein Telefongespräch läuft oder klingelt (ENF-17). Ohne Berechtigung `READ_PHONE_STATE`
 * (nicht erlaubt): Android meldet den Audiomodus des Geräts, und der steht bei einem Anruf auf
 * Klingeln, Gespräch oder Anrufprüfung. `MODE_IN_COMMUNICATION` (Internet-Telefonie, auch
 * Sprachchat in Spielen) zählt bewusst nicht, sonst ließe sich die Sperre mit einem Sprachchat
 * umgehen; eingehende Messenger-Anrufe erscheinen als eigener Vollbild-Bildschirm und lösen
 * einen Vordergrundwechsel aus.
 */
interface CallStateSource {
    val isCallActive: Boolean

    /** Beginnt, Änderungen zu melden (auf dem Hauptthread). Doppelter Aufruf ist harmlos. */
    fun start(onChange: (active: Boolean) -> Unit)
    fun stop()
}

class AudioModeCallState(
    private val audioManager: AudioManager,
    private val mainExecutor: Executor,
) : CallStateSource {
    private var listener: AudioManager.OnModeChangedListener? = null

    override val isCallActive: Boolean get() = isCallMode(audioManager.mode)

    override fun start(onChange: (active: Boolean) -> Unit) {
        if (listener != null) return
        val l = AudioManager.OnModeChangedListener { mode -> onChange(isCallMode(mode)) }
        listener = l
        audioManager.addOnModeChangedListener(mainExecutor, l)
    }

    override fun stop() {
        listener?.let { audioManager.removeOnModeChangedListener(it) }
        listener = null
    }

    companion object {
        fun isCallMode(mode: Int): Boolean =
            mode == AudioManager.MODE_RINGTONE ||
                mode == AudioManager.MODE_IN_CALL ||
                mode == AudioManager.MODE_CALL_SCREENING
    }
}
