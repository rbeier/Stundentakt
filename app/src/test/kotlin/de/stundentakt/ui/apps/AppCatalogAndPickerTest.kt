package de.stundentakt.ui.apps

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.stundentakt.domain.PackageName
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], qualifiers = "de")
class AppCatalogAndPickerTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private fun registerPackage(
        context: Context,
        pkg: String,
        label: String,
        hasLauncher: Boolean = true,
        isSettings: Boolean = false,
        isHome: Boolean = false,
    ) {
        val spm = shadowOf(context.packageManager)
        val appInfo = ApplicationInfo().apply {
            packageName = pkg
            nonLocalizedLabel = label
        }
        val actInfo = ActivityInfo().apply {
            packageName = pkg
            name = "$pkg.MainActivity"
            applicationInfo = appInfo
            nonLocalizedLabel = label
        }
        val pkgInfo = PackageInfo().apply {
            packageName = pkg
            applicationInfo = appInfo
            activities = arrayOf(actInfo)
        }
        spm.installPackage(pkgInfo)
        val resolveInfo = android.content.pm.ResolveInfo().apply {
            activityInfo = actInfo
            nonLocalizedLabel = label
        }
        if (hasLauncher) {
            spm.addResolveInfoForIntent(
                Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),
                resolveInfo,
            )
        }
        if (isSettings) {
            spm.addResolveInfoForIntent(Intent(Settings.ACTION_SETTINGS), resolveInfo)
        }
        if (isHome) {
            spm.addResolveInfoForIntent(
                Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),
                resolveInfo,
            )
        }
    }

    @Test
    fun `AndroidAppCatalog filtert geschuetzte Apps und Apps ohne Launcher-Eintrag heraus`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        registerPackage(context, "com.example.zeta", "Zeta")
        registerPackage(context, "com.example.alpha", "Alpha")
        registerPackage(context, "com.example.nolauncher", "NoLauncher", hasLauncher = false)
        registerPackage(context, "com.android.settings", "Einstellungen", isSettings = true)
        registerPackage(context, "com.example.launcher", "Home Launcher", isHome = true)
        registerPackage(context, context.packageName, "Stundentakt")

        val catalog = AndroidAppCatalog(context)
        val apps = catalog.loadSelectableApps()
        val packageNames = apps.map { it.packageName.value }

        assertTrue("Alpha muss enthalten sein", "com.example.alpha" in packageNames)
        assertTrue("Zeta muss enthalten sein", "com.example.zeta" in packageNames)
        assertFalse("Ohne Launcher darf nicht erscheinen", "com.example.nolauncher" in packageNames)
        assertFalse("Systemeinstellungen sind geschützt", "com.android.settings" in packageNames)
        assertFalse("Aktiver Launcher ist geschützt", "com.example.launcher" in packageNames)
        assertFalse("Stundentakt selbst ist geschützt", context.packageName in packageNames)

        // Alphabetische Reihenfolge
        val alphaIdx = packageNames.indexOf("com.example.alpha")
        val zetaIdx = packageNames.indexOf("com.example.zeta")
        assertTrue(alphaIdx < zetaIdx)
    }

    @Test
    fun `resolveApps markiert deinstallierte Apps mit isInstalled false`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        registerPackage(context, "com.example.insta", "Instagram")
        val catalog = AndroidAppCatalog(context)

        val resolved = catalog.resolveApps(setOf(PackageName("com.example.insta"), PackageName("com.example.gone")))
        assertTrue(resolved[PackageName("com.example.insta")]!!.isInstalled)
        assertFalse(resolved[PackageName("com.example.gone")]!!.isInstalled)
    }

    @Test
    fun `AppPicker zeigt Suche, Mehrfachauswahl, Hinweis auf andere Plaene und deinstallierte Apps`() {
        val insta = PackageName("com.example.insta")
        val tiktok = PackageName("com.example.tiktok")
        val gone = PackageName("com.example.gone")
        val apps = listOf(
            InstalledAppInfo(insta, "Instagram"),
            InstalledAppInfo(tiktok, "TikTok"),
        )
        val toggled = mutableListOf<PackageName>()

        rule.setContent {
            MaterialTheme {
                AppPickerScreen(
                    selectableApps = apps,
                    selectedPackages = setOf(gone),
                    resolvedApps = mapOf(
                        insta to apps[0],
                        tiktok to apps[1],
                        gone to InstalledAppInfo(gone, gone.value, null, isInstalled = false),
                    ),
                    otherPlanNamesByApp = mapOf(insta to listOf("Social Media")),
                    onToggleApp = { toggled.add(it) },
                    onDone = {},
                )
            }
        }

        // Deinstallierte App im Plan bleibt sichtbar und ausgegraut beschriftet
        rule.onNodeWithTag(AppPickerTags.row(gone.value))
            .assertIsDisplayed()
            .assertTextContains("deinstalliert", substring = true)

        // Hinweis bei bereits in anderem Plan verwendeter App (UI-32)
        rule.onNodeWithTag(AppPickerTags.otherPlansHint(insta.value), useUnmergedTree = true)
            .assertIsDisplayed()
            .assertTextContains("Social Media", substring = true)

        // Suche filtert Liste
        rule.onNodeWithTag(AppPickerTags.SEARCH).performTextInput("tik")
        rule.waitForIdle()
        rule.onNodeWithTag(AppPickerTags.row(tiktok.value)).assertIsDisplayed()
        rule.onNodeWithTag(AppPickerTags.row(insta.value)).assertDoesNotExist()

        // Mehrfachauswahl ruft Callback auf
        rule.onNodeWithTag(AppPickerTags.row(tiktok.value)).performClick()
        assertEquals(listOf(tiktok), toggled)
    }

    @Test
    fun `200 Prozent Schriftgroesse und TalkBack-Beschriftungen in der App-Auswahl`() {
        val insta = PackageName("com.example.insta")
        rule.setContent {
            val base = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(base.density, fontScale = 2.0f)) {
                MaterialTheme {
                    AppPickerScreen(
                        selectableApps = listOf(InstalledAppInfo(insta, "Instagram")),
                        selectedPackages = emptySet(),
                        resolvedApps = emptyMap(),
                        otherPlanNamesByApp = emptyMap(),
                        onToggleApp = {},
                        onDone = {},
                    )
                }
            }
        }

        val back = rule.onNodeWithTag(AppPickerTags.BACK).assertIsDisplayed()
        assertTrue(back.getUnclippedBoundsInRoot().width >= 48.dp)
        assertTrue(back.getUnclippedBoundsInRoot().height >= 48.dp)
        assertNotNull(back.fetchSemanticsNode().config[SemanticsProperties.ContentDescription])

        val info = rule.onNodeWithTag(AppPickerTags.INFO).assertIsDisplayed()
        assertTrue(info.getUnclippedBoundsInRoot().width >= 48.dp)
        assertTrue(info.getUnclippedBoundsInRoot().height >= 48.dp)
        assertNotNull(info.fetchSemanticsNode().config[SemanticsProperties.ContentDescription])

        val done = rule.onNodeWithTag(AppPickerTags.DONE).assertIsDisplayed()
        assertTrue(done.getUnclippedBoundsInRoot().height >= 48.dp)
    }
}
