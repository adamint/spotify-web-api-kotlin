# Build migration from 4.1.3

The Maven coordinates remain unchanged. The build now uses Kotlin 2.4.21,
Gradle 8.14.8, Ktor 3.6.2 and AGP 8.13.2; consumers should check compatibility
with their Kotlin and Android toolchains before upgrading.

Android remains on `com.android.library`. An AGP 9 / Android-KMP plugin
migration is deferred and requires separate Android verification. The
credential-free JVM check is `./gradlew -PfastJvm=true fastTest`; it does not
validate Android or other multiplatform targets.

Kotlin 2.5 rejects the existing macOS x64 target, so 2.4 is retained pending a
separate target migration.
