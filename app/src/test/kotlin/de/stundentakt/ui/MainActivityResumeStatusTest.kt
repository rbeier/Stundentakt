package de.stundentakt.ui

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.stundentakt.AppContainer
import de.stundentakt.StundentaktApp
import de.stundentakt.data.AppFlags
import de.stundentakt.data.AppFlagsRepository
import de.stundentakt.data.PlanRepository
import de.stundentakt.data.SettingsRepository
import de.stundentakt.data.UsageRepository
import de.stundentakt.domain.Clock
import de.stundentakt.domain.FakeClock
import de.stundentakt.system.EnforcementStatusMonitor
import de.stundentakt.ui.friction.FrictionCoordinator
import de.stundentakt.ui.friction.GatedPlanRepository
import de.stundentakt.ui.friction.TimedFrictionGate
import de.stundentakt.ui.overview.StatusBannerTags
import kotlinx.coroutines.CoroutineScope
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.annotation.Config

/**
 * ONB-04, ENF-06: Rückkehr aus den Systemeinstellungen (`onResume`) aktualisiert den
 * `EnforcementStatus` ohne Neustart der App.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], qualifiers = "de-w411dp-h915dp", application = MainActivityResumeStatusTest.TestApp::class)
class MainActivityResumeStatusTest {
    @get:Rule
    val rule = createEmptyComposeRule()

    class TestApp : StundentaktApp() {
        override fun createContainer(scope: CoroutineScope): AppContainer = TestContainer(this, scope)
    }

    class TestContainer(context: Context, scope: CoroutineScope) : AppContainer(context, scope) {
        var serviceEnabledInSystem = false
        var overlayGrantedInSystem = false

        override val clock: Clock = FakeClock()
        override val planRepository: PlanRepository = FakePlanRepository()
        override val usageRepository: UsageRepository = FakeUsageRepository()
        override val settingsRepository: SettingsRepository = FakeSettingsRepository()
        override val appFlagsRepository: AppFlagsRepository = FakeAppFlagsRepository(AppFlags(onboardingCompleted = true))
        override val frictionGate: TimedFrictionGate = TimedFrictionGate(clock) { 300 }
        override val frictionCoordinator: FrictionCoordinator = FrictionCoordinator()
        override val gatedPlanRepository: PlanRepository = GatedPlanRepository(planRepository, frictionGate)
        override val statusMonitor: EnforcementStatusMonitor = EnforcementStatusMonitor(
            serviceEnabledProbe = { serviceEnabledInSystem },
            overlayGrantedProbe = { overlayGrantedInSystem },
        )
    }

    @Test
    fun `onResume aktualisiert fehlende Overlay- und Bedienungshilfen-Berechtigung ohne Neustart`() {
        val app = ApplicationProvider.getApplicationContext<TestApp>()
        val container = app.container as TestContainer
        container.serviceEnabledInSystem = false
        container.overlayGrantedInSystem = false

        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        try {
            rule.waitForIdle()
            rule.onNodeWithTag(StatusBannerTags.ACCESSIBILITY_WARNING).assertIsDisplayed()
            rule.onNodeWithTag(StatusBannerTags.OVERLAY_WARNING).assertIsDisplayed()

            // Nutzer wechselt in die Systemeinstellungen und erteilt Overlay-Berechtigung
            controller.pause()
            container.overlayGrantedInSystem = true
            controller.resume()
            rule.waitForIdle()

            rule.onNodeWithTag(StatusBannerTags.OVERLAY_WARNING).assertDoesNotExist()
            rule.onNodeWithTag(StatusBannerTags.ACCESSIBILITY_WARNING).assertIsDisplayed()
        } finally {
            controller.pause().stop().destroy()
        }
    }
}
