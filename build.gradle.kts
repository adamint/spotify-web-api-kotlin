@file:Suppress("UnstableApiUsage")

import com.fasterxml.jackson.databind.json.JsonMapper
import org.jetbrains.kotlin.gradle.ExperimentalJsTestDsl
import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi
import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.plugin.mpp.KotlinNativeTarget
import org.jetbrains.kotlin.gradle.targets.js.yarn.YarnRootExtension
import org.jetbrains.kotlin.gradle.targets.js.webpack.KotlinWebpackOutput.Target

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    `maven-publish`
    signing
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.spotless)
    alias(libs.plugins.dokka)
}

repositories {
    google()
    mavenCentral()
}

// --- spotify-web-api-kotlin info ---
val libraryVersion: String = System.getenv("SPOTIFY_API_PUBLISH_VERSION") ?: "0.0.0.SNAPSHOT"

group = "com.adamratzman"
version = libraryVersion


android {
    namespace = "com.adamratzman.spotify"
    compileSdk = 36
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    packaging {
        resources.excludes.add("META-INF/*.md") // needed to prevent android compilation errors
    }
    defaultConfig {
        minSdk = 23
        setCompileSdkVersion(36)
        testInstrumentationRunner = "android.support.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        getByName("release") {
            isMinifyEnabled = false
        }
    }
    testOptions {
        this.unitTests.isReturnDefaultValues = true
    }
    sourceSets["main"].setRoot("src/androidMain")
    sourceSets["test"].setRoot("src/androidUnitTest")
}

// invoked in kotlin closure, needs to be registered before
val dokkaJar: TaskProvider<Jar> by tasks.registering(Jar::class) {
    group = JavaBasePlugin.DOCUMENTATION_GROUP
    description = "spotify-web-api-kotlin generated documentation"
    from(tasks.dokkaGeneratePublicationHtml.flatMap { it.outputDirectory })
    archiveClassifier.set("javadoc")
}

