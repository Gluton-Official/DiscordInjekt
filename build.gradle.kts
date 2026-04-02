import org.jetbrains.kotlin.gradle.internal.builtins.StandardNames.FqNames.target

plugins {
    kotlin("jvm") version "2.3.10"
    kotlin("plugin.serialization") version "2.3.10"
    id("org.gradlewebtools.minify") version "2.1.1"
}

group = "dev.gluton.discordinjekt"
version = "0.0.1"

repositories {
    mavenCentral()
}

dependencies {
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.10.0")
    implementation("com.github.ajalt.clikt:clikt:5.1.0")

    testImplementation(kotlin("test"))
    testImplementation("io.github.java-diff-utils:java-diff-utils:4.12")
}

kotlin {
    jvmToolchain(21)
}

tasks.test {
    useJUnitPlatform()
}

tasks.named("processResources") {
    dependsOn("jsMinify")
}

minification {
    js {
        val dir = project.file("src/main/resources/js")
        srcDir = dir
        dstDir = dir

        options.ignoreMinFiles = true
    }
}
