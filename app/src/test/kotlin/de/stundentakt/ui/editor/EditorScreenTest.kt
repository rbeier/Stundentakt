package de.stundentakt.ui.editor

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.stundentakt.domain.ActivePeriod
import de.stundentakt.domain.FakeClock
import de.stundentakt.domain.PackageName
import de.stundentakt.domain.Plan
import de.stundentakt.domain.PlanId
import de.stundentakt.domain.PlanValidator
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
@Config(sdk = [35], qualifiers = "de-w412dp-h892dp")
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

    private fun showEditor(
        vm: EditorViewModel,
        withFrictionHost: Boolean = false,
        darkTheme: Boolean = false,
        fontScale: Float = 1.0f,
        maxWidth: Dp? = null,
        onOpenAppPicker: () -> Unit = {},
        onSaved: () -> Unit = {},
    ) {
        rule.setContent {
            val base = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(base.density, fontScale = fontScale)) {
                MaterialTheme(colorScheme = if (darkTheme) darkColorScheme() else lightColorScheme()) {
                    val state by vm.uiState.collectAsState()
                    val editor = @androidx.compose.runtime.Composable {
                        EditorScreen(
                            state = state,
                            frictionGate = gate,
                            onBack = {},
                            onNameChange = vm::setName,
                            onOpenAppPicker = onOpenAppPicker,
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
                    val host = @androidx.compose.runtime.Composable {
                        if (withFrictionHost) {
                            FrictionGateHost(coordinator, gate, clock) { editor() }
                        } else {
                            editor()
                        }
                    }
                    if (maxWidth != null) {
                        Box(Modifier.width(maxWidth).fillMaxHeight()) { host() }
                    } else {
                        host()
                    }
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

        rule.onNodeWithTag(EditorTags.APPS_ERROR, useUnmergedTree = true).assertIsDisplayed()
        rule.onNodeWithTag(EditorTags.SAVE).assertIsNotEnabled()
        rule.onNodeWithTag(EditorTags.DELETE).assertDoesNotExist()
        assertEquals(0, repo.writes)
    }

    @Test
    fun `Klickflaeche von Apps auswaehlen deckt gesamte Breite und Fehlerzeile ab`() {
        val (vm, _) = createViewModel()
        vm.openNew()
        var pickerOpened = 0
        showEditor(vm, onOpenAppPicker = { pickerOpened++ })

        val nameBounds = rule.onNodeWithTag(EditorTags.NAME_INPUT).getUnclippedBoundsInRoot()
        val appsBounds = rule.onNodeWithTag(EditorTags.APPS_BUTTON).getUnclippedBoundsInRoot()
        val errorBounds = rule.onNodeWithTag(EditorTags.APPS_ERROR, useUnmergedTree = true).getUnclippedBoundsInRoot()

        assertEquals(
            "Apps-Schaltfläche muss die gesamte Kartenbreite wie das Namensfeld ausfüllen",
            nameBounds.width,
            appsBounds.width,
        )
        assertTrue(
            "Fehlerhinweis muss innerhalb der Klickfläche von Apps auswählen liegen",
            errorBounds.bottom <= appsBounds.bottom,
        )

        // Tippen auf die Fehlerzeile sowie nahe linker/rechter Kante öffnet jeweils den Picker.
        rule.onNodeWithTag(EditorTags.APPS_ERROR, useUnmergedTree = true).performClick()
        rule.onNodeWithTag(EditorTags.APPS_BUTTON).performTouchInput {
            click(Offset(4f, centerY))
            click(Offset(width - 4f, centerY))
        }
        rule.waitForIdle()
        assertEquals(3, pickerOpened)
    }

    @Test
    fun `App-Zeile oeffnet App-Auswahl und leerer Name zeigt erste App als Platzhalter`() {
        val (vm, _) = createViewModel()
        vm.openNew()
        vm.toggleApp(insta)
        vm.toggleApp(tiktok)
        var pickerOpened = 0
        showEditor(vm, onOpenAppPicker = { pickerOpened++ })

        // Platzhalter zeigt erste App, ohne draft.name zu überschreiben.
        assertEquals("", vm.uiState.value.draft.name)
        rule.onNodeWithTag(EditorTags.NAME_INPUT).assertTextContains("Instagram", substring = true)

        // Ganze App-Zeile öffnet Picker statt Apps zu entfernen.
        rule.onNodeWithTag(EditorTags.APPS_BUTTON).assertIsDisplayed().performClick()
        rule.waitForIdle()
        assertEquals(1, pickerOpened)
        assertEquals(setOf(insta, tiktok), vm.uiState.value.draft.apps)
    }

    @Test
    fun `Zeitfenster-Auswahlblatt oeffnet, bricht ab und uebernimmt Auswahl`() {
        val (vm, _) = createViewModel()
        vm.openNew()
        vm.toggleApp(insta)
        showEditor(vm)

        // Standard: 1 Stunde
        rule.onNodeWithTag(EditorTags.WINDOW_LENGTH_VALUE, useUnmergedTree = true)
            .assertTextEquals("1 Stunde")

        // Öffnen → alle 9 erlaubten Fensterlängen vorhanden, 1 Stunde markiert
        rule.onNodeWithTag(EditorTags.WINDOW_LENGTH_ROW).performScrollTo().performClick()
        rule.waitForIdle()
        rule.onNodeWithTag(EditorTags.WINDOW_SHEET).assertIsDisplayed()
        rule.onNodeWithTag(EditorTags.windowLength(3600)).assertIsSelected()
        PlanValidator.ALLOWED_WINDOW_LENGTHS_SECONDS.forEach { seconds ->
            rule.onNodeWithTag(EditorTags.windowLength(seconds)).assertExists()
        }

        // Abbruch ändert nichts
        rule.onNodeWithTag(EditorTags.WINDOW_SHEET_CANCEL).performClick()
        rule.waitForIdle()
        rule.onNodeWithTag(EditorTags.WINDOW_SHEET).assertDoesNotExist()
        assertEquals(3600, vm.uiState.value.draft.windowLengthSeconds)

        // Erneut öffnen und 30 Minuten wählen → übernimmt sofort und schließt Blatt
        rule.onNodeWithTag(EditorTags.WINDOW_LENGTH_ROW).performScrollTo().performClick()
        rule.waitForIdle()
        rule.onNodeWithTag(EditorTags.windowLength(1800)).performScrollTo().performClick()
        rule.waitForIdle()
        rule.onNodeWithTag(EditorTags.WINDOW_SHEET).assertDoesNotExist()
        assertEquals(1800, vm.uiState.value.draft.windowLengthSeconds)
        rule.onNodeWithTag(EditorTags.WINDOW_LENGTH_VALUE, useUnmergedTree = true)
            .assertTextEquals("30 Minuten")
    }

    @Test
    fun `Kontingent groesser als Fensterlaenge wird beim Wechsel von 45 auf 30 Minuten begrenzt`() {
        val (vm, _) = createViewModel()
        vm.openNew()
        vm.toggleApp(insta)
        vm.setWindowLength(3600) // 60 min
        vm.setQuotaMinutes(45)
        showEditor(vm)

        assertEquals(45 * 60, vm.uiState.value.draft.quotaSeconds)
        rule.onNodeWithTag(EditorTags.QUOTA_VALUE).performScrollTo().assertTextEquals("45 Min.")

        // Fenster über Auswahlblatt auf 30 min verkleinern → Kontingent auf 30 min geklemmt
        rule.onNodeWithTag(EditorTags.WINDOW_LENGTH_ROW).performScrollTo().performClick()
        rule.waitForIdle()
        rule.onNodeWithTag(EditorTags.windowLength(1800)).performScrollTo().performClick()
        rule.waitForIdle()

        assertEquals(30 * 60, vm.uiState.value.draft.quotaSeconds)
        rule.onNodeWithTag(EditorTags.QUOTA_VALUE).performScrollTo().assertTextEquals("30 Min.")
        rule.onNodeWithTag(EditorTags.QUOTA_MAX).performScrollTo().assertTextEquals("30 Min.")
        rule.onNodeWithTag(EditorTags.QUOTA_PLUS).assertIsNotEnabled()

        // Direkter Versuch > Fensterlänge wird ebenfalls geklemmt
        vm.setQuotaMinutes(120)
        assertEquals(30 * 60, vm.uiState.value.draft.quotaSeconds)
    }

    @Test
    fun `Minutenschritte funktionieren auch bei 24 Stunden und Grenzen deaktivieren Tasten`() {
        val (vm, _) = createViewModel()
        vm.openNew()
        vm.toggleApp(insta)
        showEditor(vm)

        // Auf 24 Stunden wechseln
        rule.onNodeWithTag(EditorTags.WINDOW_LENGTH_ROW).performScrollTo().performClick()
        rule.waitForIdle()
        rule.onNodeWithTag(EditorTags.windowLength(24 * 3600)).performScrollTo().performClick()
        rule.waitForIdle()

        rule.onNodeWithTag(EditorTags.QUOTA_MAX).performScrollTo().assertTextEquals("1440 Min.")
        // Standard 5 min → Plus auf 6 min, Minus zurück auf 5 min
        rule.onNodeWithTag(EditorTags.QUOTA_PLUS).performScrollTo().performClick()
        rule.waitForIdle()
        assertEquals(6 * 60, vm.uiState.value.draft.quotaSeconds)
        rule.onNodeWithTag(EditorTags.QUOTA_VALUE).assertTextEquals("6 Min.")

        rule.onNodeWithTag(EditorTags.QUOTA_MINUS).performClick()
        rule.waitForIdle()
        assertEquals(5 * 60, vm.uiState.value.draft.quotaSeconds)

        // Obergrenze 1440 Min. → Plus deaktiviert
        vm.setQuotaMinutes(1440)
        rule.waitForIdle()
        rule.onNodeWithTag(EditorTags.QUOTA_VALUE).assertTextEquals("1440 Min.")
        rule.onNodeWithTag(EditorTags.QUOTA_PLUS).assertIsNotEnabled()
        rule.onNodeWithTag(EditorTags.QUOTA_MINUS).assertIsEnabled()
    }

    @Test
    fun `Kontingent 0 wird als gesperrt angezeigt und deaktiviert Minus`() {
        val (vm, _) = createViewModel()
        vm.openNew()
        vm.toggleApp(insta)
        vm.setQuotaMinutes(0)
        showEditor(vm)

        rule.onNodeWithTag(EditorTags.QUOTA_VALUE).performScrollTo().assertTextEquals("gesperrt")
        rule.onNodeWithTag(EditorTags.QUOTA_MINUS).assertIsNotEnabled()
        rule.onNodeWithTag(EditorTags.QUOTA_PLUS).assertIsEnabled()
        val sliderState = rule.onNodeWithTag(EditorTags.QUOTA_SLIDER)
            .fetchSemanticsNode().config[SemanticsProperties.StateDescription]
        assertEquals("gesperrt", sliderState)
        rule.onNodeWithTag(EditorTags.SUMMARY).assertTextContains("gesperrt", substring = true)
    }

    @Test
    fun `Wechsel von Modus und Fensterlaenge aktualisiert Hinweis und Live-Zusammenfassung`() {
        val (vm, _) = createViewModel()
        vm.openNew()
        vm.toggleApp(insta)
        vm.toggleApp(tiktok)
        showEditor(vm)

        // Standard: Feste Uhrzeiten, 1 Stunde, 5 Minuten
        rule.onNodeWithTag(EditorTags.MODE_HINT)
            .assertTextEquals("Das Limit wird zur vollen Stunde zurückgesetzt.")
        rule.onNodeWithTag(EditorTags.SUMMARY)
            .assertTextEquals("Instagram und TikTok: zusammen 5 Minuten je voller Stunde. Der Plan gilt immer.")

        // Wechsel zu Gleitend
        rule.onNodeWithTag(EditorTags.MODE_SLIDING).performClick()
        rule.waitForIdle()
        rule.onNodeWithTag(EditorTags.MODE_HINT)
            .assertTextEquals("Es zählt immer die Nutzung der letzten Stunde.")
        rule.onNodeWithTag(EditorTags.SUMMARY)
            .assertTextEquals("Instagram und TikTok: zusammen 5 Minuten in der letzten Stunde. Der Plan gilt immer.")

        // Wechsel zu 2 Stunden (gleitend)
        rule.onNodeWithTag(EditorTags.WINDOW_LENGTH_ROW).performClick()
        rule.waitForIdle()
        rule.onNodeWithTag(EditorTags.windowLength(2 * 3600)).performScrollTo().performClick()
        rule.waitForIdle()
        rule.onNodeWithTag(EditorTags.MODE_HINT)
            .assertTextEquals("Es zählt immer die Nutzung der letzten 2 Stunden.")
        rule.onNodeWithTag(EditorTags.SUMMARY)
            .assertTextContains("in den letzten 2 Stunden", substring = true)

        // Zurück zu Feste Uhrzeiten bei 2 Stunden (kein stündliches Zurücksetzen behaupten)
        rule.onNodeWithTag(EditorTags.MODE_FIXED).performClick()
        rule.waitForIdle()
        rule.onNodeWithTag(EditorTags.MODE_HINT)
            .assertTextEquals("Das Limit wird alle 2 Stunden ab Mitternacht zurückgesetzt.")
    }

    @Test
    fun `Geltungszeit-Chips setzen Vorlagen, Nacht zu Benutzerdefiniert uebernimmt Zeitraum und Entfernen kehrt zu Immer zurueck`() {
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
        val nightlyPeriods = ActivePeriodPreset.NIGHTLY.toActivePeriods()
        assertEquals(nightlyPeriods, vm.uiState.value.draft.activePeriods)
        rule.onNodeWithTag(EditorTags.CUSTOM_SECTION).assertDoesNotExist()
        rule.onNodeWithTag(EditorTags.SUMMARY).assertTextContains("über Mitternacht", substring = true)

        // Nachts → Benutzerdefiniert übernimmt vorherige Vorlage zum Anpassen
        rule.onNodeWithTag(EditorTags.preset(ActivePeriodPreset.CUSTOM)).performScrollTo().performClick()
        rule.waitForIdle()
        rule.onNodeWithTag(EditorTags.CUSTOM_SECTION).performScrollTo().assertIsDisplayed()
        assertEquals(nightlyPeriods, vm.uiState.value.draft.activePeriods)

        // Zeitraum hinzufügen
        rule.onNodeWithTag(EditorTags.ADD_PERIOD).performScrollTo().performClick()
        rule.waitForIdle()
        assertEquals(2, vm.uiState.value.draft.activePeriods.size)

        // Beide Zeiträume entfernen → zurück zu Immer
        rule.onNodeWithTag(EditorTags.periodRemove(1)).performScrollTo().performClick()
        rule.waitForIdle()
        rule.onNodeWithTag(EditorTags.periodRemove(0)).performScrollTo().performClick()
        rule.waitForIdle()
        assertEquals(ActivePeriodPreset.ALWAYS, vm.uiState.value.draft.selectedPreset)
        assertTrue(vm.uiState.value.draft.activePeriods.isEmpty())
        rule.onNodeWithTag(EditorTags.CUSTOM_SECTION).assertDoesNotExist()
    }

    @Test
    fun `Im Referenzformat 412x892 sind alle sechs Chips ohne Scrollen sichtbar`() {
        val (vm, _) = createViewModel()
        vm.openNew()
        vm.toggleApp(insta)
        vm.toggleApp(tiktok)
        showEditor(vm)

        // Alle sechs Vorlagen-Chips müssen im Referenzformat ohne vorheriges performScrollTo sichtbar sein.
        ActivePeriodPreset.entries.forEach { preset ->
            val node = rule.onNodeWithTag(EditorTags.preset(preset)).assertIsDisplayed()
            val bounds = node.getUnclippedBoundsInRoot()
            assertTrue("Chip $preset muss innerhalb des Viewports liegen", bounds.bottom <= 892.dp)
        }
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
    fun `Speichern eines bestehenden Plans ruft Reibungstor auf, zeigt Freigabe und Abbruch erhaelt Entwurf`() {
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

        // Bestehender Plan zeigt Löschen-Schaltfläche.
        rule.onNodeWithTag(EditorTags.DELETE).assertIsDisplayed()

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
    fun `Offenes Freigabefenster wird bei bestehendem Plan angezeigt`() {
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
        val (vm, _) = createViewModel(listOf(existing))
        gate.grant(PlanId(5))
        vm.openExisting(PlanId(5))
        showEditor(vm, withFrictionHost = true)

        rule.onNodeWithTag(EditorTags.UNLOCK_INDICATOR).assertIsDisplayed()
    }

    @Test
    fun `Fehler bei benutzerdefinierten Zeitraeumen werden direkt am Feld angezeigt`() {
        val (vm, _) = createViewModel()
        vm.openNew()
        vm.toggleApp(insta)
        vm.selectPreset(ActivePeriodPreset.CUSTOM)
        showEditor(vm)

        // Alle Wochentage abwählen → Fehler direkt in der Zeitraumkarte und Speichern deaktiviert
        ActivePeriodPreset.WEEKDAYS_SET.forEach { day -> vm.togglePeriodDay(0, day) }
        rule.waitForIdle()
        rule.onNodeWithTag(EditorTags.periodDaysError(0)).performScrollTo().assertIsDisplayed()
        rule.onNodeWithTag(EditorTags.SAVE).assertIsNotEnabled()

        // Wochentag wieder wählen → wieder gültig
        vm.togglePeriodDay(0, java.time.DayOfWeek.MONDAY)
        rule.waitForIdle()
        rule.onNodeWithTag(EditorTags.periodDaysError(0)).assertDoesNotExist()
        rule.onNodeWithTag(EditorTags.SAVE).assertIsEnabled()

        // Ungültige Uhrzeit eingeben → Zeitfehler am Feld und Speichern deaktiviert
        rule.onNodeWithTag(EditorTags.periodStart(0)).performScrollTo().performTextReplacement("99:99")
        rule.waitForIdle()
        rule.onNodeWithTag(EditorTags.periodTimeError(0)).performScrollTo().assertIsDisplayed()
        rule.onNodeWithTag(EditorTags.SAVE).assertIsNotEnabled()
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
        rule.onNodeWithTag(EditorTags.appChip(uninstalled.value), useUnmergedTree = true)
            .assertIsDisplayed()
            .assertTextContains("deinstalliert", substring = true)
    }

    @Test
    fun `Dunkelmodus und schmale Breite bleiben bedienbar`() {
        val (vm, _) = createViewModel()
        vm.openNew()
        vm.toggleApp(insta)
        vm.toggleApp(tiktok)
        showEditor(vm, darkTheme = true, maxWidth = 320.dp)

        rule.onNodeWithTag(EditorTags.NAME_INPUT).assertIsDisplayed()
        rule.onNodeWithTag(EditorTags.APPS_BUTTON).assertIsDisplayed()
        rule.onNodeWithTag(EditorTags.MODE_FIXED).performScrollTo().assertIsDisplayed()
        rule.onNodeWithTag(EditorTags.MODE_SLIDING).performScrollTo().assertIsDisplayed()
        rule.onNodeWithTag(EditorTags.WINDOW_LENGTH_ROW).performScrollTo().assertIsDisplayed()
        rule.onNodeWithTag(EditorTags.QUOTA_MINUS).performScrollTo().assertIsDisplayed()
        rule.onNodeWithTag(EditorTags.QUOTA_PLUS).performScrollTo().assertIsDisplayed()
        rule.onNodeWithTag(EditorTags.preset(ActivePeriodPreset.CUSTOM)).performScrollTo().assertIsDisplayed()
        rule.onNodeWithTag(EditorTags.SUMMARY).assertIsDisplayed()
        rule.onNodeWithTag(EditorTags.SAVE).assertIsDisplayed()
    }

    @Test
    @Config(sdk = [35], qualifiers = "en-w412dp-h892dp")
    fun `Englische Oberflaeche zeigt englische Beschriftungen und Zusammenfassung`() {
        val (vm, _) = createViewModel()
        vm.openNew()
        vm.toggleApp(insta)
        vm.toggleApp(tiktok)
        showEditor(vm)

        rule.onNodeWithTag(EditorTags.MODE_HINT).assertTextEquals("The limit resets on the hour.")
        rule.onNodeWithTag(EditorTags.WINDOW_LENGTH_VALUE, useUnmergedTree = true).assertTextEquals("1 hour")
        rule.onNodeWithTag(EditorTags.SUMMARY)
            .assertTextEquals("Instagram and TikTok: together 5 minutes per clock hour. The plan is always active.")
    }

    @Test
    fun `200 Prozent Schriftgroesse und TalkBack-Beschriftungen im Editor`() {
        val existing = Plan(
            id = PlanId(12),
            name = "Social Media",
            enabled = true,
            apps = setOf(insta),
            windowMode = WindowMode.FIXED,
            windowLengthSeconds = 3600,
            quotaSeconds = 300,
            activePeriods = emptyList(),
        )
        val (vm, _) = createViewModel(listOf(existing))
        vm.openExisting(PlanId(12))
        showEditor(vm, fontScale = 2.0f)

        val back = rule.onNodeWithTag(EditorTags.BACK).assertIsDisplayed()
        assertTrue(back.getUnclippedBoundsInRoot().width >= 48.dp)
        assertTrue(back.getUnclippedBoundsInRoot().height >= 48.dp)
        assertNotNull(back.fetchSemanticsNode().config[SemanticsProperties.ContentDescription])

        val delete = rule.onNodeWithTag(EditorTags.DELETE).assertIsDisplayed()
        assertTrue(delete.getUnclippedBoundsInRoot().width >= 48.dp)
        assertTrue(delete.getUnclippedBoundsInRoot().height >= 48.dp)
        assertNotNull(delete.fetchSemanticsNode().config[SemanticsProperties.ContentDescription])

        val nameInput = rule.onNodeWithTag(EditorTags.NAME_INPUT).assertIsDisplayed()
        assertTrue(nameInput.getUnclippedBoundsInRoot().height >= 48.dp)
        assertNotNull(nameInput.fetchSemanticsNode().config[SemanticsProperties.ContentDescription])

        val appsRow = rule.onNodeWithTag(EditorTags.APPS_BUTTON).performScrollTo().assertIsDisplayed()
        assertTrue(appsRow.getUnclippedBoundsInRoot().height >= 48.dp)

        val fixedBtn = rule.onNodeWithTag(EditorTags.MODE_FIXED).performScrollTo().assertIsDisplayed()
        assertTrue(fixedBtn.getUnclippedBoundsInRoot().height >= 48.dp)
        val slidingBtn = rule.onNodeWithTag(EditorTags.MODE_SLIDING).performScrollTo().assertIsDisplayed()
        assertTrue(slidingBtn.getUnclippedBoundsInRoot().height >= 48.dp)

        val windowRow = rule.onNodeWithTag(EditorTags.WINDOW_LENGTH_ROW).performScrollTo().assertIsDisplayed()
        assertTrue(windowRow.getUnclippedBoundsInRoot().height >= 48.dp)

        val minus = rule.onNodeWithTag(EditorTags.QUOTA_MINUS).performScrollTo().assertIsDisplayed()
        assertTrue(minus.getUnclippedBoundsInRoot().width >= 48.dp)
        assertTrue(minus.getUnclippedBoundsInRoot().height >= 48.dp)
        val plus = rule.onNodeWithTag(EditorTags.QUOTA_PLUS).performScrollTo().assertIsDisplayed()
        assertTrue(plus.getUnclippedBoundsInRoot().width >= 48.dp)
        assertTrue(plus.getUnclippedBoundsInRoot().height >= 48.dp)

        val sliderContainer = rule.onNodeWithTag(EditorTags.QUOTA_SLIDER_CONTAINER).performScrollTo().assertIsDisplayed()
        assertTrue(sliderContainer.getUnclippedBoundsInRoot().height >= 48.dp)
        val slider = rule.onNodeWithTag(EditorTags.QUOTA_SLIDER).assertIsDisplayed()
        assertNotNull(slider.fetchSemanticsNode().config[SemanticsProperties.ContentDescription])
        assertEquals("5 Minuten", slider.fetchSemanticsNode().config[SemanticsProperties.StateDescription])

        val save = rule.onNodeWithTag(EditorTags.SAVE).assertIsDisplayed()
        assertTrue(save.getUnclippedBoundsInRoot().height >= 48.dp)
    }
}
