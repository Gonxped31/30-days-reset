// Default engine: AccessibilityService that reads ONLY the foreground package name.
plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "com.thirtydayreset.blocking.accessibility"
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
    testImplementation(libs.bundles.unit.test)
}
