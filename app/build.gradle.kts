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
        val releaseCode = 2
        versionCode = (System.getenv("VERSION_CODE")?.toInt() ?: releaseCode).coerceAtLeast(releaseCode)
        versionName = "1.0.1"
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
    implementation("com.joaomgcd:taskerpluginlibrary:0.4.10")
    implementation(project(":island-sdk"))
    implementation(libs.gson)
    implementation(project(":island-sdk-compose"))
    implementation(platform("androidx.compose:compose-bom:2026.06.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.13.0")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20250517")
    testImplementation("org.robolectric:robolectric:4.16.1")
    testImplementation(platform("androidx.compose:compose-bom:2026.06.01"))
    testImplementation("androidx.compose.ui:ui-test-junit4")
}
