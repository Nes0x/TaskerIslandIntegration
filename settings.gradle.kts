pluginManagement {
    repositories {
        google()
        maven {
            url = uri(if (System.getenv("CI_MAVEN_MIRROR") == "1") "https://maven-central.storage-download.googleapis.com/maven2/" else "https://repo.maven.apache.org/maven2/")
        }
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositories {
        google()
        maven {
            url = uri(if (System.getenv("CI_MAVEN_MIRROR") == "1") "https://maven-central.storage-download.googleapis.com/maven2/" else "https://repo.maven.apache.org/maven2/")
        }
    }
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
