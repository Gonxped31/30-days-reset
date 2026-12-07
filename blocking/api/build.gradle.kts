// Interface + pure decision logic shared by both blocking engines. No engine code here.
plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "com.thirtydayreset.blocking.api"
    compileSdk = libs.versions.compileSdk.get().toInt()
    defaultConfig { minSdk = libs.versions.minSdk.get().toInt() }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    api(libs.kotlinx.coroutines.android)
    testImplementation(libs.bundles.unit.test)
}