kotlin {
    @OptIn(ExperimentalKotlinGradlePluginApi::class)
    compilerOptions { 
        freeCompilerArgs.add("-Xexpect-actual-classes")
    }
    explicitApiWarning()
    jvmToolchain(17)

    androidTarget {
        compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }

        mavenPublication { setupPom(artifactId) }

        publishLibraryVariants("debug", "release")

        publishLibraryVariantsGroupedByFlavor = true
    }

    jvm {
        compilerOptions { jvmTarget.set(JvmTarget.JVM_1_8) }
        testRuns["test"].executionTask.configure {
            useJUnit()
        }

        mavenPublication { setupPom(artifactId) }
    }

    js {
        mavenPublication { setupPom(artifactId) }

        browser {
            webpackTask {
                output.globalObject = "this"
                output.libraryTarget = Target.UMD
            }

            @OptIn(ExperimentalJsTestDsl::class)
            test {
                chromium()
            }
        }

        binaries.executable()
    }

    @OptIn(ExperimentalWasmDsl::class)
    wasmJs {
        browser {
            @OptIn(ExperimentalJsTestDsl::class)
            test {
                chromium()
            }
        }
        mavenPublication { setupPom(artifactId) }
    }

    macosX64 {
        mavenPublication { setupPom(artifactId) }
    }

    linuxX64 {
        mavenPublication { setupPom(artifactId) }
    }

    mingwX64 {
        mavenPublication { setupPom(artifactId) }
    }

    iosX64 {
        binaries { framework { baseName = "spotify" } }
        mavenPublication { setupPom(artifactId) }
    }

    iosArm64 {
        binaries { framework { baseName = "spotify" } }
        mavenPublication { setupPom(artifactId) }
    }

    iosSimulatorArm64 {
        binaries { framework { baseName = "spotify" } }
        mavenPublication { setupPom(artifactId) }
    }

    // !! unable to include currently due to korlibs not being available !!
    /*
    tvos {
        binaries { framework { baseName = "spotify" } }

        mavenPublication { setupPom(artifactId) }
    }

    watchos {
        binaries { framework { baseName = "spotify" } }

        mavenPublication { setupPom(artifactId) }
    }*/

    sourceSets {
        commonMain {
            dependencies {
                implementation(libs.kotlinx.serialization.json)
                implementation(libs.ktor.client.core)
                api(libs.korlibs.image)
                api(libs.korlibs.io.vfs)
                implementation(libs.korlibs.crypto)
                implementation(libs.kotlinx.coroutines.core)
            }
        }

        commonTest {
            dependencies {
                implementation(libs.kotlinx.coroutines.test)
                implementation(libs.ktor.client.mock)
                implementation(kotlin("test-common"))
                implementation(kotlin("test-annotations-common"))
            }
        }

        val commonJvmLikeMain by creating {
            dependsOn(commonMain.get())

            dependencies {
                implementation(libs.android.retrofuture)
                implementation(libs.kotlinx.datetime)
            }
        }

        val commonJvmLikeTest by creating {
            dependsOn(commonTest.get())
            dependencies {
                implementation(kotlin("test-junit"))
                implementation(libs.spark.core)
                runtimeOnly(kotlin("reflect"))
            }
        }

        val commonNonJvmTargetsTest by creating {
            dependsOn(commonTest.get())
        }

        jvmMain {
            dependsOn(commonJvmLikeMain)

            repositories {
                mavenCentral()
            }

            dependencies {
                implementation(libs.ktor.client.cio)
            }
        }

        jvmTest.get().dependsOn(commonJvmLikeTest)
        jvmTest {
            dependencies {
                implementation(libs.ktor.client.mock)
            }
        }

        val webMain by creating { dependsOn(commonMain.get()) }
        val webTest by creating { dependsOn(commonTest.get()) }

        jsMain {
            dependsOn(webMain)

            dependencies {
                implementation(libs.ktor.client.js)
                implementation(kotlin("stdlib-js"))
            }
        }

        jsTest {
            dependsOn(webTest)
            dependsOn(commonNonJvmTargetsTest)

            dependencies {
                implementation(kotlin("test-js"))
            }
        }

        wasmJsMain.dependencies {
            implementation(libs.ktor.client.cio)
        }

        wasmJsTest {
            dependsOn(commonNonJvmTargetsTest)
        }

        androidMain {
            dependsOn(commonJvmLikeMain)

            repositories {
                mavenCentral()
            }

            dependencies {
                api(libs.spotify.android.auth)
                implementation(libs.ktor.client.okhttp)
                implementation(libs.androidx.security.crypto)
                implementation(libs.androidx.appcompat)
                implementation(libs.androidx.lifecycle.runtime)
                implementation(libs.androidx.lifecycle.viewmodel)
                // Tink's Android POM omits these annotation classes, which R8 needs when shrinking the app.
                runtimeOnly(libs.error.prone.annotations)
            }
        }

        val androidUnitTest by getting {
            dependsOn(commonJvmLikeTest)
        }

        val nativeMain by creating { dependsOn(commonMain.get()) }
        val nativeTest by creating { dependsOn(commonTest.get()) }
        val appleMain by creating { dependsOn(nativeMain) }
        val appleTest by creating { dependsOn(nativeTest) }

        // desktop targets
        // as kotlin/native, they require special ktor versions
        val desktopMain by creating {
            dependsOn(commonMain.get())

            dependencies {
                implementation(libs.kotlinx.datetime)
                implementation(libs.ktor.client.curl)
            }
        }

        linuxMain {
            dependsOn(nativeMain)
            dependsOn(desktopMain)
        }
        mingwMain {
            dependsOn(nativeMain)
            dependsOn(desktopMain)
        }
        macosMain {
            dependsOn(appleMain)
            dependsOn(desktopMain)
        }
        linuxX64Main.get().dependsOn(linuxMain.get())
        mingwX64Main.get().dependsOn(mingwMain.get())
        macosX64Main.get().dependsOn(macosMain.get())

        val desktopTest by creating { dependsOn(commonNonJvmTargetsTest) }
        linuxTest {
            dependsOn(nativeTest)
            dependsOn(desktopTest)
        }
        mingwTest {
            dependsOn(nativeTest)
            dependsOn(desktopTest)
        }
        macosTest {
            dependsOn(appleTest)
            dependsOn(desktopTest)
        }
        linuxX64Test.get().dependsOn(linuxTest.get())
        mingwX64Test.get().dependsOn(mingwTest.get())
        macosX64Test.get().dependsOn(macosTest.get())

        // darwin targets

        val nativeDarwinMain by creating {
            dependsOn(commonMain.get())

            dependencies {
                implementation(libs.kotlinx.datetime)
                implementation(libs.ktor.client.ios)
            }
        }

        val nativeDarwinTest by creating { dependsOn(commonNonJvmTargetsTest) }

        iosMain {
            dependsOn(appleMain)
            dependsOn(nativeDarwinMain)
        }
        iosTest {
            dependsOn(appleTest)
            dependsOn(nativeDarwinTest)
        }
        iosX64Main.get().dependsOn(iosMain.get())
        iosArm64Main.get().dependsOn(iosMain.get())
        iosSimulatorArm64Main.get().dependsOn(iosMain.get())
        iosX64Test.get().dependsOn(iosTest.get())
        iosArm64Test.get().dependsOn(iosTest.get())
        iosSimulatorArm64Test.get().dependsOn(iosTest.get())

        all {
            languageSettings.optIn("kotlin.RequiresOptIn")
            languageSettings.optIn("kotlinx.serialization.ExperimentalSerializationApi")
        }
    }

}

