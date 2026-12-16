package com.astro.client

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import com.astro.core.ClientPackageInstaller
import com.astro.core.LauncherDataDirectory
import com.astro.core.ModrinthApi
import com.astro.core.ProfileStorageLayout
import com.astro.core.VanillaVersionCatalog
import com.astro.core.VanillaVersionInstaller
import com.astro.core.Profiles
import com.astro.models.ClientProfile
import com.astro.models.InstallationStatus
import com.astro.models.ModrinthModVersion
import com.astro.models.ModrinthProject
import com.astro.models.VanillaRelease
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val background = Color(0xFF090B18)
private val surface = Color(0xFF14182B)
private val accent = Color(0xFF9B78FF)
private val muted = Color(0xFF9BA3BC)

private enum class Destination(val label: String, val glyph: String) {
    HOME("Home", "⌂"), MODS("Mods", "✦"), MODPACKS("Modpacks", "▦"),
    VERSIONS("Versions", "◈"), ACCOUNTS("Accounts", "◎"), SETTINGS("Settings", "⚙")
}

fun main() = application {
    Window(onCloseRequest = ::exitApplication, title = "Astro Launcher") {
        MaterialTheme(colorScheme = darkColorScheme(primary = accent, background = background, surface = surface)) {
            LauncherApp()
        }
    }
}

