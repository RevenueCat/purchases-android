import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
}

val localProperties = Properties().apply {
    val localPropsFile = rootProject.file("local.properties")
    if (localPropsFile.exists()) {
        localPropsFile.inputStream().use { load(it) }
    }
}

fun resolveProperty(name: String, default: String): String {
    val projectProp = project.findProperty(name) as? String
    if (projectProp != null) return projectProp
    return localProperties.getProperty(name) ?: default
}

android {
    namespace = "com.revenuecat.e2etests"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.revenuecat.e2etests"
        minSdk = 24
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"
        missingDimensionStrategy("apis", "defaults")

        buildConfigField(
            "String",
            "API_KEY",
            "\"${resolveProperty("MAESTRO_TEST_STORE_API_KEY", "api_key_to_replace")}\"",
        )
    }

    buildTypes {
        release {
            // Minified so the Maestro e2e flow exercises the SDK's consumer R8 rules end-to-end.
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // Debug signing so CI/Maestro can install the minified APK without release secrets;
            // this app is a test target only, never published.
            signingConfig = signingConfigs.getByName("debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_11)
    }
}

dependencies {
    implementation(project(":purchases"))
    implementation(project(":ui:debugview"))
    implementation(project(":ui:revenuecatui"))

    // Not used directly. Bundling org.json:json makes R8 treat it as app code in the minified build,
    // which guards the SDK's org.json consumer rule against the framework's copy shadowing it at runtime.
    releaseImplementation(libs.json)

    implementation(libs.androidx.core)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.activity.compose)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.material.icons.core)
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)
    debugImplementation(libs.compose.ui.tooling)
    debugImplementation(libs.androidx.test.compose.manifest)
}
