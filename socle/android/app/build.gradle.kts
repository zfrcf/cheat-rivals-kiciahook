plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

val numero = (System.getenv("SOCLE_VERSION_CODE") ?: "1").toInt()

android {
    namespace = "app.socle.apprendre"
    compileSdk = 35

    defaultConfig {
        applicationId = "app.socle.apprendre"
        minSdk = 26          // Android 8 et plus (le Huawei P30 est en Android 10)
        targetSdk = 34
        versionCode = numero
        versionName = System.getenv("SOCLE_VERSION_NAME") ?: "1.0-dev"
    }

    signingConfigs {
        create("socle") {
            // Clé « dev » publique versionnée : même signature en local et sur GitHub Actions,
            // pour que chaque nouvelle version s'installe par-dessus la précédente.
            storeFile = rootProject.file("signature/socle-dev.jks")
            storePassword = "socle-dev"
            keyAlias = "socle"
            keyPassword = "socle-dev"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.getByName("socle")
        }
        debug {
            signingConfig = signingConfigs.getByName("socle")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    lint {
        abortOnError = false
        checkReleaseBuilds = false
    }
}

// L'appli web (cours, éditeur, Python) est construite par « npm run build » dans socle/web.
tasks.register("verifierAppliWeb") {
    doLast {
        if (!file("src/main/assets/www/index.html").exists()) {
            throw GradleException("Appli web absente : lance d'abord « cd socle/web && npm ci && npm run build ».")
        }
    }
}
tasks.named("preBuild") { dependsOn("verifierAppliWeb") }

dependencies {
    implementation("androidx.activity:activity-ktx:1.9.3")
    implementation("androidx.webkit:webkit:1.12.1")
}
