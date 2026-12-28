package de.stundentakt.ui.overview

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.stundentakt.domain.ActivePeriod
import de.stundentakt.domain.DefaultQuotaCalculator
import de.stundentakt.domain.FakeClock
import de.stundentakt.domain.PackageName
import de.stundentakt.domain.Plan
import de.stundentakt.domain.PlanId
import de.stundentakt.domain.UsageSegment
import de.stundentakt.domain.WindowMode
import de.stundentakt.ui.FakeAppCatalog
import de.stundentakt.ui.FakePlanRepository
import de.stundentakt.ui.FakeUsageRepository
import de.stundentakt.ui.apps.InstalledAppInfo
import de.stundentakt.ui.format.ActivePeriodPreset
import de.stundentakt.ui.friction.FrictionCoordinator
import de.stundentakt.ui.friction.GatedPlanRepository
import de.stundentakt.ui.friction.TimedFrictionGate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.DayOfWeek

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], qualifiers = "de-w411dp-h915dp")
class OverviewScreenTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val zone = ZoneId.of("Europe/Berlin")
    // Samstag 2026-12-19 10:15 Berlin
    private val baseWallMillis = ZonedDateTime.of(2026, 12, 19, 10, 15, 0, 0, zone).toInstant().toEpochMilli()
    private val clock = FakeClock(wall = baseWallMillis, mono = 1_000_000L, zone = zone)
    private val gate = TimedFrictionGate(clock) { 300 }
    private val coordinator = FrictionCoordinator()
    private val appCatalog = FakeAppCatalog(
        listOf(
            InstalledAppInfo(PackageName("com.example.insta"), "Instagram"),
            InstalledAppInfo(PackageName("com.example.tiktok"), "TikTok"),
        ),
    )

    private fun createViewModel(
        plans: List<Plan>,
        segments: MutableList<UsageSegment> = mutableListOf(),
    ): Triple<OverviewViewModel, FakePlanRepository, GatedPlanRepository> {
        val repo = FakePlanRepository(plans)
        val gated = GatedPlanRepository(repo, gate)
        val usage = FakeUsageRepository(segments)
        val context = ApplicationProvider.getApplicationContext<Context>()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        val vm = OverviewViewModel(
            planRepository = repo,
            gatedPlanRepository = gated,
            usageRepository = usage,
            quotaCalculator = DefaultQuotaCalculator(clock),
            clock = clock,
            appCatalog = appCatalog,
            frictionCoordinator = coordinator,
            resources = context.resources,
            scope = scope,
        )
        runBlocking { vm.refresh() }
        return Triple(vm, repo, gated)
    }

    @Test
    fun `zeigt Restzeit, erschoepft, pausiert und gilt ab korrekt`() {
        val activePlan = Plan(
            id = PlanId(1),
            name = "Social Media",
            enabled = true,
            apps = setOf(PackageName("com.example.insta")),
            windowMode = WindowMode.FIXED,
            windowLengthSeconds = 3600,
            quotaSeconds = 300,
            activePeriods = emptyList(),
        )
        val exhaustedPlan = Plan(
            id = PlanId(2),
            name = "Videos",
            enabled = true,
            apps = setOf(PackageName("com.example.tiktok")),
            windowMode = WindowMode.FIXED,
            windowLengthSeconds = 3600,
            quotaSeconds = 300,
            activePeriods = emptyList(),
        )
        val pausedPlan = Plan(
            id = PlanId(3),
            name = "Nachrichten",
            enabled = false,
            apps = setOf(PackageName("com.example.insta")),
            windowMode = WindowMode.FIXED,
            windowLengthSeconds = 3600,
            quotaSeconds = 600,
            activePeriods = emptyList(),
        )
        val inactivePeriodPlan = Plan(
            id = PlanId(4),
            name = "Arbeit",
            enabled = true,
            apps = setOf(PackageName("com.example.tiktok")),
            windowMode = WindowMode.FIXED,
            windowLengthSeconds = 3600,
            quotaSeconds = 300,
            activePeriods = listOf(ActivePeriod(ActivePeriodPreset.WEEKDAYS_SET, 7 * 60, 20 * 60)),
        )
        val segments = mutableListOf(
            // Plan 1: 2 Min verbraucht → 3 Min übrig
            UsageSegment(
                planId = PlanId(1),
                startWallMillis = baseWallMillis - 120_000L,
                endWallMillis = baseWallMillis,
                startMonotonicMillis = clock.monotonicMillis() - 120_000L,
                endMonotonicMillis = clock.monotonicMillis(),
                bootId = clock.bootId(),
            ),
            // Plan 2: 5 Min verbraucht → erschöpft
            UsageSegment(
                planId = PlanId(2),
                startWallMillis = baseWallMillis - 300_000L,
                endWallMillis = baseWallMillis,
                startMonotonicMillis = clock.monotonicMillis() - 300_000L,
                endMonotonicMillis = clock.monotonicMillis(),
                bootId = clock.bootId(),
            ),
        )
        val (vm, _, _) = createViewModel(listOf(activePlan, exhaustedPlan, pausedPlan, inactivePeriodPlan), segments)

        rule.setContent {
            MaterialTheme {
                val state by vm.uiState.collectAsState()
                OverviewScreen(
                    state = state,
                    zone = zone,
                    onAddPlan = {},
                    onEditPlan = {},
                    onToggleEnabled = {},
                    onDeletePlan = {},
                )
            }

        }
        rule.waitForIdle()

        // Aktiv mit Restzeit + Reset
        rule.onNodeWithTag(OverviewTags.planStatus(1), useUnmergedTree = true).assertTextContains("3 min übrig", substring = true)
        rule.onNodeWithTag(OverviewTags.planReset(1), useUnmergedTree = true).assertTextContains("11:00", substring = true)

        // Erschöpft
        rule.onNodeWithTag(OverviewTags.planStatus(2), useUnmergedTree = true).assertTextContains("Kontingent erschöpft", substring = true)
        rule.onNodeWithTag(OverviewTags.planReset(2), useUnmergedTree = true).assertTextContains("wieder ab 11:00", substring = true)

        // Pausiert
        rule.onNodeWithTag(OverviewTags.LIST).performScrollToNode(hasTestTag(OverviewTags.planCard(3)))
        val paused = rule.onNodeWithTag(OverviewTags.planCard(3), useUnmergedTree = true).assertIsDisplayed()
        assertEquals("Pausiert", paused.fetchSemanticsNode().config.getOrNull(SemanticsProperties.StateDescription))

        // Außerhalb der Geltungszeit (heute ist Samstag → gilt ab Mo 07:00)
        rule.onNodeWithTag(OverviewTags.LIST).performScrollToNode(hasTestTag(OverviewTags.planCard(4)))
        rule.onNodeWithTag(OverviewTags.planStatus(4), useUnmergedTree = true).assertTextContains("gilt ab Mo 07:00", substring = true)
    }

    @Test
    fun `gruppiert stabil nach Geltung und verwechselt unbekannten Beginn nicht mit pausiert`() {
        val base = Plan(
            id = PlanId(1), name = "Jetzt eins", enabled = true,
            apps = setOf(PackageName("com.example.insta")), windowMode = WindowMode.FIXED,
            windowLengthSeconds = 3600, quotaSeconds = 300, activePeriods = emptyList(),
        )
        val later = base.copy(id = PlanId(2), name = "Arbeit", activePeriods = listOf(
            ActivePeriod(ActivePeriodPreset.WEEKDAYS_SET, 7 * 60, 20 * 60),
        ))
        val paused = base.copy(id = PlanId(3), name = "Pausiert eins", enabled = false)
        val blocked = base.copy(id = PlanId(4), name = "Gesperrt jetzt", quotaSeconds = 0)
        val (vm, _, _) = createViewModel(listOf(paused, later, base, blocked))
        val state = vm.uiState.value.copy(items = vm.uiState.value.items.map {
            if (it.plan.id == later.id) it.copy(nextApplicableAtWallMillis = null) else it
        })

        rule.setContent {
            MaterialTheme {
                OverviewScreen(state, zone, {}, {}, {}, {})
            }
        }

        rule.onNodeWithText("Jetzt").assertIsDisplayed()
        rule.onNodeWithText("Später").assertExists()
        rule.onNodeWithText("Pausiert").assertExists()
        rule.onNodeWithTag(OverviewTags.planStatus(4), useUnmergedTree = true)
            .assertTextContains("Gesperrt")
        rule.onNodeWithTag(OverviewTags.planReset(4), useUnmergedTree = true)
            .assertTextContains("Während der Geltungszeit gesperrt")
        listOf(1L, 2L, 3L, 4L).forEach {
            rule.onAllNodesWithTag(OverviewTags.planCard(it), useUnmergedTree = true).assertCountEquals(1)
        }
        val first = rule.onNodeWithTag(OverviewTags.planCard(1), useUnmergedTree = true)
            .getUnclippedBoundsInRoot().top
        val second = rule.onNodeWithTag(OverviewTags.planCard(4), useUnmergedTree = true)
            .getUnclippedBoundsInRoot().top
        assertTrue(first < second)
        rule.onNodeWithTag(OverviewTags.LIST).performScrollToNode(hasTestTag(OverviewTags.planCard(2)))
        rule.onNodeWithTag(OverviewTags.planStatus(2), useUnmergedTree = true)
            .assertTextContains("Außerhalb der Geltungszeit")
    }

    @Test
    fun `wechselnde Geltungszeit verschiebt Plan live und entfernt leere Gruppen`() {
        val plan = Plan(
            id = PlanId(1), name = "Arbeit", enabled = true,
            apps = setOf(PackageName("com.example.insta")), windowMode = WindowMode.FIXED,
            windowLengthSeconds = 3600, quotaSeconds = 300,
            activePeriods = listOf(ActivePeriod(setOf(DayOfWeek.SATURDAY), 10 * 60 + 16, 20 * 60)),
        )
        val (vm, _, _) = createViewModel(listOf(plan))
        rule.setContent {
            MaterialTheme {
                val state by vm.uiState.collectAsState()
                OverviewScreen(state, zone, {}, {}, {}, {})
            }
        }
        rule.onNodeWithTag(OverviewTags.SECTION_LATER).assertIsDisplayed()
        rule.onNodeWithTag(OverviewTags.SECTION_NOW).assertDoesNotExist()
        rule.onNodeWithTag(OverviewTags.SECTION_PAUSED).assertDoesNotExist()
        rule.onNodeWithTag(OverviewTags.planStatus(1), useUnmergedTree = true)
            .assertTextContains("10:16", substring = true)

        rule.runOnIdle {
            clock.advanceMinutes(1)
            runBlocking { vm.refresh() }
        }

        rule.onNodeWithTag(OverviewTags.SECTION_LATER).assertDoesNotExist()
        rule.onNodeWithTag(OverviewTags.SECTION_NOW).assertIsDisplayed()
        rule.onNodeWithTag(OverviewTags.planStatus(1), useUnmergedTree = true)
            .assertTextContains("übrig", substring = true)
    }

    @Test
    fun `viele Apps bleiben bei grosser Schrift und mit Planaktionen erreichbar`() {
        val apps = (1..18).map { PackageName("com.example.app$it") }.toSet()
        val plan = Plan(
            id = PlanId(1), name = "Ein langer gut lesbarer Planname", enabled = true,
            apps = apps, windowMode = WindowMode.FIXED, windowLengthSeconds = 3600,
            quotaSeconds = 300, activePeriods = emptyList(),
        )
        val (vm, _, _) = createViewModel(listOf(plan))
        var edited: Plan? = null
        var toggled: Plan? = null
        rule.setContent {
            val base = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(base.density, fontScale = 2f)) {
                MaterialTheme {
                    val state by vm.uiState.collectAsState()
                    OverviewScreen(state, zone, {}, { edited = it }, { toggled = it }, {})
                }
            }
        }
        rule.onNodeWithContentDescription("com.example.app18 (deinstalliert)", useUnmergedTree = true)
            .assertExists()
        rule.onNodeWithText(plan.name, useUnmergedTree = true).assertExists()
        rule.onNodeWithTag(OverviewTags.planMenu(1)).performClick()
        rule.onNodeWithTag(OverviewTags.planPauseResume(1)).performClick()
        assertEquals(plan, toggled)
        rule.onNodeWithTag(OverviewTags.planCard(1)).performClick()
        assertEquals(plan, edited)
    }

    @Test
    @Config(qualifiers = "en-w411dp-h915dp")
    fun `englische Uebersicht benennt unbekannte Geltungszeit nicht als Pause`() {
        val plan = Plan(
            id = PlanId(1), name = "Work", enabled = true,
            apps = setOf(PackageName("com.example.insta")), windowMode = WindowMode.FIXED,
            windowLengthSeconds = 3600, quotaSeconds = 300,
            activePeriods = listOf(ActivePeriod(ActivePeriodPreset.WEEKDAYS_SET, 7 * 60, 20 * 60)),
        )
        val (vm, _, _) = createViewModel(listOf(plan))
        val state = vm.uiState.value.copy(items = vm.uiState.value.items.map {
            it.copy(nextApplicableAtWallMillis = null)
        })
        rule.setContent {
            MaterialTheme { OverviewScreen(state, zone, {}, {}, {}, {}) }
        }
        rule.onNodeWithText("My plans").assertIsDisplayed()
        rule.onNodeWithText("Later").assertIsDisplayed()
        rule.onNodeWithTag(OverviewTags.planStatus(1), useUnmergedTree = true)
            .assertTextContains("Outside active hours")
    }

    @Test
    fun `Leerzustand zeigt Hinweistext und direkten Einstieg`() {
        var added = 0
        rule.setContent {
            MaterialTheme {
                OverviewScreen(
                    state = OverviewUiState(items = emptyList(), loaded = true),
                    zone = zone,
                    onAddPlan = { added++ },
                    onEditPlan = {},
                    onToggleEnabled = {},
                    onDeletePlan = {},
                )
            }
        }
        rule.onNodeWithTag(OverviewTags.EMPTY_STATE).assertIsDisplayed()
        rule.onNodeWithTag(OverviewTags.EMPTY_ACTION).performClick()
        assertEquals(1, added)
    }

    @Test
    fun `Header-Slot und Nicht-durchgesetzt-Markierung fuer Plan 09 funktionieren`() {
        val plan = Plan(
            id = PlanId(1),
            name = "Test",
            enabled = true,
            apps = setOf(PackageName("com.example.insta")),
            windowMode = WindowMode.FIXED,
            windowLengthSeconds = 3600,
            quotaSeconds = 300,
            activePeriods = emptyList(),
        )
        val (vm, _, _) = createViewModel(listOf(plan))

        rule.setContent {
            MaterialTheme {
                val state by vm.uiState.collectAsState()
                OverviewScreen(
                    state = state,
                    zone = zone,
                    enforcementReady = false,
                    headerContent = { Text("WARNUNG") },
                    onAddPlan = {},
                    onEditPlan = {},
                    onToggleEnabled = {},
                    onDeletePlan = {},
                )
            }
        }
        rule.onNodeWithTag(OverviewTags.planNotEnforced(1), useUnmergedTree = true).assertIsDisplayed()
        rule.onNodeWithTag(OverviewTags.SETTINGS_BUTTON).assertIsDisplayed()
    }

    @Test
    fun `Pausieren und Loeschen laufen zwingend durch das Reibungstor`() {
        val plan = Plan(
            id = PlanId(1),
            name = "Social Media",
            enabled = true,
            apps = setOf(PackageName("com.example.insta")),
            windowMode = WindowMode.FIXED,
            windowLengthSeconds = 3600,
            quotaSeconds = 300,
            activePeriods = emptyList(),
        )
        val (vm, repo, _) = createViewModel(listOf(plan))

        vm.toggleEnabled(plan)
        assertNotNull("Pausieren muss Reibung auslösen", coordinator.pending.value)
        assertTrue(runBlocking { repo.plan(PlanId(1))!!.enabled })
        coordinator.onCancelled()
        assertTrue(coordinator.pending.value == null)

        vm.deletePlan(plan)
        assertNotNull("Löschen muss Reibung auslösen", coordinator.pending.value)
        assertNotNull(runBlocking { repo.plan(PlanId(1)) })
        coordinator.onCancelled()
    }

    @Test
    fun `200 Prozent Schriftgroesse und TalkBack-Beschriftungen in der Uebersicht`() {
        val plan = Plan(
            id = PlanId(1),
            name = "Social Media",
            enabled = true,
            apps = setOf(PackageName("com.example.insta")),
            windowMode = WindowMode.FIXED,
            windowLengthSeconds = 3600,
            quotaSeconds = 300,
            activePeriods = emptyList(),
        )
        val (vm, _, _) = createViewModel(listOf(plan))

        rule.setContent {
            val base = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(base.density, fontScale = 2.0f)) {
                MaterialTheme {
                    val state by vm.uiState.collectAsState()
                    OverviewScreen(
                        state = state,
                        zone = zone,
                        onAddPlan = {},
                        onEditPlan = {},
                        onToggleEnabled = {},
                        onDeletePlan = {},
                    )
                }
            }
        }
        rule.waitForIdle()

        val settings = rule.onNodeWithTag(OverviewTags.SETTINGS_BUTTON).assertIsDisplayed()
        assertTrue(settings.getUnclippedBoundsInRoot().width >= 48.dp)
        assertTrue(settings.getUnclippedBoundsInRoot().height >= 48.dp)
        assertNotNull(settings.fetchSemanticsNode().config.getOrNull(SemanticsProperties.ContentDescription))
        val title = rule.onNodeWithTag(OverviewTags.TITLE).assertIsDisplayed()
        assertTrue(title.getUnclippedBoundsInRoot().right <= settings.getUnclippedBoundsInRoot().left)

        val menu = rule.onNodeWithTag(OverviewTags.planMenu(1)).assertIsDisplayed()
        assertTrue(menu.getUnclippedBoundsInRoot().width >= 48.dp)
        assertTrue(menu.getUnclippedBoundsInRoot().height >= 48.dp)
        assertNotNull(menu.fetchSemanticsNode().config.getOrNull(SemanticsProperties.ContentDescription))

        val fab = rule.onNodeWithTag(OverviewTags.FAB_ADD).assertIsDisplayed()
        assertTrue(fab.getUnclippedBoundsInRoot().height >= 48.dp)
    }
}

private fun <T> androidx.compose.ui.semantics.SemanticsConfiguration.getOrNull(
    key: androidx.compose.ui.semantics.SemanticsPropertyKey<T>,
): T? = if (contains(key)) get(key) else null
