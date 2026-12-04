plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.kotlin.serialization)
}

// Builds against a released SDK from Maven Central instead of the local modules, e.g.
// `./gradlew :test-apps:paywallfixtures:assembleDebug -PPAYWALL_FIXTURES_SDK_VERSION=10.21.0`.
val releasedSdkVersion = providers.gradleProperty("PAYWALL_FIXTURES_SDK_VERSION").orNull

// The injectedWorkflow overload that takes every offering is public from 10.27.0. Older releases take one.
val injectsAllOfferings = releasedSdkVersion?.split('.')?.let { (major, minor) ->
    major.toInt() > 10 || (major.toInt() == 10 && minor.toInt() >= 27)
} ?: true

android {
    namespace = "com.revenuecat.paywallfixtures"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.revenuecat.paywallfixtures"
        minSdk = 24
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"
        missingDimensionStrategy("apis", "defaults")
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
    }
    val injectionSources = if (injectsAllOfferings) "src/allOfferings/java" else "src/singleOffering/java"
    sourceSets["main"].kotlin.directories.add(injectionSources)
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_11)
    }
}

dependencies {
    if (releasedSdkVersion != null) {
        implementation("com.revenuecat.purchases:purchases:$releasedSdkVersion")
        implementation("com.revenuecat.purchases:purchases-ui:$releasedSdkVersion")
    } else {
        implementation(project(":purchases"))
        implementation(project(":ui:revenuecatui"))
    }

    implementation(libs.kotlinx.serialization.json)
    implementation(libs.activity.compose)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
}
