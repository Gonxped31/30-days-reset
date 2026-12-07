// Unlock keys: NFC sticker (reader mode) with QR-code fallback, behind UnlockKeySource.
plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "com.thirtydayreset.unlock"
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
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.coroutines.play.services)
    // Google code scanner: Play services UI, no CAMERA permission needed in our manifest.
    implementation(libs.play.services.code.scanner)
    // Generates the printable QR code for phones without NFC.
    implementation(libs.zxing.core)
    testImplementation(libs.bundles.unit.test)
}
