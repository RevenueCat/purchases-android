package com.revenuecat.purchases.android.buildlogic.convention

import com.dropbox.gradle.plugins.dependencyguard.DependencyGuardPluginExtension
import com.revenuecat.purchases.android.buildlogic.ktx.libs
import com.revenuecat.purchases.android.buildlogic.ktx.plugins
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

private val testOnlyDependencies = listOf(
    "junit",
    "mockk",
    "robolectric",
    "assertj",
    "hamcrest",
    "androidx.test",
    "core-testing",
    "ui-test",
    "kotlin-test",
    "kotlinx-coroutines-test",
    "coil-test",
    "mockwebserver",
    "leakcanary",
    "paparazzi",
)

/**
 * Guards the dependencies shipped with a public library against unintended changes. The baseline lives in the
 * module's `dependencies` folder and is updated with `./gradlew dependencyGuardBaseline`.
 */
internal fun Project.configureDependencyGuard() {
    applyDependencyGuard()

    extensions.configure<DependencyGuardPluginExtension> {
        guardShippedConfiguration("defaultsReleaseRuntimeClasspath")
    }
}

internal fun Project.applyDependencyGuard() {
    pluginManager.apply(libs.plugins.dependencyGuard.get().pluginId)
}

fun DependencyGuardPluginExtension.guardShippedConfiguration(name: String) {
    configuration(name) {
        allowedFilter = { dependency ->
            testOnlyDependencies.none { dependency.contains(it, ignoreCase = true) }
        }
    }
}
