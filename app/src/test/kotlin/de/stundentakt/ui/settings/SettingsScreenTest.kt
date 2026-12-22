package de.stundentakt.ui.settings

import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.stundentakt.data.AppFlags
import de.stundentakt.data.Settings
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
import de.stundentakt.ui.friction.FrictionCoordinator
import de.stundentakt.ui.friction.FrictionTags
import de.stundentakt.ui.friction.GatedPlanRepository
import de.stundentakt.ui.friction.GatedSettingsRepository
import de.stundentakt.ui.friction.TimedFrictionGate
import de.stundentakt.ui.onboarding.OnboardingTags
import de.stundentakt.ui.overview.OverviewTags
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], qualifiers = "de-w411dp-h915dp")
class SettingsScreenTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `Wartezeit erhoehen geht ohne Tor, verringern und andere Reibungsfelder brauchen das Tor`() {
        val clock = FakeClock()
        val settingsRepo = FakeSettingsRepository(Settings(frictionWaitSeconds = 90, minJustificationChars = 120, unlockWindowSeconds = 300))
        val gate = TimedFrictionGate(clock) { settingsRepo.state.value.unlockWindowSeconds }
        val coordinator = FrictionCoordinator()
        val flags = FakeAppFlagsRepository(AppFlags(onboardingCompleted = true))
        val status = MutableStateFlow(EnforcementStatus(true, true, true))

        rule.setContent {
            StundentaktAppRoot(
                clock = clock,
                planRepository = FakePlanRepository(),
                gatedPlanRepository = GatedPlanRepository(FakePlanRepository(), gate),
                usageRepository = FakeUsageRepository(),
                settingsRepository = settingsRepo,
                gatedSettingsRepository = GatedSettingsRepository(settingsRepo, gate),
                appFlagsRepository = flags,
                enforcementStatusFlow = status,
                frictionCoordinator = coordinator,
                frictionGate = gate,
                appCatalog = FakeAppCatalog(),
                appVersion = "0.1.0",
            )
        }
        rule.waitForIdle()

        rule.onNodeWithTag(OverviewTags.SETTINGS_BUTTON).performClick()
        rule.waitForIdle()
        rule.onNodeWithTag(SettingsTags.SCREEN).assertIsDisplayed()

        // FRI-05: Wartezeit erhöhen → sofort ohne Reibungstor
        rule.onNodeWithTag(SettingsTags.WAIT_INCREASE).performClick()
        rule.waitForIdle()
        assertEquals(120, settingsRepo.state.value.frictionWaitSeconds)
        assertNull(coordinator.pending.value)
        rule.onNodeWithTag(FrictionTags.DESCRIPTION).assertDoesNotExist()
        rule.onNodeWithTag(SettingsTags.WAIT_VALUE).assertTextContains("2 min", substring = true)

        // FRI-04: Wartezeit verringern → Reibungstor erscheint; Abbrechen lässt Wert unverändert
        rule.onNodeWithTag(SettingsTags.WAIT_DECREASE).performClick()
        rule.waitForIdle()
        rule.onNodeWithTag(FrictionTags.DESCRIPTION).assertIsDisplayed()
        rule.onNodeWithTag(FrictionTags.CANCEL).performClick()
        rule.waitForIdle()
        assertEquals(120, settingsRepo.state.value.frictionWaitSeconds)

        // FRI-04: Mindestzeichenzahl ändern → Reibungstor erscheint
        rule.onNodeWithTag(SettingsTags.LIST).performScrollToNode(hasTestTag(SettingsTags.MIN_CHARS_INCREASE))
        rule.onNodeWithTag(SettingsTags.MIN_CHARS_INCREASE).performClick()
        rule.waitForIdle()
        rule.onNodeWithTag(FrictionTags.DESCRIPTION).assertIsDisplayed()
        rule.onNodeWithTag(FrictionTags.CANCEL).performClick()
        rule.waitForIdle()
        assertEquals(120, settingsRepo.state.value.minJustificationChars)

        // FRI-04: Freigabefenster ändern → Reibungstor erscheint
        rule.onNodeWithTag(SettingsTags.LIST).performScrollToNode(hasTestTag(SettingsTags.UNLOCK_WINDOW_DECREASE))
        rule.onNodeWithTag(SettingsTags.UNLOCK_WINDOW_DECREASE).performClick()
        rule.waitForIdle()
        rule.onNodeWithTag(FrictionTags.DESCRIPTION).assertIsDisplayed()
        rule.onNodeWithTag(FrictionTags.CANCEL).performClick()
        rule.waitForIdle()
        assertEquals(300, settingsRepo.state.value.unlockWindowSeconds)

