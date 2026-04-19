plugins {
    application
    kotlin("jvm") version "2.3.10"
    kotlin("plugin.serialization") version "2.3.10"
    id("org.gradlewebtools.minify") version "2.1.1"
    id("com.gradleup.shadow") version "9.4.1"
}

application.mainClass = "MainKt"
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

tasks {
    processResources {
        dependsOn("jsMinify")
    }

    jar {
        enabled = false
    }

    startScripts {
        enabled = false
    }

    shadowJar {
        archiveClassifier = ""
        manifest {
            attributes["Main-Class"] = application.mainClass
        }
    }

    startShadowScripts {
        dependsOn(shadowJar)
    }

    distTar {
        dependsOn(shadowJar)
    }

    installShadowDist {
        dependsOn(shadowJar)
    }

    distZip {
        dependsOn(shadowJar)
    }

    assemble {
        dependsOn(shadowJar)
    }

    build {
        dependsOn(installShadowDist)
    }

    test {
        useJUnitPlatform()
    }
}

minification {
    js {
        val dir = project.file("src/main/resources/js")
        srcDir = dir
        dstDir = dir

        options.ignoreMinFiles = true
    }
}
