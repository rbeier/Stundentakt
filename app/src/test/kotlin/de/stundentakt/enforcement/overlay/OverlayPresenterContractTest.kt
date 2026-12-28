package de.stundentakt.enforcement.overlay

import android.view.WindowManager
import de.stundentakt.system.ForegroundDecision
import de.stundentakt.system.ForegroundEventFilter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
/** Verbindliche Eigenschaften, die nicht von einem Gerät abhängen (ENF-13, ENF-16, ARC-22). */
class OverlayPresenterContractTest {

    @Test
    fun presenterConstructorHasNoPathToAnyRepository() {
        // ENF-13, ADR-0012: nur lesende, schmale Abhängigkeiten; kein Typ aus de.stundentakt.data.
        val params = OverlayBlockPresenter::class.java.constructors.flatMap { it.parameterTypes.toList() }
        val offending = params.filter { it.name.startsWith("de.stundentakt.data") }
        assertTrue("Repository im Konstruktor: $offending", offending.isEmpty())
        assertTrue(params.isNotEmpty())
    }

    @Test
    fun overlayClassNamesDoNotEndInActivity() {
        // ENF-16: sonst würde der Ereignisfilter das eigene Overlay als Vordergrundwechsel melden.
        val filter = ForegroundEventFilter("de.stundentakt") { emptySet() }
        val names = listOf(OverlayRootView::class.java.name) +
            overlayClassNames()
        assertTrue(names.size > 3)
        for (name in names) {
            assertFalse("$name endet auf Activity", name.endsWith("Activity"))
            assertEquals(ForegroundDecision.Ignore, filter.evaluate("de.stundentakt", name))
        }
        // Fenstertitel erscheinen ebenfalls als Klassenname von Ereignissen.
        for (title in listOf(OverlayWindowParams.BLOCK_TITLE, OverlayWindowParams.WARNING_TITLE)) {
            assertEquals(ForegroundDecision.Ignore, filter.evaluate("de.stundentakt", title))
        }
    }

    private fun overlayClassNames(): List<String> {
        val dir = File("src/main/kotlin/de/stundentakt/enforcement/overlay")
        return dir.listFiles().orEmpty().filter { it.extension == "kt" }
            .flatMap { f -> Regex("""(?:class|object|interface)\s+(\w+)""").findAll(f.readText()).map { it.groupValues[1] } }
            .toList()
    }

    @Test
    fun enforcementNeverReferencesUi() {
        // ARC-22: Quelltext-Prüfung wie ForbiddenAccessTest.
        val hits = File("src/main/kotlin/de/stundentakt/enforcement").walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .filter { f -> f.readLines().any { it.contains("de.stundentakt.ui") } }
            .map { it.path }.toList()
        assertTrue("enforcement greift auf ui zu: $hits", hits.isEmpty())
    }

    @Test
    fun blockWindowDrawsEdgeToEdgeBehindSystemBarsTakesTouchesAndKeys() {
        val p = OverlayWindowParams.block()
        val flags = p.flags
        assertEquals(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, p.type)
        assertEquals(0, flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE) // ENF-11
        assertEquals(0, flags and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE) // ENF-15: Zurück-Taste
        assertTrue(flags and WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN != 0) // UI-04: randlos
        assertEquals(0, flags and WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS)
        assertEquals(0, p.fitInsetsTypes)
        assertEquals(
            WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS,
            p.layoutInDisplayCutoutMode,
        )
        assertEquals(android.graphics.PixelFormat.OPAQUE, p.format)
    }

    @Test
    fun warningWindowInterceptsNothing() {
        val p = OverlayWindowParams.warning()
        assertEquals(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, p.type)
        val required = WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
        assertEquals(required, p.flags and required) // ENF-21
        assertEquals(android.view.Gravity.TOP, p.gravity)
    }
}
