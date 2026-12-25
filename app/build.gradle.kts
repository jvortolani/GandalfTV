plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

System.getenv("CENTRALTV_BUILD_DIR")?.takeIf { it.isNotBlank() }?.let {
    layout.buildDirectory.set(File(it, "app"))
}

android {
    namespace = "com.centraltv.launcher"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.centraltv.launcher"
        minSdk = 25
        targetSdk = 34
        versionCode = 10
        versionName = "0.10"
    }

    flavorDimensions += "edition"
    productFlavors {
        create("full") {
            buildConfigField("String", "UPDATE_MANIFEST", "\"update.json\"")
        }
        create("lite") {
            applicationIdSuffix = ".lite"
            versionNameSuffix = "-lite"
            buildConfigField("String", "UPDATE_MANIFEST", "\"update-lite.json\"")
        }
    }

    buildFeatures {
        buildConfig = true
    }

    buildTypes {
        release {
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
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.recyclerview:recyclerview:1.3.2")
    implementation("androidx.media3:media3-exoplayer:1.3.1")
    implementation("androidx.media3:media3-exoplayer-hls:1.3.1")
    implementation("androidx.media3:media3-ui:1.3.1")
    implementation("io.coil-kt:coil:2.6.0")
}
