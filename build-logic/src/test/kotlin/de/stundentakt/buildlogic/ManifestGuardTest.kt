package de.stundentakt.buildlogic

import org.gradle.testkit.runner.GradleRunner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/**
 * Automatisierte Negativtests der Build-Waechter (Plan 01): Die echten Gradle-Tasks laufen
 * gegen synthetische gemergte Manifeste, und der Build muss bei jeder Verletzung scheitern.
 */
class ManifestGuardTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private val cleanManifest = manifest(
        permissions = listOf(
            "android.permission.BIND_ACCESSIBILITY_SERVICE",
            "android.permission.SYSTEM_ALERT_WINDOW",
            "android.permission.RECEIVE_BOOT_COMPLETED",
            "android.permission.POST_NOTIFICATIONS",
        ),
        components = """<activity android:name="de.stundentakt.ui.MainActivity" android:exported="true"/>
            <service android:name="x.Intern" android:exported="false"/>""",
    )

    @Test
    fun cleanManifestPasses() {
        val result = runCheck(cleanManifest, expectFailure = false)
        assertTrue(result.output, result.output.contains("BUILD SUCCESSFUL"))
    }

    @Test
    fun internetPermissionFromDependencyBreaksBuild() {
        // So sieht es im gemergten Manifest aus, wenn eine Abhaengigkeit INTERNET einschleust.
        val merged = manifest(
            permissions = listOf(
                "android.permission.SYSTEM_ALERT_WINDOW",
                "android.permission.INTERNET",
            ),
            components = "",
        )
        val result = runCheck(merged, expectFailure = true)
        assertTrue(result.output, result.output.contains("checkManifestPermissions fehlgeschlagen"))
        assertTrue(result.output, result.output.contains("android.permission.INTERNET"))
    }

    @Test
    fun sdk23PermissionVariantIsAlsoChecked() {
        val merged = manifest(
            permissions = emptyList(),
            components = "",
            extra = """<uses-permission-sdk-23 android:name="android.permission.ACCESS_NETWORK_STATE"/>""",
        )
        val result = runCheck(merged, expectFailure = true)
        assertTrue(result.output, result.output.contains("android.permission.ACCESS_NETWORK_STATE"))
    }

    @Test
    fun additionalExportedActivityBreaksBuild() {
        val merged = manifest(
            permissions = emptyList(),
            components = """<activity android:name="de.stundentakt.ui.MainActivity" android:exported="true"/>
                <activity android:name="de.stundentakt.ui.Schmuggel" android:exported="true"/>""",
        )
        val result = runCheck(merged, expectFailure = true)
        assertTrue(result.output, result.output.contains("checkExportedComponents fehlgeschlagen"))
        assertTrue(result.output, result.output.contains("de.stundentakt.ui.Schmuggel"))
    }

    @Test
    fun exportedProviderAndReceiverAreCaught() {
        val found = ManifestGuard.exportedComponents(
            write(
                manifest(
                    permissions = emptyList(),
                    components = """<provider android:name="a.P" android:exported="true"/>
                        <receiver android:name="a.R" android:exported="true"/>
                        <receiver android:name="a.Ok" android:exported="false"/>""",
                ),
            ),
        )
        assertEquals(setOf("a.P", "a.R"), found)
    }

    @Test
    fun allowListIgnoresCommentsAndBlankLines() {
        val f = tmp.newFile().apply { writeText("# Kopf\n\nfoo # Zusatz\n  bar  \n") }
        assertEquals(setOf("foo", "bar"), ManifestGuard.readAllowList(f))
    }

    private fun manifest(permissions: List<String>, components: String, extra: String = ""): String {
        val perms = permissions.joinToString("\n") { """<uses-permission android:name="$it"/>""" }
        return """<?xml version="1.0" encoding="utf-8"?>
            <manifest xmlns:android="http://schemas.android.com/apk/res/android" package="de.stundentakt">
                $perms
                $extra
                <application>
                    $components
                </application>
            </manifest>"""
    }

    private fun write(xml: String): File = tmp.newFile().apply { writeText(xml) }

    private fun runCheck(mergedManifestXml: String, expectFailure: Boolean) =
        run {
            val dir = tmp.newFolder()
            File(dir, "merged.xml").writeText(mergedManifestXml)
            File(dir, "allowed-permissions.txt").writeText(
                """# Positivliste
                android.permission.BIND_ACCESSIBILITY_SERVICE
                android.permission.SYSTEM_ALERT_WINDOW
                android.permission.RECEIVE_BOOT_COMPLETED
                android.permission.POST_NOTIFICATIONS
                """.trimIndent(),
            )
            File(dir, "allowed-exported.txt").writeText("de.stundentakt.ui.MainActivity\n")
            File(dir, "settings.gradle").writeText("rootProject.name = 'fixture'\n")
            File(dir, "build.gradle").writeText(
                """
                plugins {
                    id 'base'
                    id 'stundentakt.manifest-guard'
                }
                manifestGuard {
                    mergedManifest = file('merged.xml')
                    allowedPermissions = file('allowed-permissions.txt')
                    allowedExported = file('allowed-exported.txt')
                }
                """.trimIndent(),
            )
            val runner = GradleRunner.create()
                .withProjectDir(dir)
                .withPluginClasspath()
                .withArguments("check", "--stacktrace")
            if (expectFailure) runner.buildAndFail() else runner.build()
        }
}
