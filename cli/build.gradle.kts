plugins {
    alias(libs.plugins.kotlin.jvm)
    application
}

repositories {
    mavenCentral()
}

dependencies {
    implementation(project(":engine"))
    implementation(libs.clikt)
    implementation(libs.mordant)
    implementation(libs.mordant.coroutines)

    testImplementation(libs.kotlin.test.junit5)
}

kotlin {
    jvmToolchain(21)
}

application {
    mainClass = "gol.cli.MainKt"
    applicationName = "gol"
    // Generational ZGC keeps GC pauses well under 1 ms (ADR 001 acceptance criterion).
    // ZGenerational is deprecated in JDK 23 and obsolete in 24; ignoring it keeps newer JVMs starting.
    applicationDefaultJvmArgs = listOf("-XX:+UseZGC", "-XX:+ZGenerational", "-XX:+IgnoreUnrecognizedVMOptions")
}

tasks.test {
    useJUnitPlatform()
}
