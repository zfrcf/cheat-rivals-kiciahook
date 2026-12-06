plugins {
    id("org.jetbrains.kotlin.jvm")
}

// Moteur de cast en Kotlin pur (sans Android) : serveur HTTP, DLNA, Chromecast (CASTV2),
// DIAL/YouTube, Roku, découverte SSDP/mDNS, page « récepteur » pour le navigateur de la TV.
// Testable sur un PC ordinaire, et embarqué tel quel dans l'APK.

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}
kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }

dependencies {
    // org.json est fourni par Android à l'exécution ; on ne l'embarque pas dans l'APK.
    compileOnly("org.json:json:20240303")
    testImplementation("org.json:json:20240303")
    testImplementation(kotlin("test"))
    testImplementation("junit:junit:4.13.2")
}

tasks.test {
    useJUnit()
    testLogging { events("passed", "failed", "skipped"); showStandardStreams = true }
}

// Lance un test d'intégration manuel contre un vrai renderer DLNA : ./gradlew :core:runHarness --args="..."
tasks.register<JavaExec>("runHarness") {
    group = "verification"
    classpath = sourceSets["test"].runtimeClasspath
    mainClass.set("app.castlibre.core.HarnessKt")
    jvmArgs("-Dstdout.encoding=UTF-8", "-Dfile.encoding=UTF-8")
}

tasks.register<JavaExec>("runReceiverDemo") {
    group = "verification"
    classpath = sourceSets["test"].runtimeClasspath
    mainClass.set("app.castlibre.core.ReceiverDemoKt")
    jvmArgs("-Dstdout.encoding=UTF-8", "-Dfile.encoding=UTF-8")
}
