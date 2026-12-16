package com.astro.models

enum class ModLoader(val displayName: String) { FABRIC("Fabric"), FORGE("Forge") }

enum class InstallationStatus(val displayName: String) {
    NOT_INSTALLED("Not installed"), INSTALLING("Installing"), INSTALLED("Installed"), FAILED("Install failed")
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
