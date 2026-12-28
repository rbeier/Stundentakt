package de.stundentakt.ui.onboarding

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsDisplayed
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
import androidx.compose.ui.unit.width
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.stundentakt.data.AppFlags
import de.stundentakt.domain.FakeClock
import de.stundentakt.domain.PackageName
import de.stundentakt.domain.Plan
import de.stundentakt.domain.PlanId
import de.stundentakt.domain.WindowMode
import de.stundentakt.system.EnforcementStatus
import de.stundentakt.ui.FakeAppCatalog
import de.stundentakt.ui.FakeAppFlagsRepository
import de.stundentakt.ui.FakePlanRepository
import de.stundentakt.ui.FakeSettingsRepository
import de.stundentakt.ui.FakeUsageRepository
import de.stundentakt.ui.StundentaktAppRoot
import de.stundentakt.ui.editor.EditorTags
import de.stundentakt.ui.friction.FrictionCoordinator
import de.stundentakt.ui.friction.GatedPlanRepository
import de.stundentakt.ui.friction.TimedFrictionGate
import de.stundentakt.ui.overview.OverviewTags
import de.stundentakt.ui.settings.SettingsTags
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], qualifiers = "de-w412dp-h892dp")
class OnboardingScreenTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `Schritt 1 erklaert Beispiel ohne Datenschutzblock und Abfrage erfolgt erst auf Schritt 3`() {
        var accRequests = 0
        var overlayRequests = 0
        var completed = 0
        val missing = EnforcementStatus(serviceEnabled = false, serviceConnected = false, overlayPermissionGranted = false)

        rule.setContent {
            MaterialTheme {
                OnboardingScreen(
                    enforcementStatus = missing,
                    hasPlans = false,
                    onOpenAccessibilitySettings = { accRequests++ },
                    onOpenOverlaySettings = { overlayRequests++ },
                    onComplete = { completed++ },
                    onSkip = {},
                )
            }
        }

        // Schritt 1: Beispielüberschrift und -karte sichtbar, höchstens 3 erklärende Sätze, kein Berechtigungshinweis, keine Abfrage
        rule.onNodeWithTag(OnboardingTags.STEP_INTRO).assertIsDisplayed()
        rule.onNodeWithTag(OnboardingTags.BACK).assertDoesNotExist()
        rule.onNodeWithTag(OnboardingTags.INTRO_EXAMPLE_HEADING)
            .assertIsDisplayed()
            .assertTextEquals("Beispiel")
        rule.onNodeWithTag(OnboardingTags.INTRO_EXAMPLE_CARD).assertIsDisplayed()
        rule.onNodeWithTag(OnboardingTags.INTRO_EXAMPLE_NOTE)
            .assertIsDisplayed()
            .assertTextContains("Intervalle und Zeitrahmen", substring = true)
        rule.onNodeWithTag(OnboardingTags.INTRO_TIMER_NOTE)
            .assertIsDisplayed()
            .assertTextContains("Timer", substring = true)
        rule.onNodeWithTag(OnboardingTags.PRIVACY_BOX_BODY).assertDoesNotExist()
        rule.onNodeWithTag(OnboardingTags.REQUEST_ACCESSIBILITY).assertDoesNotExist()
        rule.onNodeWithTag(OnboardingTags.REQUEST_OVERLAY).assertDoesNotExist()

        val allIntroSentences = listOf(
            OnboardingTags.INTRO_BODY,
            OnboardingTags.INTRO_EXAMPLE_NOTE,
            OnboardingTags.INTRO_TIMER_NOTE,
        ).joinToString(" ") { tag ->
            rule.onNodeWithTag(tag)
                .fetchSemanticsNode()
                .config[SemanticsProperties.Text]
                .joinToString(" ") { it.text }
        }
        val sentenceCount = allIntroSentences.split(Regex("[.!?]+")).count { it.isNotBlank() }
        assertTrue("Schritt 1 darf höchstens 3 Sätze haben, hat $sentenceCount: $allIntroSentences", sentenceCount <= 3)
        assertFalse("Kein Datenschutzblock auf Schritt 1", allIntroSentences.contains("Netzwerkzugriff", ignoreCase = true))
        assertFalse("Kein Berechtigungshinweis auf Schritt 1", allIntroSentences.contains("Freigaben", ignoreCase = true))

