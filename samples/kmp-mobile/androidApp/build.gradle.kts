plugins {
    id("com.android.application") version "8.2.2"
    kotlin("android") version "1.9.22"
}

repositories {
    google()
    mavenCentral()
}

val spotifyClientId = providers.gradleProperty("spotifyClientId").orElse("")

android {
    namespace = "sample.mobile.android"
    compileSdk = 34

    defaultConfig {
        applicationId = "sample.mobile.android"
        minSdk = 24
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"
        buildConfigField("String", "SPOTIFY_CLIENT_ID", "\"${spotifyClientId.get()}\"")
    }

    sourceSets.getByName("main").java.srcDir("../shared/src/commonMain/kotlin")
    buildFeatures { buildConfig = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    implementation("androidx.appcompat:appcompat:1.6.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.7.0")
    implementation("io.ktor:ktor-client-core:2.3.8")
    implementation("io.ktor:ktor-client-okhttp:2.3.8")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.6.2")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.7.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.7.3")
}
