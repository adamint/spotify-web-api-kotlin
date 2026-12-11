pluginManagement {
    repositories {
        mavenCentral()
        gradlePluginPortal()
        google()
    }
}

rootProject.name = "spotify-api-kotlin"

if (providers.gradleProperty("fastJvm").orNull == "true") {
    rootProject.buildFileName = "build-fast-jvm.gradle.kts"
}