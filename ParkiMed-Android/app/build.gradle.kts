import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("com.google.devtools.ksp")
}

// Apply google-services only when the user has added google-services.json.
// Keep on building offline otherwise.
if (file("google-services.json").exists()) {
    apply(plugin = "com.google.gms.google-services")
}

android {
    namespace = "com.parkimed.ai"
    compileSdk = 35

    buildFeatures {
        buildConfig = true
    }

    defaultConfig {
        applicationId = "com.parkimed.ai"
        minSdk = 29          // Android 10+ per SRS
        targetSdk = 35
        versionCode = 2
        versionName = "1.1"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        val localProps = Properties()
        val localPropsFile = rootProject.file("local.properties")
        if (localPropsFile.exists()) {
            localPropsFile.inputStream().use { stream -> localProps.load(stream) }
        }

        ndk {
            // phone builds target arm64 (small APK); local.properties may add
            // "PARKIMED_ABIS=x86_64" for emulator testing
            abiFilters += (localProps.getProperty("PARKIMED_ABIS") ?: "arm64-v8a")
                .split(",").map { it.trim() }.filter { it.isNotEmpty() }
        }

        // Default AI key injected from local.properties (git-ignored).
        // A key entered in the app's Settings overrides this at runtime.
        buildConfigField(
            "String",
            "DEFAULT_AI_KEY",
            "\"${localProps.getProperty("PARKIMED_AI_KEY") ?: ""}\"",
        )
    }

    androidResources {
        noCompress += "tflite"   // TFLite loaded via mmap (AssetFileDescriptor)
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }

    buildFeatures {
        viewBinding = true
    }
}

dependencies {
    // Core
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.activity:activity-ktx:1.9.2")
    implementation("com.google.android.material:material:1.12.0")
    implementation("androidx.constraintlayout:constraintlayout:2.1.4")

    // TensorFlow Lite (on-device AI)
    implementation("org.tensorflow:tensorflow-lite:2.14.0")

    // Room (offline local DB)
    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")

    // Coroutines
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")

    // WorkManager (offline sync)
    implementation("androidx.work:work-runtime-ktx:2.9.1")

    // Firebase (optional sync — app works fully offline without it)
    implementation(platform("com.google.firebase:firebase-bom:33.2.0"))
    implementation("com.google.firebase:firebase-firestore-ktx")
    implementation("com.google.firebase:firebase-auth-ktx")
    // suspend .await() for Firebase Tasks
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.8.1")

    // Camera for pill intake detection
    implementation("androidx.camera:camera-core:1.3.4")
    implementation("androidx.camera:camera-camera2:1.3.4")
    implementation("androidx.camera:camera-lifecycle:1.3.4")
    implementation("androidx.camera:camera-view:1.3.4")
    implementation("com.google.mediapipe:tasks-vision:0.10.14")
}

// Room needs KSP
ksp { arg("room.schemaLocation", "$projectDir/schemas") }