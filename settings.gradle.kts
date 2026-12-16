pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

rootProject.name = "astro-client"
include(":launcher:app", ":launcher-core", ":shared:models", ":shared:theme")