@Composable
private fun LauncherApp() {
    var selected by remember { mutableStateOf(Destination.HOME) }
    var profile by remember { mutableStateOf(Profiles.supported.first()) }
    val installationStatuses = remember { mutableStateMapOf(*Profiles.supported.map { it.id to InstallationStatus.NOT_INSTALLED }.toTypedArray()) }
    val installationMessages = remember { mutableStateMapOf<String, String>() }
    val scope = rememberCoroutineScope()
    val packageInstaller = remember { ClientPackageInstaller() }
    val vanillaCatalog = remember { VanillaVersionCatalog() }
    val vanillaInstaller = remember { VanillaVersionInstaller(vanillaCatalog) }
    val vanillaVersions = remember { mutableStateListOf<VanillaRelease>() }
    val vanillaDownloadMessages = remember { mutableStateMapOf<String, String>() }
    val addAstroToVanilla = remember { mutableStateMapOf<String, Boolean>() }
    var vanillaLoading by remember { mutableStateOf(false) }
    var vanillaCatalogMessage by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(selected) {
        if (selected == Destination.VERSIONS && vanillaVersions.isEmpty() && !vanillaLoading) {
            vanillaLoading = true
            try {
                vanillaVersions.addAll(withContext(Dispatchers.IO) { vanillaCatalog.fetchReleases() })
                vanillaCatalogMessage = "Loaded ${vanillaVersions.size} official Minecraft releases."
            } catch (error: Exception) {
                vanillaCatalogMessage = "Could not load Mojang's version list: ${error.message ?: error.javaClass.simpleName}"
            } finally {
                vanillaLoading = false
            }
        }
    }
    Row(Modifier.fillMaxSize().background(background)) {
        Column(Modifier.width(226.dp).fillMaxHeight().background(Color(0xFF0D1020)).padding(20.dp)) {
            Text("✦ ASTRO", color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Black)
            Text("YOUR MINECRAFT. YOUR UNIVERSE.", color = muted, fontSize = 9.sp, letterSpacing = 1.sp)
            Spacer(Modifier.height(38.dp))
            Destination.entries.forEach { destination ->
                NavigationItem(destination, selected == destination) { selected = destination }
            }
            Spacer(Modifier.weight(1f))
            Text("ASTRO CLIENT  •  FOUNDATION", color = muted, fontSize = 9.sp)
        }
        AnimatedContent(selected, modifier = Modifier.fillMaxSize(), label = "destination") { destination ->
            Screen(
                destination,
                profile,
                installationStatuses[profile.id] ?: InstallationStatus.NOT_INSTALLED,
                installationStatuses,
                installationMessages[profile.id],
                vanillaVersions,
                vanillaLoading,
                vanillaCatalogMessage,
                vanillaDownloadMessages,
                addAstroToVanilla,
                onProfileChange = { profile = it },
                onDownloadVanilla = { release, addAstro ->
                    if (vanillaDownloadMessages[release.id]?.startsWith("Downloading") != true) {
                        vanillaDownloadMessages[release.id] = "Downloading and verifying Minecraft ${release.id}..."
                        scope.launch {
                            try {
                                val vanillaRoot = LauncherDataDirectory.resolve().resolve("vanilla")
                                val jarPath = withContext(Dispatchers.IO) { vanillaInstaller.downloadClientJar(release, vanillaRoot) }
                                val matchingProfile = Profiles.supported.firstOrNull { it.minecraftVersion == release.id }
                                if (addAstro && matchingProfile != null) {
                                    val instanceMods = vanillaRoot.resolve(release.id).resolve("mods")
                                    try {
                                        val packagePath = withContext(Dispatchers.IO) { packageInstaller.installLatest(matchingProfile, instanceMods, release.id) }
                                        vanillaDownloadMessages[release.id] = "Downloaded Minecraft to $jarPath and verified ${matchingProfile.name} at $packagePath. Install its ${matchingProfile.loader.displayName} loader before using it."
                                    } catch (error: Exception) {
                                        vanillaDownloadMessages[release.id] = "Downloaded Minecraft to $jarPath, but the Astro package could not be added: ${error.message ?: error.javaClass.simpleName}"
                                    }
                                } else {
                                    vanillaDownloadMessages[release.id] = "Downloaded official client JAR to $jarPath. Game libraries/assets and sign-in are still required before launch."
                                }
                            } catch (error: Exception) {
                                vanillaDownloadMessages[release.id] = "Download failed: ${error.message ?: error.javaClass.simpleName}"
                            }
                        }
                    }
                },
                onInstallPackage = { selectedProfile ->
                    if (installationStatuses[selectedProfile.id] != InstallationStatus.DOWNLOADING_PACKAGE) {
                        installationStatuses[selectedProfile.id] = InstallationStatus.DOWNLOADING_PACKAGE
                        installationMessages[selectedProfile.id] = "Downloading and verifying ${selectedProfile.name}..."
                        scope.launch {
                            try {
                                val layout = ProfileStorageLayout.forProfile(selectedProfile, LauncherDataDirectory.resolve())
                                val installedPath = withContext(Dispatchers.IO) { packageInstaller.installLatest(selectedProfile, layout) }
                                installationStatuses[selectedProfile.id] = InstallationStatus.CLIENT_PACKAGE_INSTALLED
                                installationMessages[selectedProfile.id] = "Verified client package saved to $installedPath. Minecraft game files and sign-in are still required before Play can be enabled."
                            } catch (error: Exception) {
                                installationStatuses[selectedProfile.id] = InstallationStatus.FAILED
                                installationMessages[selectedProfile.id] = "${error.message ?: error.javaClass.simpleName}"
                            }
                        }
                    }
                },
            )
        }
    }
}

@Composable
private fun NavigationItem(destination: Destination, active: Boolean, onClick: () -> Unit) {
    Surface(onClick = onClick, color = if (active) Color(0xFF24203D) else Color.Transparent,
        shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(destination.glyph, color = if (active) accent else muted, fontSize = 17.sp)
            Spacer(Modifier.width(13.dp))
            Text(destination.label, color = if (active) Color.White else muted, fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal)
        }
    }
}

