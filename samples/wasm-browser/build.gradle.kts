import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl

plugins {
    alias(libs.plugins.kotlin.multiplatform)
}

val sdkVersion = providers.gradleProperty("sdkVersion").get()

kotlin {
    @OptIn(ExperimentalWasmDsl::class)
    wasmJs {
        browser()
        binaries.executable()
    }

    sourceSets.wasmJsMain {
        kotlin.srcDir("../catalog")
        kotlin.srcDir("../browser-auth")
        dependencies {
            implementation("com.adamratzman:spotify-api-kotlin-core:$sdkVersion")
            implementation(libs.kotlinx.coroutines.core)
        }
    }
}
