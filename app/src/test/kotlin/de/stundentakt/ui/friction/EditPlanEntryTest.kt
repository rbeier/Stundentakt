package de.stundentakt.ui.friction

import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.stundentakt.domain.PlanId
import de.stundentakt.ui.MainActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** FRI-07: Einsprung aus dem Overlay in den Editor eines bestimmten Plans. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class EditPlanEntryTest {
    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()

    @Test
    fun `Intent fuehrt in die eine App-Activity und traegt nur die Plan-ID`() {
        val intent = EditPlanEntry.intent(context, PlanId(42))
        assertEquals(MainActivity::class.java.name, intent.component?.className)
        assertEquals(context.packageName, intent.component?.packageName)
        assertEquals(setOf(EditPlanEntry.EXTRA_PLAN_ID), intent.extras!!.keySet())
        assertEquals(EditPlanRequest(PlanId(42)), EditPlanEntry.parse(intent))
    }

    @Test
    fun `fehlende oder ungueltige ID ergibt keinen Wunsch`() {
        assertNull(EditPlanEntry.parse(null))
        assertNull(EditPlanEntry.parse(Intent()))
        assertNull(EditPlanEntry.parse(Intent().putExtra(EditPlanEntry.EXTRA_PLAN_ID, 0L)))
        assertNull(EditPlanEntry.parse(Intent().putExtra(EditPlanEntry.EXTRA_PLAN_ID, -3L)))
    }
}