@Composable
private fun Screen(destination: Destination, selectedProfile: ClientProfile, installationStatus: InstallationStatus, installationStatuses: Map<String, InstallationStatus>, installationMessage: String?, vanillaVersions: List<VanillaRelease>, vanillaLoading: Boolean, vanillaCatalogMessage: String?, vanillaDownloadMessages: Map<String, String>, addAstroToVanilla: MutableMap<String, Boolean>, onProfileChange: (ClientProfile) -> Unit, onInstallPackage: (ClientProfile) -> Unit, onDownloadVanilla: (VanillaRelease, Boolean) -> Unit) {
    Column(Modifier.fillMaxSize().padding(34.dp)) {
        Text(destination.label.uppercase(), color = muted, fontSize = 11.sp, letterSpacing = 2.sp)
        Spacer(Modifier.height(24.dp))
        when (destination) {
            Destination.HOME -> HomeScreen(selectedProfile, installationStatus, installationMessage, onProfileChange, onInstallPackage)
            Destination.MODS -> ModrinthScreen(selectedProfile)
            Destination.MODPACKS -> PlaceholderScreen("Modpacks", "Browse curated modpacks and prepare a profile installation.", "Modpack browsing is not connected yet.")
            Destination.VERSIONS -> VersionsScreen(selectedProfile, installationStatuses, vanillaVersions, vanillaLoading, vanillaCatalogMessage, vanillaDownloadMessages, addAstroToVanilla, onProfileChange, onDownloadVanilla)
            Destination.ACCOUNTS -> PlaceholderScreen("Accounts", "Manage game accounts after secure Microsoft sign-in is implemented.", "No account is signed in.")
            Destination.SETTINGS -> PlaceholderScreen("Launcher settings", "Configure memory, Java, resolution, game directory, theme, and language.", "Settings storage is not implemented yet.")
        }
    }
}

@Composable
private fun HomeScreen(profile: ClientProfile, installationStatus: InstallationStatus, installationMessage: String?, onProfileChange: (ClientProfile) -> Unit, onInstallPackage: (ClientProfile) -> Unit) {
    Text("Your Minecraft. Your Universe.", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
    Text("A new home for your Minecraft worlds.", color = muted, fontSize = 14.sp)
    Spacer(Modifier.height(28.dp))
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = surface), shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.padding(24.dp)) {
            Text("SELECTED PROFILE", color = muted, fontSize = 10.sp, letterSpacing = 1.5.sp)
            Spacer(Modifier.height(8.dp))
            Text(profile.name, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text("Minecraft ${profile.minecraftVersion}  •  ${profile.loader.displayName}  •  Java ${profile.javaMajorVersion}", color = muted)
            Text("${installationStatus.displayName}  •  ${profile.targetAudience}", color = accent, fontSize = 12.sp)
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Profiles.supported.forEach { option ->
                    OutlinedButton(onClick = { onProfileChange(option) }) { Text(option.name) }
                }
            }
            ProfileStorageSummary(profile)
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = { onInstallPackage(profile) },
                enabled = installationStatus != InstallationStatus.DOWNLOADING_PACKAGE,
                shape = RoundedCornerShape(12.dp),
            ) {
                Text(if (installationStatus == InstallationStatus.DOWNLOADING_PACKAGE) "DOWNLOADING..." else "DOWNLOAD ASTRO CLIENT PACKAGE")
            }
            installationMessage?.let { Text(it, color = if (installationStatus == InstallationStatus.FAILED) Color(0xFFFF8B9C) else muted, fontSize = 11.sp) }
            Spacer(Modifier.height(14.dp))
            Button(onClick = {}, enabled = false, modifier = Modifier.height(48.dp), shape = RoundedCornerShape(12.dp)) {
                Text("PLAY  •  GAME INSTALL / SIGN-IN NOT READY", fontWeight = FontWeight.Bold)
            }
        }
    }
    Spacer(Modifier.height(18.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        InfoCard("CLIENT PACKAGE STATUS", installationStatus.displayName, Modifier.weight(1f))
        InfoCard("NEWS", "Updates will appear here", Modifier.weight(1f))
    }
}

