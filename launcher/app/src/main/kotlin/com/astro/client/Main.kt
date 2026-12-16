package com.astro.client

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import java.awt.Desktop
import java.net.URI
import com.astro.core.ClientPackageInstaller
import com.astro.core.LauncherDataDirectory
import com.astro.core.ModrinthApi
import com.astro.core.MicrosoftMinecraftAuthenticator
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
private val galaxyBlue = Color(0xFF65A7FF)

private enum class Destination(val label: String, val glyph: String) {
    HOME("Home", "⌂"), MODS("Mods", "✦"), MODPACKS("Modpacks", "▦"),
    VERSIONS("Versions", "◈"), ACCOUNTS("Accounts", "◎"), SETTINGS("Settings", "⚙")
}

fun main() = application {
    Window(onCloseRequest = ::exitApplication, title = "Astro Launcher 0.3.0") {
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
    val authenticator = remember { MicrosoftMinecraftAuthenticator() }
    var microsoftClientId by remember { mutableStateOf(System.getenv("ASTRO_MICROSOFT_CLIENT_ID")?.takeIf(String::isNotBlank) ?: "475199e3-330c-4866-b104-825f81931722") }
    var minecraftAccount by remember { mutableStateOf<MicrosoftMinecraftAuthenticator.MinecraftAccount?>(null) }
    var accountMessage by remember { mutableStateOf("Sign in with Microsoft to verify Minecraft: Java Edition ownership.") }
    var signingIn by remember { mutableStateOf(false) }
    var deviceChallenge by remember { mutableStateOf<MicrosoftMinecraftAuthenticator.DeviceChallenge?>(null) }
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
    Box(Modifier.fillMaxSize()) {
      Canvas(Modifier.fillMaxSize()) {
        drawRect(Brush.linearGradient(listOf(Color(0xFF0A1022), Color(0xFF14112E), Color(0xFF091728))))
        drawCircle(Color(0x206C49CB), radius = size.minDimension * 0.30f, center = Offset(size.width * 0.87f, size.height * 0.08f))
        drawCircle(Color(0x183A84DC), radius = size.minDimension * 0.23f, center = Offset(size.width * 0.71f, size.height * 0.89f))
        val stars = listOf(Offset(.10f, .12f), Offset(.32f, .21f), Offset(.72f, .15f), Offset(.92f, .37f), Offset(.58f, .62f), Offset(.84f, .79f), Offset(.17f, .83f), Offset(.43f, .94f))
        stars.forEachIndexed { index, point -> drawCircle(Color.White.copy(alpha = if (index % 2 == 0) .45f else .24f), radius = if (index % 3 == 0) 2.2f else 1.2f, center = Offset(point.x * size.width, point.y * size.height)) }
      }
      Row(Modifier.fillMaxSize()) {
        Column(Modifier.width(226.dp).fillMaxHeight().background(Color(0xDD0A0E1D)).padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Image(painterResource("astro-icon.png"), contentDescription = "Astro Client logo", modifier = Modifier.size(42.dp))
                Column {
                    Text("ASTRO", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                    Text("CLIENT", color = galaxyBlue, fontSize = 9.sp, letterSpacing = 3.sp)
                }
            }
            Text("YOUR MINECRAFT. YOUR UNIVERSE.", color = muted, fontSize = 8.sp, letterSpacing = 0.6.sp)
            Spacer(Modifier.height(34.dp))
            Destination.entries.forEach { destination ->
                NavigationItem(destination, selected == destination) { selected = destination }
            }
            Spacer(Modifier.weight(1f))
            Text("PRE-RELEASE  •  0.3.0", color = galaxyBlue, fontSize = 9.sp, letterSpacing = 1.sp)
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
                microsoftClientId,
                minecraftAccount,
                accountMessage,
                signingIn,
                deviceChallenge,
                onMicrosoftClientIdChange = { microsoftClientId = it },
                onBeginMicrosoftSignIn = {
                    if (signingIn) return@Screen
                    signingIn = true
                    accountMessage = "Requesting a secure Microsoft device sign-in code…"
                    scope.launch {
                        try {
                            val challenge = withContext(Dispatchers.IO) { authenticator.beginDeviceLogin(microsoftClientId.trim()) }
                            deviceChallenge = challenge
                            accountMessage = "Enter code ${challenge.userCode} at ${challenge.verificationUri}. Complete the sign-in in your browser."
                            try { if (Desktop.isDesktopSupported()) Desktop.getDesktop().browse(URI(challenge.verificationUri)) } catch (_: Exception) { accountMessage += " Open the address above manually." }
                            val signedIn = withContext(Dispatchers.IO) {
                                authenticator.finishDeviceLogin(challenge) { status -> scope.launch(Dispatchers.Main) { accountMessage = status } }
                            }
                            minecraftAccount = signedIn
                            deviceChallenge = null
                            accountMessage = "Signed in as ${signedIn.username}. Minecraft: Java Edition ownership verified."
                        } catch (error: Exception) {
                            deviceChallenge = null
                            accountMessage = error.message ?: "Microsoft sign-in failed."
                        } finally {
                            signingIn = false
                        }
                    }
                },
                onMicrosoftSignOut = {
                    minecraftAccount = null
                    deviceChallenge = null
                    accountMessage = "Signed out. The session token was cleared from memory."
                },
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
private fun Screen(destination: Destination, selectedProfile: ClientProfile, installationStatus: InstallationStatus, installationStatuses: Map<String, InstallationStatus>, installationMessage: String?, vanillaVersions: List<VanillaRelease>, vanillaLoading: Boolean, vanillaCatalogMessage: String?, vanillaDownloadMessages: Map<String, String>, addAstroToVanilla: MutableMap<String, Boolean>, microsoftClientId: String, minecraftAccount: MicrosoftMinecraftAuthenticator.MinecraftAccount?, accountMessage: String, signingIn: Boolean, deviceChallenge: MicrosoftMinecraftAuthenticator.DeviceChallenge?, onMicrosoftClientIdChange: (String) -> Unit, onBeginMicrosoftSignIn: () -> Unit, onMicrosoftSignOut: () -> Unit, onProfileChange: (ClientProfile) -> Unit, onInstallPackage: (ClientProfile) -> Unit, onDownloadVanilla: (VanillaRelease, Boolean) -> Unit) {
    Column(Modifier.fillMaxSize().padding(34.dp)) {
        Text(destination.label.uppercase(), color = muted, fontSize = 11.sp, letterSpacing = 2.sp)
        Spacer(Modifier.height(24.dp))
        when (destination) {
            Destination.HOME -> HomeScreen(selectedProfile, installationStatus, installationMessage, onProfileChange, onInstallPackage)
            Destination.MODS -> ModrinthScreen(selectedProfile, isModpack = false)
            Destination.MODPACKS -> ModrinthScreen(selectedProfile, isModpack = true)
            Destination.VERSIONS -> VersionsScreen(selectedProfile, installationStatuses, vanillaVersions, vanillaLoading, vanillaCatalogMessage, vanillaDownloadMessages, addAstroToVanilla, onProfileChange, onDownloadVanilla)
            Destination.ACCOUNTS -> AccountsScreen(microsoftClientId, minecraftAccount, accountMessage, signingIn, deviceChallenge, onMicrosoftClientIdChange, onBeginMicrosoftSignIn, onMicrosoftSignOut)
            Destination.SETTINGS -> PlaceholderScreen("Launcher settings", "Configure memory, Java, resolution, game directory, theme, and language.", "Settings storage is not implemented yet.")
        }
    }
}

@Composable
private fun HomeScreen(profile: ClientProfile, installationStatus: InstallationStatus, installationMessage: String?, onProfileChange: (ClientProfile) -> Unit, onInstallPackage: (ClientProfile) -> Unit) {
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color(0xD91A2040)), shape = RoundedCornerShape(24.dp)) {
      Box(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(Color(0xFF241846), Color(0xFF122D4B), Color(0xFF151A32))), RoundedCornerShape(24.dp))) {
        Row(Modifier.fillMaxWidth().padding(20.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
          Image(painterResource("astro-logo.png"), contentDescription = "Astro Client — Your Minecraft. Your Universe.", modifier = Modifier.size(190.dp), contentScale = ContentScale.Fit)
          Column {
            Text("ASTRO LAUNCHER  /  PRE-RELEASE 0.3.0", color = galaxyBlue, fontSize = 10.sp, letterSpacing = 1.3.sp)
            Spacer(Modifier.height(10.dp))
            Text("A universe of your own.", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(5.dp))
            Text("Choose your client and shape your next Minecraft session.", color = muted, fontSize = 14.sp)
          }
        }
      }
    }
    Spacer(Modifier.height(18.dp))
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color(0xE613192B)), shape = RoundedCornerShape(20.dp)) {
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
                Text(if (installationStatus == InstallationStatus.DOWNLOADING_PACKAGE) "DOWNLOADING..." else "GET ${profile.name.uppercase()}")
            }
            installationMessage?.let { Text(it, color = if (installationStatus == InstallationStatus.FAILED) Color(0xFFFF8B9C) else muted, fontSize = 11.sp) }
            Spacer(Modifier.height(14.dp))
            Button(onClick = {}, enabled = false, modifier = Modifier.height(48.dp), shape = RoundedCornerShape(12.dp)) {
                Text("PLAY  •  GAME INSTALLATION NOT READY", fontWeight = FontWeight.Bold)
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
private fun AccountsScreen(
    clientId: String,
    account: MicrosoftMinecraftAuthenticator.MinecraftAccount?,
    message: String,
    signingIn: Boolean,
    challenge: MicrosoftMinecraftAuthenticator.DeviceChallenge?,
    onClientIdChange: (String) -> Unit,
    onSignIn: () -> Unit,
    onSignOut: () -> Unit,
) {
    Text("Microsoft account", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Bold)
    Text("Sign in securely and verify Minecraft: Java Edition ownership.", color = muted)
    Spacer(Modifier.height(18.dp))
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color(0xE613192B)), shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (account == null) {
                Text("Connect your Microsoft account", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                Text("Astro uses Microsoft's device-code sign-in, then checks Xbox and Minecraft services. Your password is entered only on Microsoft's site.", color = muted, fontSize = 12.sp)
                OutlinedTextField(
                    value = clientId,
                    onValueChange = { onClientIdChange(it.take(80)) },
                    label = { Text("Microsoft app client ID") },
                    placeholder = { Text("00000000-0000-0000-0000-000000000000") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("Setup: create a Microsoft Entra app registration for personal Microsoft accounts, enable public client/device-code flow, and enter its Application (client) ID. Do not enter a client secret.", color = muted, fontSize = 11.sp)
                Button(onClick = onSignIn, enabled = !signingIn && clientId.isNotBlank(), shape = RoundedCornerShape(12.dp)) {
                    Text(if (signingIn) "WAITING FOR MICROSOFT…" else "SIGN IN WITH MICROSOFT")
                }
                challenge?.let {
                    Text("Your sign-in code", color = muted, fontSize = 11.sp)
                    Text(it.userCode, color = Color.White, fontSize = 27.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
                    Text(it.verificationUri, color = galaxyBlue, fontSize = 13.sp)
                }
            } else {
                Text("Signed in", color = galaxyBlue, fontSize = 11.sp, letterSpacing = 1.4.sp)
                Text(account.username, color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                Text("Minecraft profile ID: ${account.uuid}", color = muted, fontSize = 11.sp)
                Text("Minecraft: Java Edition ownership verified for this session.", color = Color(0xFF91E5C0), fontSize = 12.sp)
                OutlinedButton(onClick = onSignOut) { Text("Sign out") }
            }
            Text(message, color = if (message.contains("failed", ignoreCase = true) || message.contains("expired", ignoreCase = true) || message.contains("does not", ignoreCase = true)) Color(0xFFFF8B9C) else muted, fontSize = 11.sp)
            Text("The session token stays in memory and is cleared when you sign out or close Astro Launcher. No password or token is saved in launcher config files.", color = muted, fontSize = 10.sp)
        }
    }
}

@Composable
private fun ColumnScope.ModrinthScreen(profile: ClientProfile, isModpack: Boolean) {
    val api = remember { ModrinthApi() }
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf(if (isModpack) "Browse Modrinth modpacks for Minecraft ${profile.minecraftVersion}." else "Search Modrinth for mods compatible with ${profile.loader.displayName} ${profile.minecraftVersion}.") }
    val results = remember { mutableStateListOf<ModrinthProject>() }
    var selectedProject by remember { mutableStateOf<ModrinthProject?>(null) }
    var selectedVersion by remember { mutableStateOf<ModrinthModVersion?>(null) }
    LaunchedEffect(profile.id) {
        results.clear()
        selectedProject = null
        selectedVersion = null
        message = if (isModpack) "Browse Modrinth modpacks for Minecraft ${profile.minecraftVersion}." else "Search Modrinth for mods compatible with ${profile.loader.displayName} ${profile.minecraftVersion}."
    }

    Text(if (isModpack) "Modrinth modpacks" else "Modrinth mods", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Bold)
    Text(if (isModpack) "Browse modpacks for ${profile.name} • Minecraft ${profile.minecraftVersion}" else "Compatible with ${profile.name} • ${profile.loader.displayName} ${profile.minecraftVersion}", color = muted)
    Spacer(Modifier.height(14.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it.take(100) },
            label = { Text(if (isModpack) "Search modpacks" else "Search mods") },
            singleLine = true,
            modifier = Modifier.weight(1f),
        )
        Button(enabled = !busy, onClick = {
            busy = true
            selectedProject = null
            selectedVersion = null
            scope.launch {
                try {
                    val found = withContext(Dispatchers.IO) { if (isModpack) api.searchModpacks(query.trim(), profile) else api.searchMods(query.trim(), profile) }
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
                            selectedVersion = if (isModpack) null else withContext(Dispatchers.IO) { api.latestCompatibleVersion(project, profile) }
                            message = if (isModpack) "Modpack found. Direct modpack import is not implemented yet; use this view to browse compatible packs." else if (selectedVersion == null) "No compatible release is available for this profile." else "Compatible release selected. Review its license before installing."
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
                Text("Modrinth project: ${project.slug} • ${project.downloads} downloads", color = muted, fontSize = 11.sp)
                Text(project.description, color = muted, fontSize = 12.sp, maxLines = 4)
                if (isModpack) {
                    Text("Modpack profile import is not available yet.", color = accent, fontSize = 12.sp)
                } else {
                    Text(
                        selectedVersion?.let { "Version ${it.versionNumber} • License ${it.license} • ${it.loaders.joinToString()} • ${(it.fileSize / (1024 * 1024)).coerceAtLeast(1)} MB" }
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
