import java.util.Properties

// ADB Wi-Fi: a home-screen button that turns on Android 11's Wireless debugging on boxes
// where Settings hides it (the GTMEDIA HDTV Converter X1). It needs WRITE_SECURE_SETTINGS,
// granted once over adb:
//   adb shell pm grant com.ferrellsl.adbtoggle android.permission.WRITE_SECURE_SETTINGS
plugins {
    id("com.android.application")
}

// Signed with the key named in keystore.properties beside settings.gradle.kts (not in git).
val keystoreFile = rootProject.file("keystore.properties")
val keystore = Properties().apply {
    if (keystoreFile.exists()) keystoreFile.inputStream().use { load(it) }
}

android {
    namespace = "com.ferrellsl.adbtoggle"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.ferrellsl.adbtoggle"
        // Wireless debugging (adb over TLS, adb_wifi_enabled) arrived in Android 11.
        minSdk = 30
        targetSdk = 30
        versionCode = 5
        versionName = "1.4"
    }
    signingConfigs {
        if (keystoreFile.exists()) {
            create("release") {
                storeFile = file(keystore.getProperty("storeFile"))
                storePassword = keystore.getProperty("storePassword")
                keyAlias = keystore.getProperty("keyAlias")
                keyPassword = keystore.getProperty("keyPassword")
            }
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = false
            if (keystoreFile.exists()) signingConfig = signingConfigs.getByName("release")
        }
    }
    lint {
        checkReleaseBuilds = false
        abortOnError = false
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