        // Vorwarnung umschalten → kein Tor nötig
        rule.onNodeWithTag(SettingsTags.LIST).performScrollToNode(hasTestTag(SettingsTags.WARNINGS_ROW))
        rule.onNodeWithTag(SettingsTags.WARNINGS_ROW).performClick()
        rule.waitForIdle()
        assertFalse(settingsRepo.state.value.warningsEnabled)
        rule.onNodeWithTag(FrictionTags.DESCRIPTION).assertDoesNotExist()
    }

    @Test
    fun `Alle Daten loeschen leert Plaene, Einstellungen und Flags ohne Reibungstor`() {
        val clock = FakeClock()
        val plan = Plan(
            id = PlanId(1),
            name = "Social",
            enabled = true,
            apps = setOf(PackageName("com.example.insta")),
            windowMode = WindowMode.FIXED,
            windowLengthSeconds = 3600,
            quotaSeconds = 300,
            activePeriods = emptyList(),
        )
        val plans = FakePlanRepository(listOf(plan))
        val settingsRepo = FakeSettingsRepository(Settings(frictionWaitSeconds = 240))
        val flags = FakeAppFlagsRepository(AppFlags(onboardingCompleted = true, batteryHintDismissed = true))
        val gate = TimedFrictionGate(clock) { 300 }
        val coordinator = FrictionCoordinator()
        var wipedCalls = 0

        rule.setContent {
            StundentaktAppRoot(
                clock = clock,
                planRepository = plans,
                gatedPlanRepository = GatedPlanRepository(plans, gate),
                usageRepository = FakeUsageRepository(),
                settingsRepository = settingsRepo,
                gatedSettingsRepository = GatedSettingsRepository(settingsRepo, gate),
                appFlagsRepository = flags,
                enforcementStatusFlow = MutableStateFlow(EnforcementStatus(true, true, true)),
                frictionCoordinator = coordinator,
                frictionGate = gate,
                appCatalog = FakeAppCatalog(),
                onWipeAllData = {
                    wipedCalls++
                    plans.state.value = emptyMap()
                    settingsRepo.state.value = Settings()
                    flags.reset()
                },
                appVersion = "0.1.0",
            )
        }
        rule.waitForIdle()

        rule.onNodeWithTag(OverviewTags.SETTINGS_BUTTON).performClick()
        rule.waitForIdle()

        rule.onNodeWithTag(SettingsTags.LIST).performScrollToNode(hasTestTag(SettingsTags.VERSION_VALUE))
        rule.onNodeWithTag(SettingsTags.VERSION_VALUE).assertTextContains("0.1.0")

        rule.onNodeWithTag(SettingsTags.LIST).performScrollToNode(hasTestTag(SettingsTags.WIPE_ALL))
        rule.onNodeWithTag(SettingsTags.WIPE_ALL).performClick()
        rule.waitForIdle()

        rule.onNodeWithTag(SettingsTags.WIPE_CONFIRM_DIALOG).assertIsDisplayed()
        rule.onNodeWithTag(SettingsTags.WIPE_CONFIRM_BUTTON).performClick()
        rule.waitForIdle()

        assertEquals(1, wipedCalls)
        assertNull(coordinator.pending.value)
        assertTrue(plans.state.value.isEmpty())
        assertEquals(Settings(), settingsRepo.state.value)
        assertFalse(flags.state.value.onboardingCompleted)
        assertFalse(flags.state.value.batteryHintDismissed)
        rule.onNodeWithTag(OnboardingTags.SCREEN).assertIsDisplayed()
    }

    @Test
    fun `200 Prozent Schriftgroesse in den Einstellungen bleibt bedienbar`() {
        rule.setContent {
            val base = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(base.density, fontScale = 2.0f)) {
                MaterialTheme {
                    SettingsScreen(
                        settings = Settings(),
                        enforcementStatus = EnforcementStatus(true, true, true),
                        appVersion = "0.1.0",
                        onBack = {},
                        onFrictionWaitChange = {},
                        onMinJustificationCharsChange = {},
                        onUnlockWindowChange = {},
                        onWarningsEnabledChange = {},
                        onOpenAccessibilitySettings = {},
                        onOpenOverlaySettings = {},
                        onReplayOnboarding = {},
                        onOpenPrivacy = {},
                        onWipeAllData = {},
                    )
                }
            }
        }
        rule.waitForIdle()

        assertTrue(rule.onNodeWithTag(SettingsTags.BACK).getUnclippedBoundsInRoot().height >= 48.dp)
        assertTrue(rule.onNodeWithTag(SettingsTags.WAIT_INCREASE).getUnclippedBoundsInRoot().height >= 48.dp)
        assertTrue(rule.onNodeWithTag(SettingsTags.WAIT_DECREASE).getUnclippedBoundsInRoot().height >= 48.dp)
    }
}
