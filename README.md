# Astro Client

**Astro Client — Your Minecraft. Your Universe.**

Astro Launcher provides two isolated client profiles:

- **Astro Bedwars** — Forge 1.8.9, Java 8, for legacy PvP and Bedwars players.
- **Astro Stabile** — Fabric 1.21.11, Java 21, for modern Minecraft players.

Each profile has a distinct internal ID and separate game, mods, configuration, Java runtime configuration, and installation status locations. Profile data is rooted under `~/.astro-launcher/profiles/<profile-id>/`; game and mod files never share a profile directory.

The launcher currently provides profile selection and status placeholders. Game installation, actual launch, persistent settings, Microsoft authentication, and Modrinth integration are not implemented yet. The Play control stays disabled until the installation and launch workflow exists.

## Project layout

- `launcher/app` — Compose Multiplatform Desktop UI and six navigation destinations.
- `launcher-core` — profile catalog and isolated profile storage layout.
- `shared/models` — client profile and installation status models.
- `shared/theme` — shared Astro palette.
- `clients/astro-bedwars` — independent ForgeGradle 2.1 / Java 8 project for Astro Bedwars.
- `clients/astro-stabile` — independent Fabric Loom / Java 21 project for Astro Stabile.
- `docs/architecture.md` — module boundaries and profile isolation rules.

## Requirements

- JDK 21 and Gradle 8.13 or compatible for the launcher.
- JDK 21 and Gradle 9.8.2 for Astro Stabile's current Fabric example configuration.
- JDK 8 and legacy Gradle 2.14.1 for Astro Bedwars. ForgeGradle 2.1 is intentionally isolated because it is not compatible with the modern root build.

The repository does not include wrapper binaries yet. Install the matching Gradle version or generate wrapper scripts in each build environment once the toolchains are available. Select the right JDK for each build; never build Astro Bedwars with Java 21.

## Build and run

From the repository root, with JDK 21 installed:

```sh
gradle :launcher:app:run
```

Build Astro Stabile independently:

```sh
cd clients/astro-stabile
gradle build
```

Build Astro Bedwars independently using Gradle 2.14.1 and JDK 8:

```sh
cd clients/astro-bedwars
gradle build
```

## Automated client builds

GitHub Actions builds both Astro client JARs separately. To publish downloadable client packages, push a tag such as `client-v0.1.0`; the workflow creates a GitHub Release with each JAR and its SHA-256 checksum. The launcher can download Astro client packages and individual vanilla client JARs, but it does not yet install or launch the complete Minecraft runtime.

In Astro Launcher, **Versions** fetches Mojang's official release list and can download a version's client JAR into its own vanilla directory. It verifies the official SHA-1 and file size. This is only the client JAR download step: the complete libraries/assets setup and Microsoft sign-in flow are not implemented, so downloaded vanilla versions cannot be launched yet. Astro client package downloads are checksum-verified and saved to the selected Astro profile's own `mods` directory.

