package de.stundentakt.system

import android.content.Context
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class EnforcementStatusTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun statusFollowsProbesAndConnection() {
        var enabled = false
        var overlay = false
        val monitor = EnforcementStatusMonitor({ enabled }, { overlay })
        assertEquals(EnforcementStatus(false, false, false), monitor.status.value)
        assertFalse(monitor.status.value.enforcing)

        enabled = true
        monitor.onServiceConnected(true)
        assertTrue(monitor.status.value.enforcing)
        assertFalse(monitor.status.value.overlayPermissionGranted)

        overlay = true
        monitor.refresh()
        assertTrue(monitor.status.value.overlayPermissionGranted)

        monitor.onServiceConnected(false)
        assertFalse(monitor.status.value.enforcing)
    }

    private fun setEnabled(value: String?) {
        Settings.Secure.putString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, value)
    }

    @Test
    fun serviceEnabledIsReadFromSecureSettings() {
        val ours = "${context.packageName}/${StundentaktAccessibilityService::class.java.name}"
        setEnabled(null)
        assertFalse(EnforcementStatusMonitor.isServiceEnabled(context))
        setEnabled("com.other/com.other.Service")
        assertFalse(EnforcementStatusMonitor.isServiceEnabled(context))
        setEnabled("com.other/com.other.Service:$ours")
        assertTrue(EnforcementStatusMonitor.isServiceEnabled(context))

        val releaseContext = object : android.content.ContextWrapper(context) {
            override fun getPackageName(): String = "de.stundentakt"
        }
        setEnabled("de.stundentakt/.system.StundentaktAccessibilityService")
        assertTrue("Kurzform", EnforcementStatusMonitor.isServiceEnabled(releaseContext))
    }
}
