package de.stundentakt.enforcement.overlay

import android.content.Context
import android.graphics.PixelFormat
import android.media.AudioManager
import android.provider.Settings
import android.view.Gravity
import android.view.WindowInsets
import android.view.WindowManager
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import de.stundentakt.domain.Clock
import de.stundentakt.domain.PlanId
import de.stundentakt.system.BlockPresenter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Blockier-Overlay und Vorwarnung (Plan 06). Setzt die Aktionen der Engine in Fenster am
 * `WindowManager` um und trifft selbst keine Entscheidung.
 *
 * Nur lesende Abhängigkeiten (ENF-13, ADR-0012): Uhr, zwei Funktionen ("darf ich Fenster über
 * anderen Apps zeigen?" und "zum Startbildschirm") und die Anrufquelle. Kein Repository, also
 * auch kein Schreibpfad zu einem Plan; `OverlayPresenterContractTest` prüft das an der
 * Konstruktorsignatur.
 *
 * Aufrufe kommen auf dem Hauptthread (Vertrag aus Plan 05) und sind idempotent:
 * ein zweites `showBlock` aktualisiert das vorhandene Fenster, es entsteht nie ein zweites.
 */
class OverlayBlockPresenter(
    private val context: Context,
    private val clock: Clock,
    private val windows: WindowHost,
    private val canDrawOverlays: () -> Boolean,
    private val goHome: () -> Boolean,
    private val callState: CallStateSource,
    /** Hauptthread-Bereich; für die 4 Sekunden der Vorwarnung. Im Test mit virtueller Zeit. */
    private val scope: CoroutineScope,
    private val warningMillis: Long = WARNING_VISIBLE_MILLIS,
) : BlockPresenter {

    private val blockContent = mutableStateOf<BlockContent?>(null)
    private val warningSeconds = mutableIntStateOf(0)

    private var blockWindow: ComposeOverlayWindow? = null
    private var warningWindow: ComposeOverlayWindow? = null
    private var warningJob: Job? = null

    /** Was die Engine gerade angezeigt haben will; bleibt über einen Anruf hinweg erhalten. */
    private var wanted: BlockContent? = null

    /** true, sobald die blockierte App beim Anzeigen bereits in den Hintergrund geschickt wurde. */
    private var minimizedToHome = false

    override fun showBlock(planId: PlanId, planName: String, resetAtWallMillis: Long?, nextFreeInSeconds: Int?) {
        if (!canDrawOverlays()) {
            // ENF-18: ohne Overlay-Berechtigung zum Startbildschirm wechseln.
            discardBlock()
            goHome()
            return
        }
        val content = BlockContent(
            planName,
            Availability.of(resetAtWallMillis, nextFreeInSeconds, clock.monotonicMillis()),
        )
        wanted = content
        blockContent.value = content
        callState.start(::onCallChanged)
        if (callState.isCallActive) {
            removeBlockWindow() // ENF-17: ein Anruf geht vor
            return
        }
        ensureBlockWindow()
    }

    override fun hideBlock() = discardBlock()

    override fun showWarning(planId: PlanId, secondsLeft: Int) {
        if (!canDrawOverlays() || blockWindow?.isShown == true) return
        warningSeconds.intValue = secondsLeft
        if (warningWindow == null) {
            val window = ComposeOverlayWindow(
                context, windows, OverlayWindowParams.warning(), onBack = null,
            ) { WarningBanner(warningSeconds.intValue) }
            if (!window.show()) return
            warningWindow = window
        }
        warningJob?.cancel()
        warningJob = scope.launch {
            delay(warningMillis)
            removeWarning()
        }
    }

    private fun ensureBlockWindow() {
        if (blockWindow?.isShown == true) return
        val window = ComposeOverlayWindow(
            context, windows, OverlayWindowParams.block(), onBack = ::goHomeAndClose,
        ) { LiveBlockScreen(blockContent, clock, ::goHomeAndClose) }
        if (window.show()) {
            blockWindow = window
            // Blockierte App sofort minimieren, damit Medien (Reels/TikTok) per onPause/onStop stoppen.
            minimizedToHome = goHome()
        } else {
            // Berechtigung zwischen Prüfung und Anzeigen entzogen: dieselbe Rückfallebene.
            discardBlock()
            goHome()
        }
    }

    /** Zurück-Taste und Schaltfläche: Overlay schließen und ggf. noch zum Startbildschirm wechseln (ENF-15). */
    private fun goHomeAndClose() {
        if (wanted == null) return // schon erledigt (zweites Ereignis derselben Geste)
        val needsHome = !minimizedToHome
        discardBlock()
        if (needsHome) goHome()
    }

    private fun onCallChanged(active: Boolean) {
        if (active) {
            if (minimizedToHome) {
                // Die blockierte App liegt schon im Hintergrund; nach dem Anruf nicht über dem Launcher neu öffnen.
                discardBlock()
            } else {
                removeBlockWindow()
            }
        } else if (wanted != null && canDrawOverlays()) {
            ensureBlockWindow()
        }
    }

    private fun discardBlock() {
        wanted = null
        minimizedToHome = false
        blockContent.value = null
        removeBlockWindow()
        callState.stop()
    }

    private fun removeBlockWindow() {
        blockWindow?.remove()
        blockWindow = null
    }

    private fun removeWarning() {
        warningJob?.cancel()
        warningJob = null
        warningWindow?.remove()
        warningWindow = null
    }

    companion object {
        const val WARNING_VISIBLE_MILLIS = 4_000L

        /** Verdrahtung für die App; `goHome` kommt vom Bedienungshilfen-Dienst (`SystemActions`). */
        fun create(context: Context, clock: Clock, goHome: () -> Boolean): OverlayBlockPresenter {
            val app = context.applicationContext
            val audio = app.getSystemService(AudioManager::class.java)
            return OverlayBlockPresenter(
                context = app,
                clock = clock,
                windows = AndroidWindowHost(app.getSystemService(WindowManager::class.java)),
                canDrawOverlays = { Settings.canDrawOverlays(app) },
                goHome = goHome,
                callState = AudioModeCallState(audio, app.mainExecutor),
                scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
            )
        }
    }
}

/**
 * Die Fenster-Flags, der heikelste Teil: zu streng blockiert Systemfunktionen, zu locker lässt
 * es Berührungen durch. Begründung der Wahl steht in `docs/plans/06-overlay.md`.
 */
internal object OverlayWindowParams {
    const val BLOCK_TITLE = "Stundentakt-Blockade"
    const val WARNING_TITLE = "Stundentakt-Vorwarnung"

    fun block(): WindowManager.LayoutParams = WindowManager.LayoutParams(
        WindowManager.LayoutParams.MATCH_PARENT,
        WindowManager.LayoutParams.MATCH_PARENT,
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        // Absichtlich NICHT gesetzt: FLAG_NOT_TOUCHABLE (Berührungen würden zur App durchgehen,
        // ENF-11) und FLAG_NOT_FOCUSABLE (dann bekäme das Fenster die Zurück-Taste nicht, ENF-15).
        // FLAG_LAYOUT_IN_SCREEN + fitInsetsTypes = 0: randlos hinter Status- und Navigationsleiste
        // (UI-04). Bei TYPE_APPLICATION_OVERLAY liegen die Systemleisten weiterhin darüber und
        // bleiben bedienbar (ENF-17); der Inhalt hält über safeDrawingPadding() Abstand.
        WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
        PixelFormat.OPAQUE,
    ).apply {
        title = BLOCK_TITLE
        fitInsetsTypes = 0
        layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
    }

    fun warning(): WindowManager.LayoutParams = WindowManager.LayoutParams(
        WindowManager.LayoutParams.MATCH_PARENT,
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        // Nicht fokussierbar und nicht berührbar: der Streifen fängt nichts ab (ENF-21).
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
            WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
        PixelFormat.TRANSLUCENT,
    ).apply {
        title = WARNING_TITLE
        gravity = Gravity.TOP
        fitInsetsTypes = WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout()
    }
}
