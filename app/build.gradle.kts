plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
android {
    namespace = "tr.olgun.guvenlierisim"
    compileSdk = 35
    defaultConfig {
        applicationId = "tr.olgun.guvenlierisim"
        minSdk = 29
        targetSdk = 35
        versionCode = 5
        versionName = "1.4"
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
}
