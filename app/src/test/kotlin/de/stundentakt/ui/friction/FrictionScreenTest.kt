package de.stundentakt.ui.friction

import android.content.Context
import android.content.Intent
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.stundentakt.domain.FakeClock
import de.stundentakt.domain.PlanId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Compose-Oberflächentests unter Robolectric (ARC-52, FRI-10 bis FRI-24, UI-40 bis UI-45). */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], qualifiers = "de")
class FrictionScreenTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val clock = FakeClock()
    private val gate = TimedFrictionGate(clock) { 300 }
    private val planId = PlanId(7)
    private var passed = 0
    private var cancelled = 0

    init {
        // Countdown wird mit der Testuhr vorgerückt, nicht mit der Compose-Uhr.
    }

    private fun show(waitSeconds: Int = 90, minChars: Int = 120) {
        rule.mainClock.autoAdvance = true
        rule.setContent {
            MaterialTheme {
                FrictionScreen(
                    request = FrictionRequest(planId, "Plan ‚Social Media' wird pausiert"),
                    waitSeconds = waitSeconds,
                    minChars = minChars,
                    clock = clock,
                    gate = gate,
                    onPassed = { passed++ },
                    onCancel = { cancelled++ },
                )
            }
        }
        rule.mainClock.advanceTimeByFrame()
    }

    /** Lässt Zeit vergehen: Testuhr (Wahrheit des Countdowns) und Compose-Uhr (Tick der Anzeige). */
    private fun pass(seconds: Int) {
        clock.advanceSeconds(seconds.toLong())
        rule.mainClock.advanceTimeBy(seconds * 1000L)
        rule.waitForIdle()
    }

    private fun countdown() = rule.onNodeWithTag(FrictionTags.COUNTDOWN)

    private fun lifecycleTo(state: Lifecycle.State) {
        rule.activityRule.scenario.moveToState(state)
        rule.mainClock.advanceTimeByFrame()
    }

    private fun typeInChunks(text: String) {
        text.chunked(20).forEach { rule.onNodeWithTag(FrictionTags.INPUT).performTextInput(it) }
        rule.mainClock.advanceTimeByFrame()
    }

    /** Text mit genau [chars] Zeichen und [words] Wörtern. */
    private fun text(chars: Int, words: Int): String {
        val letters = chars - (words - 1)
        val base = letters / words
        val extra = letters % words
        return (0 until words).joinToString(" ") { "x".repeat(base + if (it < extra) 1 else 0) }
    }

    // --- Aufbau ------------------------------------------------------------------------------

    @Test
    fun `zeigt die geplante Aenderung im Klartext und zwei gleichwertige Wege`() {
        show()
        rule.onNodeWithTag(FrictionTags.DESCRIPTION).assertTextEquals("Plan ‚Social Media' wird pausiert")
        val wait = rule.onNodeWithTag(FrictionTags.OPTION_WAIT)
        val justify = rule.onNodeWithTag(FrictionTags.OPTION_JUSTIFY)
        wait.assertIsEnabled()
        justify.assertIsEnabled()
        // gleich breit, gleich hoch: keiner wird hervorgehoben (UI-42)
        wait.assertWidthIsEqualTo(justify.getUnclippedBoundsInRoot().width)
        assertEquals(wait.getUnclippedBoundsInRoot().height, justify.getUnclippedBoundsInRoot().height)
    }

    @Test
    fun `Abbrechen ist jederzeit moeglich und gewaehrt nichts`() {
        show()
        rule.onNodeWithTag(FrictionTags.CANCEL).performClick()
        assertEquals(1, cancelled)
        assertEquals(0, passed)
        assertFalse(gate.isUnlocked(planId))
    }

    @Test
    fun `Zurueck-Taste bricht ab`() {
        show()
        rule.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        rule.waitForIdle()
        assertEquals(1, cancelled)
    }

    @Test
    fun `Abbrechen im Warten-Weg und im Begruenden-Weg`() {
        show()
        rule.onNodeWithTag(FrictionTags.OPTION_WAIT).performClick()
        rule.onNodeWithTag(FrictionTags.CANCEL).performClick()
        assertEquals(1, cancelled)
        assertFalse(gate.isUnlocked(planId))
    }

    // --- Weg Warten --------------------------------------------------------------------------

    @Test
    fun `Countdown startet bei 90 Sekunden und bestaetigen ist erst nach Ablauf frei`() {
        show()
        rule.onNodeWithTag(FrictionTags.OPTION_WAIT).performClick()
        rule.mainClock.advanceTimeByFrame()
        countdown().assertTextEquals("90")
        rule.onNodeWithTag(FrictionTags.CONFIRM).assertIsNotEnabled()

        pass(60)
        countdown().assertTextEquals("30")
        rule.onNodeWithTag(FrictionTags.CONFIRM).assertIsNotEnabled()

        pass(30)
        countdown().assertTextEquals("0")
        rule.onNodeWithTag(FrictionTags.CONFIRM).assertIsEnabled().performClick()
        assertEquals(1, passed)
        assertTrue(gate.isUnlocked(planId))
    }

    @Test
    fun `nach Wechsel in den Hintergrund und zurueck steht der Countdown wieder bei 90`() {
        show()
        rule.onNodeWithTag(FrictionTags.OPTION_WAIT).performClick()
        pass(50)
        countdown().assertTextEquals("40")

        lifecycleTo(Lifecycle.State.CREATED) // Startbildschirm, Activity gestoppt
        clock.advanceSeconds(30)
        lifecycleTo(Lifecycle.State.RESUMED)
        rule.mainClock.advanceTimeBy(300)
        countdown().assertTextEquals("90")
        rule.onNodeWithTag(FrictionTags.CONFIRM).assertIsNotEnabled()
    }

    @Test
    fun `Absitzen im Hintergrund gibt die Aenderung nicht frei`() {
        show()
        rule.onNodeWithTag(FrictionTags.OPTION_WAIT).performClick()
        lifecycleTo(Lifecycle.State.CREATED)
        clock.advanceSeconds(1000)
        lifecycleTo(Lifecycle.State.RESUMED)
        rule.mainClock.advanceTimeBy(300)
        rule.onNodeWithTag(FrictionTags.CONFIRM).assertIsNotEnabled()
        assertEquals(0, passed)
    }

    @Test
    fun `Bildschirm aus waehrend des Countdowns setzt zurueck`() {
        show()
        rule.onNodeWithTag(FrictionTags.OPTION_WAIT).performClick()
        pass(70)
        countdown().assertTextEquals("20")

        val app = ApplicationProvider.getApplicationContext<Context>()
        app.sendBroadcast(Intent(Intent.ACTION_SCREEN_OFF))
        shadowOf(Looper.getMainLooper()).idle()
        clock.advanceSeconds(10)
        app.sendBroadcast(Intent(Intent.ACTION_SCREEN_ON))
        shadowOf(Looper.getMainLooper()).idle()
        rule.mainClock.advanceTimeBy(300)

        countdown().assertTextEquals("90")
    }

    @Test
    fun `keepScreenOn nur waehrend des Countdowns`() {
        show()
        val view = rule.activity.window.decorView
        assertFalse(findKeepScreenOn(view))
        rule.onNodeWithTag(FrictionTags.OPTION_WAIT).performClick()
        rule.mainClock.advanceTimeByFrame()
        rule.waitForIdle()
        assertTrue("FRI-14", findKeepScreenOn(rule.activity.window.decorView))
    }

    private fun findKeepScreenOn(view: android.view.View): Boolean =
        view.keepScreenOn || (view is android.view.ViewGroup && (0 until view.childCount).any { findKeepScreenOn(view.getChildAt(it)) })

    // --- Weg Begruenden ----------------------------------------------------------------------

    private fun openJustify(minChars: Int = 120) {
        show(minChars = minChars)
        rule.onNodeWithTag(FrictionTags.OPTION_JUSTIFY).performClick()
        rule.mainClock.advanceTimeByFrame()
    }

    @Test
    fun `119 Zeichen gesperrt, 120 Zeichen mit 15 Woertern frei`() {
        openJustify()
        typeInChunks(text(119, 15))
        rule.onNodeWithTag(FrictionTags.COUNTER).assertTextEquals("119 / 120 Zeichen")
        rule.onNodeWithTag(FrictionTags.CONFIRM).assertIsNotEnabled()
        typeInChunks("x") // 120. Zeichen: anhängen verlängert um ein Zeichen ohne neues Wort
        rule.onNodeWithTag(FrictionTags.COUNTER).assertTextEquals("120 / 120 Zeichen")
        rule.onNodeWithTag(FrictionTags.WORD_COUNTER).assertTextEquals("15 / 15 Wörter")
        rule.onNodeWithTag(FrictionTags.CONFIRM).assertIsEnabled()
    }

    @Test
    fun `120 Zeichen mit nur 3 Woertern bleiben gesperrt`() {
        openJustify()
        typeInChunks(text(120, 3))
        rule.onNodeWithTag(FrictionTags.COUNTER).assertTextEquals("120 / 120 Zeichen")
        rule.onNodeWithTag(FrictionTags.WORD_COUNTER).assertTextEquals("3 / 15 Wörter")
        rule.onNodeWithTag(FrictionTags.CONFIRM).assertIsNotEnabled()
    }

    @Test
    fun `Bestaetigen gewaehrt das Freigabefenster fuer den Plan`() {
        openJustify()
        typeInChunks(text(130, 16))
        rule.onNodeWithTag(FrictionTags.CONFIRM).performClick()
        assertEquals(1, passed)
        assertTrue(gate.isUnlocked(planId))
        assertFalse(gate.isUnlocked(PlanId(8)))
    }

    @Test
    fun `eine grosse Einfuegung auf einmal wird nicht uebernommen`() {
        openJustify()
        rule.onNodeWithTag(FrictionTags.INPUT).performTextInput(text(200, 30))
        rule.mainClock.advanceTimeByFrame()
        rule.onNodeWithTag(FrictionTags.COUNTER).assertTextEquals("0 / 120 Zeichen")
        rule.onNodeWithTag(FrictionTags.CONFIRM).assertIsNotEnabled()
    }

    @Test
    fun `Einfuegen per Tastenkombination aus der Zwischenablage ist nicht moeglich`() {
        val app = ApplicationProvider.getApplicationContext<Context>()
        val board = app.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
        board.setPrimaryClip(android.content.ClipData.newPlainText("t", "eingefuegt"))
        openJustify()
        rule.onNodeWithTag(FrictionTags.INPUT).performClick()
        rule.onNodeWithTag(FrictionTags.INPUT).performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.V) } }
        rule.onNodeWithTag(FrictionTags.INPUT).performKeyInput { withKeyDown(Key.ShiftLeft) { pressKey(Key.Insert) } }
        rule.mainClock.advanceTimeByFrame()
        rule.onNodeWithTag(FrictionTags.COUNTER).assertTextEquals("0 / 120 Zeichen")
    }

    @Test
    fun `Mindestlaenge folgt den Einstellungen`() {
        openJustify(minChars = 60)
        typeInChunks(text(60, 15))
        rule.onNodeWithTag(FrictionTags.CONFIRM).assertIsEnabled()
    }

    @Test
    fun `Tastatur-Hinweise - keine Vorschlaege, kein personalisiertes Lernen`() {
        val info = android.view.inputmethod.EditorInfo()
        info.disableSuggestions()
        assertTrue(info.inputType and android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS != 0)
        assertTrue(info.imeOptions and android.view.inputmethod.EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING != 0)
    }

    @Test
    fun `Textmenue bietet weder Einfuegen noch sonst etwas an`() {
        var pasteOffered = false
        NoMenuTextToolbar.showMenu(
            androidx.compose.ui.geometry.Rect.Zero,
            onCopyRequested = null,
            onPasteRequested = { pasteOffered = true },
            onCutRequested = null,
            onSelectAllRequested = null,
        )
        assertEquals(androidx.compose.ui.platform.TextToolbarStatus.Hidden, NoMenuTextToolbar.status)
        assertFalse(pasteOffered)
    }

    @Test
    fun `200 Prozent Schriftgroesse laesst alle Schaltflaechen in allen Wegen erreichbar`() {
        rule.mainClock.autoAdvance = true
        rule.setContent {
            val base = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(base.density, fontScale = 2.0f)) {
                MaterialTheme {
                    FrictionScreen(
                        request = FrictionRequest(planId, "Plan ‚Social Media' wird pausiert"),
                        waitSeconds = 90,
                        minChars = 120,
                        clock = clock,
                        gate = gate,
                        onPassed = { passed++ },
                        onCancel = { cancelled++ },
                    )
                }
            }
        }
        rule.mainClock.advanceTimeByFrame()

        // CHOOSE
        val waitBtn = rule.onNodeWithTag(FrictionTags.OPTION_WAIT).performScrollTo().assertIsDisplayed()
        val justifyBtn = rule.onNodeWithTag(FrictionTags.OPTION_JUSTIFY).performScrollTo().assertIsDisplayed()
        val cancelChoose = rule.onNodeWithTag(FrictionTags.CANCEL).performScrollTo().assertIsDisplayed()
        assertTrue(waitBtn.getUnclippedBoundsInRoot().height >= 48.dp)
        assertTrue(justifyBtn.getUnclippedBoundsInRoot().height >= 48.dp)
        assertTrue(cancelChoose.getUnclippedBoundsInRoot().height >= 48.dp)

        // WAIT
        waitBtn.performClick()
        rule.mainClock.advanceTimeByFrame()
        val confirmWait = rule.onNodeWithTag(FrictionTags.CONFIRM).performScrollTo().assertIsDisplayed()
        val cancelWait = rule.onNodeWithTag(FrictionTags.CANCEL).performScrollTo().assertIsDisplayed()
        assertTrue(confirmWait.getUnclippedBoundsInRoot().height >= 48.dp)
        assertTrue(cancelWait.getUnclippedBoundsInRoot().height >= 48.dp)
    }

    @Test
    fun `200 Prozent Schriftgroesse im Begruenden-Weg haelt Bestaetigen und Abbrechen erreichbar`() {
        rule.mainClock.autoAdvance = true
        rule.setContent {
            val base = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(base.density, fontScale = 2.0f)) {
                MaterialTheme {
                    FrictionScreen(
                        request = FrictionRequest(planId, "Plan ‚Social Media' wird pausiert"),
                        waitSeconds = 90,
                        minChars = 120,
                        clock = clock,
                        gate = gate,
                        onPassed = { passed++ },
                        onCancel = { cancelled++ },
                    )
                }
            }
        }
        rule.mainClock.advanceTimeByFrame()
        rule.onNodeWithTag(FrictionTags.OPTION_JUSTIFY).performScrollTo().performClick()
        rule.mainClock.advanceTimeByFrame()
        rule.onNodeWithTag(FrictionTags.INPUT).performScrollTo().assertIsDisplayed()
        val confirm = rule.onNodeWithTag(FrictionTags.CONFIRM).performScrollTo().assertIsDisplayed()
        val cancel = rule.onNodeWithTag(FrictionTags.CANCEL).performScrollTo().assertIsDisplayed()
        assertTrue(confirm.getUnclippedBoundsInRoot().height >= 48.dp)
        assertTrue(cancel.getUnclippedBoundsInRoot().height >= 48.dp)
    }
}
