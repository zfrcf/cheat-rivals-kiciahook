plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val versionStep = (System.getenv("CRISTAL_VERSION_CODE") ?: "1").toInt()

android {
    namespace = "app.cristal"
    compileSdk = 35

    defaultConfig {
        applicationId = "app.cristal.launcher"
        minSdk = 29
        // targetSdk 28 volontaire : permet d'activer/couper le Wi-Fi depuis le centre de contrôle
        // sur Android 10 (API bloquée pour les apps qui ciblent 29+). APK installé hors Play Store.
        //noinspection ExpiredTargetSdkVersion
        targetSdk = 28
        versionCode = versionStep
        versionName = System.getenv("CRISTAL_VERSION_NAME") ?: "0.1-dev"
    }

    signingConfigs {
        create("cristal") {
            val ks = System.getenv("CRISTAL_KEYSTORE")
            if (ks != null && file(ks).exists()) {
                storeFile = file(ks)
                storePassword = System.getenv("CRISTAL_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("CRISTAL_KEY_ALIAS") ?: "cristal"
                keyPassword = System.getenv("CRISTAL_KEYSTORE_PASSWORD")
            } else {
                // Clé « dev » publique, versionnée : même signature en local et sur GitHub Actions,
                // pour que chaque nouvelle étape s'installe par-dessus la précédente.
                storeFile = rootProject.file("signing/cristal-dev.jks")
                storePassword = "cristal-dev"
                keyAlias = "cristal"
                keyPassword = "cristal-dev"
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.getByName("cristal")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true; buildConfig = true }
    lint {
        abortOnError = false
        checkReleaseBuilds = false
        disable += setOf("ExpiredTargetSdkVersion", "OldTargetApi")
    }
    packaging { resources.excludes += "/META-INF/{AL2.0,LGPL2.1}" }
}

dependencies {
    val bom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(bom)
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.profileinstaller:profileinstaller:1.4.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
}
