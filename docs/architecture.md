# Architecture

## Product profiles

Astro Client contains two distinct client products selected from Astro Launcher's Home screen:

| Display name | Internal module | Minecraft | Loader | Java | Audience |
| --- | --- | --- | --- | --- | --- |
| Astro Bedwars | `astro-bedwars` | 1.8.9 | Forge | 8 | Legacy PvP and Bedwars players |
| Astro Stabile | `astro-stabile` | 1.21.11 | Fabric | 21 | Modern Minecraft players |

The profile IDs are also used as storage namespaces. `ProfileStorageLayout` resolves game files under `~/.astro-launcher/profiles/<id>/game`, mods under that profile's `game/mods`, and separate configuration, Java runtime configuration, and installation status files beside the game directory. All profile-specific paths are derived from the selected profile, preventing mods, configurations, and game files from crossing profile boundaries.

The launcher currently exposes profile selection and independent in-memory installation status for each profile. The path model establishes where each profile's configuration and status will be persisted; persistence and installation are future work. Play remains disabled until safe installation and launch workflows exist.

## Build boundaries

The root Gradle build owns the JVM launcher only. Its Compose Desktop UI depends on launcher-core and shared profile models. Minecraft client code is not shared across implementations.

`clients/astro-stabile` is a separate Fabric Loom project for Minecraft 1.21.11 and Java 21. `clients/astro-bedwars` is a separate legacy ForgeGradle 2.1 project for Minecraft 1.8.9 and Java 8. Their Gradle settings and plugin resolution remain isolated from the launcher and each other.

## Launcher responsibilities

- `launcher/app`: presentation, screen navigation, theme application, and desktop entry point.
- `launcher-core`: profile catalog and deterministic profile storage paths.
- `shared/models`: profile and installation status types independent of Minecraft runtime APIs.
- `shared/theme`: shared palette values.

The six routes are Home, Mods, Modpacks, Versions, Accounts, and Settings. Unimplemented routes state their status. Microsoft sign-in must use a supported OAuth flow and secure OS credential storage; the foundation does not claim to authenticate. Modrinth work should use its official API, confirm loader and game-version compatibility, validate downloaded content, and honor project licensing. Minecraft game files must come from an authorized installation flow and must not be redistributed.
