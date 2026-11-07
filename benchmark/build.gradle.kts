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
    configurations {
        named("main") {
            warmups = 5
            iterations = 10
            iterationTime = 1
            iterationTimeUnit = "s"
            outputTimeUnit = "ms"
            advanced("jvmForks", "2")
            include("StepBenchmark")
        }
        // Tail latency at 2000x2000 (JMH SampleTime reports p0.99).
        register("p99") {
            warmups = 5
            iterations = 10
            iterationTime = 1
            iterationTimeUnit = "s"
            outputTimeUnit = "ms"
            advanced("jvmForks", "2")
            include("StepSampleBenchmark")
            param("size", "2000")
        }
    }
}

tasks.test {
    useJUnitPlatform()
}
