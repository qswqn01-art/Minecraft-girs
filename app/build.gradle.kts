plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "id.girs.engine"
    compileSdk = 35
    defaultConfig {
        applicationId = "id.girs.engine"
        minSdk = 26
        targetSdk = 35
        versionCode = 2
        versionName = "0.2.0-alpha"
    }
}
