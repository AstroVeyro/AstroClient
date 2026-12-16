package com.astro.core

import java.nio.file.Path

/** Chooses the platform's standard writable application-data directory. */
object LauncherDataDirectory {
    fun resolve(
        osName: String = System.getProperty("os.name", ""),
        home: Path = Path.of(System.getProperty("user.home")),
        environment: Map<String, String> = System.getenv(),
    ): Path = when {
        osName.startsWith("Windows", ignoreCase = true) ->
            environment["APPDATA"]?.let(Path::of)?.resolve("AstroLauncher")
                ?: home.resolve("AppData").resolve("Roaming").resolve("AstroLauncher")
        osName.contains("Linux", ignoreCase = true) ->
            environment["XDG_DATA_HOME"]?.let(Path::of)?.resolve("astro-launcher")
                ?: home.resolve(".local").resolve("share").resolve("astro-launcher")
        else -> home.resolve(".astro-launcher")
    }
}
