plugins {
    kotlin("jvm") version "2.2.21" apply false
    id("org.jetbrains.compose") version "1.9.3" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.2.21" apply false
}

allprojects {
    group = "com.astro.client"
    version = "0.1.0-SNAPSHOT"
    repositories {
        google()
        mavenCentral()
    }
}
