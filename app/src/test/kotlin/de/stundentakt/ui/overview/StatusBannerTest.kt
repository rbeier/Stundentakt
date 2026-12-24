package de.stundentakt.ui.overview

import androidx.activity.ComponentActivity
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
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
import de.stundentakt.ui.friction.FrictionCoordinator
import de.stundentakt.ui.friction.GatedPlanRepository
import de.stundentakt.ui.friction.TimedFrictionGate
import de.stundentakt.ui.onboarding.BatteryHintPolicy
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], qualifiers = "de-w411dp-h915dp")
class StatusBannerTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private fun samplePlan(id: Long, name: String) = Plan(
        id = PlanId(id),
        name = name,
        enabled = true,
        apps = setOf(PackageName("com.example.app$id")),
        windowMode = WindowMode.FIXED,
        windowLengthSeconds = 3600,
        quotaSeconds = 300,
        activePeriods = emptyList(),
    )

    @Test
    fun `BatteryHintPolicy erkennt aggressive Hersteller und ignoriert Google`() {
        assertTrue(BatteryHintPolicy.shouldShowHint("Xiaomi"))
        assertTrue(BatteryHintPolicy.shouldShowHint("samsung"))
        assertTrue(BatteryHintPolicy.shouldShowHint("OnePlus"))
        assertTrue(BatteryHintPolicy.shouldShowHint("Huawei"))
        assertTrue(BatteryHintPolicy.shouldShowHint("OPPO"))
        assertTrue(BatteryHintPolicy.shouldShowHint("realme"))
        assertTrue(BatteryHintPolicy.shouldShowHint("vivo"))
        assertTrue(BatteryHintPolicy.shouldShowHint("ASUS"))
        assertTrue(BatteryHintPolicy.shouldShowHint("HMD Global"))

        assertFalse(BatteryHintPolicy.shouldShowHint("Google"))
        assertFalse(BatteryHintPolicy.shouldShowHint(""))
    }

    @Test
    fun `Warnkarte erscheint bei fehlender Berechtigung und verschwindet bei Erteilung`() {
        val clock = FakeClock()
        val plans = FakePlanRepository(listOf(samplePlan(1, "Social"), samplePlan(2, "Video")))
        val gate = TimedFrictionGate(clock) { 300 }
        val flags = FakeAppFlagsRepository(AppFlags(onboardingCompleted = true))
        val status = MutableStateFlow(
            EnforcementStatus(serviceEnabled = false, serviceConnected = false, overlayPermissionGranted = false),
        )
        var accClicks = 0
        var overlayClicks = 0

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
                manufacturer = "Google",
                onOpenAccessibilitySettings = { accClicks++ },
                onOpenOverlaySettings = { overlayClicks++ },
            )
        }
        rule.waitForIdle()

        // Beide Warnkarten sichtbar und alle Pläne als "Nicht durchgesetzt" markiert (ONB-10, ONB-11)
        rule.onNodeWithTag(StatusBannerTags.ACCESSIBILITY_WARNING).assertIsDisplayed()
        rule.onNodeWithTag(StatusBannerTags.OVERLAY_WARNING).assertIsDisplayed()
        rule.onNodeWithTag(OverviewTags.planNotEnforced(1), useUnmergedTree = true).assertIsDisplayed()
        rule.onNodeWithTag(OverviewTags.planNotEnforced(2), useUnmergedTree = true).assertIsDisplayed()

        rule.onNodeWithTag(StatusBannerTags.ACCESSIBILITY_ACTION).performClick()
        rule.onNodeWithTag(StatusBannerTags.OVERLAY_ACTION).performClick()
        assertEquals(1, accClicks)
        assertEquals(1, overlayClicks)

        // Bedienungshilfen aktiviert + verbunden, Overlay fehlt noch
        status.value = EnforcementStatus(serviceEnabled = true, serviceConnected = true, overlayPermissionGranted = false)
        rule.waitForIdle()
        rule.onNodeWithTag(StatusBannerTags.ACCESSIBILITY_WARNING).assertDoesNotExist()
        rule.onNodeWithTag(StatusBannerTags.OVERLAY_WARNING).assertIsDisplayed()
        rule.onNodeWithTag(OverviewTags.planNotEnforced(1), useUnmergedTree = true).assertDoesNotExist()
        rule.onNodeWithTag(OverviewTags.planNotEnforced(2), useUnmergedTree = true).assertDoesNotExist()

        // Auch Overlay erteilt → alle Warnkarten weg
        status.value = EnforcementStatus(serviceEnabled = true, serviceConnected = true, overlayPermissionGranted = true)
        rule.waitForIdle()
        rule.onNodeWithTag(StatusBannerTags.ACCESSIBILITY_WARNING).assertDoesNotExist()
        rule.onNodeWithTag(StatusBannerTags.OVERLAY_WARNING).assertDoesNotExist()
    }

    @Test
    fun `Akku-Hinweis erscheint nur bei passenden Herstellern und bleibt nach Wegklicken ausgeblendet`() {
        val clock = FakeClock()
        val plans = FakePlanRepository(listOf(samplePlan(1, "Social")))
        val gate = TimedFrictionGate(clock) { 300 }
        val flags = FakeAppFlagsRepository(AppFlags(onboardingCompleted = true, batteryHintDismissed = false))
        val status = MutableStateFlow(
            EnforcementStatus(serviceEnabled = true, serviceConnected = true, overlayPermissionGranted = true),
        )
        var batteryClicks = 0

        rule.setContent {
            val unused by flags.state.collectAsState()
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
                manufacturer = "Xiaomi",
                onOpenBatterySettings = { batteryClicks++ },
            )
        }
        rule.waitForIdle()

        rule.onNodeWithTag(StatusBannerTags.BATTERY_HINT).assertIsDisplayed()
        rule.onNodeWithTag(StatusBannerTags.BATTERY_ACTION).performClick()
        assertEquals(1, batteryClicks)

        rule.onNodeWithTag(StatusBannerTags.BATTERY_DISMISS).performClick()
        rule.waitForIdle()
        assertTrue(flags.state.value.batteryHintDismissed)
        rule.onNodeWithTag(StatusBannerTags.BATTERY_HINT).assertDoesNotExist()
    }

    @Test
    fun `Alert erscheint wenn Dienst angehakt aber nicht verbunden ist und verschwindet nach Verbindung`() {
        val clock = FakeClock()
        val plans = FakePlanRepository(listOf(samplePlan(1, "Social")))
        val gate = TimedFrictionGate(clock) { 300 }
        val flags = FakeAppFlagsRepository(AppFlags(onboardingCompleted = true))
        val status = MutableStateFlow(
            EnforcementStatus(serviceEnabled = true, serviceConnected = false, overlayPermissionGranted = true),
        )
        var accClicks = 0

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
                manufacturer = "Google",
                onOpenAccessibilitySettings = { accClicks++ },
            )
        }
        rule.waitForIdle()

        rule.onNodeWithTag(StatusBannerTags.PERMISSION_REBIND_DIALOG).assertIsDisplayed()
        rule.onNodeWithTag(StatusBannerTags.PERMISSION_REBIND_CONFIRM).performClick()
        assertEquals(1, accClicks)

        // Wegklicken schließt den Dialog, Warnkarte bleibt bestehen
        rule.onNodeWithTag(StatusBannerTags.PERMISSION_REBIND_DISMISS).performClick()
        rule.waitForIdle()
        rule.onNodeWithTag(StatusBannerTags.PERMISSION_REBIND_DIALOG).assertDoesNotExist()
        rule.onNodeWithTag(StatusBannerTags.ACCESSIBILITY_WARNING).assertIsDisplayed()

        // Verbindung wiederhergestellt → Warnkarte weg; bei erneutem Abbruch erscheint der Alert wieder
        status.value = EnforcementStatus(serviceEnabled = true, serviceConnected = true, overlayPermissionGranted = true)
        rule.waitForIdle()
        rule.onNodeWithTag(StatusBannerTags.ACCESSIBILITY_WARNING).assertDoesNotExist()

        status.value = EnforcementStatus(serviceEnabled = true, serviceConnected = false, overlayPermissionGranted = true)
        rule.waitForIdle()
        rule.onNodeWithTag(StatusBannerTags.PERMISSION_REBIND_DIALOG).assertIsDisplayed()
    }
}
