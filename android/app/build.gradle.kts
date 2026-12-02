// The BTLB app: the application with its container of dependencies, MainActivity, the manifest
// and the app icon (ADR 0003, ADR 0004).
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "dev.neoneon.btlb"
    compileSdk = libs.versions.android.compileSdk.get().toInt()

    defaultConfig {
        // Can never change once the app is on Google Play (ADR 0003)
        applicationId = "dev.neoneon.btlb"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        // Raised for every build that goes to testers; versionName is the milestone's version with
        // a testing suffix (ADR 0015)
        versionCode = 1
        versionName = "1.0.0-beta.1"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    androidResources {
        // Only the app's languages, so libraries' texts don't show in a language the app doesn't
        // have yet (ADR 0012)
        localeFilters += setOf("en", "de")
    }

    buildTypes {
        release {
            // R8; JNA and the uniffi bindings bring their keep rules with core/paper.
            // Signing is set up locally with the upload key, never in the repository (ADR 0015).
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }
}

dependencies {
    implementation(project(":core:data"))
    implementation(project(":core:paper"))
    implementation(project(":core:ui"))
    implementation(project(":feature:accounts"))

    implementation(libs.activity.compose)
    implementation(libs.kotlinx.coroutines.core)

    // The smoke test with the real libpaper, database and credential store (ADR 0013)
    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.compose.ui.test.junit4)
    androidTestImplementation(libs.compose.ui.test.junit4.accessibility)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.kotlinx.coroutines.test)
}
