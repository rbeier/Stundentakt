plugins {
    `kotlin-dsl`
}

gradlePlugin {
    plugins {
        register("manifestGuard") {
            id = "stundentakt.manifest-guard"
            implementationClass = "de.stundentakt.buildlogic.ManifestGuardPlugin"
        }
    }
}

dependencies {
    testImplementation(libs.junit)
    testImplementation(gradleTestKit())
}

tasks.test {
    // Die TestKit-Tests brauchen den Plugin-Klassenpfad aus java-gradle-plugin.
    useJUnit()
}
