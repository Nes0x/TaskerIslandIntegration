plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.compose) apply false
}

subprojects {
    if (name == "island-sdk" || name == "island-sdk-compose") {
        layout.buildDirectory.set(rootProject.layout.buildDirectory.dir(name))
    }
}
