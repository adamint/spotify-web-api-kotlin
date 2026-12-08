plugins {
    kotlin("multiplatform") version "1.9.22"
    kotlin("plugin.serialization") version "1.9.22"
}

repositories {
    mavenCentral()
}

kotlin {
    js(IR) {
        nodejs()
        browser {
            binaries.executable()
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
            implementation(kotlin("test-js"))
            implementation("io.ktor:ktor-client-mock:2.3.8")
            implementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.7.3")
        }
        jsMain.dependencies {
            implementation("io.ktor:ktor-client-js:2.3.8")
        }
    }
}
