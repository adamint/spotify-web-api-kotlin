pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
    }
}

dependencyResolutionManagement {
    repositories {
        exclusiveContent {
            forRepository {
                maven {
                    url = uri(providers.gradleProperty("sdkRepository").getOrElse("../../build/staged-ios-maven"))
                }
            }
            filter { includeGroup("com.adamratzman") }
        }
        mavenCentral()
    }
    versionCatalogs {
        create("libs") { from(files("../../gradle/libs.versions.toml")) }
    }
}

rootProject.name = "spotify-ios-swiftui-sample"
include(":shared")