extensions.getByType(YarnRootExtension::class.java).apply {
    // Keep Kotlin/JS tooling on patched transitive dependencies.
    resolution("**/mocha/diff", "8.0.3")
    resolution("**/mocha/glob", "14.0.6")
    resolution("**/ajv/glob", "14.0.6")
    resolution("**/object-inspect/glob", "14.0.6")
    resolution("**/qs/glob", "14.0.6")
    resolution("**/fdir/glob", "14.0.6")
    resolution("**/tinyglobby/glob", "14.0.6")
    resolution("**/mocha/minimatch", "11.0.10")
    resolution("**/mocha/serialize-javascript", "7.1.3")
    resolution("ws", "8.23.1")
}

dependencies {
    constraints {
        add("androidMainImplementation", libs.okhttp.android.compat) {
            because("OkHttp 5.5.x requires compileSdk 37; AGP 8.13.2 supports API 36.")
        }
    }
}

publishing { registerPublishing() }

nmcpAggregation {
    localRepository {
        name.set("Validation")
        path.set(layout.buildDirectory.dir("nmcp-validation").get().asFile.absolutePath)
    }
}

dokka {
    dokkaPublications.html {
        outputDirectory.set(layout.buildDirectory.dir("dokka"))
    }

    dokkaSourceSets.configureEach {
        skipDeprecated.set(true)
        sourceLink {
            localDirectory.set(file("src"))
            remoteUrl.set(uri("https://github.com/adamint/spotify-web-api-kotlin/tree/main/src"))
            remoteLineSuffix.set("#L")
        }
    }
}

tasks {
    spotless {
        kotlin {
            target("**/*.kt")
            licenseHeader("/* Spotify Web API, Kotlin Wrapper; MIT License, 2017-2023; Original author: Adam Ratzman */")
            ktlint()
        }
    }

    withType<Test> {
        testLogging {
            showStandardStreams = true
        }
    }

    val jvmTestTask = named<Test>("jvmTest")
    register<Test>("fastTest") {
        group = JavaBasePlugin.VERIFICATION_GROUP
        description = "Runs credential-free, offline JVM regression tests."
        testClassesDirs = jvmTestTask.get().testClassesDirs
        classpath = jvmTestTask.get().classpath
        dependsOn("jvmTestClasses")
        filter {
            includeTestsMatching("com.adamratzman.spotify.FastJvmRegressionTest")
            includeTestsMatching("com.adamratzman.spotify.SpotifyApiContractRegressionTest")
            includeTestsMatching("com.adamratzman.spotify.*ApiOfflineTest")
            includeTestsMatching("com.soywiz.korim.format.jpg.JPEGDecoderTest")
        }
        useJUnit()
    }

    val packForXcode by creating(Sync::class) {
        group = "build"
        val mode = System.getenv("CONFIGURATION") ?: "DEBUG"
        val sdkName = System.getenv("SDK_NAME") ?: "iphonesimulator"
        val targetName = "ios" + if (sdkName.startsWith("iphoneos")) "Arm64" else "X64"
        val framework = kotlin.targets.getByName<KotlinNativeTarget>(targetName).binaries.getFramework(mode)
        inputs.property("mode", mode)
        dependsOn(framework.linkTaskProvider)
        val targetDir = File(layout.buildDirectory.asFile.get(), "xcode-frameworks")
        from({ framework.outputDirectory })
        into(targetDir)
    }
    getByName("build").dependsOn(packForXcode)
}

