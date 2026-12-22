package de.stundentakt.ui.friction

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.stundentakt.data.Settings
import de.stundentakt.domain.FakeClock
import de.stundentakt.domain.PlanId
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * Das Tor am Beispiel eines Mini-Editors (Plan 08 baut den echten): Der Entwurf lebt im Editor, das
 * Tor liegt darüber; das Speichern geht über `FrictionCoordinator` und die gesperrten Repositories.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], qualifiers = "de")
class FrictionHostTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val clock = FakeClock()
    private val gate = TimedFrictionGate(clock) { 300 }
    private val plans = InMemoryPlanRepository(listOf(testPlan(1)))
    private val gated = GatedPlanRepository(plans, gate)
    private val coordinator = FrictionCoordinator()

    private var saveClicks = 0

    @Composable
    private fun MiniEditor(planId: Long) {
        var draft by remember { mutableStateOf("") }
        val scope = rememberCoroutineScope()
        Column {
            BasicTextField(draft, { draft = it }, Modifier.testTag("draft"))
            Button(
                onClick = {
                    saveClicks++
                    scope.launch {
                        coordinator.guarded(FrictionRequest(PlanId(planId).takeIf { it.value != 0L }, "Plan wird geändert")) {
                            gated.upsert(testPlan(planId, draft))
                        }
                    }
                },
                modifier = Modifier.testTag("save"),
            ) { Text("Speichern") }
        }
    }

    private fun setContent(planId: Long) = rule.setContent {
        MaterialTheme {
            FrictionGateHost(coordinator, gate, clock, Settings(frictionWaitSeconds = 90)) { MiniEditor(planId) }
        }
    }

    private fun typeJustification() {
        rule.onNodeWithTag(FrictionTags.OPTION_JUSTIFY).performClick()
        val text = (1..16).joinToString(" ") { "wirklich" } // 16 Wörter, 143 Zeichen
        text.chunked(20).forEach { rule.onNodeWithTag(FrictionTags.INPUT).performTextInput(it) }
        rule.onNodeWithTag(FrictionTags.CONFIRM).assertIsEnabled().performClick()
        rule.waitForIdle()
    }

    @Test
    fun `Tor erscheint beim Speichern eines bestehenden Plans`() {
        setContent(1)
        rule.onNodeWithTag("draft").performTextInput("neuer Name")
        rule.onNodeWithTag("save").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag(FrictionTags.DESCRIPTION).assertIsDisplayed().assertTextEquals("Plan wird geändert")
        assertEquals("Plan 1", runBlocking { plans.plan(PlanId(1))?.name })
    }

    @Test
    fun `Tor erscheint nicht beim Anlegen eines neuen Plans`() {
        setContent(0)
        rule.onNodeWithTag("draft").performTextInput("neu")
        rule.onNodeWithTag("save").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag(FrictionTags.DESCRIPTION).assertDoesNotExist()
        assertEquals("neu", runBlocking { plans.plan(PlanId(2))?.name })
    }

    @Test
    fun `Abbrechen laesst den Planentwurf unveraendert und schreibt nichts`() {
        setContent(1)
        rule.onNodeWithTag("draft").performTextInput("mein Entwurf")
        rule.onNodeWithTag("save").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag(FrictionTags.CANCEL).performClick()
        rule.waitForIdle()

        rule.onNodeWithTag(FrictionTags.DESCRIPTION).assertDoesNotExist()
        rule.onNodeWithTag("draft").assertTextEquals("mein Entwurf")
        assertEquals(0, plans.writes)
        assertFalse(gate.isUnlocked(PlanId(1)))
    }

    @Test
    fun `nach bestandener Reibung wird gespeichert, die zweite Aenderung braucht kein Tor`() {
        setContent(1)
        rule.onNodeWithTag("draft").performTextInput("erste")
        rule.onNodeWithTag("save").performClick()
        rule.waitForIdle()
        typeJustification()
        assertEquals("erste", runBlocking { plans.plan(PlanId(1))?.name })

        rule.onNodeWithTag("draft").performTextInput(" und zweite")
        rule.onNodeWithTag("save").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag(FrictionTags.DESCRIPTION).assertDoesNotExist()
        assertEquals("erste und zweite", runBlocking { plans.plan(PlanId(1))?.name })
        assertEquals(2, plans.writes)
    }

    @Test
    fun `Freigabefenster gilt nicht fuer einen anderen Plan`() {
        gate.grant(PlanId(1))
        setContent(2)
        plans.plans.value = plans.plans.value + (PlanId(2) to testPlan(2))
        rule.onNodeWithTag("save").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag(FrictionTags.DESCRIPTION).assertIsDisplayed()
    }

    @Test
    fun `Hintergrund beendet das Freigabefenster, danach ist wieder Reibung noetig`() {
        gate.grant(PlanId(1))
        setContent(1)
        gate.revokeAll() // so reagiert GateRevocation auf Hintergrund und Bildschirm aus
        rule.onNodeWithTag("save").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag(FrictionTags.DESCRIPTION).assertIsDisplayed()
    }

    @Test
    fun `Editor darunter ist waehrend des Tores nicht beruehrbar`() {
        setContent(1)
        rule.onNodeWithTag("save").performClick()
        rule.waitForIdle()
        // Der Mini-Editor ist für Bedienungshilfen ausgeblendet (keine Semantik), das Tor ist da.
        rule.onNodeWithTag("save").assertDoesNotExist()
        rule.onNodeWithTag(FrictionTags.OPTION_WAIT).assertIsEnabled()
    }

    @Test
    fun `Beruehrungen erreichen den Editor unter dem Tor nicht`() {
        setContent(1)
        val b = rule.onNodeWithTag("save").getBoundsInRoot()
        val density = rule.density
        val target = with(density) {
            androidx.compose.ui.geometry.Offset(
                ((b.left + b.right) / 2).toPx(),
                ((b.top + b.bottom) / 2).toPx(),
            )
        }
        rule.onNodeWithTag("save").performClick()
        rule.waitForIdle()
        assertEquals(1, saveClicks)
        rule.onRoot().performTouchInput { click(target) }
        rule.waitForIdle()
        assertEquals("kein Durchreichen an den Editor", 1, saveClicks)
    }

    @Test
    fun `Wartezeit-Weg ist ohne Ablauf nicht abschliessbar`() {
        setContent(1)
        rule.onNodeWithTag("save").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag(FrictionTags.OPTION_WAIT).performClick()
        rule.waitForIdle()
        rule.onNodeWithTag(FrictionTags.CONFIRM).assertIsNotEnabled()
        assertTrue(plans.writes == 0)
    }

    @Test
    fun `Freigabe-Anzeige zeigt die verbleibende Dauer (FRI-33)`() {
        gate.grant(PlanId(1))
        clock.advanceSeconds(68)
        rule.setContent { MaterialTheme { UnlockWindowIndicator(gate, PlanId(1), Modifier.testTag("remaining")) } }
        rule.onNodeWithTag("remaining").assertTextEquals("Freigegeben, noch 3:52")
    }

    @Test
    fun `Freigabe-Anzeige bleibt leer, wenn kein Fenster offen ist`() {
        rule.setContent { MaterialTheme { UnlockWindowIndicator(gate, PlanId(1), Modifier.testTag("remaining")) } }
        rule.onNodeWithTag("remaining").assertDoesNotExist()
    }
}
