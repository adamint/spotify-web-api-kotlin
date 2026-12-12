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
        providers.environmentVariable("CENTRAL_PORTAL_USERNAME").orNull?.let {
            username.set(it)
        }
        providers.environmentVariable("CENTRAL_PORTAL_PASSWORD").orNull?.let {
            password.set(it)
        }
        publishingType.set("USER_MANAGED")
    }
}

rootProject.name = "spotify-api-kotlin"

if (providers.gradleProperty("fastJvm").orNull == "true") {
    rootProject.buildFileName = "build-fast-jvm.gradle.kts"
}

if (providers.gradleProperty("includeSamples").orNull == "true") {
    val sdkRepository = providers.gradleProperty("sdkRepository").orNull
    val sdkVersion = providers.gradleProperty("sdkVersion").orNull
    require((sdkRepository == null) == (sdkVersion == null)) {
        "Set both sdkRepository and sdkVersion to run the samples against staged Maven artifacts."
    }
    if (sdkRepository != null) {
        gradle.beforeProject {
            if (path.startsWith(":samples:")) {
                repositories.exclusiveContent {
                    forRepository { repositories.maven { url = uri(sdkRepository) } }
                    filter { includeGroup("com.adamratzman") }
                }
            }
        }
    }
    include(":samples:desktop", ":samples:java", ":samples:js-browser")
    if (providers.gradleProperty("fastJvm").orNull != "true") {
        include(":samples:android-pkce")
    }
}