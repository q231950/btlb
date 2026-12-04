// BTLB's Material 3 theme and the Compose parts the features share: due status texts, the
// progress button, icons and the account avatars with their names (ADR 0002, ADR 0003).
plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "dev.neoneon.btlb.core.ui"
    compileSdk = libs.versions.android.compileSdk.get().toInt()
    compileSdkMinor = libs.versions.android.compileSdkMinor.get().toInt()

    defaultConfig {
        minSdk = libs.versions.android.minSdk.get().toInt()
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }

    testOptions {
        // Robolectric reads the English and German texts (ADR 0013)
        unitTests.isIncludeAndroidResources = true
    }
}

dependencies {
    api(project(":core:model"))

    api(platform(libs.compose.bom))
    api(libs.compose.ui)
    api(libs.compose.foundation)
    api(libs.compose.material3)
    api(libs.compose.ui.tooling.preview)
    // FileProvider, which shares RIS files, and the share intents
    implementation(libs.androidx.core)
    // Avatars are decoded off the main thread
    implementation(libs.kotlinx.coroutines.core)
    debugImplementation(libs.compose.ui.tooling)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.androidx.test.ext.junit)
}