val signingTasks = tasks.withType<Sign>()
tasks.withType<AbstractPublishToMaven>().configureEach {
    dependsOn(signingTasks)
}


fun MavenPublication.setupPom(publicationName: String) {
    artifactId = artifactId.replace("-web", "")
    artifact(dokkaJar.get()) // add javadocs to publication

    pom {
        name.set(publicationName)
        description.set("A Kotlin wrapper for the Spotify Web API.")
        url.set("https://github.com/adamint/spotify-web-api-kotlin")
        inceptionYear.set("2018")

        scm {
            url.set("https://github.com/adamint/spotify-web-api-kotlin")
            connection.set("scm:https://github.com/adamint/spotify-web-api-kotlin.git")
            developerConnection.set("scm:git://github.com/adamint/spotify-web-api-kotlin.git")
        }

        licenses {
            license {
                name.set("MIT License")
                url.set("https://github.com/adamint/spotify-web-api-kotlin/blob/master/LICENSE")
                distribution.set("repo")
            }
        }
        developers {
            developer {
                id.set("adamratzman")
                name.set("Adam Ratzman")
                email.set("adam@adamratzman.com")
            }
        }
    }
}


// --- Publishing ---

fun PublishingExtension.registerPublishing() {
    publications {
        val kotlinMultiplatform by getting(MavenPublication::class) {
            artifactId = "spotify-api-kotlin-core"
            setupPom(artifactId)
        }
    }
}

// --- Signing ---
val signingKey = project.findProperty("SIGNING_KEY") as? String
val signingPassword = project.findProperty("SIGNING_PASSWORD") as? String

signing {
    if (signingKey != null && signingPassword != null) {
        useInMemoryPgpKeys(
            project.findProperty("SIGNING_KEY") as? String,
            project.findProperty("SIGNING_PASSWORD") as? String
        )
        sign(publishing.publications)
    }
}

// Test tasks
tasks.register("updateNonJvmTestFakes") {
    if (System.getenv("SPOTIFY_TOKEN_STRING") == null
        || System.getenv("SHOULD_RECACHE_RESPONSES")?.toBoolean() != true
    ) {
        return@register
    }

    dependsOn("jvmTest")
    val responseCacheDir =
        System.getenv("RESPONSE_CACHE_DIR")?.let { File(it) }
            ?: throw IllegalArgumentException("No response cache directory provided")
    val commonTestResourcesSource = projectDir.resolve("src/commonTest/resources")
    if (!commonTestResourcesSource.exists()) commonTestResourcesSource.mkdir()

    val commonTestResourceFileToSet = commonTestResourcesSource.resolve("cached_responses.json")

    if (commonTestResourceFileToSet.exists()) commonTestResourceFileToSet.delete()
    commonTestResourceFileToSet.createNewFile()

    val testToOrderedResponseMap: Map<String, List<String>> = responseCacheDir.walk()
        .filter { it.isFile && it.name.matches("http_request_\\d+.txt".toRegex()) }
        .groupBy { "${it.parentFile.parentFile.name}.${it.parentFile.name}" }
        .map { (key, group) -> key to group.sorted().map { it.readText() } }
        .toMap()

    val jsonLiteral = JsonMapper().writeValueAsString(testToOrderedResponseMap)
    commonTestResourceFileToSet.writeText(jsonLiteral)
    println(commonTestResourceFileToSet.absolutePath)
}