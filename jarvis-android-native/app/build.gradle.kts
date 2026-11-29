plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

val jarvisKeystorePath = System.getenv("JARVIS_KEYSTORE_FILE")
val jarvisKeystorePassword = System.getenv("JARVIS_KEYSTORE_PASSWORD")
val jarvisKeyAlias = System.getenv("JARVIS_KEY_ALIAS")
val jarvisKeyPassword = System.getenv("JARVIS_KEY_PASSWORD")

val jarvisSigningConfigured = listOf(
    jarvisKeystorePath,
    jarvisKeystorePassword,
    jarvisKeyAlias,
    jarvisKeyPassword
).all { !it.isNullOrBlank() }

android {
    namespace = "com.stark.jarvis"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.stark.jarvis"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        vectorDrawables {
            useSupportLibrary = true
        }
    }

    signingConfigs {
        create("jarvis") {
            if (jarvisSigningConfigured) {
                storeFile = file(jarvisKeystorePath!!)
                storePassword = jarvisKeystorePassword
                keyAlias = jarvisKeyAlias
                keyPassword = jarvisKeyPassword
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }

        debug {
            isDebuggable = true

            if (jarvisSigningConfigured) {
                signingConfig = signingConfigs.getByName("jarvis")
            }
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
}

dependencies {
    implementation(project(":core:ai"))
    implementation(project(":core:security"))
    implementation(project(":core:database"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    implementation(libs.kotlinx.coroutines.android)

    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    debugImplementation(libs.androidx.ui.tooling)
}
