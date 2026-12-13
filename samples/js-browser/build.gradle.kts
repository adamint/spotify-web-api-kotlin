import org.jetbrains.kotlin.gradle.ExperimentalJsTestDsl

plugins {
    alias(libs.plugins.kotlin.multiplatform)
}

repositories {
    mavenCentral()
}

kotlin {
    js {
        browser {
            commonWebpackConfig {
                outputFileName = "sample.js"
            }
            @OptIn(ExperimentalJsTestDsl::class)
            test {
                chromium()
            }
        }
        binaries.executable()
    }
    sourceSets {
        jsMain {
            kotlin.srcDir("../browser-auth")
        }
        jsMain.dependencies {
            implementation(providers.gradleProperty("sdkVersion").orNull?.let { "com.adamratzman:spotify-api-kotlin-core:$it" } ?: project(":"))
            implementation(libs.kotlinx.coroutines.core)
            implementation(libs.kotlinx.serialization.json)
        }
        jsTest.dependencies {
            implementation(kotlin("test"))
        }
    }
}
