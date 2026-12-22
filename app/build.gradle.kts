import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.google.services)
}

// Exactly one blocking engine module is bundled. Both expose the same
// com.thirtydayreset.blocking.impl.BlockingEngineFactory, so :app code compiles
// against either. See docs/adr/0002-blocking-accessibility-with-fallback.md.
val blockingEngine = providers.gradleProperty("reset.blocking").getOrElse("accessibility")
require(blockingEngine in setOf("accessibility", "usagestats")) {
    "reset.blocking must be 'accessibility' or 'usagestats', was '$blockingEngine'"
}
val inviteHost = providers.gradleProperty("reset.inviteHost").get()
val useFirebaseEmulator = providers.gradleProperty("reset.useFirebaseEmulator").getOrElse("false").toBoolean()

// Upload-key signing (Play App Signing holds the real app signing key; we only have the upload key).
// Locally: keystore.properties in the repo root (git-ignored). In the release workflow: environment
// variables filled from GitHub Secrets (docs/release.md). Without either, release builds are unsigned.
val keystorePropsFile = rootProject.file("keystore.properties")
val keystoreProps = Properties().apply { if (keystorePropsFile.exists()) keystorePropsFile.inputStream().use(::load) }

fun signingValue(
    property: String,
    env: String,
): String? = keystoreProps.getProperty(property) ?: providers.environmentVariable(env).orNull

val uploadStoreFile = signingValue("storeFile", "RESET_UPLOAD_STORE_FILE")

android {
    namespace = "com.thirtydayreset.app"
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
        applicationId = "com.thirtydayreset.app" // OWNER DECISION: permanent once published
        minSdk =
            libs.versions.minSdk
                .get()
                .toInt()
        targetSdk =
            libs.versions.targetSdk
                .get()
                .toInt()
        // Release CI passes -Preset.versionCode / -Preset.versionName derived from the git tag.
        versionCode = providers.gradleProperty("reset.versionCode").get().toInt()
        versionName = providers.gradleProperty("reset.versionName").get()
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        buildConfigField("String", "BLOCKING_ENGINE", "\"$blockingEngine\"")
        buildConfigField("String", "INVITE_HOST", "\"$inviteHost\"")
        // Off in every build type, so subscriptions stay on the in-memory fake. Flip to "true" once the
        // owner has created the product in Play Console and a test purchase has been verified.
        buildConfigField("Boolean", "PLAY_BILLING_ENABLED", "false")
        manifestPlaceholders["inviteHost"] = inviteHost
    }

    signingConfigs {
        if (uploadStoreFile != null) {
            create("upload") {
                storeFile = rootProject.file(uploadStoreFile)
                storePassword = signingValue("storePassword", "RESET_UPLOAD_STORE_PASSWORD")
                keyAlias = signingValue("keyAlias", "RESET_UPLOAD_KEY_ALIAS")
                keyPassword = signingValue("keyPassword", "RESET_UPLOAD_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            buildConfigField("Boolean", "USE_FIREBASE_EMULATOR", "$useFirebaseEmulator")
            buildConfigField("Boolean", "FRIENDS_ENABLED", "true")
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            buildConfigField("Boolean", "USE_FIREBASE_EMULATOR", "false")
            // The Friends tab stays hidden in release builds until FirestoreGroupRepository replaces the
            // in-memory stand-in (AppGraph.groups). Flip this to "true" in the PR that wires Firestore.
            buildConfigField("Boolean", "FRIENDS_ENABLED", "false")
            signingConfigs.findByName("upload")?.let { signingConfig = it }
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    lint {
        warningsAsErrors = false
        abortOnError = true
        checkDependencies = true
    }
}

dependencies {
    implementation(project(":core:designsystem"))
    implementation(project(":core:data"))
    implementation(project(":core:remote"))
    implementation(project(":blocking:api"))
    implementation(project(":blocking:$blockingEngine"))
    implementation(project(":unlock"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.work.runtime)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.play.billing)

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.compose.ui.tooling.preview)
    debugImplementation(libs.compose.ui.tooling)
    debugImplementation(libs.compose.ui.test.manifest)

    testImplementation(libs.bundles.unit.test)
    testImplementation(testFixtures(project(":core:data")))
    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
}
