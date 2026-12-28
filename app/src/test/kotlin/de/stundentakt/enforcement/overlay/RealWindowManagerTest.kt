package de.stundentakt.enforcement.overlay

import android.content.Context
import android.view.WindowManager
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.stundentakt.domain.FakeClock
import de.stundentakt.domain.PlanId
import kotlinx.coroutines.test.TestScope
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowWindowManagerImpl

/** Der echte (von Robolectric nachgebildete) WindowManager: Fenster werden angelegt und wieder entfernt. */
@RunWith(AndroidJUnit4::class)
class RealWindowManagerTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val windowManager = context.getSystemService(WindowManager::class.java)

    private fun windowCount() = (shadowOf(windowManager) as ShadowWindowManagerImpl).views.size

    @Test
    fun windowsAreAddedAndRemovedWithoutLeak() {
        var home = 0
        val presenter = OverlayBlockPresenter(
            context, FakeClock(), AndroidWindowHost(windowManager), { true }, { home++; true },
            FakeCallState(), TestScope(),
        )
        repeat(20) {
            presenter.showBlock(PlanId(1), "Abend", 1_000L, null)
            presenter.showBlock(PlanId(1), "Abend", 1_000L, null)
            assertEquals(1, windowCount())
            presenter.hideBlock()
            assertEquals(0, windowCount())
        }
        presenter.showWarning(PlanId(1), 60)
        assertEquals(1, windowCount())
        presenter.showBlock(PlanId(1), "Abend", 1_000L, null)
        assertEquals(2, windowCount()) // Banner (läuft noch 4 s) und Overlay sind getrennte Fenster
        presenter.hideBlock()
        assertEquals(1, windowCount())
        assertEquals(21, home)
    }
}
