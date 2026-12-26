plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.kapt")
}

android {
    namespace = "com.stride.steptracker"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.stride.steptracker"
        minSdk = 26
        targetSdk = 35
        versionCode = 7
        versionName = "2.2.0"
    }
    // One permanent key, so each version installs over the last and keeps its data.
    // stride.jks is private and never committed; without it the release APK is unsigned.
    val keyFile = rootProject.file("stride.jks")
    if (keyFile.exists()) signingConfigs.create("stride") {
        storeFile = keyFile
        storePassword = providers.gradleProperty("strideKeyPassword").get()
        keyAlias = "stride"
        keyPassword = storePassword
    }
    buildTypes {
        release {
            // Compose runs far smoother in an optimised, non-debuggable build.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = signingConfigs.findByName("stride")
        }
    }
    buildFeatures { compose = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.activity:activity-compose:1.10.0")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    kapt("androidx.room:room-compiler:2.6.1")
    implementation("androidx.health.connect:connect-client:1.1.0")
    debugImplementation("androidx.compose.ui:ui-tooling")
}
