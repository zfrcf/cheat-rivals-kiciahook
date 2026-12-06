plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val buildNumber = (System.getenv("CASTLIBRE_VERSION_CODE") ?: "1").toInt()

android {
    namespace = "app.castlibre.android"
    compileSdk = 35

    defaultConfig {
        applicationId = "app.castlibre"
        // Android 7.0+ : couvre la quasi-totalité des téléphones Android en service.
        minSdk = 24
        targetSdk = 35
        versionCode = buildNumber
        versionName = System.getenv("CASTLIBRE_VERSION_NAME") ?: "1.1-dev"
    }

    signingConfigs {
        create("castlibre") {
            // Clé « dev » publique versionnée : même signature en local et sur GitHub Actions,
            // pour que chaque nouvelle version s'installe par-dessus la précédente.
            storeFile = rootProject.file("signing/castlibre-dev.jks")
            storePassword = "castlibre-dev"
            keyAlias = "castlibre"
            keyPassword = "castlibre-dev"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.getByName("castlibre")
        }
        debug {
            signingConfig = signingConfigs.getByName("castlibre")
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
    }
    packaging { resources.excludes += setOf("/META-INF/{AL2.0,LGPL2.1}", "/META-INF/versions/9/previous-compilation-data.bin") }
}

dependencies {
    implementation(project(":core"))
    val bom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(bom)
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.exifinterface:exifinterface:1.3.7")
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("io.coil-kt:coil-video:2.7.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
}
