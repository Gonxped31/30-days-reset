// Fallback engine: UsageStatsManager polling + overlay from a foreground service.
// Bundled with -Preset.blocking=usagestats. CI builds it on every PR so it never rots.
plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "com.thirtydayreset.blocking.usagestats"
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
    api(project(":blocking:api"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.service)
    testImplementation(libs.bundles.unit.test)
}
