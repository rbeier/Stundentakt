package de.stundentakt.buildlogic

import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction

@CacheableTask
abstract class CheckManifestPermissionsTask : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val mergedManifest: RegularFileProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val allowList: RegularFileProperty

    @TaskAction
    fun check() {
        val found = ManifestGuard.declaredPermissions(mergedManifest.get().asFile)
        val allowed = ManifestGuard.readAllowList(allowList.get().asFile)
        val violations = ManifestGuard.violations(found, allowed, "Berechtigung", allowList.get().asFile.name)
        if (violations.isNotEmpty()) {
            throw GradleException(
                "checkManifestPermissions fehlgeschlagen:\n" + violations.joinToString("\n") { "  - $it" },
            )
        }
    }
}

@CacheableTask
abstract class CheckExportedComponentsTask : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val mergedManifest: RegularFileProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val allowList: RegularFileProperty

    @TaskAction
    fun check() {
        val found = ManifestGuard.exportedComponents(mergedManifest.get().asFile)
        val allowed = ManifestGuard.readAllowList(allowList.get().asFile)
        val violations = ManifestGuard.violations(found, allowed, "Exportierte Komponente", allowList.get().asFile.name)
        if (violations.isNotEmpty()) {
            throw GradleException(
                "checkExportedComponents fehlgeschlagen:\n" + violations.joinToString("\n") { "  - $it" },
            )
        }
    }
}
