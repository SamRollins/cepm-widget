plugins {
    id("com.android.application")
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

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
