package com.astro.client

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import com.astro.core.ProfileStorageLayout
import com.astro.core.Profiles
import com.astro.models.ClientProfile
import com.astro.models.InstallationStatus
import java.nio.file.Path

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
            Screen(destination, profile, installationStatuses[profile.id] ?: InstallationStatus.NOT_INSTALLED, installationStatuses, onProfileChange = { profile = it })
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
private fun Screen(destination: Destination, selectedProfile: ClientProfile, installationStatus: InstallationStatus, installationStatuses: Map<String, InstallationStatus>, onProfileChange: (ClientProfile) -> Unit) {
    Column(Modifier.fillMaxSize().padding(34.dp)) {
        Text(destination.label.uppercase(), color = muted, fontSize = 11.sp, letterSpacing = 2.sp)
        Spacer(Modifier.height(24.dp))
        when (destination) {
            Destination.HOME -> HomeScreen(selectedProfile, installationStatus, onProfileChange)
            Destination.MODS -> PlaceholderScreen("Discover mods", "Search and install compatible Modrinth projects in a future launcher phase.", "Modrinth integration is not connected yet.")
            Destination.MODPACKS -> PlaceholderScreen("Modpacks", "Browse curated modpacks and prepare a profile installation.", "Modpack browsing is not connected yet.")
            Destination.VERSIONS -> VersionsScreen(selectedProfile, installationStatuses, onProfileChange)
            Destination.ACCOUNTS -> PlaceholderScreen("Accounts", "Manage game accounts after secure Microsoft sign-in is implemented.", "No account is signed in.")
            Destination.SETTINGS -> PlaceholderScreen("Launcher settings", "Configure memory, Java, resolution, game directory, theme, and language.", "Settings storage is not implemented yet.")
        }
    }
}

@Composable
private fun HomeScreen(profile: ClientProfile, installationStatus: InstallationStatus, onProfileChange: (ClientProfile) -> Unit) {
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
            Spacer(Modifier.height(18.dp))
            Button(onClick = {}, enabled = false, modifier = Modifier.height(48.dp), shape = RoundedCornerShape(12.dp)) {
                Text("PLAY  •  INSTALLATION NOT READY", fontWeight = FontWeight.Bold)
            }
        }
    }
    Spacer(Modifier.height(18.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        InfoCard("INSTALLATION STATUS", installationStatus.displayName, Modifier.weight(1f))
        InfoCard("NEWS", "Updates will appear here", Modifier.weight(1f))
    }
}

@Composable
private fun VersionsScreen(profile: ClientProfile, installationStatuses: Map<String, InstallationStatus>, onProfileChange: (ClientProfile) -> Unit) {
    Text("Client profiles", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Bold)
    Text("Each client uses its own Minecraft and Java toolchain.", color = muted)
    Spacer(Modifier.height(20.dp))
    Profiles.supported.forEach { candidate ->
        Card(Modifier.fillMaxWidth().padding(bottom = 12.dp), colors = CardDefaults.cardColors(containerColor = surface)) {
            Row(Modifier.fillMaxWidth().padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(candidate.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    Text("Minecraft ${candidate.minecraftVersion} • ${candidate.loader.displayName} • Java ${candidate.javaMajorVersion}", color = muted)
                    Text("${if (candidate == profile) "Selected • " else ""}${installationStatuses[candidate.id]?.displayName ?: InstallationStatus.NOT_INSTALLED.displayName}", color = accent, fontSize = 12.sp)
                    Text(candidate.targetAudience, color = muted, fontSize = 12.sp)
                }
                OutlinedButton(onClick = { onProfileChange(candidate) }) { Text(if (candidate == profile) "Selected" else "Select") }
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
    val layout = ProfileStorageLayout.forProfile(profile, Path.of(System.getProperty("user.home"), ".astro-launcher"))
    Spacer(Modifier.height(14.dp))
    Text("ISOLATED PROFILE STORAGE", color = accent, fontSize = 10.sp, letterSpacing = 1.2.sp)
    Text("Game: ${layout.gameDirectory}", color = muted, fontSize = 11.sp)
    Text("Mods: ${layout.modDirectory}", color = muted, fontSize = 11.sp)
    Text("Config: ${layout.configurationFile}", color = muted, fontSize = 11.sp)
    Text("Java runtime: ${layout.javaRuntimeConfigurationFile}", color = muted, fontSize = 11.sp)
    Text("Install status: ${layout.installationStatusFile}", color = muted, fontSize = 11.sp)
}
