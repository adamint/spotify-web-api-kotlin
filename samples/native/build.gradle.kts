plugins {
    alias(libs.plugins.kotlin.multiplatform)
}

val sdkVersion = providers.gradleProperty("sdkVersion").get()

kotlin {
    iosSimulatorArm64()
    iosX64()
    linuxX64()
    macosX64()
    mingwX64()

    sourceSets.nativeTest.dependencies {
        implementation("com.adamratzman:spotify-api-kotlin-core:$sdkVersion")
        implementation(libs.kotlinx.coroutines.core)
        implementation(kotlin("test"))
    }
}
