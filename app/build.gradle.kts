plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.google.services) // Add this line

}

android {
    namespace = "com.a143.superiorcollege"
    compileSdk = 36



    defaultConfig {
        applicationId = "com.a143.superiorcollege"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
        vectorDrawables.useSupportLibrary = true
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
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
        // Updated to 17 for better compatibility with newer Android Studio versions
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
    }
    // ... other settings
    packaging {
        resources {
            // Fixes the "2 files found with path 'META-INF/INDEX.LIST'" error
            excludes += "/META-INF/INDEX.LIST"
            excludes += "/META-INF/DEPENDENCIES"
            excludes += "/META-INF/LICENSE*"
            excludes += "/META-INF/NOTICE*"
        }
    }

}

dependencies {
    // Cloudinary
    implementation("com.cloudinary:cloudinary-android:3.0.2") {
        exclude(group = "com.cloudinary", module = "kotlin-url-gen")
    }
    // --- FIX: CLEANED UP DEPENDENCIES ---
    // Firebase (Using BoM from libs.versions.toml)
    implementation(platform(libs.firebase.bom))
    implementation("com.google.firebase:firebase-auth-ktx")
    implementation("com.google.firebase:firebase-firestore-ktx")
    implementation("com.google.firebase:firebase-messaging-ktx")
    implementation("com.google.firebase:firebase-analytics-ktx")
    implementation("com.google.firebase:firebase-storage-ktx")
    implementation("com.google.android.gms:play-services-location:21.0.1")

    // For generating OAuth2 tokens from the JSON
    implementation("com.google.auth:google-auth-library-oauth2-http:1.23.0")
    // OkHttp + Kotlin Extensions (Fixes the .toMediaType() error)
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.squareup.okhttp3:okhttp-dnsoverhttps:4.12.0")


    // Google Sign-In
    implementation(libs.google.auth)
    // AndroidX & Core
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.activity)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    // UI & Compose
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation("androidx.compose.material:material-icons-extended-android:1.7.0") // Using a stable version
    implementation(libs.androidx.navigation.compose)
    // Other UI libraries
    implementation(libs.material)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.cardview)

    // Coil for Image Loading
    implementation("io.coil-kt:coil-compose:2.7.0")


    // Data & Export
    implementation(libs.androidx.datastore.preferences)
    implementation("org.apache.poi:poi:5.2.3")
    implementation("org.apache.poi:poi-ooxml:5.2.3")
    implementation(libs.androidx.room.common.jvm)
    implementation(libs.androidx.material3)

    // Testing
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    // Force specific Compose versions to fix mutableIntOf and tabIndicatorOffset
    implementation("androidx.compose.runtime:runtime:1.7.0")
    implementation("androidx.compose.foundation:foundation:1.7.0")

    // Explicitly add Material 3 if the version catalog is causing conflicts
    implementation("androidx.compose.material3:material3:1.3.0")


}