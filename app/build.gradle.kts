plugins {
    id("com.android.application")
}

android {
    namespace = "com.unityportkit"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.unityportkit"
        minSdk = 26
        targetSdk = 35
        versionCode = 4
        versionName = "0.6.0"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
}
dependencies {
    implementation("androidx.documentfile:documentfile:1.0.1")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}
