// On-device data: encrypted Room DB (SQLCipher, key wrapped by Android Keystore) + repositories.
// MUST NOT depend on Firebase or :core:remote. scripts/check-privacy.sh enforces this.
plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.ksp)
    alias(libs.plugins.room)
}

android {
    namespace = "com.thirtydayreset.core.data"
    compileSdk {
        version =
            release(
                libs.versions.compileSdk
                    .get()
                    .toInt(),
            ) {
                minorApiLevel =
                    libs.versions.compileSdkMinor
                        .get()
                        .toInt()
            }
    }
    defaultConfig {
        minSdk =
            libs.versions.minSdk
                .get()
                .toInt()
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    // In-memory fakes of every repository, for ViewModel tests and previews in other modules.
    testFixtures {
        enable = true
    }
}

room {
    // Exported schemas are committed; every schema change needs a migration + migration test.
    schemaDirectory("$projectDir/schemas")
}

dependencies {
    implementation(libs.room.runtime)
    ksp(libs.room.compiler)
    implementation(libs.sqlcipher.android)
    implementation(libs.androidx.sqlite)
    // Flow appears in the public repository interfaces.
    api(libs.kotlinx.coroutines.android)

    testFixturesImplementation(libs.kotlinx.coroutines.android)

    testImplementation(libs.bundles.unit.test)
    // SQLCipher is native: DB/encryption tests run on a device (connectedDebugAndroidTest).
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(libs.kotlin.test)
}
