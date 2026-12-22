package de.stundentakt.system

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Plan 05, Erfolgskriterium: die Dienstkonfiguration enthält nachweislich
 * `canRetrieveWindowContent="false"` und nur `typeWindowStateChanged` (ENF-01, ENF-02, PRIV-15).
 * Liest die Quelldateien, wie `ForbiddenAccessTest`; Arbeitsverzeichnis ist `app/`.
 */
class ServiceConfigurationTest {
    private val ns = "http://schemas.android.com/apk/res/android"

    private fun parse(path: String): Element {
        val file = File(path)
        assertTrue("${file.absolutePath} fehlt", file.isFile)
        val f = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
        return f.newDocumentBuilder().parse(file).documentElement
    }

    private val config get() = parse("src/main/res/xml/accessibility_service_config.xml")

    @Test
    fun windowContentIsNotRetrieved() {
        assertEquals("false", config.getAttributeNS(ns, "canRetrieveWindowContent"))
    }

    @Test
    fun onlyWindowStateChangedIsSubscribed() {
        assertEquals("typeWindowStateChanged", config.getAttributeNS(ns, "accessibilityEventTypes"))
    }

    @Test
    fun noFlagsAndNoFurtherCapabilitiesAreRequested() {
        val attrs = (0 until config.attributes.length).map { config.attributes.item(it).localName }.toSet()
        assertFalse("accessibilityFlags (u. a. flagRetrieveInteractiveWindows)", "accessibilityFlags" in attrs)
        val forbidden = setOf("canPerformGestures", "canRequestTouchExplorationMode", "canRequestFilterKeyEvents", "canControlMagnification", "canTakeScreenshot", "packageNames")
        assertEquals(emptySet<String>(), attrs intersect forbidden)
    }

    @Test
    fun manifestRegistersServiceWithBindPermissionAndConfig() {
        val manifest = parse("src/main/AndroidManifest.xml")
        val services = manifest.getElementsByTagName("service")
        val service = (0 until services.length).map { services.item(it) as Element }
            .single { it.getAttributeNS(ns, "name") == ".system.StundentaktAccessibilityService" }
        assertEquals("android.permission.BIND_ACCESSIBILITY_SERVICE", service.getAttributeNS(ns, "permission"))
        val meta = service.getElementsByTagName("meta-data").item(0) as Element
        assertEquals("android.accessibilityservice", meta.getAttributeNS(ns, "name"))
        assertEquals("@xml/accessibility_service_config", meta.getAttributeNS(ns, "resource"))
    }

    @Test
    fun bindPermissionIsNotDeclaredAsUsesPermission() {
        val manifest = parse("src/main/AndroidManifest.xml")
        val perms = manifest.getElementsByTagName("uses-permission")
        val names = (0 until perms.length).map { (perms.item(it) as Element).getAttributeNS(ns, "name") }
        assertFalse(names.contains("android.permission.BIND_ACCESSIBILITY_SERVICE"))
    }
}
