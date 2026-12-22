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

// Shared Island Kit from the sibling repository; substitutes me.nes0x.islandkit:* coordinates locally.
includeBuild("../nesland-island-kit")
