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
    namespace = "pl.nes0x.taskerislandintegration"
    compileSdk = 37
    compileSdkMinor = 1

    // Translations for library resources that the pinned Island Kit does not localize.
    sourceSets.getByName("main").res.directories.add("../island-kit-translations/src/main/res")

    androidResources {
        // A language-only filter drops regional resources. Keep both the base
        // language for library fallbacks and each selectable Android qualifier.
        val kit = providers.gradleProperty("islandKitDir")
            .orElse(providers.environmentVariable("ISLAND_KIT_DIR"))
            .orElse("../nesland-island-kit")
        val localeConfig = rootProject.file(kit.get())
            .resolve("island-cards-core/src/main/res/xml/island_kit_locales_config.xml")
        localeFilters += Regex("android:name=\"([^\"]+)\"")
            .findAll(localeConfig.readText())
            .flatMap { match ->
                val tag = match.groupValues[1]
                listOf(tag.substringBefore('-'), tag.replace("-", "-r"))
            }
            .toSet()
    }

    defaultConfig {
        // Keep the published spelling for in-place upgrades, Tasker profiles and Essentials grants.
        applicationId = "pl.nes0x.taskerislandintergration"
        minSdk = 30
        targetSdk = 35
        val releaseCode = 12
        versionCode = (System.getenv("VERSION_CODE")?.toInt() ?: releaseCode).coerceAtLeast(releaseCode)
        versionName = "1.7.0"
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

        // Private release-like build using the debug certificate, not the release key.
        create("performance") {
            initWith(getByName("release"))
            matchingFallbacks += listOf("release")
            signingConfig = signingConfigs.getByName("debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
    buildFeatures { compose = true }
    testOptions { unitTests.isIncludeAndroidResources = true }
}

dependencies {
    implementation("pl.nes0x.islandkit:island-sdk:1.0.0")
    implementation("pl.nes0x.islandkit:island-sdk-compose:1.0.0")
    implementation("pl.nes0x.islandkit:island-cards-core:1.0.0")
    implementation("pl.nes0x.islandkit:island-cards-ui:1.0.0")
    implementation("pl.nes0x.islandkit:island-tasker-plugin:1.0.0")
    implementation(libs.tasker.plugin)
    implementation(libs.gson)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)

    // Keep the Compose BOM aligned with the Island Kit.
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material3)

    testImplementation(libs.junit)
    testImplementation(libs.json)
    testImplementation(libs.robolectric)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.compose.test.junit4)
}
