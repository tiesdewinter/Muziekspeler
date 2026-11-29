plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "nl.muziekslot"
    compileSdk = 34
    defaultConfig {
        applicationId = "nl.muziekslot"
        minSdk = 27
        targetSdk = 34
        versionCode = 100 + (System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 0)
        versionName = "1.4"
    }
    signingConfigs {
        create("fixed") {
            storeFile = file("muziekslot.jks")
            storePassword = "muziekslot"
            keyAlias = "muziekslot"
            keyPassword = "muziekslot"
        }
    }
    buildTypes {
        getByName("release") { signingConfig = signingConfigs.getByName("fixed") }
        getByName("debug") { signingConfig = signingConfigs.getByName("fixed") }
    }
    lint { checkReleaseBuilds = false }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
}
