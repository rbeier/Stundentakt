package de.stundentakt.system

import de.stundentakt.domain.PackageName
import org.junit.Assert.assertEquals
import org.junit.Test

class ForegroundEventFilterTest {
    private val filter = ForegroundEventFilter("de.stundentakt") { setOf("com.google.android.inputmethod.latin") }

    private fun forward(pkg: String?) = ForegroundDecision.Forward(pkg?.let(::PackageName))

    @Test
    fun realAppIsForwarded() {
        assertEquals(forward("com.instagram.android"), filter.evaluate("com.instagram.android", "com.instagram.mainactivity.MainActivity"))
    }

    @Test
    fun launcherIsForwardedAsRealSwitch() {
        assertEquals(forward("com.google.android.apps.nexuslauncher"), filter.evaluate("com.google.android.apps.nexuslauncher", "com.android.launcher3.uioverrides.QuickstepLauncher"))
    }

    @Test
    fun missingPackageIsIgnored() {
        assertEquals(ForegroundDecision.Ignore, filter.evaluate(null, "x.Y"))
        assertEquals(ForegroundDecision.Ignore, filter.evaluate("  ", "x.Y"))
    }

    @Test
    fun systemUiWindowsAreIgnored() {
        // Statusleiste, Schublade, Lautstärkeregler, Navigationsleiste
        for (cls in listOf("com.android.systemui.statusbar.phone.NotificationShadeWindowView", "android.widget.FrameLayout", "com.android.systemui.volume.VolumeDialogImpl")) {
            assertEquals(cls, ForegroundDecision.Ignore, filter.evaluate("com.android.systemui", cls))
        }
    }

    @Test
    fun systemDialogsAndPermissionDialogsAreIgnored() {
        for (pkg in listOf("android", "com.google.android.permissioncontroller", "com.android.permissioncontroller", "com.android.intentresolver")) {
            assertEquals(pkg, ForegroundDecision.Ignore, filter.evaluate(pkg, "x.Dialog"))
        }
    }

    @Test
    fun inputMethodByPackageIsIgnored() {
        assertEquals(ForegroundDecision.Ignore, filter.evaluate("com.google.android.inputmethod.latin", "android.widget.FrameLayout"))
    }

    @Test
    fun inputMethodWindowClassIsIgnoredEvenFromUnknownPackage() {
        assertEquals(ForegroundDecision.Ignore, filter.evaluate("org.unknown.keyboard", "android.inputmethodservice.SoftInputWindow"))
    }

    @Test
    fun ownActivityIsForwardedAsNoMonitoredApp() {
        assertEquals(forward(null), filter.evaluate("de.stundentakt", "de.stundentakt.ui.MainActivity"))
    }

    @Test
    fun ownOverlayWindowIsIgnoredSoItCannotRemoveItself() {
        assertEquals(ForegroundDecision.Ignore, filter.evaluate("de.stundentakt", "android.widget.FrameLayout"))
        assertEquals(ForegroundDecision.Ignore, filter.evaluate("de.stundentakt", "androidx.compose.ui.platform.ComposeView"))
    }

    @Test
    fun packagesThatMerelyStartWithAnIgnoredNameAreForwarded() {
        assertEquals(forward("android.something.app"), filter.evaluate("android.something.app", "A"))
        assertEquals(forward("com.android.systemui.fake"), filter.evaluate("com.android.systemui.fake", "A"))
    }
}
