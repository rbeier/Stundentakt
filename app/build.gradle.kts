import com.android.build.api.artifact.SingleArtifact

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.androidx.room)
    id("jacoco")
    id("stundentakt.manifest-guard")
}

android {
    namespace = "de.stundentakt"
    // ARC-02: aktuelle stabile API; die Abhängigkeiten verlangen mindestens 37.1.
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

    defaultConfig {
        applicationId = "de.stundentakt"
        minSdk = 31 // ARC-01
        targetSdk = 37
        versionCode = 2
        versionName = "1.0.1"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        debug {
            // Parallel neben dem Produktions-Build (de.stundentakt) auf Testgeräten installierbar.
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-dev"
            enableUnitTestCoverage = true
        }
        release {
            // ARC-42, PRIV-14: R8 mit Log-Entfernung (siehe proguard-rules.pro)
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // Reproduzierbarer Build (ARC-40, ADR-0001): keine VCS-Info (version-control-info.textproto) im APK.
            vcsInfo.include = false
        }
    }

    // Reproduzierbarer Build (ARC-40, ADR-0001): keine Signatur-Blobs und keine VCS-Info im APK.
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true // Robolectric
        // ForbiddenAccessTest liest src/main; ohne diese Eingabe bliebe der Test "up to date".
        unitTests.all { it.inputs.dir("src/main").withPropertyName("productionSources") }

        managedDevices {
            localDevices {
                // ARC-57: Emulator-Konfiguration liegt im Repository.
                create("pixel8api37") {
                    device = "Pixel 8"
                    apiLevel = 37
                    systemImageSource = "aosp-atd"
                }
            }
        }
    }
}

// ARC-55: Room exportiert seine Schemata ins Repository (app/schemas, eingecheckt).
room {
    schemaDirectory("$projectDir/schemas")
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material3)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.room.runtime)
    ksp(libs.androidx.room.compiler)
    implementation(libs.androidx.datastore.preferences)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.turbine)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.androidx.test.ext.junit)
    // Compose-Oberflächentests unter Robolectric (kein Gerät nötig); ARC-52.
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)

    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.room.testing)
    androidTestImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(libs.turbine)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    // room-testing (MigrationTestHelper) braucht kotlinx-serialization >= 1.8; die Instrumentierungs-
    // Klassenpfade spiegeln den Debug-Laufzeit-Klassenpfad (konsistente Auflösung), sonst bliebe 1.7.3.
    // Nur Debug: gelangt nicht in den Release-Build.
    debugImplementation(libs.kotlinx.serialization.core)
}

// --- Build-Wächter (ARC-14, ARC-15, ARC-43) ---------------------------------------------
// Geprüft wird das gemergte RELEASE-Manifest, nicht die Quelle.
manifestGuard {
    allowedPermissions.set(rootProject.layout.projectDirectory.file("build-config/allowed-permissions.txt"))
    allowedExported.set(rootProject.layout.projectDirectory.file("build-config/allowed-exported.txt"))
}

androidComponents {
    onVariants(selector().withBuildType("release")) { variant ->
        manifestGuard.mergedManifest.set(variant.artifacts.get(SingleArtifact.MERGED_MANIFEST))
    }
}

// --- Abdeckung (ARC-53, ADR-0013): Schwelle NUR für de.stundentakt.domain ----------------
jacoco {
    toolVersion = libs.versions.jacoco.get()
}

val debugClasses = fileTree(layout.buildDirectory.dir("intermediates/built_in_kotlinc/debug/compileDebugKotlin/classes")) {
    exclude("**/R.class", "**/R\$*.class", "**/BuildConfig.*")
}
val unitTestExec = layout.buildDirectory.file("outputs/unit_test_code_coverage/debugUnitTest/testDebugUnitTest.exec")

// Beobachtung für alle Pakete, kein Tor.
val jacocoUnitTestReport = tasks.register<JacocoReport>("jacocoUnitTestReport") {
    group = "verification"
    description = "Abdeckungsbericht über alle Pakete (nur Beobachtung)."
    dependsOn("testDebugUnitTest")
    executionData.setFrom(unitTestExec)
    classDirectories.setFrom(debugClasses)
    reports {
        xml.required.set(true)
        html.required.set(true)
    }
}

// Tor: mindestens 90 % Zweigabdeckung in de.stundentakt.domain.
val verifyDomainCoverage = tasks.register<JacocoCoverageVerification>("verifyDomainCoverage") {
    group = "verification"
    description = "Erzwingt >= 90 % Zweigabdeckung in de.stundentakt.domain."
    dependsOn("testDebugUnitTest")
    executionData.setFrom(unitTestExec)
    classDirectories.setFrom(debugClasses.matching { include("de/stundentakt/domain/**") })
    violationRules {
        rule {
            element = "BUNDLE"
            limit {
                counter = "BRANCH"
                value = "COVEREDRATIO"
                minimum = "0.90".toBigDecimal()
            }
        }
    }
}

tasks.named("check") {
    dependsOn(verifyDomainCoverage, jacocoUnitTestReport)
}
