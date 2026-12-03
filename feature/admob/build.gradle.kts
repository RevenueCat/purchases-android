plugins {
    alias(libs.plugins.revenuecat.public.library)
    alias(libs.plugins.poko)
}

metalava {
    filename.set("api.txt")
}

android {
    namespace = "com.revenuecat.purchases.admob"

    defaultConfig {
        missingDimensionStrategy("apis", "defaults")
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
        unitTests.isIncludeAndroidResources = true
    }
}

dependencies {
    implementation(project(":purchases"))
    // The checkpoint presenters implement the Checkpoints API of the UI module. An app that uses them has the UI
    // module already; an app that only tracks ads should not get it through this adapter.
    compileOnly(project(":ui:revenuecatui"))
    implementation(libs.google.mobile.ads)

    testImplementation(libs.bundles.test)
    testImplementation(project(":ui:revenuecatui"))
    testImplementation(libs.google.mobile.ads)
}
