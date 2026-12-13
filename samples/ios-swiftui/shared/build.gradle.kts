import org.jetbrains.kotlin.gradle.plugin.mpp.apple.XCFramework

plugins {
    alias(libs.plugins.kotlin.multiplatform)
}

val sdkVersion = providers.gradleProperty("sdkVersion").getOrElse("0.0.0.SNAPSHOT")

kotlin {
    val xcframework = XCFramework("SpotifySample")
    listOf(iosArm64(), iosSimulatorArm64(), iosX64()).forEach { target ->
        target.binaries.framework {
            baseName = "SpotifySample"
            isStatic = true
            binaryOption("bundleId", "com.adamratzman.spotify.samples.swiftui.shared")
            xcframework.add(this)
        }
    }

    sourceSets.iosMain.dependencies {
        implementation("com.adamratzman:spotify-api-kotlin-core:$sdkVersion")
        implementation(libs.kotlinx.coroutines.core)
        implementation(libs.kotlinx.serialization.json)
    }
}
