plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.muse360.tv"
    compileSdk = 37

    defaultConfig {
        // Not the phone app's id: this app only plays, and is kept apart from the one that manages a library.
        applicationId = "com.muse360.tv"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0"
    }

    // The same app twice, and no Google services in either. They differ in the platform they sign in as and in what
    // their store asks of the manifest.
    flavorDimensions += "store"
    productFlavors {
        create("google") {
            dimension = "store"
            buildConfigField("String", "PLATFORM", "\"androidtv\"")
            manifestPlaceholders["leanbackRequired"] = "true"
        }
        create("amazon") {
            dimension = "store"
            buildConfigField("String", "PLATFORM", "\"firetv\"")
            manifestPlaceholders["leanbackRequired"] = "false"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    // Never :core:network: that is the client of the management app, and nothing of it belongs on a TV.
    implementation(project(":core:player"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material3)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.zxing.core)
}
