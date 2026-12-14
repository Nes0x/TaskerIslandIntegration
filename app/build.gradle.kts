plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

val releaseKeystore = providers.environmentVariable("KS_PATH").orNull?.takeIf { it.isNotBlank() }
val releasePassword = providers.environmentVariable("KS_PASS").orNull?.takeIf { it.isNotBlank() }
require((releaseKeystore == null) == (releasePassword == null)) {
    "Set both KS_PATH and KS_PASS to sign a release APK."
}

android {
    namespace = "pl.nes0x.taskerislandintergration"
    compileSdk = 37
    compileSdkMinor = 1
    defaultConfig {
        applicationId = "pl.nes0x.taskerislandintergration"
        minSdk = 30
        targetSdk = 35
        val releaseCode = 5
        versionCode = (System.getenv("VERSION_CODE")?.toInt() ?: releaseCode).coerceAtLeast(releaseCode)
        versionName = "1.3.0"
    }
    if (releaseKeystore != null) {
        signingConfigs.create("release") {
            storeFile = file(releaseKeystore)
            storePassword = releasePassword
            keyAlias = "key"
            keyPassword = releasePassword
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = false
            isDebuggable = false
            signingConfig = signingConfigs.findByName("release")
        }
    }
    lint { checkReleaseBuilds = false; abortOnError = false }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
    buildFeatures { compose = true }
    testOptions { unitTests.isIncludeAndroidResources = true }
}

// Wersje Compose MUSZĄ być takie same jak w modułach SDK z Essentials (island-sdk-compose używa BOM 2026.06.01).
// Inna wersja = kompilacja pod stare API, a uruchomienie na nowym (NoSuchMethodError przy pierwszym użyciu komponentu).
dependencies {
    implementation(libs.tasker.plugin)
    implementation(project(":island-sdk"))
    implementation(libs.gson)
    implementation(project(":island-sdk-compose"))
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.activity.compose)
    testImplementation(libs.junit)
    testImplementation(libs.json)
    testImplementation(libs.robolectric)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.compose.test.junit4)
}
