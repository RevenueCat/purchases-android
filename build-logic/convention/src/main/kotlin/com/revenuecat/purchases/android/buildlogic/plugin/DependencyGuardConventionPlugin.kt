package com.revenuecat.purchases.android.buildlogic.plugin

import com.revenuecat.purchases.android.buildlogic.convention.applyDependencyGuard
import org.gradle.api.Plugin
import org.gradle.api.Project

/**
 * Convention plugin for published modules that are not Android libraries. Applies Dependency Guard and makes
 * `guardShippedConfiguration` available to the build script, which chooses the configurations to guard.
 */
class DependencyGuardConventionPlugin : Plugin<Project> {

    override fun apply(target: Project) = target.applyDependencyGuard()
}
