plugins {
    id("com.android.application")
}

repositories {
    google()
    mavenCentral()
}

val spotifyClientId = providers.gradleProperty("spotifySampleClientId").orElse("").get()
val offlineSmoke = providers.gradleProperty("spotifySampleSmoke").orNull == "true"
require(spotifyClientId.isEmpty() || spotifyClientId.matches(Regex("[A-Za-z0-9]+"))) {
    "Set spotifySampleClientId to your app's Spotify client ID, not a client secret."
}
require(!offlineSmoke || spotifyClientId.isEmpty()) { "Do not configure a Spotify client ID for the offline smoke APK." }

android {
    namespace = "com.adamratzman.spotify.samples.pkce"
    compileSdk = 36

    buildFeatures {
        buildConfig = true
    }

    defaultConfig {
        applicationId = "com.adamratzman.spotify.samples.pkce"
        minSdk = 23
        targetSdk = 36
        val scheme = "spotify-api-kotlin-sample"
        val host = "callback"
        manifestPlaceholders["spotifyPkceScheme"] = scheme
        manifestPlaceholders["spotifyPkceHost"] = host
        buildConfigField("String", "SPOTIFY_CLIENT_ID", "\"$spotifyClientId\"")
        buildConfigField("String", "SPOTIFY_REDIRECT_URI_PKCE", "\"$scheme://$host\"")
        buildConfigField("boolean", "OFFLINE_SMOKE", "false")
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildTypes.named("release") {
        isMinifyEnabled = true
        proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        if (offlineSmoke) {
            applicationIdSuffix = ".smoke"
            signingConfig = signingConfigs.getByName("debug")
            manifestPlaceholders["spotifyPkceScheme"] = "spotify-api-kotlin-sample-smoke"
            buildConfigField("String", "SPOTIFY_REDIRECT_URI_PKCE", "\"spotify-api-kotlin-sample-smoke://callback\"")
            buildConfigField("boolean", "OFFLINE_SMOKE", "true")
        }
    }
    if (offlineSmoke) {
        sourceSets.named("release") {
            manifest.srcFile("src/debug/AndroidManifest.xml")
            res.srcDir("src/debug/res")
        }
    }
}

dependencies {
    implementation(providers.gradleProperty("sdkVersion").orNull?.let { "com.adamratzman:spotify-api-kotlin-core:$it" } ?: project(":"))
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.lifecycle.runtime)
}
