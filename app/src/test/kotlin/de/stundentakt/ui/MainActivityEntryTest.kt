package de.stundentakt.ui

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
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
import de.stundentakt.domain.PackageName
import de.stundentakt.domain.Plan
import de.stundentakt.domain.PlanId
import de.stundentakt.domain.WindowMode
import de.stundentakt.ui.friction.EditPlanEntry
import de.stundentakt.ui.friction.FrictionCoordinator
import de.stundentakt.ui.friction.FrictionTags
import de.stundentakt.ui.friction.GatedPlanRepository
import de.stundentakt.ui.friction.TimedFrictionGate
import de.stundentakt.ui.overview.OverviewTags
import kotlinx.coroutines.CoroutineScope
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * Testet den direkten Einsprung aus dem Blockier-Overlay (`EditPlanEntry`, FRI-07) in `MainActivity`.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], qualifiers = "de", application = MainActivityEntryTest.TestApp::class)
class MainActivityEntryTest {
    @get:Rule
    val rule = createEmptyComposeRule()

    class TestApp : StundentaktApp() {
        override fun createContainer(scope: CoroutineScope): AppContainer = TestContainer(this, scope)
    }

    class TestContainer(context: Context, scope: CoroutineScope) : AppContainer(context, scope) {
        override val clock: Clock = FakeClock()
        private val fakePlans = FakePlanRepository(
            listOf(
                Plan(
                    id = PlanId(42),
                    name = "Social Media",
                    enabled = true,
                    apps = setOf(PackageName("com.example.insta")),
                    windowMode = WindowMode.FIXED,
                    windowLengthSeconds = 3600,
                    quotaSeconds = 300,
                    activePeriods = emptyList(),
                ),
            ),
        )
        override val planRepository: PlanRepository = fakePlans
        override val usageRepository: UsageRepository = FakeUsageRepository()
        override val settingsRepository: SettingsRepository = FakeSettingsRepository()
        override val appFlagsRepository: AppFlagsRepository = FakeAppFlagsRepository(AppFlags(onboardingCompleted = true))
        override val frictionGate: TimedFrictionGate = TimedFrictionGate(clock) { 300 }
        override val frictionCoordinator: FrictionCoordinator = FrictionCoordinator()
        override val gatedPlanRepository: PlanRepository = GatedPlanRepository(fakePlans, frictionGate)
    }

    @Test
    fun `EditPlanEntry oeffnet Editor und startet sofort das Reibungstor`() {
        val app = ApplicationProvider.getApplicationContext<TestApp>()
        val container = app.container as TestContainer
        val intent = EditPlanEntry.intent(app, PlanId(42))

        ActivityScenario.launch<MainActivity>(intent).use {
            rule.waitForIdle()
            rule.onNodeWithTag(FrictionTags.DESCRIPTION)
                .assertIsDisplayed()
                .assertTextContains("Social Media", substring = true)

            // Abbrechen führt sauber zurück zur Übersicht ohne Freigabe
            rule.onNodeWithTag(FrictionTags.CANCEL).performClick()
            rule.waitForIdle()
            rule.onNodeWithTag(OverviewTags.SCREEN).assertIsDisplayed()
            assertFalse(container.frictionGate.isUnlocked(PlanId(42)))
        }
    }

    @Test
    fun `EditPlanEntry mit unbekannter Plan-ID kehrt sauber zur Uebersicht zurueck`() {
        val app = ApplicationProvider.getApplicationContext<TestApp>()
        val intent = EditPlanEntry.intent(app, PlanId(999))

        ActivityScenario.launch<MainActivity>(intent).use {
            rule.waitForIdle()
            rule.onNodeWithTag(FrictionTags.DESCRIPTION).assertDoesNotExist()
            rule.onNodeWithTag(OverviewTags.SCREEN).assertIsDisplayed()
        }
    }

    @Test(timeout = 15_000)
    fun `onNewIntent mit EditPlanEntry oeffnet Editor und startet Reibungstor`() {
        val app = ApplicationProvider.getApplicationContext<TestApp>()
        val container = app.container as TestContainer
        val newIntent = EditPlanEntry.intent(app, PlanId(42))

        val controller = org.robolectric.Robolectric.buildActivity(MainActivity::class.java).setup()
        try {
            rule.waitForIdle()
            rule.onNodeWithTag(OverviewTags.SCREEN).assertIsDisplayed()

            controller.newIntent(newIntent)
            rule.waitForIdle()
            rule.onNodeWithTag(FrictionTags.DESCRIPTION)
                .assertIsDisplayed()
                .assertTextContains("Social Media", substring = true)

            rule.onNodeWithTag(FrictionTags.CANCEL).performClick()
            rule.waitForIdle()
            rule.onNodeWithTag(OverviewTags.SCREEN).assertIsDisplayed()
            assertFalse(container.frictionGate.isUnlocked(PlanId(42)))
        } finally {
            controller.pause().stop().destroy()
        }
    }
}
