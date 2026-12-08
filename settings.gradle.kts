pluginManagement {
    val kotlinVersion: String by settings
    val androidBuildToolsVersion: String by settings
    val dokkaVersion: String by settings

    plugins {
        id("org.jetbrains.kotlin.multiplatform").version(kotlinVersion)
        id("org.jetbrains.kotlin.plugin.serialization").version(kotlinVersion)
        id("org.jetbrains.dokka").version(dokkaVersion)
        id("com.android.library").version(androidBuildToolsVersion)
    }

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