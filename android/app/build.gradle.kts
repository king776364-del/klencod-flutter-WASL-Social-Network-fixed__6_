plugins {
    id("com.android.application")
    id("kotlin-android")
    // The Flutter Gradle Plugin must be applied after the Android and Kotlin plugins.
    id("dev.flutter.flutter-gradle-plugin")
}

android {
    namespace = "app.wasl.wasl_mobile"
    compileSdk = 36

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    defaultConfig {
        applicationId = "app.wasl.wasl_mobile"
        minSdk = 24
        targetSdk = 36
        // Uses the version from pubspec.yaml.
        versionCode = flutter.versionCode
        versionName = flutter.versionName
    }

    signingConfigs {
        create("release") {
            // Ships with the project so every build produces a properly signed,
            // installable APK. Replace it with your own key before publishing
            // an update to Google Play (a new key cannot update an old install).
            storeFile = file("wasl-release.jks")
            storePassword = "wasl-release-2026"
            keyAlias = "wasl"
            keyPassword = "wasl-release-2026"
        }
    }

    buildTypes {
        release {
            // Fall back to the debug key only if the keystore file is missing.
            signingConfig = signingConfigs.getByName(
                if (file("wasl-release.jks").exists()) "release" else "debug"
            )
        }
    }
}

flutter {
    source = "../.."
}
