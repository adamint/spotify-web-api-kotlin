plugins {
    kotlin("multiplatform")
    kotlin("plugin.serialization")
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
        val kotlinxDatetimeVersion: String by project
        val kotlinxSerializationVersion: String by project
        val kotlinxCoroutinesVersion: String by project
        val ktorVersion: String by project
        val korlibsVersion: String by project
        val sparkVersion: String by project

        commonMain {
            dependencies {
                implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:$kotlinxSerializationVersion")
                implementation("io.ktor:ktor-client-core:$ktorVersion")
                implementation("com.soywiz.korlibs.krypto:krypto:$korlibsVersion")
                implementation("com.soywiz.korlibs.korim:korim:$korlibsVersion")
                implementation("org.jetbrains.kotlinx:kotlinx-datetime:$kotlinxDatetimeVersion")
                implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:$kotlinxCoroutinesVersion")
            }
        }
        commonTest {
            dependencies {
                implementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:$kotlinxCoroutinesVersion")
                implementation("io.ktor:ktor-client-mock:$ktorVersion")
                implementation(kotlin("test"))
            }
        }
        val commonJvmLikeMain by creating {
            dependsOn(commonMain.get())
            dependencies {
                implementation("net.sourceforge.streamsupport:android-retrofuture:1.7.3")
            }
        }
        val commonJvmLikeTest by creating {
            dependsOn(commonTest.get())
            dependencies {
                implementation(kotlin("test-junit"))
                implementation("com.sparkjava:spark-core:$sparkVersion")
                runtimeOnly(kotlin("reflect"))
            }
        }
        jvmMain {
            dependsOn(commonJvmLikeMain)
            dependencies {
                implementation("io.ktor:ktor-client-cio:$ktorVersion")
            }
        }
        jvmTest {
            dependsOn(commonJvmLikeTest)
            dependencies {
                implementation("io.ktor:ktor-client-mock:$ktorVersion")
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
    }
    useJUnit()
}
