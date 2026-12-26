plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "app.craftlibre.android"
    compileSdk = 35

    defaultConfig {
        applicationId = "app.craftlibre"
        minSdk = 26
        // Volontairement 28 : à partir de 29, Android interdit à une appli de lancer un programme
        // qu'elle a téléchargé, or c'est exactement ce que fait CraftLibre avec Java.
        //noinspection ExpiredTargetSdkVersion
        targetSdk = 28
        versionCode = (System.getenv("CRAFTLIBRE_VERSION_CODE") ?: "1").toInt()
        versionName = System.getenv("CRAFTLIBRE_VERSION_NAME") ?: "1.0-dev"
        ndk { abiFilters += listOf("arm64-v8a", "x86_64") }
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        create("craftlibre") {
            // Clé « dev » publique versionnée : même signature partout, pour que chaque
            // nouvelle version s'installe par-dessus la précédente sans perdre les serveurs.
            storeFile = rootProject.file("signing/craftlibre-dev.jks")
            storePassword = "craftlibre-dev"
            keyAlias = "craftlibre"
            keyPassword = "craftlibre-dev"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.getByName("craftlibre")
        }
        debug { signingConfig = signingConfigs.getByName("craftlibre") }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true; buildConfig = true }
    lint { abortOnError = false; checkReleaseBuilds = false }
    packaging {
        // L'agent playit.gg est un programme, pas une bibliothèque : il doit exister en vrai fichier.
        jniLibs { useLegacyPackaging = true; keepDebugSymbols += "**/libplayit.so" }
        resources.excludes += setOf("/META-INF/{AL2.0,LGPL2.1}", "/META-INF/versions/9/previous-compilation-data.bin")
    }
}

dependencies {
    implementation(project(":core"))
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test.uiautomator:uiautomator:2.3.0")
}
