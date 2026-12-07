plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Firebase is activated once the project-specific google-services.json is added.
if (file("google-services.json").exists()) {
    apply(plugin = "com.google.gms.google-services")
}

android {
    namespace = "com.seemsfunny.applications"
    compileSdk = 36

    defaultConfig {
        applicationId = "gr.seemsfunny.applications.native"
        minSdk = 26
        targetSdk = 36
        versionCode = 12
        versionName = "2.0.5.1-native-preview"
    }

    signingConfigs {
        create("release") {
            storeFile = file(System.getenv("ANDROID_KEYSTORE_PATH") ?: "release-keystore.jks")
            storePassword = System.getenv("ANDROID_KEYSTORE_PASSWORD") ?: ""
            keyAlias = System.getenv("ANDROID_KEY_ALIAS") ?: ""
            keyPassword = System.getenv("ANDROID_KEY_PASSWORD") ?: ""
        }
    }

    buildTypes {
        getByName("release") {
            signingConfig = signingConfigs.getByName("release")
            isMinifyEnabled = false
        }
    }

    buildFeatures {
        compose = true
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
    implementation(platform("androidx.compose:compose-bom:2025.10.00"))
    implementation(platform("com.google.firebase:firebase-bom:35.2.0"))
    implementation("com.google.firebase:firebase-messaging")
    implementation("androidx.activity:activity-compose:1.12.0")
    implementation("androidx.core:core-ktx:1.17.0")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.foundation:foundation")
    debugImplementation("androidx.compose.ui:ui-tooling")

    implementation(project(":feature:admin"))
    implementation(project(":feature:voltes"))
    implementation(project(":feature:activity"))
    implementation(project(":feature:dromologia"))
    implementation(project(":feature:reminders"))
    implementation(project(":feature:parking"))
    implementation(project(":feature:weather"))
    implementation(project(":feature:tvguide"))
    implementation(project(":feature:predictions"))
    implementation(project(":feature:apothiki"))
    implementation(project(":feature:adeies"))
    implementation(project(":feature:staff"))
    implementation(project(":feature:games"))
}
