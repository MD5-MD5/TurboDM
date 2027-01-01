plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.turbodm.app"
    compileSdk = 35

    val envVersionCode = System.getenv("VERSION_CODE")?.toIntOrNull()
        ?: project.findProperty("versionCode")?.toString()?.toIntOrNull()
        ?: 10
    val envVersionName = System.getenv("VERSION_NAME")?.takeIf { it.isNotBlank() }
        ?: project.findProperty("versionName")?.toString()?.takeIf { it.isNotBlank() }
        ?: "2.0.0"

    defaultConfig {
        applicationId = "com.turbodm.app"
        minSdk = 26
        targetSdk = 35
        versionCode = envVersionCode
        versionName = envVersionName

        ndk {
            abiFilters += listOf("arm64-v8a")
        }

        vectorDrawables {
            useSupportLibrary = true
        }
    }

    val keystorePath = System.getenv("TURBODM_KEYSTORE_PATH")
    val hasPersistentKeystore = !keystorePath.isNullOrBlank() && file(keystorePath).exists()

    signingConfigs {
        if (hasPersistentKeystore) {
            create("persistent") {
                storeFile = file(keystorePath!!)
                storePassword = System.getenv("TURBODM_STORE_PASS") ?: "turbodm"
                keyAlias = System.getenv("TURBODM_KEY_ALIAS") ?: "turbodm"
                keyPassword = System.getenv("TURBODM_KEY_PASS") ?: "turbodm"
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            if (hasPersistentKeystore) {
                signingConfig = signingConfigs.getByName("persistent")
            }
        }
        debug {
            applicationIdSuffix = ""
            isDebuggable = true
            if (hasPersistentKeystore) {
                signingConfig = signingConfigs.getByName("persistent")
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
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
    arg("room.incremental", "true")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)

    implementation(libs.google.material)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.androidx.datastore.preferences)
    implementation(libs.okhttp)
    implementation(libs.kotlinx.coroutines.android)

    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.ui)
    implementation(libs.androidx.browser)
    implementation(libs.mozilla.geckoview)

    debugImplementation(libs.androidx.ui.tooling)
}
