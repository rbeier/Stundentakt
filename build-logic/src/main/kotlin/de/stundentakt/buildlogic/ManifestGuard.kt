package de.stundentakt.buildlogic

import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Reine Logik der Build-Wächter (PRIV-11, PRIV-16, ARC-14, ARC-15). Kein Gradle-Bezug,
 * damit sie ohne Build testbar ist.
 */
object ManifestGuard {
    private const val ANDROID_NS = "http://schemas.android.com/apk/res/android"
    private val COMPONENT_TAGS = listOf("activity", "activity-alias", "service", "receiver", "provider")
    private val PERMISSION_TAGS = listOf("uses-permission", "uses-permission-sdk-23")

    /** Liest eine Positivliste: ein Eintrag je Zeile, `#` leitet einen Kommentar ein. */
    fun readAllowList(file: File): Set<String> =
        file.readLines()
            .map { it.substringBefore('#').trim() }
            .filter { it.isNotEmpty() }
            .toSet()

    fun declaredPermissions(manifest: File): Set<String> = elements(manifest, PERMISSION_TAGS)
        .mapNotNull { it.getAttributeNS(ANDROID_NS, "name").takeIf(String::isNotEmpty) }
        .toSet()

    /** Namen aller Komponenten mit `android:exported="true"`. */
    fun exportedComponents(manifest: File): Set<String> = elements(manifest, COMPONENT_TAGS)
        .filter { it.getAttributeNS(ANDROID_NS, "exported") == "true" }
        .map { it.getAttributeNS(ANDROID_NS, "name") }
        .toSet()

    /** Fehlermeldungen; leer, wenn alles auf der Positivliste steht. */
    fun violations(found: Set<String>, allowed: Set<String>, kind: String, allowListName: String): List<String> =
        (found - allowed).sorted().map {
            "$kind nicht auf der Positivliste ($allowListName): $it"
        }

    private fun elements(manifest: File, tags: List<String>): List<Element> {
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
            // Keine externen Entitäten: das Manifest stammt aus dem Build, aber sicher ist sicher.
            setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
        }
        val doc = factory.newDocumentBuilder().parse(manifest)
        return tags.flatMap { tag ->
            val nodes = doc.getElementsByTagName(tag)
            (0 until nodes.length).map { nodes.item(it) as Element }
        }
    }
}
