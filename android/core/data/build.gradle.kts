// Room, the credential store, the demo account and the repositories the screens and, later,
// workers and widgets use (ADR 0003, ADR 0004, ADR 0007, ADR 0008).
plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.ksp)
    alias(libs.plugins.room)
}

android {
    namespace = "dev.neoneon.btlb.core.data"
    compileSdk = libs.versions.android.compileSdk.get().toInt()
    compileSdkMinor = libs.versions.android.compileSdkMinor.get().toInt()

    defaultConfig {
        minSdk = libs.versions.android.minSdk.get().toInt()
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    testOptions {
        // Robolectric runs the database and credential store tests on the JVM (ADR 0013)
        unitTests.isIncludeAndroidResources = true
    }
}

// Every schema version is exported here and committed, for migrations and their tests (ADR 0007)
room3 {
    schemaDirectory("$projectDir/schemas")
}

dependencies {
    api(project(":core:model"))
    // AccountRepository is created with a PaperGateway
    api(project(":core:paper"))

    // BtlbDatabase extends RoomDatabase, so modules that create it, the app and tests with an
    // in-memory database, compile against Room too
    api(libs.room.runtime)
    ksp(libs.room.compiler)
    implementation(libs.datastore.preferences)
    implementation(libs.tink.android)
    implementation(libs.kotlinx.coroutines.core)

    testImplementation(project(":core:testing"))
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.androidx.test.ext.junit)

    // The credential store with the real Android Keystore, which Robolectric doesn't have, and
    // the migrations with MigrationTestHelper and the schemas in schemas/
    androidTestImplementation(libs.room.testing)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.kotlinx.coroutines.test)
}
