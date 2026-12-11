pluginManagement {
    repositories {
        mavenCentral()
        gradlePluginPortal()
        google()
    }
}

plugins {
    id("com.gradleup.nmcp.settings") version "1.6.2"
}

nmcpSettings {
    centralPortal {
        username.set(providers.environmentVariable("CENTRAL_PORTAL_USERNAME"))
        password.set(providers.environmentVariable("CENTRAL_PORTAL_PASSWORD"))
        publishingType.set("USER_MANAGED")
    }
}

rootProject.name = "spotify-api-kotlin"

if (providers.gradleProperty("fastJvm").orNull == "true") {
    rootProject.buildFileName = "build-fast-jvm.gradle.kts"
}

if (providers.gradleProperty("includeSamples").orNull == "true") {
    include(":samples:desktop", ":samples:java", ":samples:js-browser")
}