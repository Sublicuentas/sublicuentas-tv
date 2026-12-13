plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Firma: si existen las variables (GitHub Actions o tu PC) firma con la llave de Sublicuentas,
// así la 2.0 se instala encima de la 1.x. Si no, firma de prueba (debug).
val subliKeystore: String? = System.getenv("SUBLI_KEYSTORE")

android {
    namespace = "com.sublicuentas.tv"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.sublicuentas.tv"
        minSdk = 24
        targetSdk = 35
        versionCode = 20
        versionName = "2.0"
    }

    signingConfigs {
        create("subli") {
            if (subliKeystore != null && file(subliKeystore).exists()) {
                storeFile = file(subliKeystore)
                storePassword = System.getenv("SUBLI_KS_PASS")
                keyAlias = System.getenv("SUBLI_KEY_ALIAS")
                keyPassword = System.getenv("SUBLI_KEY_PASS")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = if (subliKeystore != null && file(subliKeystore).exists())
                signingConfigs.getByName("subli") else signingConfigs.getByName("debug")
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
        buildConfig = true
    }
    packaging {
        resources { excludes += "/META-INF/{AL2.0,LGPL2.1}" }
    }
}

dependencies {
    val bom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(bom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.runtime:runtime-saveable")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("androidx.media3:media3-exoplayer:1.5.1")
    implementation("androidx.media3:media3-exoplayer-hls:1.5.1")
    implementation("androidx.media3:media3-ui:1.5.1")
}
