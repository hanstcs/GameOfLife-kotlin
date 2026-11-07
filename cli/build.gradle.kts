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
}

tasks.test {
    useJUnitPlatform()
}
