plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.allopen)
    alias(libs.plugins.kotlinx.benchmark)
}

repositories {
    mavenCentral()
}

dependencies {
    implementation(project(":engine"))
    implementation(libs.kotlinx.benchmark.runtime)
}

kotlin {
    jvmToolchain(21)
}

allOpen {
    annotation("org.openjdk.jmh.annotations.State")
}

benchmark {
    targets {
        register("main")
    }
}

tasks.test {
    useJUnitPlatform()
}
