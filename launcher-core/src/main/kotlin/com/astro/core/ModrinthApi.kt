package com.astro.core

import com.astro.models.ClientProfile
import com.astro.models.ModrinthModVersion
import com.astro.models.ModrinthDependency
import com.astro.models.ModrinthProject
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.net.URI
import java.net.URLEncoder
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.time.Duration

/** Read-only Modrinth project browsing and checksum-verified mod downloads. */
class ModrinthApi(
    private val httpClient: HttpClient = HttpClient.newBuilder()
        .followRedirects(HttpClient.Redirect.NORMAL)
        .connectTimeout(Duration.ofSeconds(20))
        .build(),
) {
    fun searchMods(query: String, profile: ClientProfile): List<ModrinthProject> = searchProjects(query, profile, "mod")

    /** Finds Modrinth modpacks for the active Minecraft version. */
    fun searchModpacks(query: String, profile: ClientProfile): List<ModrinthProject> = searchProjects(query, profile, "modpack")

    private fun searchProjects(query: String, profile: ClientProfile, projectType: String): List<ModrinthProject> {
        require(query.length <= MAX_QUERY_LENGTH) { "Search text is too long." }
        require(projectType == "mod" || projectType == "modpack") { "Unsupported Modrinth project type." }
        val facets = if (projectType == "mod") {
            "[[\"project_type:mod\"],[\"versions:${profile.minecraftVersion}\"],[\"categories:${profile.loader.displayName.lowercase()}\"]]"
        } else {
            "[[\"project_type:modpack\"],[\"versions:${profile.minecraftVersion}\"]]"
        }
        val url = "$API/search?query=${encode(query)}&facets=${encode(facets)}&limit=20&index=relevance"
        val hits = getJson(url).getAsJsonArray("hits") ?: return emptyList()
        return hits.mapNotNull { item ->
            if (!item.isJsonObject) return@mapNotNull null
            val hit = item.asJsonObject
            ModrinthProject(
                id = hit.string("project_id") ?: return@mapNotNull null,
                slug = hit.string("slug") ?: "",
                title = hit.string("title") ?: "Untitled project",
                description = hit.string("description") ?: "",
                iconUrl = hit.string("icon_url"),
                downloads = hit.get("downloads")?.takeIf { it.isJsonPrimitive }?.asLong ?: 0L,
            )
        }
    }

    fun latestCompatibleVersion(project: ModrinthProject, profile: ClientProfile): ModrinthModVersion? {
        val gameVersions = encode("[\"${profile.minecraftVersion}\"]")
        val loaders = encode("[\"${profile.loader.displayName.lowercase()}\"]")
        val versions = getJsonArray("$API/project/${safeId(project.id)}/version?game_versions=$gameVersions&loaders=$loaders")
        val version = versions.firstOrNull { it.isJsonObject }?.asJsonObject ?: return null
        val parsed = parseVersion(version) ?: return null
        val details = getJson("$API/project/${safeId(project.id)}")
        val license = details.getAsJsonObject("license")?.get("id")?.takeIf { it.isJsonPrimitive }?.asString ?: "Unknown"
        return parsed.copy(license = license)
    }

    fun install(version: ModrinthModVersion, profile: ClientProfile, layout: ProfileStorageLayout): Path {
        val plan = resolveInstallPlan(version, profile, mutableSetOf())
        val resolvedProjects = plan.map { it.projectId }.toSet()
        val resolvedVersions = plan.map { it.id }.toSet()
        require(plan.sumOf { it.fileSize } <= MAX_TOTAL_INSTALL_BYTES) {
            "The Modrinth project and its required dependencies exceed the total install size limit."
        }
        val conflicts = plan.flatMap { it.dependencies }
            .filter { it.type == "incompatible" }
            .filter { dependency ->
                dependency.projectId?.let(resolvedProjects::contains) == true ||
                    dependency.versionId?.let(resolvedVersions::contains) == true
            }
            .mapNotNull { it.projectId ?: it.versionId }
        require(conflicts.isEmpty()) { "Modrinth dependency metadata marks these installed mods incompatible: ${conflicts.joinToString()}" }

        var installedPrimary: Path? = null
        plan.forEach { selected ->
            val installed = installFile(selected, profile, layout.modDirectory)
            if (selected.id == version.id) installedPrimary = installed
        }
        return installedPrimary ?: error("The requested Modrinth version was not included in the resolved installation.")
    }

    private fun resolveInstallPlan(version: ModrinthModVersion, profile: ClientProfile, visited: MutableSet<String>): List<ModrinthModVersion> {
        if (version.id in visited) return emptyList()
        require(visited.size < MAX_DEPENDENCIES) { "The Modrinth project has too many required dependencies." }
        visited += version.id
        require(version.gameVersions.contains(profile.minecraftVersion) && version.loaders.contains(profile.loader.displayName.lowercase())) {
            "This Modrinth version or one of its required dependencies is incompatible with ${profile.name}."
        }
        val dependencies = version.dependencies.filter { it.type == "required" }.flatMap { dependency ->
            val pinnedVersionId = dependency.versionId
            val requiredProjectId = dependency.projectId
            val resolved = when {
                pinnedVersionId != null -> getVersionById(pinnedVersionId)
                requiredProjectId != null -> getCompatibleVersionByProjectId(requiredProjectId, profile)
                else -> error("A required Modrinth dependency has no project or version identifier.")
            }
            require(requiredProjectId == null || resolved.projectId == requiredProjectId) {
                "A required Modrinth dependency resolved to a different project than requested."
            }
            resolveInstallPlan(resolved, profile, visited)
        }
        return dependencies + version
    }

    private fun getVersionById(versionId: String): ModrinthModVersion {
        require(versionId.matches(Regex("[A-Za-z0-9]{1,32}"))) { "The Modrinth dependency version ID is invalid." }
        return parseVersion(getJson("$API/version/$versionId"))
            ?: error("Modrinth dependency version $versionId has no downloadable JAR.")
    }

    private fun getCompatibleVersionByProjectId(projectId: String, profile: ClientProfile): ModrinthModVersion {
        val gameVersions = encode("[\"${profile.minecraftVersion}\"]")
        val loaders = encode("[\"${profile.loader.displayName.lowercase()}\"]")
        val versions = getJsonArray("$API/project/${safeId(projectId)}/version?game_versions=$gameVersions&loaders=$loaders")
        val selected = versions.firstOrNull { it.isJsonObject }?.asJsonObject
            ?: error("No compatible Modrinth version is available for required dependency $projectId.")
        return parseVersion(selected) ?: error("Required Modrinth dependency $projectId has no downloadable JAR.")
    }

    private fun installFile(version: ModrinthModVersion, profile: ClientProfile, modDirectory: Path): Path {
        require(version.gameVersions.contains(profile.minecraftVersion) && version.loaders.contains(profile.loader.displayName.lowercase())) {
            "This Modrinth version is incompatible with ${profile.name}."
        }
        require(version.fileName.endsWith(".jar", ignoreCase = true)) { "The selected Modrinth file is not a JAR mod." }
        require(version.fileName.matches(Regex("[A-Za-z0-9._+ -]{1,180}\\.jar", RegexOption.IGNORE_CASE))) { "The Modrinth file name is invalid." }
        val downloadUri = URI.create(version.fileUrl)
        require(downloadUri.scheme == "https" && downloadUri.host == MODRINTH_CDN_HOST) {
            "Modrinth mod files must download from its official HTTPS CDN."
        }
        require(version.fileSize in 1..MAX_MOD_BYTES) { "The Modrinth file size is outside the allowed limit." }
        require(version.sha512.matches(Regex("[a-fA-F0-9]{128}"))) { "The Modrinth SHA-512 checksum is invalid." }

        Files.createDirectories(modDirectory)
        val target = modDirectory.resolve(version.fileName)
        val temporary = Files.createTempFile(modDirectory, ".modrinth-", ".part")
        try {
            val request = HttpRequest.newBuilder(URI.create(version.fileUrl))
                .timeout(Duration.ofMinutes(5))
                .header("User-Agent", USER_AGENT)
                .GET().build()
            val response = httpClient.send(request, HttpResponse.BodyHandlers.ofInputStream())
            check(response.statusCode() == 200) {
                response.body().close()
                "Modrinth download failed (HTTP ${response.statusCode()})."
            }
            val digest = MessageDigest.getInstance("SHA-512")
            var bytes = 0L
            response.body().use { input ->
                Files.newOutputStream(temporary).use { output ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        bytes += count
                        check(bytes <= version.fileSize && bytes <= MAX_MOD_BYTES) { "The Modrinth file exceeds its published size." }
                        digest.update(buffer, 0, count)
                        output.write(buffer, 0, count)
                    }
                }
            }
            val actualHash = digest.digest().joinToString("") { "%02x".format(it) }
            check(bytes == version.fileSize) { "The Modrinth file size did not match its published metadata." }
            check(actualHash.equals(version.sha512, ignoreCase = true)) {
                "The Modrinth SHA-512 checksum did not match; the download was discarded."
            }
            try {
                Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
            } catch (_: java.nio.file.AtomicMoveNotSupportedException) {
                Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING)
            }
            return target
        } finally {
            Files.deleteIfExists(temporary)
        }
    }

    private fun parseVersion(version: JsonObject): ModrinthModVersion? {
        val versions = version.getAsJsonArray("game_versions")?.mapNotNull { it.takeIf { v -> v.isJsonPrimitive }?.asString }.orEmpty()
        val loaders = version.getAsJsonArray("loaders")?.mapNotNull { it.takeIf { v -> v.isJsonPrimitive }?.asString }.orEmpty()
        val primary = version.getAsJsonArray("files")?.mapNotNull { it.takeIf { v -> v.isJsonObject }?.asJsonObject }
            ?.firstOrNull { it.get("primary")?.takeIf { v -> v.isJsonPrimitive }?.asBoolean == true }
            ?: version.getAsJsonArray("files")?.firstOrNull { it.isJsonObject }?.asJsonObject
            ?: return null
        val hashes = primary.getAsJsonObject("hashes") ?: return null
        return ModrinthModVersion(
            id = version.string("id") ?: return null,
            projectId = version.string("project_id") ?: return null,
            name = version.string("name") ?: "Mod release",
            versionNumber = version.string("version_number") ?: "unknown",
            gameVersions = versions,
            loaders = loaders,
            license = "Unknown",
            fileName = primary.string("filename") ?: return null,
            fileUrl = primary.string("url") ?: return null,
            fileSize = primary.get("size")?.takeIf { it.isJsonPrimitive }?.asLong ?: return null,
            sha512 = hashes.string("sha512") ?: return null,
            dependencies = version.getAsJsonArray("dependencies")?.mapNotNull { item ->
                val dependency = item.takeIf { it.isJsonObject }?.asJsonObject ?: return@mapNotNull null
                val type = dependency.string("dependency_type") ?: return@mapNotNull null
                if (type !in setOf("required", "optional", "incompatible", "embedded")) return@mapNotNull null
                ModrinthDependency(dependency.string("project_id"), dependency.string("version_id"), type)
            }.orEmpty(),
        )
    }

    private fun getJson(url: String): JsonObject {
        val request = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(45))
            .header("User-Agent", USER_AGENT).GET().build()
        val response = httpClient.send(request, HttpResponse.BodyHandlers.ofString())
        check(response.statusCode() == 200) { apiError(response.statusCode()) }
        return JsonParser.parseString(response.body()).asJsonObject
    }

    private fun getJsonArray(url: String) = run {
        val request = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(45))
            .header("User-Agent", USER_AGENT).GET().build()
        val response = httpClient.send(request, HttpResponse.BodyHandlers.ofString())
        check(response.statusCode() == 200) { apiError(response.statusCode()) }
        JsonParser.parseString(response.body()).asJsonArray
    }

    private fun apiError(status: Int) = when (status) {
        429 -> "Modrinth rate limit reached. Wait briefly, then try again."
        else -> "Modrinth request failed (HTTP $status)."
    }

    private fun JsonObject.string(key: String) = get(key)?.takeIf { it.isJsonPrimitive && !it.isJsonNull }?.asString
    private fun encode(value: String) = URLEncoder.encode(value, StandardCharsets.UTF_8)
    private fun safeId(value: String): String {
        require(value.matches(Regex("[A-Za-z0-9]{1,32}"))) { "The Modrinth project ID is invalid." }
        return value
    }

    companion object {
        private const val API = "https://api.modrinth.com/v2"
        private const val USER_AGENT = "AstroVeyro/AstroClient/0.3.0 (https://github.com/AstroVeyro/AstroClient)"
        private const val MODRINTH_CDN_HOST = "cdn.modrinth.com"
        private const val MAX_QUERY_LENGTH = 100
        private const val MAX_MOD_BYTES = 100L * 1024L * 1024L
        private const val MAX_TOTAL_INSTALL_BYTES = 512L * 1024L * 1024L
        private const val MAX_DEPENDENCIES = 64
    }
}
