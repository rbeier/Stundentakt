package de.stundentakt.ui.editor

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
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
import androidx.compose.ui.unit.width
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.stundentakt.data.Settings
import de.stundentakt.domain.ActivePeriod
import de.stundentakt.domain.FakeClock
import de.stundentakt.domain.PackageName
import de.stundentakt.domain.Plan
import de.stundentakt.domain.PlanId
import de.stundentakt.domain.WindowMode
import de.stundentakt.ui.FakeAppCatalog
import de.stundentakt.ui.FakePlanRepository
import de.stundentakt.ui.apps.InstalledAppInfo
import de.stundentakt.ui.format.ActivePeriodPreset
import de.stundentakt.ui.friction.FrictionCoordinator
import de.stundentakt.ui.friction.FrictionGateHost
import de.stundentakt.ui.friction.FrictionTags
import de.stundentakt.ui.friction.GatedPlanRepository
import de.stundentakt.ui.friction.TimedFrictionGate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], qualifiers = "de-w411dp-h915dp")
class EditorScreenTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val clock = FakeClock()
    private val gate = TimedFrictionGate(clock) { 300 }
    private val coordinator = FrictionCoordinator()
    private val insta = PackageName("com.example.insta")
    private val tiktok = PackageName("com.example.tiktok")
    private val uninstalled = PackageName("com.example.removed")

    private val catalog = FakeAppCatalog(
        listOf(
            InstalledAppInfo(insta, "Instagram"),
            InstalledAppInfo(tiktok, "TikTok"),
        ),
    )

    private fun createViewModel(initialPlans: List<Plan> = emptyList()): Pair<EditorViewModel, FakePlanRepository> {
        val repo = FakePlanRepository(initialPlans)
        val gated = GatedPlanRepository(repo, gate)
        val context = ApplicationProvider.getApplicationContext<Context>()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        val vm = EditorViewModel(
            planRepository = repo,
            gatedPlanRepository = gated,
            appCatalog = catalog,
            frictionCoordinator = coordinator,
            frictionGate = gate,
            resources = context.resources,
            scope = scope,
        )
        return vm to repo
    }

    private fun showEditor(vm: EditorViewModel, withFrictionHost: Boolean = false, onSaved: () -> Unit = {}) {
        rule.setContent {
            MaterialTheme {
                val state by vm.uiState.collectAsState()
                val content = @androidx.compose.runtime.Composable {
                    EditorScreen(
                        state = state,
                        frictionGate = gate,
                        onBack = {},
                        onNameChange = vm::setName,
                        onOpenAppPicker = {},
                        onRemoveApp = vm::removeApp,
                        onWindowModeChange = vm::setWindowMode,
                        onWindowLengthChange = vm::setWindowLength,
                        onQuotaMinutesChange = vm::setQuotaMinutes,
                        onPresetSelected = vm::selectPreset,
                        onAddCustomPeriod = vm::addCustomPeriod,
                        onRemovePeriod = vm::removePeriodAt,
                        onTogglePeriodDay = vm::togglePeriodDay,
                        onUpdatePeriodTimes = vm::updatePeriodTimes,
                        onSave = { vm.save { onSaved() } },
                        onDelete = { vm.delete(onSaved) },
                    )
                }
                if (withFrictionHost) {
                    FrictionGateHost(coordinator, gate, clock, Settings()) { content() }
                } else {
                    content()
                }
            }
        }
        rule.waitForIdle()
    }

    @Test
    fun `Plan ohne App laesst sich nicht speichern`() {
        val (vm, repo) = createViewModel()
        vm.openNew()
        showEditor(vm)

        rule.onNodeWithTag(EditorTags.APPS_ERROR).assertIsDisplayed()
        rule.onNodeWithTag(EditorTags.SAVE).assertIsNotEnabled()
        assertEquals(0, repo.writes)
    }

    @Test
    fun `Kontingent groesser als Fensterlaenge wird verhindert`() {
        val (vm, _) = createViewModel()
        vm.openNew()
        vm.toggleApp(insta)
        vm.setWindowLength(3600) // 60 min
        vm.setQuotaMinutes(45)
        assertEquals(45 * 60, vm.uiState.value.draft.quotaSeconds)

        // Fenster auf 30 min verkleinern → Kontingent muss auf 30 min geklemmt werden
        vm.setWindowLength(1800)
        assertEquals(30 * 60, vm.uiState.value.draft.quotaSeconds)

        // Direkter Versuch > Fensterlänge wird ebenfalls geklemmt
        vm.setQuotaMinutes(120)
        assertEquals(30 * 60, vm.uiState.value.draft.quotaSeconds)
    }

    @Test
    fun `Kontingent 0 wird als gesperrt angezeigt`() {
        val (vm, _) = createViewModel()
        vm.openNew()
        vm.toggleApp(insta)
        vm.setQuotaMinutes(0)
        showEditor(vm)

        rule.onNodeWithTag(EditorTags.QUOTA_VALUE).performScrollTo().assertTextEquals("gesperrt")
        rule.onNodeWithTag(EditorTags.SUMMARY).assertTextContains("gesperrt", substring = true)
    }

    @Test
    fun `Geltungszeit-Chips setzen Vorlagen und Benutzerdefiniert klappt auf`() {
        val (vm, _) = createViewModel()
        vm.openNew()
        vm.toggleApp(insta)
        showEditor(vm)

        // Vorgabe: Immer, Benutzerdefiniert eingeklappt
        assertTrue(vm.uiState.value.draft.activePeriods.isEmpty())
        rule.onNodeWithTag(EditorTags.CUSTOM_SECTION).assertDoesNotExist()
        rule.onNodeWithTag(EditorTags.SUMMARY).assertTextContains("gilt immer", substring = true)

        // Nachts → über Mitternacht
        rule.onNodeWithTag(EditorTags.preset(ActivePeriodPreset.NIGHTLY)).performScrollTo().performClick()
        rule.waitForIdle()
        assertEquals(ActivePeriodPreset.NIGHTLY.toActivePeriods(), vm.uiState.value.draft.activePeriods)
        rule.onNodeWithTag(EditorTags.CUSTOM_SECTION).assertDoesNotExist()
        rule.onNodeWithTag(EditorTags.SUMMARY).assertTextContains("über Mitternacht", substring = true)

        // Benutzerdefiniert → klappt auf, Zeitraum hinzufügen möglich
        rule.onNodeWithTag(EditorTags.preset(ActivePeriodPreset.CUSTOM)).performScrollTo().performClick()
        rule.waitForIdle()
        rule.onNodeWithTag(EditorTags.CUSTOM_SECTION).performScrollTo().assertIsDisplayed()
        assertEquals(1, vm.uiState.value.draft.activePeriods.size)

        rule.onNodeWithTag(EditorTags.ADD_PERIOD).performScrollTo().performClick()
        rule.waitForIdle()
        assertEquals(2, vm.uiState.value.draft.activePeriods.size)
    }

    @Test
    fun `Speichern eines neuen Plans ruft kein Reibungstor auf und nutzt erste App als Namen`() {
        val (vm, repo) = createViewModel()
        vm.openNew()
        vm.toggleApp(insta)
        vm.toggleApp(tiktok)
        var saved = false
        showEditor(vm, withFrictionHost = true, onSaved = { saved = true })

        rule.onNodeWithTag(EditorTags.SAVE).assertIsEnabled().performClick()
        rule.waitForIdle()

        assertNull("Neuer Plan darf kein Tor öffnen", coordinator.pending.value)
        rule.onNodeWithTag(FrictionTags.DESCRIPTION).assertDoesNotExist()
        assertTrue(saved)
        assertEquals(1, repo.writes)
        assertEquals("Instagram", runBlocking { repo.plan(PlanId(1))?.name })
    }

    @Test
    fun `Speichern eines bestehenden Plans ruft Reibungstor auf und Abbruch erhaelt Entwurf`() {
        val existing = Plan(
            id = PlanId(5),
            name = "Social Media",
            enabled = true,
            apps = setOf(insta),
            windowMode = WindowMode.FIXED,
            windowLengthSeconds = 3600,
            quotaSeconds = 300,
            activePeriods = emptyList(),
        )
        val (vm, repo) = createViewModel(listOf(existing))
        vm.openExisting(PlanId(5))
        showEditor(vm, withFrictionHost = true)

        vm.setName("Geaenderter Name")
        rule.waitForIdle()
        rule.onNodeWithTag(EditorTags.SAVE).performClick()
        rule.waitForIdle()

        rule.onNodeWithTag(FrictionTags.DESCRIPTION).assertIsDisplayed()
        assertEquals("Social Media", runBlocking { repo.plan(PlanId(5))?.name })

        // Abbrechen lässt Entwurf unverändert (FRI-34)
        rule.onNodeWithTag(FrictionTags.CANCEL).performClick()
        rule.waitForIdle()
        assertEquals("Geaenderter Name", vm.uiState.value.draft.name)
        assertFalse(gate.isUnlocked(PlanId(5)))
        assertEquals(0, repo.writes)
    }

    @Test
    fun `deinstallierte App bleibt im Plan und wird ausgegraut markiert`() {
        val existing = Plan(
            id = PlanId(9),
            name = "Alt",
            enabled = true,
            apps = setOf(insta, uninstalled),
            windowMode = WindowMode.FIXED,
            windowLengthSeconds = 3600,
            quotaSeconds = 300,
            activePeriods = listOf(ActivePeriod(ActivePeriodPreset.WEEKDAYS_SET, 8 * 60, 18 * 60)),
        )
        val (vm, _) = createViewModel(listOf(existing))
        vm.openExisting(PlanId(9))
        showEditor(vm)

        assertTrue(uninstalled in vm.uiState.value.draft.apps)
        rule.onNodeWithTag(EditorTags.appChip(uninstalled.value))
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("deinstalliert", substring = true)
    }

    @Test
    fun `200 Prozent Schriftgroesse und TalkBack-Beschriftungen im Editor`() {
        val (vm, _) = createViewModel()
        vm.openNew()
        vm.toggleApp(insta)

        rule.setContent {
            val base = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(base.density, fontScale = 2.0f)) {
                MaterialTheme {
                    val state by vm.uiState.collectAsState()
                    EditorScreen(
                        state = state,
                        frictionGate = gate,
                        onBack = {},
                        onNameChange = vm::setName,
                        onOpenAppPicker = {},
                        onRemoveApp = vm::removeApp,
                        onWindowModeChange = vm::setWindowMode,
                        onWindowLengthChange = vm::setWindowLength,
                        onQuotaMinutesChange = vm::setQuotaMinutes,
                        onPresetSelected = vm::selectPreset,
                        onAddCustomPeriod = vm::addCustomPeriod,
                        onRemovePeriod = vm::removePeriodAt,
                        onTogglePeriodDay = vm::togglePeriodDay,
                        onUpdatePeriodTimes = vm::updatePeriodTimes,
                        onSave = {},
                        onDelete = {},
                    )
                }
            }
        }
        rule.waitForIdle()

        val back = rule.onNodeWithTag(EditorTags.BACK).assertIsDisplayed()
        assertTrue(back.getUnclippedBoundsInRoot().width >= 48.dp)
        assertTrue(back.getUnclippedBoundsInRoot().height >= 48.dp)
        assertNotNull(back.fetchSemanticsNode().config[SemanticsProperties.ContentDescription])

        val save = rule.onNodeWithTag(EditorTags.SAVE).assertIsDisplayed()
        assertTrue(save.getUnclippedBoundsInRoot().height >= 48.dp)

        val sliderContainer = rule.onNodeWithTag(EditorTags.QUOTA_SLIDER_CONTAINER).performScrollTo().assertIsDisplayed()
        assertTrue(sliderContainer.getUnclippedBoundsInRoot().height >= 48.dp)
        val slider = rule.onNodeWithTag(EditorTags.QUOTA_SLIDER).assertIsDisplayed()
        assertNotNull(slider.fetchSemanticsNode().config[SemanticsProperties.ContentDescription])
    }
}
