package com.astro.models

enum class ModLoader(val displayName: String) { FABRIC("Fabric"), FORGE("Forge") }

enum class InstallationStatus(val displayName: String) {
    NOT_INSTALLED("Not downloaded"), DOWNLOADING_PACKAGE("Downloading client package"),
    CLIENT_PACKAGE_INSTALLED("Client package ready"), FAILED("Package download failed")
}

data class ClientProfile(
    val id: String,
    val name: String,
    val minecraftVersion: String,
    val loader: ModLoader,
    val javaMajorVersion: Int,
    val targetAudience: String,
) {
    init {
        require(id.isNotBlank())
        require(name.isNotBlank())
        require(javaMajorVersion > 0)
        require(targetAudience.isNotBlank())
    }
}

data class VanillaRelease(
    val id: String,
    val releaseTime: String,
    val metadataUrl: String,
)
