// The ONLY module allowed to talk to Firebase. It knows nothing about letters, blocked apps or
// stickers: it must not depend on :core:data (scripts/check-privacy.sh enforces this).
// Everything it uploads is a MemberStatus or group metadata, mirrored by firebase/firestore.rules.
plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "com.thirtydayreset.core.remote"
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
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.auth)
    implementation(libs.firebase.firestore)
    implementation(libs.firebase.appcheck.playintegrity)
    debugImplementation(libs.firebase.appcheck.debug)
    implementation(libs.kotlinx.coroutines.play.services)
    api(libs.kotlinx.coroutines.android)

    testImplementation(libs.bundles.unit.test)
}
