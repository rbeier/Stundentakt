package de.stundentakt.enforcement.overlay

import android.content.Context
import android.view.KeyEvent
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.stundentakt.domain.FakeClock
import de.stundentakt.domain.PlanId
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Fenster-Lebenslauf des Presenters gegen einen zählenden WindowHost (Plan 06, Tests). */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class OverlayBlockPresenterTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val host = FakeWindowHost()
    private val calls = FakeCallState()
    private val clock = FakeClock()
    private val scope = TestScope(StandardTestDispatcher())
    private var overlayAllowed = true
    private var homeCalls = 0
    private var homeResult = true

    private val presenter = OverlayBlockPresenter(
        context = context,
        clock = clock,
        windows = host,
        canDrawOverlays = { overlayAllowed },
        goHome = { homeCalls++; homeResult },
        callState = calls,
        scope = scope,
    )

    private fun show(name: String = "Abend", resetAt: Long? = 5_000L, free: Int? = null) =
        presenter.showBlock(PlanId(1), name, resetAt, free)

    @Test
    fun showAddsExactlyOneWindowMinimizesAppAndHideRemovesIt() {
        show()
        assertEquals(1, host.views.size)
        assertEquals(1, homeCalls)
        show() // zweites showBlock minimiert nicht erneut
        assertEquals(1, homeCalls)
        presenter.hideBlock()
        assertEquals(0, host.views.size)
        assertEquals(1, host.addCount)
        assertEquals(1, host.removeCount)
    }

    @Test
    fun repeatedShowUpdatesInsteadOfAddingWindows() {
        repeat(5) { show(name = "Plan $it") }
        assertEquals(1, host.views.size)
        assertEquals(1, host.addCount)
    }

    @Test
    fun openAndCloseManyTimesLeavesNoWindow() {
        repeat(50) {
            show()
            show()
            presenter.hideBlock()
            presenter.hideBlock() // idempotent
        }
        assertEquals(0, host.views.size)
        assertEquals(50, host.addCount)
        assertEquals(50, host.removeCount)
    }

    @Test
    fun hideWithoutShowIsNotAnError() {
        presenter.hideBlock()
        assertEquals(0, host.addCount)
        assertEquals(0, homeCalls)
    }

    @Test
    fun withoutPermissionNoWindowIsCreatedAndFallbackGoesHome() {
        overlayAllowed = false
        show()
        assertEquals(0, host.addCount)
        assertEquals(1, homeCalls)
    }

    @Test
    fun permissionRevokedBetweenCheckAndAddFallsBackWithoutLeftovers() {
        host.failWithSecurityException = true
        show()
        assertEquals(0, host.views.size)
        assertEquals(1, homeCalls)
        assertFalse(calls.isListening)
    }

    @Test
    fun backKeyClosesOverlayWithoutSecondHomeSwitchWhenAlreadyMinimized() {
        show()
        assertEquals(1, homeCalls)
        val root = host.views.single()
        assertTrue(root.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BACK)))
        assertEquals(1, homeCalls) // erst beim Loslassen
        assertTrue(root.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_BACK)))
        // zweiter Auslöser derselben Geste (z. B. Rückruf der Zurück-Geste) darf nichts mehr tun
        root.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_BACK))
        assertEquals(1, homeCalls)
        assertEquals(0, host.views.size)
    }

    @Test
    fun backKeyFallsBackToHomeSwitchWhenInitialMinimizeFailed() {
        homeResult = false
        show()
        assertEquals(1, homeCalls)
        host.views.single().dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_BACK))
        assertEquals(2, homeCalls)
        assertEquals(0, host.views.size)
    }

    @Test
    fun cancelledBackKeyDoesNothing() {
        show()
        val root = host.views.single()
        val up = KeyEvent(0, 0, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_BACK, 0, 0, 0, 0, KeyEvent.FLAG_CANCELED)
        root.dispatchKeyEvent(up)
        assertEquals(1, homeCalls)
        assertEquals(1, host.views.size)
    }

    @Test
    fun otherKeysAreNotConsumedAsBack() {
        show()
        val root = host.views.single()
        root.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_HOME))
        assertEquals(1, homeCalls)
        assertEquals(1, host.views.size)
    }

    @Test
    fun overlayIsGoneAfterBackEvenIfHomeActionFails() {
        homeResult = false
        show()
        host.views.single().dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_BACK))
        assertEquals(0, host.views.size)
    }

    @Test
    fun showAfterBackCreatesNewWindowAgain() {
        show()
        host.views.single().dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_BACK))
        show()
        assertEquals(1, host.views.size)
        assertEquals(2, host.addCount)
    }

    // --- Anrufe (ENF-17) ------------------------------------------------------------------

    @Test
    fun callAfterMinimizingDismissesOverlayWithoutReappearingOverLauncher() {
        show()
        calls.changeTo(true)
        assertEquals(0, host.views.size)
        calls.changeTo(false)
        assertEquals(0, host.views.size)
        assertFalse(calls.isListening)
        assertEquals(1, homeCalls)
    }

    @Test
    fun callWhenInitialMinimizeFailedTemporarilyHidesOverlayAndBringsItBack() {
        homeResult = false
        show()
        calls.changeTo(true)
        assertEquals(0, host.views.size)
        calls.changeTo(false)
        assertEquals(1, host.views.size)
        assertEquals(2, homeCalls) // beim erneuten Anzeigen wird das Minimieren erneut versucht
    }

    @Test
    fun noOverlayOrHomeSwitchWhileCallIsActive() {
        calls.active = true
        show()
        assertEquals(0, host.addCount)
        assertEquals(0, homeCalls)
        calls.changeTo(false)
        assertEquals(1, host.views.size)
        assertEquals(1, homeCalls)
    }

    @Test
    fun hideDuringCallPreventsReappearanceAfterCall() {
        show()
        calls.changeTo(true)
        presenter.hideBlock() // Engine: Vordergrund hat gewechselt
        calls.active = false
        assertFalse(calls.isListening)
        assertEquals(0, host.views.size)
    }

    @Test
    fun callListenerOnlyRunsWhileOverlayIsWanted() {
        assertFalse(calls.isListening)
        show()
        assertTrue(calls.isListening)
        presenter.hideBlock()
        assertFalse(calls.isListening)
        assertEquals(1, calls.startCount)
    }

    // --- Vorwarnung (ENF-20, ENF-21) -------------------------------------------------------

    @Test
    fun warningAppearsAndVanishesAfterFourSeconds() {
        presenter.showWarning(PlanId(1), 60)
        assertEquals(1, host.views.size)
        scope.advanceTimeBy(3_999)
        scope.runCurrent()
        assertEquals(1, host.views.size)
        scope.advanceTimeBy(1)
        scope.runCurrent()
        assertEquals(0, host.views.size)
        assertEquals(1, host.removeCount)
    }

    @Test
    fun warningWindowInterceptsNoTouches() {
        presenter.showWarning(PlanId(1), 60)
        val p = host.warningParams.single()
        assertTrue(p.flags and android.view.WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE != 0)
        assertTrue(p.flags and android.view.WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE != 0)
    }

    @Test
    fun secondWarningRestartsTimerWithoutSecondWindow() {
        presenter.showWarning(PlanId(1), 60)
        scope.advanceTimeBy(3_000)
        presenter.showWarning(PlanId(1), 59)
        assertEquals(1, host.views.size)
        scope.advanceTimeBy(3_000)
        scope.runCurrent()
        assertEquals(1, host.views.size) // Frist begann neu
        scope.advanceTimeBy(1_000)
        scope.runCurrent()
        assertEquals(0, host.views.size)
        assertEquals(1, host.addCount)
    }

    @Test
    fun warningWithoutPermissionIsSilentlySkipped() {
        overlayAllowed = false
        presenter.showWarning(PlanId(1), 60)
        assertEquals(0, host.addCount)
        assertEquals(0, homeCalls)
    }

    @Test
    fun warningAndBlockAreIndependentWindows() {
        presenter.showWarning(PlanId(1), 60)
        show()
        assertEquals(2, host.views.size)
        presenter.hideBlock()
        assertEquals(1, host.views.size)
        scope.advanceTimeBy(4_000)
        scope.runCurrent()
        assertEquals(0, host.views.size)
    }

    @Test
    fun warningDoesNotAppearOverVisibleBlock() {
        show()
        presenter.showWarning(PlanId(1), 60)
        assertEquals(1, host.views.size)
    }
}
