plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kotlin.serialization)
}

repositories {
    mavenCentral()
}

kotlin {
    jvm {
        testRuns["test"].executionTask.configure {
            useJUnit()
        }
    }

    sourceSets {
        commonMain {
            dependencies {
                implementation(libs.kotlinx.serialization.json)
                implementation(libs.ktor.client.core)
                api(libs.korlibs.image)
                api(libs.korlibs.io.vfs)
                implementation(libs.korlibs.crypto)
                implementation(libs.kotlinx.datetime)
                implementation(libs.kotlinx.coroutines.core)
            }
        }
        commonTest {
            kotlin.include(
                "**/ExternalUrlsTests.kt",
                "**/JPEGDecoderTest.kt",
                "**/SpotifyApiContractRegressionTest.kt",
                "**/OfflineTestSupport.kt",
                "**/*ApiOfflineTest.kt"
            )
            dependencies {
                implementation(libs.kotlinx.coroutines.test)
                implementation(libs.ktor.client.mock)
                implementation(kotlin("test"))
            }
        }
        val commonJvmLikeMain by creating {
            dependsOn(commonMain.get())
            dependencies {
                implementation(libs.android.retrofuture)
            }
        }
        jvmMain {
            dependsOn(commonJvmLikeMain)
            dependencies {
                implementation(libs.ktor.client.cio)
            }
        }
        jvmTest {
            kotlin.include("**/FastJvmRegressionTest.kt")
            dependencies {
                implementation(kotlin("test-junit"))
                implementation(libs.ktor.client.mock)
            }
        }
        all {
            languageSettings.optIn("kotlin.RequiresOptIn")
            languageSettings.optIn("kotlinx.serialization.ExperimentalSerializationApi")
        }
    }
}

val jvmTestTask = tasks.named<Test>("jvmTest")
tasks.register<Test>("fastTest") {
    group = JavaBasePlugin.VERIFICATION_GROUP
    description = "Runs credential-free JVM regression tests without configuring Android."
    testClassesDirs = jvmTestTask.get().testClassesDirs
    classpath = jvmTestTask.get().classpath
    dependsOn("jvmTestClasses")
    filter {
        includeTestsMatching("com.adamratzman.spotify.FastJvmRegressionTest")
        includeTestsMatching("com.adamratzman.spotify.utilities.ExternalUrlsTests")
        includeTestsMatching("com.adamratzman.spotify.SpotifyApiContractRegressionTest")
        includeTestsMatching("com.adamratzman.spotify.*ApiOfflineTest")
        includeTestsMatching("com.soywiz.korim.format.jpg.JPEGDecoderTest")
    }
    useJUnit()
}
