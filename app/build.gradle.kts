plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.angel.personalizacion"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.angel.personalizacion"
        minSdk = 26
        targetSdk = 34
        versionCode = 3
        versionName = "1.2"
    }

    // Misma firma en celular y reloj (necesario para que se comuniquen)
    signingConfigs {
        create("shared") {
            storeFile = rootProject.file("keystore/personalizacion.jks")
            storePassword = "personalizacion"
            keyAlias = "personalizacion"
            keyPassword = "personalizacion"
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("shared")
        }
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("shared")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation("com.google.android.gms:play-services-wearable:18.2.0")
    implementation("androidx.work:work-runtime:2.9.1")
}
