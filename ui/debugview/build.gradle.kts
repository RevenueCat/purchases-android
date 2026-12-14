import org.gradle.api.tasks.testing.Test

plugins {
    alias(libs.plugins.revenuecat.public.library)
    alias(libs.plugins.paparazzi)
    alias(libs.plugins.compose.compiler)
}

android {
    namespace = "com.revenuecat.purchases.ui.debugview"

    defaultConfig {
        minSdk = 23
    }

    buildFeatures {
        compose = true
    }
}

dependencies {
    implementation(project(":purchases"))

    implementation(libs.androidx.core)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material)
    implementation(libs.compose.material3)

    debugImplementation(libs.compose.ui.tooling)
    debugImplementation(libs.androidx.test.compose.manifest)

    testImplementation(libs.androidx.appcompat)
    testImplementation(project(":test-support:snapshots"))
    testImplementation(libs.androidx.lifecycle.runtime.ktx)
    testImplementation(libs.androidx.test.espresso.core)
    testImplementation(libs.androidx.test.runner)
    testImplementation(libs.androidx.test.rules)
    testImplementation(libs.androidx.test.junit)

    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.androidx.test.compose)

    testImplementation(libs.assertJ)
    testImplementation(libs.mockk.android)
    testImplementation(libs.mockk.agent)

    testImplementation(libs.androidx.legacy.core.ui)
}

// Same rule as in ui/revenuecatui: snapshot tests only run through Paparazzi's record/verify tasks.
val paparazziTaskRequested = gradle.startParameter.taskNames.any { it.contains("Paparazzi") }
if (!paparazziTaskRequested) {
    tasks.withType<Test>().configureEach {
        filter.excludeTestsMatching("com.revenuecat.purchases.ui.debugview.DebugViewSnapshotTest")
        filter.isFailOnNoMatchingTests = false
    }
}
