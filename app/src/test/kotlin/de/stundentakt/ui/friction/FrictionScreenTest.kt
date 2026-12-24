package de.stundentakt.ui.friction

import android.content.Context
import android.content.Intent
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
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

/** Compose-Oberflächentests unter Robolectric (ARC-52, FRI-10 bis FRI-14, UI-40 bis UI-45). */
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

    private fun show() {
        rule.mainClock.autoAdvance = true
        rule.setContent {
            MaterialTheme {
                FrictionScreen(
                    request = FrictionRequest(planId, "Plan ‚Social Media' wird pausiert"),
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

    // --- Aufbau ------------------------------------------------------------------------------

    @Test
    fun `zeigt die geplante Aenderung im Klartext und startet sofort den 60s-Countdown`() {
        show()
        rule.onNodeWithTag(FrictionTags.DESCRIPTION).assertTextEquals("Plan ‚Social Media' wird pausiert")
        countdown().assertIsDisplayed().assertTextEquals("60")
        rule.onNodeWithTag(FrictionTags.CONFIRM).assertIsNotEnabled()
        rule.onNodeWithTag(FrictionTags.CANCEL).assertIsEnabled()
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

    // --- Wartezeit ---------------------------------------------------------------------------

    @Test
    fun `Countdown startet bei 60 Sekunden und bestaetigen ist erst nach Ablauf frei`() {
        show()
        countdown().assertTextEquals("60")
        rule.onNodeWithTag(FrictionTags.CONFIRM).assertIsNotEnabled()

        pass(40)
        countdown().assertTextEquals("20")
        rule.onNodeWithTag(FrictionTags.CONFIRM).assertIsNotEnabled()

        pass(20)
        countdown().assertTextEquals("0")
        rule.onNodeWithTag(FrictionTags.CONFIRM).assertIsEnabled().performClick()
        assertEquals(1, passed)
        assertTrue(gate.isUnlocked(planId))
    }

    @Test
    fun `nach Wechsel in den Hintergrund und zurueck steht der Countdown wieder bei 60`() {
        show()
        pass(35)
        countdown().assertTextEquals("25")

        lifecycleTo(Lifecycle.State.CREATED) // Startbildschirm, Activity gestoppt
        clock.advanceSeconds(30)
        lifecycleTo(Lifecycle.State.RESUMED)
        rule.mainClock.advanceTimeBy(300)
        countdown().assertTextEquals("60")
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
        countdown().assertTextEquals("15")

        val app = ApplicationProvider.getApplicationContext<Context>()
        app.sendBroadcast(Intent(Intent.ACTION_SCREEN_OFF))
        shadowOf(Looper.getMainLooper()).idle()
        clock.advanceSeconds(10)
        app.sendBroadcast(Intent(Intent.ACTION_SCREEN_ON))
        shadowOf(Looper.getMainLooper()).idle()
        rule.mainClock.advanceTimeBy(300)

        countdown().assertTextEquals("60")
    }

    @Test
    fun `keepScreenOn ist waehrend des Reibungsbildschirms aktiv`() {
        show()
        rule.waitForIdle()
        assertTrue("FRI-14", findKeepScreenOn(rule.activity.window.decorView))
    }

    private fun findKeepScreenOn(view: android.view.View): Boolean =
        view.keepScreenOn || (view is android.view.ViewGroup && (0 until view.childCount).any { findKeepScreenOn(view.getChildAt(it)) })

    @Test
    fun `200 Prozent Schriftgroesse laesst alle Schaltflaechen erreichbar`() {
        rule.mainClock.autoAdvance = true
        rule.setContent {
            val base = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(base.density, fontScale = 2.0f)) {
                MaterialTheme {
                    FrictionScreen(
                        request = FrictionRequest(planId, "Plan ‚Social Media' wird pausiert"),
                        clock = clock,
                        gate = gate,
                        onPassed = { passed++ },
                        onCancel = { cancelled++ },
                    )
                }
            }
        }
        rule.mainClock.advanceTimeByFrame()

        rule.onNodeWithTag(FrictionTags.COUNTDOWN).performScrollTo().assertIsDisplayed()
        val confirmWait = rule.onNodeWithTag(FrictionTags.CONFIRM).performScrollTo().assertIsDisplayed()
        val cancelWait = rule.onNodeWithTag(FrictionTags.CANCEL).performScrollTo().assertIsDisplayed()
        assertTrue(confirmWait.getUnclippedBoundsInRoot().height >= 48.dp)
        assertTrue(cancelWait.getUnclippedBoundsInRoot().height >= 48.dp)
    }
}
