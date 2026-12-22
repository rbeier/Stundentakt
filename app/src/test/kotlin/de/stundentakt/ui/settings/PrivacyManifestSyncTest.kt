package de.stundentakt.ui.settings

import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Gleichen den Datenschutz-Bildschirm (PRIV-40, ROB-30) gegen das gemergte Manifest ab,
 * damit angezeigte Berechtigungen und Wirklichkeit nicht auseinanderlaufen.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], qualifiers = "de-w411dp-h915dp")
class PrivacyManifestSyncTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private fun readDeclaredPermissionsFromMergedManifest(): Set<String> {
        val candidates = listOf(
            File("build/intermediates/merged_manifest/release/processReleaseMainManifest/AndroidManifest.xml"),
            File("build/intermediates/merged_manifest/debug/processDebugMainManifest/AndroidManifest.xml"),
        )
        val manifest = candidates.firstOrNull { it.isFile }
            ?: error("Kein gemergtes Manifest gefunden. Gesucht in: ${candidates.map { it.path }}")

        val doc = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
            .newDocumentBuilder()
            .parse(manifest)

        val result = linkedSetOf<String>()
        val usesPermissions = doc.getElementsByTagName("uses-permission")
        for (i in 0 until usesPermissions.length) {
            val el = usesPermissions.item(i) as Element
            val name = el.getAttributeNS(ANDROID_NS, "name").ifEmpty { el.getAttribute("android:name") }
            if (name.isNotBlank()) result.add(name)
        }
        listOf("service", "receiver", "activity", "provider").forEach { tag ->
            val nodes = doc.getElementsByTagName(tag)
            for (i in 0 until nodes.length) {
                val el = nodes.item(i) as Element
                val perm = el.getAttributeNS(ANDROID_NS, "permission").ifEmpty { el.getAttribute("android:permission") }
                if (perm.isNotBlank()) result.add(perm)
            }
        }
        return result
    }

    @Test
    fun `Datenschutz-Bildschirm nennt alle vier Berechtigungen aus dem gemergten Manifest und alle Umgehungen`() {
        val manifestPermissions = readDeclaredPermissionsFromMergedManifest()
        val expectedShortNames = setOf(
            "BIND_ACCESSIBILITY_SERVICE",
            "SYSTEM_ALERT_WINDOW",
            "RECEIVE_BOOT_COMPLETED",
            "POST_NOTIFICATIONS",
        )
        val manifestShortNames = manifestPermissions.map { it.substringAfterLast('.') }.toSet()
        assertEquals(
            "Gemergtes Manifest enthält unerwartete Berechtigungen: $manifestPermissions",
            expectedShortNames,
            manifestShortNames,
        )

        rule.setContent {
            MaterialTheme {
                PrivacyScreen(onBack = {})
            }
        }
        rule.waitForIdle()

        // Jede Berechtigung aus dem gemergten Manifest ist namentlich auf dem Bildschirm sichtbar.
        manifestShortNames.forEach { shortName ->
            val tag = PrivacyTags.permissionCard(shortName)
            rule.onNodeWithTag(PrivacyTags.LIST).performScrollToNode(hasTestTag(tag))
            val node = rule.onNodeWithTag(tag).assertIsDisplayed().fetchSemanticsNode()
            val text = collectText(node)
            assertTrue("Berechtigung '$shortName' fehlt in Karte '$tag': $text", text.contains(shortName))
        }

        // Alle sieben bewusst nicht abgesicherten Umgehungen aus 08-robustheit.md sind sichtbar.
        val expectedBypasses = listOf("uninstall", "accessibility", "profiles", "browser", "clone", "other_app", "reset")
        expectedBypasses.forEach { key ->
            val tag = PrivacyTags.bypassCard(key)
            rule.onNodeWithTag(PrivacyTags.LIST).performScrollToNode(hasTestTag(tag))
            rule.onNodeWithTag(tag).assertIsDisplayed()
        }
    }

    @Test
    fun `200 Prozent Schriftgroesse im Datenschutz-Bildschirm bleibt bedienbar`() {
        rule.setContent {
            val base = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(base.density, fontScale = 2.0f)) {
                MaterialTheme {
                    PrivacyScreen(onBack = {})
                }
            }
        }
        rule.waitForIdle()

        assertTrue(rule.onNodeWithTag(PrivacyTags.BACK).getUnclippedBoundsInRoot().height >= 48.dp)
        rule.onNodeWithTag(PrivacyTags.LIST)
            .performScrollToNode(hasTestTag(PrivacyTags.permissionCard("BIND_ACCESSIBILITY_SERVICE")))
        rule.onNodeWithTag(PrivacyTags.permissionCard("BIND_ACCESSIBILITY_SERVICE")).assertIsDisplayed()
    }

    private fun collectText(node: androidx.compose.ui.semantics.SemanticsNode): String {
        val own = if (node.config.contains(SemanticsProperties.Text)) {
            node.config[SemanticsProperties.Text].joinToString(" ") { it.text }
        } else {
            ""
        }
        return (listOf(own) + node.children.map(::collectText))
            .filter { it.isNotBlank() }
            .joinToString(" ")
    }

    companion object {
        private const val ANDROID_NS = "http://schemas.android.com/apk/res/android"
    }
}
