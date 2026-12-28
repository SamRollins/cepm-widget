plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.cepm.balance"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.cepm.balance"
        minSdk = 26
        targetSdk = 35
        versionCode = (project.findProperty("versionCode") as String?)?.toIntOrNull() ?: 1
        versionName = (project.findProperty("versionName") as String?) ?: "1.0"
    }

    val keystorePath = System.getenv("CEPM_KEYSTORE_FILE")
    val hasKeystore = !keystorePath.isNullOrEmpty() && file(keystorePath).exists()

    signingConfigs {
        if (hasKeystore) {
            create("fixed") {
                storeFile = file(keystorePath!!)
                storePassword = System.getenv("CEPM_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("CEPM_KEY_ALIAS")
                keyPassword = System.getenv("CEPM_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        getByName("debug") {
            if (hasKeystore) {
                signingConfig = signingConfigs.getByName("fixed")
            }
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
