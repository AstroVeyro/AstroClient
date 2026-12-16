package com.astro.core

import com.astro.models.ClientProfile
import java.nio.file.Path

/** Resolves separate profile-owned paths; callers must never share these paths across profiles. */
data class ProfileStorageLayout(
    val gameDirectory: Path,
    val modDirectory: Path,
    val configurationFile: Path,
    val javaRuntimeConfigurationFile: Path,
    val installationStatusFile: Path,
) {
    companion object {
        fun forProfile(profile: ClientProfile, launcherDataDirectory: Path): ProfileStorageLayout {
            val profileDirectory = launcherDataDirectory.resolve("profiles").resolve(profile.id)
            val gameDirectory = profileDirectory.resolve("game")
            return ProfileStorageLayout(
                gameDirectory = gameDirectory,
                modDirectory = gameDirectory.resolve("mods"),
                configurationFile = profileDirectory.resolve("config.json"),
                javaRuntimeConfigurationFile = profileDirectory.resolve("java-runtime.json"),
                installationStatusFile = profileDirectory.resolve("installation-status.json"),
            )
        }
    }
}
