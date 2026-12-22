package de.stundentakt.buildlogic

import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.file.RegularFileProperty

abstract class ManifestGuardExtension {
    /** Gemergtes Release-Manifest. */
    abstract val mergedManifest: RegularFileProperty
    abstract val allowedPermissions: RegularFileProperty
    abstract val allowedExported: RegularFileProperty
}

/**
 * Registriert `checkManifestPermissions` und `checkExportedComponents` (ARC-14, ARC-15)
 * und hängt beide an `check` (ARC-43). Die Plugin-Klasse kennt kein Android; das gemergte
 * Manifest wird von aussen verdrahtet.
 */
class ManifestGuardPlugin : Plugin<Project> {
    override fun apply(project: Project) {
        val ext = project.extensions.create("manifestGuard", ManifestGuardExtension::class.java)

        val permissions = project.tasks.register("checkManifestPermissions", CheckManifestPermissionsTask::class.java) {
            group = "verification"
            description = "Prueft die Berechtigungen des gemergten Release-Manifests gegen die Positivliste."
            mergedManifest.set(ext.mergedManifest)
            allowList.set(ext.allowedPermissions)
        }
        val exported = project.tasks.register("checkExportedComponents", CheckExportedComponentsTask::class.java) {
            group = "verification"
            description = "Prueft exportierte Komponenten des gemergten Release-Manifests gegen die Positivliste."
            mergedManifest.set(ext.mergedManifest)
            allowList.set(ext.allowedExported)
        }
        // `check` kommt je nach Projektart aus `base` oder aus dem Android-Plugin.
        project.tasks.matching { it.name == "check" }.configureEach { dependsOn(permissions, exported) }
    }
}
