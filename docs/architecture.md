# Architecture

## Product profiles

Astro Client contains two distinct client products selected from Astro Launcher's Home screen:

| Display name | Internal module | Minecraft | Loader | Java | Audience |
| --- | --- | --- | --- | --- | --- |
| Astro Bedwars | `astro-bedwars` | 1.8.9 | Forge | 8 | Legacy PvP and Bedwars players |
| Astro Stabile | `astro-stabile` | 1.21.11 | Fabric | 21 | Modern Minecraft players |

The profile IDs are also used as storage namespaces. `LauncherDataDirectory` chooses the platform root. `ProfileStorageLayout` resolves game files under `<app-data>/profiles/<id>/game`, mods under that profile's `game/mods`, and separate configuration, Java runtime configuration, and installation status files beside the game directory. All profile-specific paths are derived from the selected profile, preventing mods, configurations, and game files from crossing profile boundaries.

The launcher currently exposes profile selection and independent in-memory installation status for each profile. The path model establishes where each profile's configuration and status will be persisted; persistence and installation are future work. Play remains disabled until safe installation and launch workflows exist.

## Build boundaries

The root Gradle build owns the JVM launcher only. Its Compose Desktop UI depends on launcher-core and shared profile models. Minecraft client code is not shared across implementations.

`clients/astro-stabile` is a separate Fabric Loom project for Minecraft 1.21.11 and Java 21. `clients/astro-bedwars` is a separate legacy ForgeGradle 2.1 project for Minecraft 1.8.9 and Java 8. Their Gradle settings and plugin resolution remain isolated from the launcher and each other.

## Launcher responsibilities

- `launcher/app`: presentation, screen navigation, theme application, and desktop entry point.
- `launcher-core`: profile catalog and deterministic profile storage paths.
- `shared/models`: profile and installation status types independent of Minecraft runtime APIs.
- `shared/theme`: shared palette values.

The six routes are Home, Mods, Modpacks, Versions, Accounts, and Settings. Unimplemented routes state their status. Microsoft sign-in uses a public-client device-code flow, then Xbox Live, XSTS, and Minecraft Services. It checks Java Edition entitlements and profile data. The Microsoft client ID is supplied by the app owner; the current session token exists only in memory and is cleared on sign-out or app exit. Modrinth work should use its official API, confirm loader and game-version compatibility, validate downloaded content, and honor project licensing. Minecraft game files must come from an authorized installation flow and must not be redistributed.

## Automated client builds

`.github/workflows/build-client-packages.yml` builds Astro Stabile and Astro Bedwars independently on GitHub Actions using their matching Java and Gradle versions. The launcher release workflow also builds both JARs, publishes their SHA-256 files, and attaches the assets alongside Windows/Linux packages. These packages contain Astro client code only; they do not contain Minecraft game files.

The Versions screen lists vanilla releases from Mojang's official manifest and downloads their client JARs separately from Astro packages. The launcher has Microsoft device-code sign-in and checks account ownership, but it does not yet download all game runtime libraries/assets or launch Minecraft. Vanilla versions cannot yet be launched from Astro Launcher.

## Download boundaries

`ClientPackageInstaller` downloads the matching Astro JAR from the latest GitHub Release, validates the published SHA-256, and writes it atomically to the selected Astro profile's own `game/mods` directory. It does not install Minecraft or enable Play.

`VanillaVersionCatalog` reads the official Mojang version manifest. `VanillaVersionInstaller` downloads the selected version's official client JAR into `<app-data>/vanilla/<version>/versions/<version>/`, then verifies the manifest's expected byte count and SHA-1 before keeping it. Each vanilla version has a separate directory. This is not a complete Minecraft installation: runtime libraries, assets, launch arguments, and Microsoft account authentication still need implementation before a downloaded vanilla version can launch.

## Modrinth integration

`ModrinthApi` uses the official v2 API with an identifying User-Agent. Mod search facets constrain results to the active profile's loader and Minecraft version. Modpack search uses its project type and game-version facets; profile import is not implemented. Installation resolves required project/version dependencies, rejects declared incompatible projects, validates JAR file names and HTTPS URLs, then checks the Modrinth SHA-512 before atomically placing each JAR in the selected profile's mods directory. Project licenses are displayed before the user installs a project. Optional dependencies are not added automatically.

## In-game watermark

Astro Bedwars and Astro Stabile render the Astro star mark next to the local username using their respective Forge and Fabric HUD hooks. This is a local client overlay. Showing Astro presence beside other players' names requires a server-side component or a server protocol that relays presence messages; the client packages do not claim to make the badge visible on unmodified servers.
# Desktop distribution

Astro Launcher is packaged for Windows and Linux only. Compose's native distribution configuration creates a Windows EXE and Linux application image; GitHub Actions wraps the Linux image as an AppImage and Flatpak bundle. The app image includes its Java runtime. The Flatpak manifest grants network access for metadata and package downloads, graphics/display access for Compose Desktop, and a profile-owned application data folder. Platform data roots are selected by `LauncherDataDirectory`; each named client still has separate profile subdirectories. macOS distribution is intentionally not configured.

## Microsoft sign-in

`MicrosoftMinecraftAuthenticator` performs OAuth device-code polling and the Xbox Live → XSTS → Minecraft Services exchange. It confirms one of the Java Edition entitlement names (`product_minecraft` or `game_minecraft`) before returning a Minecraft profile. It does not save credentials. The app owner must register a public client that permits personal Microsoft accounts and provide its client ID through the Accounts screen or `ASTRO_MICROSOFT_CLIENT_ID`.

## In-game widgets

The Minecraft modules remain independent. Each writes a sample HUD config on first launch and reads widget booleans from that client's game directory. The widgets are original Astro implementations and do not bundle third-party client code or assets.
