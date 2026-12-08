plugins {
    kotlin("multiplatform") version "1.9.22"
    kotlin("plugin.serialization") version "1.9.22"
}

repositories {
    mavenCentral()
}

kotlin {
    jvmToolchain(17)
    jvm()
    linuxX64 {
        binaries.executable()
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
        jvmMain.dependencies {
            implementation("io.ktor:ktor-client-cio:2.3.8")
        }
        val linuxX64Main by getting {
            dependencies {
                implementation("io.ktor:ktor-client-curl:2.3.8")
            }
        }
    }
}

val runJvm by tasks.registering(JavaExec::class) {
    dependsOn("jvmMainClasses")
    mainClass.set("sample.MainKt")
    classpath = files(
        kotlin.targets.getByName("jvm").compilations.getByName("main").output.allOutputs,
        configurations.getByName("jvmRuntimeClasspath")
    )
}
