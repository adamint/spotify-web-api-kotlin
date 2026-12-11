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

if (providers.gradleProperty("includeSamples").orNull == "true") {
    include(":samples:desktop", ":samples:java", ":samples:js-browser")
}