plugins { id("org.jetbrains.kotlin.jvm") }

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}
kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }

dependencies {
    // org.json est fourni par Android ; ici il ne sert qu'à compiler et à tester.
    compileOnly("org.json:json:20240303")
    testImplementation("org.json:json:20240303")
    testImplementation(kotlin("test-junit"))
}

tasks.test {
    testLogging { showStandardStreams = true; exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL }
    // Les essais « reels » (réseau + vrais serveurs) ne tournent que sur demande : -Preel
    systemProperty("craftlibre.reel", project.hasProperty("reel"))
    systemProperty("craftlibre.bore", System.getenv("CRAFTLIBRE_BORE") ?: "")
    outputs.upToDateWhen { false }
}