@Composable
private fun VersionsScreen(profile: ClientProfile, installationStatuses: Map<String, InstallationStatus>, vanillaVersions: List<VanillaRelease>, vanillaLoading: Boolean, vanillaCatalogMessage: String?, vanillaDownloadMessages: Map<String, String>, addAstroToVanilla: MutableMap<String, Boolean>, onProfileChange: (ClientProfile) -> Unit, onDownloadVanilla: (VanillaRelease, Boolean) -> Unit) {
    Text("Client profiles", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Bold)
    Text("Each client uses its own Minecraft and Java toolchain.", color = muted)
    Spacer(Modifier.height(20.dp))
    Profiles.supported.forEach { candidate ->
        Card(Modifier.fillMaxWidth().padding(bottom = 10.dp), colors = CardDefaults.cardColors(containerColor = surface)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(candidate.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    Text("Minecraft ${candidate.minecraftVersion} • ${candidate.loader.displayName} • Java ${candidate.javaMajorVersion}", color = muted)
                    Text("${if (candidate == profile) "Selected • " else ""}${installationStatuses[candidate.id]?.displayName ?: InstallationStatus.NOT_INSTALLED.displayName}", color = accent, fontSize = 12.sp)
                }
                OutlinedButton(onClick = { onProfileChange(candidate) }) { Text(if (candidate == profile) "Selected" else "Select") }
            }
        }
    }
    Spacer(Modifier.height(8.dp))
    Text("Vanilla Minecraft releases", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
    Text("Versions come from Mojang's official manifest and download into separate vanilla folders.", color = muted, fontSize = 12.sp)
    vanillaCatalogMessage?.let { Text(it, color = if (it.startsWith("Could not")) Color(0xFFFF8B9C) else muted, fontSize = 11.sp) }
    if (vanillaLoading && vanillaVersions.isEmpty()) Text("Loading Minecraft releases...", color = accent)
    LazyColumn(Modifier.fillMaxWidth().heightIn(max = 280.dp)) {
        items(vanillaVersions) { release ->
            Card(Modifier.fillMaxWidth().padding(vertical = 3.dp), colors = CardDefaults.cardColors(containerColor = surface)) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Minecraft ${release.id}", color = Color.White, fontWeight = FontWeight.SemiBold)
                        Text(vanillaDownloadMessages[release.id] ?: release.releaseTime.take(10), color = muted, fontSize = 11.sp)
                        val astroProfile = Profiles.supported.firstOrNull { it.minecraftVersion == release.id }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = addAstroToVanilla[release.id] == true,
                                onCheckedChange = { addAstroToVanilla[release.id] = it },
                                enabled = astroProfile != null && vanillaDownloadMessages[release.id]?.startsWith("Downloading") != true,
                            )
                            Text(
                                astroProfile?.let { "Add ${it.name} package (${it.loader.displayName} loader required)" }
                                    ?: "No Astro Client package supports this version",
                                color = if (astroProfile == null) muted else accent,
                                fontSize = 10.sp,
                            )
                        }
                    }
                    Button(onClick = { onDownloadVanilla(release, addAstroToVanilla[release.id] == true) }, enabled = vanillaDownloadMessages[release.id]?.startsWith("Downloading") != true) {
                        Text(if (vanillaDownloadMessages[release.id]?.startsWith("Downloading") == true) "Downloading" else if (vanillaDownloadMessages[release.id]?.startsWith("Downloaded") == true) "Downloaded" else "Download")
                    }
                }
            }
        }
    }
}

@Composable
private fun PlaceholderScreen(title: String, description: String, status: String) {
    Text(title, color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Bold)
    Text(description, color = muted)
    Spacer(Modifier.height(20.dp))
    InfoCard("FOUNDATION STATUS", status, Modifier.fillMaxWidth())
}

