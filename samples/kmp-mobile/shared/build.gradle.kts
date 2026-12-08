plugins {
    kotlin("multiplatform")
    kotlin("plugin.serialization")
}
repositories {
    google()
    mavenCentral()
}

kotlin {
    jvmToolchain(17)
    jvm()
    if (System.getProperty("os.name").startsWith("Mac", ignoreCase = true)) {
        iosArm64 {
            binaries.framework { baseName = "SpotifyMobile" }
        }
        iosSimulatorArm64 {
            binaries.framework { baseName = "SpotifyMobile" }
        }
        iosX64 {
            binaries.framework { baseName = "SpotifyMobile" }
        }
    }

    sourceSets {
        commonMain.dependencies {
            implementation("io.ktor:ktor-client-core:2.3.8")
            implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.6.2")
            implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.7.3")
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation("io.ktor:ktor-client-mock:2.3.8")
            implementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.7.3")
        }
        val jvmMain by getting {
            dependencies {
                implementation("io.ktor:ktor-client-cio:2.3.8")
            }
        }
        if (System.getProperty("os.name").startsWith("Mac", ignoreCase = true)) {
            val iosMain by getting {
                dependencies {
                    implementation("io.ktor:ktor-client-darwin:2.3.8")
                }
            }
        }
    }
}
