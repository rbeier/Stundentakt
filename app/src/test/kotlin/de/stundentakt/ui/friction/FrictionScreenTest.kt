package de.stundentakt.ui.friction

import android.content.Context
import android.content.Intent
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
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

/** Compose-Oberflächentests unter Robolectric (ARC-52, FRI-10 bis FRI-14, UI-40 bis UI-45, ADR-0014). */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], qualifiers = "de-w412dp-h892dp")
class FrictionScreenTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val clock = FakeClock()
    private val gate = TimedFrictionGate(clock) { 300 }
    private val planId = PlanId(7)
    private var passed = 0
    private var cancelled = 0

    private fun show(
        request: FrictionRequest = FrictionRequest(
            planId = planId,
            description = "Plan „Soziale Medien“ wird pausiert",
            planName = "Soziale Medien",
            action = FrictionAction.PAUSE,
        ),
    ) {
        rule.mainClock.autoAdvance = true
        rule.setContent {
            MaterialTheme {
                FrictionScreen(
                    request = request,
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

    // --- Aufbau & beide Zustände je Aktion ---------------------------------------------------

    @Test
    fun `Pausieren zeigt Warte- und Bereit-Zustand mit mm_ss und aktiviert Bestaetigung erst bei 00_00`() {
        show()
        rule.onNodeWithTag(FrictionTags.DESCRIPTION).assertTextEquals("„Soziale Medien“\npausieren")
        rule.onNodeWithTag(FrictionTags.EXPLANATION)
            .assertIsDisplayed()
            .assertTextEquals("Das Pausieren eines Plans darf erst nach einer kleinen Denkpause durchgeführt werden. Nimm dir die Zeit und überlege, ob du wirklich deine Limits anpassen möchtest.")
        rule.onNodeWithTag(FrictionTags.TIMER_STATUS).assertTextEquals("Bestätigen in")
        countdown()
            .assertIsDisplayed()
            .assertTextEquals("01:30")
            .assertContentDescriptionEquals("Noch 90 Sekunden")
        rule.onNodeWithTag(FrictionTags.PROGRESS).assertIsDisplayed()
        rule.onNodeWithTag(FrictionTags.STAY_HINT)
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("Bleib auf diesem Bildschirm.", substring = true)
        rule.onNodeWithTag(FrictionTags.CONFIRM)
            .assertIsNotEnabled()
            .assertTextEquals("Plan pausieren")
        rule.onNodeWithTag(FrictionTags.CANCEL).assertIsEnabled().assertTextEquals("Abbrechen")

        pass(53)
        countdown()
            .assertTextEquals("00:37")
            .assertContentDescriptionEquals("Noch 37 Sekunden")
        rule.onNodeWithTag(FrictionTags.CONFIRM).assertIsNotEnabled()

        pass(37)
        rule.onNodeWithTag(FrictionTags.TIMER_STATUS).assertTextEquals("Du kannst jetzt bestätigen")
        rule.onNodeWithTag(FrictionTags.EXPLANATION)
            .assertTextContains("Die Wartezeit ist vorbei.", substring = true)
            .assertTextContains("Plan pausieren", substring = true)
        countdown()
            .assertTextEquals("00:00")
            .assertContentDescriptionEquals("Wartezeit abgelaufen, du kannst jetzt bestätigen")
        rule.onNodeWithTag(FrictionTags.CONFIRM)
            .assertIsEnabled()
            .assertTextEquals("Plan pausieren")
            .performClick()

        assertEquals(1, passed)
        assertTrue(gate.isUnlocked(planId))
    }

    @Test
    fun `Aendern zeigt beide Zustaende und speichert erst nach Ablauf der 90 Sekunden`() {
        show(
            FrictionRequest(
                planId = planId,
                description = "Plan „Soziale Medien“ wird geändert",
                planName = "Soziale Medien",
                action = FrictionAction.SAVE,
            ),
        )
        rule.onNodeWithTag(FrictionTags.DESCRIPTION).assertTextEquals("„Soziale Medien“\nändern")
        rule.onNodeWithTag(FrictionTags.EXPLANATION)
            .assertTextEquals("Das Ändern eines Plans darf erst nach einer kleinen Denkpause durchgeführt werden. Nimm dir die Zeit und überlege, ob du wirklich deine Limits anpassen möchtest.")
        rule.onNodeWithTag(FrictionTags.TIMER_STATUS).assertTextEquals("Bestätigen in")
        countdown().assertTextEquals("01:30")
        rule.onNodeWithTag(FrictionTags.CONFIRM)
            .assertIsNotEnabled()
            .assertTextEquals("Änderungen speichern")

        pass(90)
        rule.onNodeWithTag(FrictionTags.TIMER_STATUS).assertTextEquals("Du kannst jetzt bestätigen")
        rule.onNodeWithTag(FrictionTags.EXPLANATION)
            .assertTextEquals("Die Wartezeit ist vorbei. Dein Plan bleibt unverändert, bis du auf „Änderungen speichern“ tippst.")
        countdown().assertTextEquals("00:00")
        rule.onNodeWithTag(FrictionTags.CONFIRM)
            .assertIsEnabled()
            .assertTextEquals("Änderungen speichern")
            .performClick()

        assertEquals(1, passed)
        assertTrue(gate.isUnlocked(planId))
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

    // --- Wartezeit & Unterbrechungen ---------------------------------------------------------

    @Test
    fun `nach Wechsel in den Hintergrund und zurueck steht der Countdown wieder bei 01_30`() {
        show()
        pass(35)
        countdown().assertTextEquals("00:55")

        lifecycleTo(Lifecycle.State.CREATED) // Startbildschirm, Activity gestoppt
        clock.advanceSeconds(30)
        lifecycleTo(Lifecycle.State.RESUMED)
        rule.mainClock.advanceTimeBy(300)
        countdown().assertTextEquals("01:30")
        rule.onNodeWithTag(FrictionTags.CONFIRM).assertIsNotEnabled()
    }

    @Test
    fun `Absitzen im Hintergrund gibt die Aenderung nicht frei`() {
        show()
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
        pass(45)
        countdown().assertTextEquals("00:45")

        val app = ApplicationProvider.getApplicationContext<Context>()
        app.sendBroadcast(Intent(Intent.ACTION_SCREEN_OFF))
        shadowOf(Looper.getMainLooper()).idle()
        clock.advanceSeconds(10)
        app.sendBroadcast(Intent(Intent.ACTION_SCREEN_ON))
        shadowOf(Looper.getMainLooper()).idle()
        rule.mainClock.advanceTimeBy(300)

        countdown().assertTextEquals("01:30")
    }

    @Test
    fun `keepScreenOn ist waehrend des Reibungsbildschirms aktiv`() {
        show()
        rule.waitForIdle()
        assertTrue("FRI-14", findKeepScreenOn(rule.activity.window.decorView))
    }

    private fun findKeepScreenOn(view: android.view.View): Boolean =
        view.keepScreenOn || (view is android.view.ViewGroup && (0 until view.childCount).any { findKeepScreenOn(view.getChildAt(it)) })

    // --- Sprache, Dunkelmodus & 200 % Schrift ------------------------------------------------

    @Test
    @Config(sdk = [35], qualifiers = "en-w412dp-h892dp")
    fun `Englische Lokalisierung bildet Warte- und Bereit-Zustand ab`() {
        show(
            FrictionRequest(
                planId = planId,
                description = "Changing plan \"Social Media\"",
                planName = "Social Media",
                action = FrictionAction.SAVE,
            ),
        )
        rule.onNodeWithTag(FrictionTags.DESCRIPTION).assertTextEquals("“Social Media”\nChange plan")
        rule.onNodeWithTag(FrictionTags.TIMER_STATUS).assertTextEquals("Confirm in")
        countdown().assertTextEquals("01:30").assertContentDescriptionEquals("90 seconds left")
        rule.onNodeWithTag(FrictionTags.CONFIRM).assertIsNotEnabled().assertTextEquals("Save changes")
        rule.onNodeWithTag(FrictionTags.CANCEL).assertTextEquals("Cancel")

        pass(90)
        rule.onNodeWithTag(FrictionTags.TIMER_STATUS).assertTextEquals("You can confirm now")
        countdown().assertTextEquals("00:00").assertContentDescriptionEquals("Wait complete, you can confirm now")
        rule.onNodeWithTag(FrictionTags.CONFIRM).assertIsEnabled()
    }

    @Test
    fun `200 Prozent Schriftgroesse im Dunkelmodus laesst alle Elemente erreichbar`() {
        rule.mainClock.autoAdvance = true
        rule.setContent {
            val base = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(base.density, fontScale = 2.0f)) {
                MaterialTheme(colorScheme = darkColorScheme()) {
                    Box(Modifier.size(width = 360.dp, height = 600.dp)) {
                        FrictionScreen(
                            request = FrictionRequest(
                                planId = planId,
                                description = "Plan „Soziale Medien“ wird pausiert",
                                planName = "Soziale Medien",
                                action = FrictionAction.PAUSE,
                            ),
                            clock = clock,
                            gate = gate,
                            onPassed = { passed++ },
                            onCancel = { cancelled++ },
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
        }
        rule.mainClock.advanceTimeByFrame()

        rule.onNodeWithTag(FrictionTags.COUNTDOWN).performScrollTo().assertIsDisplayed()
        rule.onNodeWithTag(FrictionTags.STAY_HINT).performScrollTo().assertIsDisplayed()
        val confirmWait = rule.onNodeWithTag(FrictionTags.CONFIRM).assertIsDisplayed()
        val cancelWait = rule.onNodeWithTag(FrictionTags.CANCEL).assertIsDisplayed()
        assertTrue(confirmWait.getUnclippedBoundsInRoot().height >= 48.dp)
        assertTrue(cancelWait.getUnclippedBoundsInRoot().height >= 48.dp)
    }
}
