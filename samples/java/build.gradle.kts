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
    implementation(providers.gradleProperty("sdkVersion").orNull?.let { "com.adamratzman:spotify-api-kotlin-core:$it" } ?: project(":"))
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.ktor.client.core)
}

sourceSets.main {
    resources.srcDir("../fixtures")
}

application {
    mainClass.set("JavaConsumer")
}
