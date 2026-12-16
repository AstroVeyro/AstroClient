# Astro Client

**Astro Client — Your Minecraft. Your Universe.**

Astro Launcher provides two isolated client profiles:

- **Astro Bedwars** — Forge 1.8.9, Java 8, for legacy PvP and Bedwars players.
- **Astro Stabile** — Fabric 1.21.11, Java 21, for modern Minecraft players.

Each profile has a distinct internal ID and separate game, mods, configuration, Java runtime configuration, and installation status locations. Profile data is rooted under the operating system's Astro Launcher data directory at `profiles/<profile-id>/`; game and mod files never share a profile directory.

The launcher provides profile selection, Modrinth mod and modpack browsing, compatible mod installation, and vanilla client-JAR downloads. Microsoft sign-in uses a device-code flow and confirms Java Edition ownership; the account token stays in memory for the current launcher session. Full Minecraft installation and game launching are still not implemented, so Play stays disabled.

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
- JDK 21 and Gradle 9.8.2 for Astro Stabile (Loom 1.14.10).
- JDK 8 and legacy Gradle 2.14.1 for Astro Bedwars. ForgeGradle 2.1 is intentionally isolated because it is not compatible with the modern root build.

GitHub Actions builds release packages on native Windows and Linux runners. The launcher bundles its Java 21 runtime, so end users do not need to install Java to run Astro Launcher. macOS packages are not built or distributed.

## Build and run

From the repository root, with JDK 21 installed:

```sh
gradle :launcher:app:run
```

## Install a packaged launcher

Download the latest Windows `.exe`, Linux `.AppImage`, or Linux `.flatpak` from [AstroClient Releases](https://github.com/AstroVeyro/AstroClient/releases). These are x86_64 packages. The Flatpak bundle uses the Flathub Freedesktop 24.08 runtime; install the runtime when prompted. On Linux, Astro Launcher stores application data under `$XDG_DATA_HOME/astro-launcher` (normally `~/.local/share/astro-launcher`). On Windows, it uses `%APPDATA%/AstroLauncher`. Each Astro client profile remains isolated beneath its own profile folder.

To install a downloaded Flatpak bundle from a terminal:

```sh
flatpak install --user --bundle AstroLauncher-Linux-x86_64.flatpak
```

The build workflow publishes Astro Launcher packages and both Astro client JARs as GitHub Release assets. The 0.3.0 release is tagged `launcher-v0.3.0`; later releases use a new `launcher-v*` tag.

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

In Astro Launcher, **Versions** fetches Mojang's official release list and can download a version's client JAR into its own vanilla directory. It verifies the official SHA-1 and file size. For Minecraft 1.8.9 or 1.21.11, users can also check **Add Astro Client package**; the launcher saves the matching verified mod JAR into that version's separate `mods` folder. This does not install Forge/Fabric or complete the game runtime, so the instance still cannot launch from Astro Launcher.

**Mods** searches Modrinth through its official API, filters by the selected Astro profile's Minecraft version and loader, displays project details and license information, resolves required dependencies, rejects declared incompatible dependencies, and verifies each JAR's SHA-512 before saving it to that profile's mod folder. **Modpacks** browses compatible Modrinth projects; importing modpack archives is not yet implemented. Modrinth requests use an identifying User-Agent and handle API rate-limit responses.

Astro Bedwars and Astro Stabile show the Astro star mark beside the local player's username in the in-game HUD. Other clients cannot see that mark from client-only code. Showing it beside player names for peers requires server-side support to relay a presence signal; ordinary Minecraft servers do not provide that feature.

## Platform packaging

- Windows EXE: built on a Windows GitHub Actions runner.
- Linux AppImage and Flatpak: built on Ubuntu. The AppImage bundles the Java runtime. The Flatpak uses the Freedesktop 24.08 runtime and requests network access for Minecraft metadata and package downloads.
- macOS: no package target or release asset is configured.


## Microsoft sign-in setup

Astro uses Microsoft device-code sign-in, Xbox Live and XSTS token exchange, and Minecraft Services profile and Java Edition entitlement checks. Register an app in Microsoft Entra that supports personal Microsoft accounts, enable public client/device-code authentication, then enter its Application (client) ID on the Accounts screen. A client secret is not needed and must not be entered. The Accounts field is prefilled with the configured client ID; set `ASTRO_MICROSOFT_CLIENT_ID` before starting the launcher to override it when developing with another registration.

The Minecraft access token remains in process memory only and is cleared by sign-out or closing Astro Launcher. Passwords and tokens are not written to configuration files. Full game launching is not enabled yet, so sign-in currently verifies the account and displays its Minecraft profile.

## Astro client HUD widgets

Both client source modules include an original Astro HUD with a watermark, FPS, coordinates, ping, and keystrokes. Each widget can be enabled or disabled in that client profile's config file: `config/astro-stabile-hud.properties` for Fabric and `config/astro-bedwars-hud.properties` for Forge. Edit a widget value to `true` or `false` and restart Minecraft.
