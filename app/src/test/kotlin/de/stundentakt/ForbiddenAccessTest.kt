package de.stundentakt

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * PRIV-17: Kein Zugriff auf Kamera, Mikrofon, Standort, Kontakte oder Zwischenablage -
 * weder deklariert noch im Code. Einfache Textsuche über die Produktivquellen; läuft mit
 * `check` und damit in CI.
 */
class ForbiddenAccessTest {
    private val forbidden = listOf(
        // Kamera
        "android.hardware.camera", "android.hardware.Camera", "CameraManager", "androidx.camera",
        "android.permission.CAMERA",
        // Mikrofon
        "MediaRecorder", "AudioRecord", "android.permission.RECORD_AUDIO", "SpeechRecognizer",
        // Standort
        "LocationManager", "FusedLocation", "android.location", "ACCESS_FINE_LOCATION",
        "ACCESS_COARSE_LOCATION", "ACCESS_BACKGROUND_LOCATION",
        // Kontakte
        "ContactsContract", "android.permission.READ_CONTACTS", "android.permission.WRITE_CONTACTS",
        // Zwischenablage
        "ClipboardManager", "ClipData", "Context.CLIPBOARD_SERVICE", "LocalClipboard",
    )

    @Test
    fun productionSourcesContainNoForbiddenAccess() {
        // Arbeitsverzeichnis von Unit-Tests ist das Modulverzeichnis (app/).
        val root = File("src/main")
        assertTrue("src/main nicht gefunden unter ${root.absolutePath}", root.isDirectory)
        val hits = root.walkTopDown()
            .filter { it.isFile && it.extension in setOf("kt", "java", "xml") }
            .flatMap { file ->
                file.readLines().withIndex().flatMap { (i, line) ->
                    forbidden.filter { line.contains(it) }.map { "${file.path}:${i + 1}: $it" }
                }
            }
            .toList()
        assertTrue("Verbotene Zugriffe (PRIV-17):\n" + hits.joinToString("\n"), hits.isEmpty())
    }
}
