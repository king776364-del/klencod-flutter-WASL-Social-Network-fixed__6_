pluginManagement {
    val flutterSdkPath =
        run {
            val properties = java.util.Properties()
            file("local.properties").inputStream().use { properties.load(it) }
            val flutterSdkPath = properties.getProperty("flutter.sdk")
            require(flutterSdkPath != null) { "flutter.sdk not set in local.properties" }
            flutterSdkPath
        }

    includeBuild("$flutterSdkPath/packages/flutter_tools/gradle")

    repositories {
        // Google's official Maven Central mirror first: shared CI runners often
        // receive "429 Too Many Requests" from repo.maven.apache.org itself.
        maven("https://maven-central.storage-download.googleapis.com/maven2/")
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

plugins {
    id("dev.flutter.flutter-plugin-loader") version "1.0.0"
    // Toolchain tuned to the CI image that builds this app
    // (Flutter 3.47.2 / JDK 17 / Gradle 8.14):
    //  * AGP 8.13.2 - above Flutter 3.47's minimum of 8.11.1, and its own
    //    minimum Gradle is 8.13, so Gradle 8.14 satisfies it.
    //  * Kotlin 2.2.20 - supports Gradle 8.14 and AGP 8.13.
    id("com.android.application") version "8.13.2" apply false
    id("org.jetbrains.kotlin.android") version "2.2.20" apply false
}

include(":app")
