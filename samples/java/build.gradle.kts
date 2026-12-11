plugins {
    kotlin("jvm")
    application
}

repositories {
    mavenCentral()
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    implementation(project(":"))
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.ktor.client.core)
}

sourceSets.main {
    resources.srcDir("../fixtures")
}

application {
    mainClass.set("JavaConsumer")
}
