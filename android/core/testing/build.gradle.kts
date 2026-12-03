// Fakes shared by the tests of every module (ADR 0003, ADR 0013). Only test source sets depend on
// this module.
plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "dev.neoneon.btlb.core.testing"
    compileSdk = libs.versions.android.compileSdk.get().toInt()
    compileSdkMinor = libs.versions.android.compileSdkMinor.get().toInt()

    defaultConfig {
        minSdk = libs.versions.android.minSdk.get().toInt()
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    api(project(":core:model"))
    api(project(":core:paper"))
    api(project(":core:data"))

    // MainDispatcherRule, for view model tests
    api(libs.junit)
    api(libs.kotlinx.coroutines.test)
}
