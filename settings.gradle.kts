pluginManagement {
    repositories { google(); mavenCentral(); gradlePluginPortal() }
}
dependencyResolutionManagement {
    repositories { google(); mavenCentral() }
}
rootProject.name = "TaskerIslandIntegration"
include(":app")

val sdkRoot = providers.gradleProperty("essentialsDir").orNull?.let { file(it) }
    ?: file("../essentials").takeIf { it.resolve("island-sdk").isDirectory }
    ?: file("../essentials-main")
include(":island-sdk")
project(":island-sdk").projectDir = sdkRoot.resolve("island-sdk")
include(":island-sdk-compose")
project(":island-sdk-compose").projectDir = sdkRoot.resolve("island-sdk-compose")
