plugins {
    java
    id("org.jetbrains.intellij") version "1.17.4"
}

group = "co.slashtype"
version = "1.0.1"

repositories {
    mavenCentral()
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

intellij {
    version.set("2023.1.7")
    type.set("IC")
    updateSinceUntilBuild.set(false)
}

sourceSets {
    main {
        java.setSrcDirs(listOf("../src"))
        resources.setSrcDirs(listOf("../resources"))
    }
    test {
        java.setSrcDirs(listOf("src/test/java"))
    }
}

tasks {
    buildSearchableOptions {
        enabled = false
    }
    test {
        useJUnit()
        testLogging {
            events("passed", "skipped", "failed", "standardOut", "standardError")
            showStandardStreams = true
        }
    }
}