@Composable
private fun ColumnScope.ModrinthScreen(profile: ClientProfile) {
    val api = remember { ModrinthApi() }
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("Search Modrinth for mods compatible with ${profile.loader.displayName} ${profile.minecraftVersion}.") }
    val results = remember { mutableStateListOf<ModrinthProject>() }
    var selectedProject by remember { mutableStateOf<ModrinthProject?>(null) }
    var selectedVersion by remember { mutableStateOf<ModrinthModVersion?>(null) }

    Text("Modrinth mods", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Bold)
    Text("Compatible with ${profile.name} • ${profile.loader.displayName} ${profile.minecraftVersion}", color = muted)
    Spacer(Modifier.height(14.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it.take(100) },
            label = { Text("Search mods") },
            singleLine = true,
            modifier = Modifier.weight(1f),
        )
        Button(enabled = !busy, onClick = {
            busy = true
            selectedProject = null
            selectedVersion = null
            scope.launch {
                try {
                    val found = withContext(Dispatchers.IO) { api.searchMods(query.trim(), profile) }
                    results.clear()
                    results.addAll(found)
                    message = if (found.isEmpty()) "No compatible projects found." else "Found ${found.size} compatible projects."
                } catch (error: Exception) {
                    message = "Modrinth search failed: ${error.message ?: error.javaClass.simpleName}"
                } finally {
                    busy = false
                }
            }
        }) { Text(if (busy) "Loading…" else "Search") }
    }
    Text(message, color = if (message.startsWith("Modrinth search failed")) Color(0xFFFF8B9C) else muted, fontSize = 12.sp)
    Spacer(Modifier.height(10.dp))
    LazyColumn(Modifier.fillMaxWidth().weight(1f, fill = false).heightIn(max = 430.dp)) {
        items(results, key = { it.id }) { project ->
            Surface(
                onClick = {
                    selectedProject = project
                    selectedVersion = null
                    busy = true
                    scope.launch {
                        try {
                            selectedVersion = withContext(Dispatchers.IO) { api.latestCompatibleVersion(project, profile) }
                            message = if (selectedVersion == null) "No compatible release is available for this profile." else "Compatible release selected. Review its license before installing."
                        } catch (error: Exception) {
                            message = "Could not load compatible release: ${error.message ?: error.javaClass.simpleName}"
                        } finally {
                            busy = false
                        }
                    }
                },
                color = if (selectedProject?.id == project.id) Color(0xFF24203D) else surface,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
            ) {
                Column(Modifier.padding(12.dp)) {
                    Text("✦  ${project.title}  ·  ${project.downloads} downloads", color = Color.White, fontWeight = FontWeight.SemiBold)
                    Text(project.description, color = muted, fontSize = 11.sp, maxLines = 2)
                }
            }
        }
    }
    selectedProject?.let { project ->
        Spacer(Modifier.height(10.dp))
        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = surface), shape = RoundedCornerShape(14.dp)) {
            Column(Modifier.padding(14.dp)) {
                Text(project.title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                Text("Project: ${project.slug} • ${project.iconUrl?.let { "Icon available" } ?: "No icon"}", color = muted, fontSize = 11.sp)
                Text(
                    selectedVersion?.let { "Version ${it.versionNumber} • License ${it.license} • ${it.loaders.joinToString()}" }
                        ?: "${if (busy) "Checking compatibility…" else "No compatible version selected"}",
                    color = accent,
                    fontSize = 12.sp,
                )
                Spacer(Modifier.height(8.dp))
                Button(enabled = !busy && selectedVersion != null, onClick = {
                    val version = selectedVersion ?: return@Button
                    busy = true
                    scope.launch {
                        try {
                            val layout = ProfileStorageLayout.forProfile(profile, LauncherDataDirectory.resolve())
                            val installed = withContext(Dispatchers.IO) { api.install(version, profile, layout) }
                            message = "Installed ${version.fileName} and its required dependencies with SHA-512 verification. Main mod: $installed. License: ${version.license}."
                        } catch (error: Exception) {
                            message = "Mod install failed: ${error.message ?: error.javaClass.simpleName}"
                        } finally {
                            busy = false
                        }
                    }
                }) { Text("Install compatible mod") }
            }
        }
    }
}

@Composable
private fun InfoCard(title: String, body: String, modifier: Modifier = Modifier) {
    Card(modifier, colors = CardDefaults.cardColors(containerColor = surface), shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.padding(18.dp)) {
            Text(title, color = muted, fontSize = 10.sp, letterSpacing = 1.3.sp)
            Spacer(Modifier.height(8.dp))
            Text(body, color = Color.White, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun ProfileStorageSummary(profile: ClientProfile) {
    val layout = ProfileStorageLayout.forProfile(profile, LauncherDataDirectory.resolve())
    Spacer(Modifier.height(14.dp))
    Text("ISOLATED PROFILE STORAGE", color = accent, fontSize = 10.sp, letterSpacing = 1.2.sp)
    Text("Game: ${layout.gameDirectory}", color = muted, fontSize = 11.sp)
    Text("Mods: ${layout.modDirectory}", color = muted, fontSize = 11.sp)
    Text("Config: ${layout.configurationFile}", color = muted, fontSize = 11.sp)
    Text("Java runtime: ${layout.javaRuntimeConfigurationFile}", color = muted, fontSize = 11.sp)
    Text("Install status: ${layout.installationStatusFile}", color = muted, fontSize = 11.sp)
}
