plugins {
    alias(libs.plugins.revenuecat.public.library)
}

metalava {
    filename.set("api.txt")
}

android {
    namespace = "com.revenuecat.purchases.admob.nextgen"

    defaultConfig {
        missingDimensionStrategy("apis", "defaults")
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

dependencies {
    implementation(project(":purchases"))
    // The checkpoint presenters implement the Checkpoints API of the UI module. An app that uses them has the UI
    // module already; an app that only tracks ads should not get it through this adapter.
    compileOnly(project(":ui:revenuecatui"))
    compileOnly(libs.google.mobile.ads.next.gen.minimum)

    testImplementation(libs.bundles.test)
    testImplementation(project(":ui:revenuecatui"))
    testImplementation(libs.google.mobile.ads.next.gen)
}
