// Home screen widgets with Jetpack Glance: the next due date and the loans due soonest, built from
// what Room holds (ADR 0017, Step 9). Widgets run in the app's process, so they read the same
// AccountRepository as the screens (ADR 0004).
plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "dev.neoneon.btlb.widget"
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
        // The widget tests read the English and German texts and use an in-memory Room database on
        // Robolectric (ADR 0013)
        unitTests.isIncludeAndroidResources = true
    }
}

dependencies {
    api(project(":core:model"))
    // WidgetDependencies hands the widget the AccountRepository
    api(project(":core:data"))
    // The due status texts (DueStatus.text) and the due date format
    implementation(project(":core:ui"))

    implementation(libs.glance.appwidget)
    implementation(libs.glance.material3)
    implementation(libs.kotlinx.coroutines.core)

    testImplementation(project(":core:testing"))
    testImplementation(libs.glance.appwidget.testing)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.androidx.test.ext.junit)
}