        // Schritt 2: Datenschutz auch ohne Aufklappen der Details (ONB-03), noch keine Abfrage
        rule.onNodeWithTag(OnboardingTags.NEXT).performClick()
        rule.waitForIdle()
        rule.onNodeWithTag(OnboardingTags.STEP_PERMISSIONS).assertIsDisplayed()
        rule.onNodeWithTag(OnboardingTags.BACK).assertIsDisplayed()
        rule.onNodeWithTag(OnboardingTags.PRIVACY_BOX_TITLE)
            .assertIsDisplayed()
            .assertTextEquals("Datenschutz von Anfang an")
        rule.onNodeWithTag(OnboardingTags.PRIVACY_BOX_BODY)
            .assertIsDisplayed()
            .assertTextContains("kein Konto", substring = true)
            .assertTextContains("keinen Internetzugriff", substring = true)
            .assertTextContains("keine Daten senden", substring = true)
            .assertTextContains("keine Bildschirminhalte lesen", substring = true)
        val combinedPrivacy = collectSubtreeText(rule.onNodeWithTag(OnboardingTags.STEP_PERMISSIONS).fetchSemanticsNode())
        assertFalse(combinedPrivacy.contains("abgeschaltet"))
        assertFalse("Onboarding darf keinen XML-Flag-Namen zeigen: $combinedPrivacy", combinedPrivacy.contains("canRetrieveWindowContent"))
        rule.onNodeWithTag(OnboardingTags.STORAGE_TOGGLE)
            .assertTextContains("Was wird gespeichert?")
        rule.onNodeWithTag(OnboardingTags.REQUEST_ACCESSIBILITY).assertDoesNotExist()
        rule.onNodeWithTag(OnboardingTags.REQUEST_OVERLAY).assertDoesNotExist()
        assertEquals(0, accRequests)
        assertEquals(0, overlayRequests)

        // Schritt 3 (ohne Pflichtklick auf Details): Erst hier sind die Direktlinks vorhanden
        rule.onNodeWithTag(OnboardingTags.NEXT).assertTextContains("Zur Einrichtung").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag(OnboardingTags.STEP_SETUP).assertIsDisplayed()
        rule.onNodeWithTag(OnboardingTags.REQUEST_ACCESSIBILITY)
            .assertContentDescriptionEquals("Bedienungshilfen: Einstellung öffnen")
            .performScrollTo()
            .performClick()
        rule.onNodeWithTag(OnboardingTags.REQUEST_OVERLAY)
            .assertContentDescriptionEquals("Über anderen Apps einblenden: Einstellung öffnen")
            .performScrollTo()
            .performClick()
        assertEquals(1, accRequests)
        assertEquals(1, overlayRequests)

