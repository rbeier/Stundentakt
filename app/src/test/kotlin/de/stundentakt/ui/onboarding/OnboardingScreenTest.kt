package de.stundentakt.ui.onboarding

import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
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
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], qualifiers = "de-w411dp-h915dp")
class OnboardingScreenTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `Erklaerung und ehrlicher Hinweis erscheinen vor jeder Berechtigungsabfrage`() {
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

        // Schritt 1: Einführung mit höchstens 3 Sätzen, noch keine Abfrage
        rule.onNodeWithTag(OnboardingTags.STEP_INTRO).assertIsDisplayed()
        rule.onNodeWithTag(OnboardingTags.REQUEST_ACCESSIBILITY).assertDoesNotExist()
        rule.onNodeWithTag(OnboardingTags.REQUEST_OVERLAY).assertDoesNotExist()
        val introText = rule.onNodeWithTag(OnboardingTags.INTRO_BODY)
            .fetchSemanticsNode()
            .config[androidx.compose.ui.semantics.SemanticsProperties.Text]
            .joinToString(" ") { it.text }
        val sentenceCount = introText.split(Regex("[.!?]+")).count { it.isNotBlank() }
        assertTrue("Schritt 1 darf höchstens 3 Sätze haben, hat $sentenceCount: $introText", sentenceCount <= 3)

        // Schritt 2: Jede Berechtigung erklärt + ehrlicher Bedienungshilfen-Absatz (ONB-03) in Alltagssprache, noch keine Abfrage
        rule.onNodeWithTag(OnboardingTags.NEXT).performClick()
        rule.onNodeWithTag(OnboardingTags.STEP_PERMISSIONS).assertIsDisplayed()
        val honestNode = rule.onNodeWithTag(OnboardingTags.ACCESSIBILITY_HONEST_NOTE)
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("Bildschirminhalte", substring = true)
            .assertTextContains("abgeschaltet", substring = true)
            .assertTextContains("Netzwerkzugriff", substring = true)
        val honestText = honestNode.fetchSemanticsNode()
            .config[androidx.compose.ui.semantics.SemanticsProperties.Text]
            .joinToString(" ") { it.text }
        assertTrue("Onboarding darf keinen XML-Flag-Namen zeigen: $honestText", !honestText.contains("canRetrieveWindowContent"))
        rule.onNodeWithTag(OnboardingTags.REQUEST_ACCESSIBILITY).assertDoesNotExist()
        rule.onNodeWithTag(OnboardingTags.REQUEST_OVERLAY).assertDoesNotExist()
        assertEquals(0, accRequests)
        assertEquals(0, overlayRequests)

        // Schritt 3: Erst hier sind die Direktlinks in die Systemeinstellungen vorhanden
        rule.onNodeWithTag(OnboardingTags.NEXT).performClick()
        rule.onNodeWithTag(OnboardingTags.STEP_SETUP).assertIsDisplayed()
        rule.onNodeWithTag(OnboardingTags.REQUEST_ACCESSIBILITY).performScrollTo().performClick()
        rule.onNodeWithTag(OnboardingTags.REQUEST_OVERLAY).performScrollTo().performClick()
        assertEquals(1, accRequests)
        assertEquals(1, overlayRequests)

        rule.onNodeWithTag(OnboardingTags.FINISH).performClick()
        assertEquals(1, completed)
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
    fun `Onboarding fuehrt mit bestehenden Plaenen zur Uebersicht`() {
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

        rule.onNodeWithTag(OnboardingTags.SCREEN).assertIsDisplayed()
        rule.onNodeWithTag(OnboardingTags.SKIP).performClick()
        rule.waitForIdle()

        assertTrue(flags.state.value.onboardingCompleted)
        rule.onNodeWithTag(OverviewTags.SCREEN).assertIsDisplayed()
    }

    @Test
    fun `200 Prozent Schriftgroesse im Onboarding bleibt bedienbar`() {
        rule.setContent {
            val base = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(base.density, fontScale = 2.0f)) {
                MaterialTheme {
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
        }
        rule.waitForIdle()

        val skip = rule.onNodeWithTag(OnboardingTags.SKIP).assertIsDisplayed()
        assertTrue(skip.getUnclippedBoundsInRoot().height >= 48.dp)
        val next = rule.onNodeWithTag(OnboardingTags.NEXT).assertIsDisplayed()
        assertTrue(next.getUnclippedBoundsInRoot().height >= 48.dp)
        next.performClick()
        rule.onNodeWithTag(OnboardingTags.STEP_PERMISSIONS).assertIsDisplayed()
        rule.onNodeWithTag(OnboardingTags.NEXT).performClick()
        rule.onNodeWithTag(OnboardingTags.STEP_SETUP).assertIsDisplayed()
        assertTrue(rule.onNodeWithTag(OnboardingTags.FINISH).getUnclippedBoundsInRoot().height >= 48.dp)
    }
}
