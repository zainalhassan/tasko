plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "app.tasko"
    compileSdk = 35
    defaultConfig {
        applicationId = "app.tasko"
        minSdk = 26
        targetSdk = 35
        versionCode = 45
        versionName = "2.14.0"
    }
    buildTypes {
        debug {
            if (providers.gradleProperty("galleryPreview").isPresent) applicationIdSuffix = ".preview"
        }
        release {
            if (providers.gradleProperty("benchmarkPreview").isPresent) {
                applicationIdSuffix = ".preview"
                signingConfig = signingConfigs.getByName("debug")
            }
            isMinifyEnabled = false
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.8.7")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("sh.calvin.reorderable:reorderable:3.1.0")
    implementation("com.mohamedrejeb.richeditor:richeditor-compose:1.0.0-rc10")
}