        rule.onNodeWithTag(OnboardingTags.FINISH)
            .assertTextContains("Ersten Plan anlegen")
            .performClick()
        assertEquals(1, completed)
    }

    @Test
    fun `Schritt 2 klappt Speicher- und Berechtigungsdetails unabhaengig auf und zeigt nur zwei Freigaben`() {
        var accRequests = 0
        var overlayRequests = 0
        rule.setContent {
            MaterialTheme {
                OnboardingScreen(
                    enforcementStatus = EnforcementStatus(false, false, false),
                    hasPlans = false,
                    initialStep = 1,
                    onOpenAccessibilitySettings = { accRequests++ },
                    onOpenOverlaySettings = { overlayRequests++ },
                    onComplete = {},
                    onSkip = {},
                )
            }
        }
        rule.waitForIdle()

        // Anfangs beide geschlossen, Datenschutz-Hinweise dennoch sichtbar
        rule.onNodeWithTag(OnboardingTags.PRIVACY_BOX_BODY).assertIsDisplayed()
        rule.onNodeWithTag(OnboardingTags.STORAGE_DETAILS).assertDoesNotExist()
        rule.onNodeWithTag(OnboardingTags.PERMISSIONS_INFO_DETAILS).assertDoesNotExist()
        assertEquals(
            "eingeklappt",
            rule.onNodeWithTag(OnboardingTags.STORAGE_TOGGLE).fetchSemanticsNode().config[SemanticsProperties.StateDescription],
        )
        assertEquals(
            "eingeklappt",
            rule.onNodeWithTag(OnboardingTags.PERMISSIONS_INFO_TOGGLE).fetchSemanticsNode().config[SemanticsProperties.StateDescription],
        )

        // Nur Speicherdetails öffnen → Berechtigungsdetails bleiben geschlossen
        rule.onNodeWithTag(OnboardingTags.STORAGE_TOGGLE).performScrollTo().performClick()
        rule.waitForIdle()
        rule.onNodeWithTag(OnboardingTags.STORAGE_DETAILS).performScrollTo().assertIsDisplayed()
        rule.onNodeWithTag(OnboardingTags.PERMISSIONS_INFO_DETAILS).assertDoesNotExist()
        assertEquals(
            "ausgeklappt",
            rule.onNodeWithTag(OnboardingTags.STORAGE_TOGGLE).fetchSemanticsNode().config[SemanticsProperties.StateDescription],
        )
        val storageText = rule.onNodeWithTag(OnboardingTags.STORAGE_DETAILS)
            .fetchSemanticsNode()
            .children
            .flatMap { it.config[SemanticsProperties.Text] }
            .joinToString(" ") { it.text }
        assertTrue(storageText.contains("24 Stunden"))
        assertTrue(storageText.contains("Nutzungszeiten pro Plan"))
        assertFalse(storageText.contains("keine Daten werden gespeichert", ignoreCase = true))

        // Zusätzlich Berechtigungsdetails öffnen → beide offen, nur die 2 relevanten Freigaben
        rule.onNodeWithTag(OnboardingTags.PERMISSIONS_INFO_TOGGLE).performScrollTo().performClick()
        rule.waitForIdle()
        rule.onNodeWithTag(OnboardingTags.STORAGE_DETAILS).assertExists()
        rule.onNodeWithTag(OnboardingTags.PERMISSIONS_INFO_DETAILS).performScrollTo().assertIsDisplayed()
        assertEquals(
            "ausgeklappt",
            rule.onNodeWithTag(OnboardingTags.PERMISSIONS_INFO_TOGGLE).fetchSemanticsNode().config[SemanticsProperties.StateDescription],
        )

        val permText = collectSubtreeText(rule.onNodeWithTag(OnboardingTags.PERMISSIONS_INFO_DETAILS).fetchSemanticsNode())
        assertTrue(permText.contains("Bedienungshilfen"))
        assertTrue(permText.contains("Über anderen Apps einblenden"))
        assertFalse("Neustart darf nicht im Onboarding stehen", permText.contains("Neustart", ignoreCase = true))
        assertFalse("Benachrichtigungen dürfen nicht im Onboarding stehen", permText.contains("Benachrichtigung", ignoreCase = true))
        assertFalse("Kein interner Begriff Overlay", permText.contains("Overlay", ignoreCase = true))

        // Aufklappen öffnet keine Systemeinstellungen
        assertEquals(0, accRequests)
        assertEquals(0, overlayRequests)

        // Speicherdetails schließen → Berechtigungsdetails bleiben offen
        rule.onNodeWithTag(OnboardingTags.STORAGE_TOGGLE).performScrollTo().performClick()
        rule.waitForIdle()
        rule.onNodeWithTag(OnboardingTags.STORAGE_DETAILS).assertDoesNotExist()
        rule.onNodeWithTag(OnboardingTags.PERMISSIONS_INFO_DETAILS).assertExists()
    }

    @Test
    fun `Schritt 3 bildet Statuswechsel inklusive Trennung, fehlendem Pausenbildschirm und Entzug ab`() {
        val statusFlow = MutableStateFlow(
            EnforcementStatus(serviceEnabled = false, serviceConnected = false, overlayPermissionGranted = false),
        )
        var completed = 0

        rule.setContent {
            MaterialTheme {
                val status by statusFlow.collectAsState()
                OnboardingScreen(
                    enforcementStatus = status,
                    hasPlans = false,
                    initialStep = 2,
                    onOpenAccessibilitySettings = {},
                    onOpenOverlaySettings = {},
                    onComplete = { completed++ },
                    onSkip = {},
                )
            }
        }
        rule.waitForIdle()

        // 1. Beide aus
        rule.onNodeWithTag(OnboardingTags.SETUP_TITLE).assertTextEquals("Stundentakt einrichten")
        rule.onNodeWithTag(OnboardingTags.ACCESSIBILITY_STATUS).assertTextEquals("Noch offen")
        rule.onNodeWithTag(OnboardingTags.OVERLAY_STATUS).assertTextEquals("Noch offen")

        // 2. Bedienungshilfen eingeschaltet, aber nicht verbunden → NICHT als aktiv markieren
        statusFlow.value = EnforcementStatus(serviceEnabled = true, serviceConnected = false, overlayPermissionGranted = false)
        rule.waitForIdle()
        rule.onNodeWithTag(OnboardingTags.ACCESSIBILITY_STATUS).assertTextEquals("Eingeschaltet, aber nicht verbunden")
        rule.onNodeWithTag(OnboardingTags.REQUEST_ACCESSIBILITY)
            .assertContentDescriptionEquals("Bedienungshilfen: Einstellung prüfen")

        // 3. Bedienungshilfen verbunden, Pausenbildschirm fehlt
        statusFlow.value = EnforcementStatus(serviceEnabled = true, serviceConnected = true, overlayPermissionGranted = false)
        rule.waitForIdle()
        rule.onNodeWithTag(OnboardingTags.ACCESSIBILITY_STATUS).assertTextEquals("Aktiv")
        rule.onNodeWithTag(OnboardingTags.OVERLAY_STATUS).assertTextEquals("Noch offen")

        // 4. Beide aktiv → „Alles eingerichtet“, kein automatischer Sprung, keine untere Hinweisbox
        statusFlow.value = EnforcementStatus(serviceEnabled = true, serviceConnected = true, overlayPermissionGranted = true)
        rule.waitForIdle()
        rule.onNodeWithTag(OnboardingTags.STEP_SETUP).assertIsDisplayed()
        rule.onNodeWithTag(OnboardingTags.SETUP_TITLE).assertTextEquals("Alles eingerichtet")
        rule.onNodeWithTag(OnboardingTags.OVERLAY_STATUS).assertTextEquals("Aktiv")
        rule.onNodeWithTag(OnboardingTags.REQUEST_OVERLAY)
            .assertContentDescriptionEquals("Über anderen Apps einblenden: Einstellung prüfen")
        rule.onNodeWithTag(OnboardingTags.SKIP).assertDoesNotExist()
        assertEquals(0, completed)

        // 5. Entzug der Bedienungshilfen → Zustand springt sofort zurück
        statusFlow.value = EnforcementStatus(serviceEnabled = false, serviceConnected = false, overlayPermissionGranted = true)
        rule.waitForIdle()
        rule.onNodeWithTag(OnboardingTags.SETUP_TITLE).assertTextEquals("Stundentakt einrichten")
        rule.onNodeWithTag(OnboardingTags.ACCESSIBILITY_STATUS).assertTextEquals("Noch offen")
        rule.onNodeWithTag(OnboardingTags.SKIP).assertIsDisplayed()
    }

    @Test
    fun `Zurueck-Pfeil navigiert schrittweise zurueck`() {
        rule.setContent {
            MaterialTheme {
                OnboardingScreen(
                    enforcementStatus = EnforcementStatus(false, false, false),
                    hasPlans = false,
                    initialStep = 2,
                    onOpenAccessibilitySettings = {},
                    onOpenOverlaySettings = {},
                    onComplete = {},
                    onSkip = {},
                )
            }
        }
        rule.waitForIdle()

        rule.onNodeWithTag(OnboardingTags.STEP_SETUP).assertIsDisplayed()
        rule.onNodeWithTag(OnboardingTags.BACK).performClick()
        rule.waitForIdle()
        rule.onNodeWithTag(OnboardingTags.STEP_PERMISSIONS).assertIsDisplayed()
        rule.onNodeWithTag(OnboardingTags.BACK).performClick()
        rule.waitForIdle()
        rule.onNodeWithTag(OnboardingTags.STEP_INTRO).assertIsDisplayed()
        rule.onNodeWithTag(OnboardingTags.BACK).assertDoesNotExist()
    }

    @Test
    fun `Onboarding ist ueberspringbar und fuehrt ohne Plaene direkt zum ersten Plan`() {
        val clock = FakeClock()
        val plans = FakePlanRepository()
        val gate = TimedFrictionGate(clock) { 300 }
        val flags = FakeAppFlagsRepository(AppFlags(onboardingCompleted = false))
        val status = MutableStateFlow(EnforcementStatus(serviceEnabled = false, serviceConnected = false, overlayPermissionGranted = false))

        rule.setContent {
            StundentaktAppRoot(
                clock = clock,
                planRepository = plans,
                gatedPlanRepository = GatedPlanRepository(plans, gate),
                usageRepository = FakeUsageRepository(),
                settingsRepository = FakeSettingsRepository(),
                appFlagsRepository = flags,
                enforcementStatusFlow = status,
                frictionCoordinator = FrictionCoordinator(),
                frictionGate = gate,
                appCatalog = FakeAppCatalog(),
            )
        }
        rule.waitForIdle()

        rule.onNodeWithTag(OnboardingTags.SCREEN).assertIsDisplayed()
        rule.onNodeWithTag(OnboardingTags.SKIP).performClick()
        rule.waitForIdle()

        assertTrue(flags.state.value.onboardingCompleted)
        rule.onNodeWithTag(EditorTags.SCREEN).assertIsDisplayed()
    }

    @Test
    fun `Onboarding fuehrt mit bestehenden Plaenen zur Uebersicht und zeigt Fertig`() {
        val clock = FakeClock()
        val existingPlan = Plan(
            id = PlanId(1),
            name = "Social",
            enabled = true,
            apps = setOf(PackageName("com.example.insta")),
            windowMode = WindowMode.FIXED,
            windowLengthSeconds = 3600,
            quotaSeconds = 300,
            activePeriods = emptyList(),
        )
        val plans = FakePlanRepository(listOf(existingPlan))
        val gate = TimedFrictionGate(clock) { 300 }
        val flags = FakeAppFlagsRepository(AppFlags(onboardingCompleted = false))
        val status = MutableStateFlow(EnforcementStatus(serviceEnabled = true, serviceConnected = true, overlayPermissionGranted = true))

        rule.setContent {
            StundentaktAppRoot(
                clock = clock,
                planRepository = plans,
                gatedPlanRepository = GatedPlanRepository(plans, gate),
                usageRepository = FakeUsageRepository(),
                settingsRepository = FakeSettingsRepository(),
                appFlagsRepository = flags,
                enforcementStatusFlow = status,
                frictionCoordinator = FrictionCoordinator(),
                frictionGate = gate,
                appCatalog = FakeAppCatalog(),
            )
        }
        rule.waitForIdle()

        rule.onNodeWithTag(OnboardingTags.NEXT).performClick()
        rule.onNodeWithTag(OnboardingTags.NEXT).performClick()
        rule.waitForIdle()

        rule.onNodeWithTag(OnboardingTags.FINISH).assertTextEquals("Fertig").performClick()
        rule.waitForIdle()

        assertTrue(flags.state.value.onboardingCompleted)
        rule.onNodeWithTag(OverviewTags.SCREEN).assertIsDisplayed()
    }

    @Test
    fun `Wiederholung aus Einstellungen zeigt Fertig und kehrt in die Einstellungen zurueck`() {
        val clock = FakeClock()
        val plans = FakePlanRepository() // selbst ohne Pläne zurück zu den Einstellungen!
        val gate = TimedFrictionGate(clock) { 300 }
        val flags = FakeAppFlagsRepository(AppFlags(onboardingCompleted = true))
        val status = MutableStateFlow(EnforcementStatus(serviceEnabled = true, serviceConnected = true, overlayPermissionGranted = true))

        rule.setContent {
            StundentaktAppRoot(
                clock = clock,
                planRepository = plans,
                gatedPlanRepository = GatedPlanRepository(plans, gate),
                usageRepository = FakeUsageRepository(),
                settingsRepository = FakeSettingsRepository(),
                appFlagsRepository = flags,
                enforcementStatusFlow = status,
                frictionCoordinator = FrictionCoordinator(),
                frictionGate = gate,
                appCatalog = FakeAppCatalog(),
            )
        }
        rule.waitForIdle()

        rule.onNodeWithTag(OverviewTags.SETTINGS_BUTTON).performClick()
        rule.waitForIdle()
        rule.onNodeWithTag(SettingsTags.REPLAY_ONBOARDING).performScrollTo().performClick()
        rule.waitForIdle()

        rule.onNodeWithTag(OnboardingTags.SCREEN).assertIsDisplayed()
        rule.onNodeWithTag(OnboardingTags.NEXT).performClick()
        rule.onNodeWithTag(OnboardingTags.NEXT).performClick()
        rule.waitForIdle()

        // Kein neuer Plan folgt → „Fertig“ statt „Ersten Plan anlegen“
        rule.onNodeWithTag(OnboardingTags.FINISH).assertTextEquals("Fertig").performClick()
        rule.waitForIdle()

        rule.onNodeWithTag(SettingsTags.SCREEN).assertIsDisplayed()
    }

    @Test
    fun `Dunkelmodus, kleines Querformat und 200 Prozent Schriftgroesse bleiben bedienbar`() {
        rule.setContent {
            val base = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(base.density, fontScale = 2.0f)) {
                MaterialTheme(colorScheme = darkColorScheme()) {
                    Box(Modifier.size(width = 360.dp, height = 600.dp)) {
                        OnboardingScreen(
                            enforcementStatus = EnforcementStatus(false, false, false),
                            hasPlans = false,
                            onOpenAccessibilitySettings = {},
                            onOpenOverlaySettings = {},
                            onComplete = {},
                            onSkip = {},
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
        }
        rule.waitForIdle()

        val skip = rule.onNodeWithTag(OnboardingTags.SKIP).assertIsDisplayed()
        assertTrue(skip.getUnclippedBoundsInRoot().height >= 48.dp)
        val next = rule.onNodeWithTag(OnboardingTags.NEXT).assertIsDisplayed()
        assertTrue(next.getUnclippedBoundsInRoot().height >= 48.dp)

        next.performClick()
        rule.waitForIdle()
        rule.onNodeWithTag(OnboardingTags.STEP_PERMISSIONS).assertIsDisplayed()
        val back = rule.onNodeWithTag(OnboardingTags.BACK).assertIsDisplayed()
        assertTrue(back.getUnclippedBoundsInRoot().width >= 48.dp)
        assertTrue(back.getUnclippedBoundsInRoot().height >= 48.dp)
        val storageToggle = rule.onNodeWithTag(OnboardingTags.STORAGE_TOGGLE).performScrollTo().assertIsDisplayed()
        assertTrue(storageToggle.getUnclippedBoundsInRoot().height >= 48.dp)
        val permToggle = rule.onNodeWithTag(OnboardingTags.PERMISSIONS_INFO_TOGGLE).performScrollTo().assertIsDisplayed()
        assertTrue(permToggle.getUnclippedBoundsInRoot().height >= 48.dp)

        rule.onNodeWithTag(OnboardingTags.NEXT).performClick()
        rule.waitForIdle()
        rule.onNodeWithTag(OnboardingTags.STEP_SETUP).assertIsDisplayed()
        assertTrue(rule.onNodeWithTag(OnboardingTags.REQUEST_ACCESSIBILITY).performScrollTo().getUnclippedBoundsInRoot().height >= 48.dp)
        assertTrue(rule.onNodeWithTag(OnboardingTags.REQUEST_OVERLAY).performScrollTo().getUnclippedBoundsInRoot().height >= 48.dp)
        assertTrue(rule.onNodeWithTag(OnboardingTags.FINISH).getUnclippedBoundsInRoot().height >= 48.dp)
    }

    @Test
    @Config(sdk = [35], qualifiers = "en-w412dp-h892dp")
    fun `Englisches Onboarding im Hellmodus zeigt idiomatische Texte auf allen drei Schritten`() {
        rule.setContent {
            MaterialTheme(colorScheme = lightColorScheme()) {
                OnboardingScreen(
                    enforcementStatus = EnforcementStatus(false, false, false),
                    hasPlans = false,
                    onOpenAccessibilitySettings = {},
                    onOpenOverlaySettings = {},
                    onComplete = {},
                    onSkip = {},
                )
            }
        }
        rule.waitForIdle()

        rule.onNodeWithTag(OnboardingTags.STEP_INDICATOR).assertTextEquals("Step 1 of 3")
        rule.onNodeWithTag(OnboardingTags.INTRO_BODY).assertTextContains("how much of your time apps can take", substring = true)
        rule.onNodeWithTag(OnboardingTags.INTRO_EXAMPLE_HEADING).assertTextEquals("Example")
        rule.onNodeWithTag(OnboardingTags.INTRO_TIMER_NOTE).assertTextContains("timer", substring = true, ignoreCase = true)

        rule.onNodeWithTag(OnboardingTags.NEXT).performClick()
        rule.waitForIdle()
        rule.onNodeWithTag(OnboardingTags.PRIVACY_BOX_TITLE)
            .assertTextEquals("Privacy built in")
        rule.onNodeWithTag(OnboardingTags.PRIVACY_BOX_BODY)
            .assertTextContains("an account", substring = true)
            .assertTextContains("no internet access", substring = true)
            .assertTextContains("cannot send any data", substring = true)
            .assertTextContains("cannot read your screen", substring = true)
        rule.onNodeWithTag(OnboardingTags.STORAGE_TOGGLE)
            .assertTextContains("What gets stored?")

        rule.onNodeWithTag(OnboardingTags.NEXT).assertTextContains("Continue to setup").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag(OnboardingTags.SETUP_TITLE).assertTextEquals("Set up Stundentakt")
        rule.onNodeWithTag(OnboardingTags.REQUEST_ACCESSIBILITY)
            .assertContentDescriptionEquals("Accessibility: Open setting")
        rule.onNodeWithTag(OnboardingTags.REQUEST_OVERLAY)
            .assertContentDescriptionEquals("Display over other apps: Open setting")
    }

    private fun collectSubtreeText(node: androidx.compose.ui.semantics.SemanticsNode): String {
        val own = node.config.getOrElse(SemanticsProperties.Text) { emptyList() }.map { it.text }
        val children = node.children.map { collectSubtreeText(it) }
        return (own + children).filter { it.isNotBlank() }.joinToString(" ")
    }
}
