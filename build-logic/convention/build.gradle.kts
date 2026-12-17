import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

plugins {
    `kotlin-dsl`
}

group = "com.revenuecat.purchases.android.buildlogic"

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

tasks.withType<KotlinCompile>().configureEach {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    compileOnly(libs.android.gradlePlugin)
    compileOnly(libs.kotlin.gradlePlugin)
    compileOnly(libs.dependencyGuard.gradlePlugin)
}

gradlePlugin {
    plugins {
        register("PublicLibrary") {
            id = "revenuecat-public-library"
            implementationClass =
                "com.revenuecat.purchases.android.buildlogic.plugin.PublicLibraryConventionPlugin"
        }
        register("DependencyGuard") {
            id = "revenuecat-dependency-guard"
            implementationClass =
                "com.revenuecat.purchases.android.buildlogic.plugin.DependencyGuardConventionPlugin"
        }
        register("AndroidApplication") {
            id = "revenuecat-android-application"
            implementationClass =
                "com.revenuecat.purchases.android.buildlogic.plugin.AndroidApplicationConventionPlugin"
        }
        register("ApiTesterApplication") {
            id = "revenuecat-api-tester-application"
            implementationClass =
                "com.revenuecat.purchases.android.buildlogic.plugin.ApiTesterApplicationConventionPlugin"
        }
    }
}
