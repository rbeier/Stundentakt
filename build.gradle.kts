plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.androidx.room) apply false
}

// Die Build-Wächter selbst (build-logic) werden mit `check` mitgeprüft (PLAN-01: Negativtests).
tasks.register("check") {
    group = "verification"
    dependsOn(gradle.includedBuild("build-logic").task(":check"))
}
