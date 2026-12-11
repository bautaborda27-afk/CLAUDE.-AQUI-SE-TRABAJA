plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "app.freno"
    compileSdk = 35

    defaultConfig {
        applicationId = "app.freno"
        minSdk = 26
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            // Para instalar a mano alcanza con el APK debug. Si algún día la subís a Play Store, configurá tu propia firma.
            signingConfig = signingConfigs.getByName("debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

// Sin librerías externas: todo con el framework de Android, para que sea liviana.
dependencies {}
