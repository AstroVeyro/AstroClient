package com.astro.core

import com.astro.models.ClientProfile
import com.astro.models.ModLoader

/** Catalog of supported client identities; it does not install game files. */
object Profiles {
    val supported: List<ClientProfile> = listOf(
        ClientProfile("astro-bedwars", "Astro Bedwars", "1.8.9", ModLoader.FORGE, 8, "Legacy PvP and Bedwars players"),
        ClientProfile("astro-stabile", "Astro Stabile", "1.21.11", ModLoader.FABRIC, 21, "Modern Minecraft players"),
    )
}
