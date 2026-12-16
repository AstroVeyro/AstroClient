plugins {
    kotlin("jvm")
    id("org.jetbrains.compose")
    id("org.jetbrains.kotlin.plugin.compose")
}

kotlin { jvmToolchain(21) }

dependencies {
    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
    implementation(project(":launcher-core"))
    implementation(project(":shared:models"))
    implementation(project(":shared:theme"))
}

compose.desktop {
    application {
        mainClass = "com.astro.client.MainKt"
        nativeDistributions {
            packageName = "Astro Launcher"
            packageVersion = "0.2.1"
            // Compose's jlink analysis can miss modules referenced by launcher-core.
            includeAllModules = true
            // CI creates the Windows EXE and Linux app image used for AppImage and Flatpak.
            // macOS targets are deliberately omitted.
            targetFormats(
                org.jetbrains.compose.desktop.application.dsl.TargetFormat.Exe,
                org.jetbrains.compose.desktop.application.dsl.TargetFormat.Deb,
            )
            windows {
                iconFile.set(project.file("../../packaging/icons/astro-icon.ico"))
            }
            linux {
                iconFile.set(project.file("../../packaging/icons/astro-icon.png"))
            }
        }
    }
}
