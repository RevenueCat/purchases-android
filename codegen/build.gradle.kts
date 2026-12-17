import com.revenuecat.purchases.android.buildlogic.convention.guardShippedConfiguration
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.jvm)
    `java-gradle-plugin`
    alias(libs.plugins.revenuecat.dependency.guard)
}

if (!project.properties["ANDROID_VARIANT_TO_PUBLISH"].toString().contains("customEntitlementComputation")) {
    apply(plugin = "com.vanniktech.maven.publish")
}

kotlin {
    explicitApi()
    jvmToolchain(21)
    // Keep the published plugin usable by consumers running Gradle on Java 17.
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
        freeCompilerArgs.add("-Xjdk-release=17")
    }
}

tasks.withType<JavaCompile>().configureEach {
    options.release.set(17)
}

dependencies {
    implementation(gradleApi())
    implementation(libs.kotlinpoet)
    implementation(libs.json)
    compileOnly(libs.android.gradlePlugin)
    compileOnly(libs.kotlin.gradlePlugin)

    testImplementation(libs.kotlin.test)
    testImplementation(libs.okhttp.mockwebserver)
}

dependencyGuard {
    guardShippedConfiguration("runtimeClasspath")
}

gradlePlugin {
    plugins {
        create("revenuecatCodegen") {
            id = "com.revenuecat.purchases.codegen"
            implementationClass = "com.revenuecat.purchases.codegen.RevenueCatCodeGenPlugin"
        }
    }
}
