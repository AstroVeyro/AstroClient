package com.astro.core

import com.astro.models.ClientProfile
import java.io.InputStream
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.time.Duration

/** Downloads a published Astro client JAR and verifies it before placing it in that profile's mods directory. */
class ClientPackageInstaller(
    private val httpClient: HttpClient = HttpClient.newBuilder()
        .followRedirects(HttpClient.Redirect.NORMAL)
        .connectTimeout(Duration.ofSeconds(20))
        .build(),
) {
    fun installLatest(profile: ClientProfile, layout: ProfileStorageLayout): java.nio.file.Path {
        return installLatest(profile, layout.modDirectory, profile.minecraftVersion)
    }

    fun installLatest(profile: ClientProfile, modDirectory: java.nio.file.Path, minecraftVersion: String): java.nio.file.Path {
        require(Profiles.supported.any { it.id == profile.id }) { "Unsupported Astro client profile: ${profile.id}" }
        require(profile.minecraftVersion == minecraftVersion) {
            "${profile.name} supports Minecraft ${profile.minecraftVersion}, not $minecraftVersion."
        }
        val assetName = "${profile.id}.jar"
        val baseUrl = "https://github.com/AstroVeyro/AstroClient/releases/download/$CLIENT_RELEASE_TAG"
        val expectedHash = downloadText("$baseUrl/$assetName.sha256").trim()
        require(SHA256_PATTERN.matches(expectedHash)) { "The published checksum for $assetName is invalid." }

        Files.createDirectories(modDirectory)
        val target = modDirectory.resolve(assetName)
        val temporary = Files.createTempFile(modDirectory, ".$assetName-", ".part")
        try {
            downloadVerifiedJar("$baseUrl/$assetName", temporary, expectedHash)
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

    private fun downloadText(url: String): String {
        val request = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(45)).GET().build()
        val response = httpClient.send(request, HttpResponse.BodyHandlers.ofString())
        check(response.statusCode() == 200) { "Could not download the Astro package checksum (HTTP ${response.statusCode()})." }
        return response.body()
    }

    private fun downloadVerifiedJar(url: String, destination: java.nio.file.Path, expectedHash: String) {
        val request = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofMinutes(5)).GET().build()
        val response = httpClient.send(request, HttpResponse.BodyHandlers.ofInputStream())
        check(response.statusCode() == 200) {
            response.body().close()
            "Could not download the Astro client package (HTTP ${response.statusCode()})."
        }

        val digest = MessageDigest.getInstance("SHA-256")
        response.body().use { input ->
            Files.newOutputStream(destination).use { output ->
                val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                var totalBytes = 0L
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    totalBytes += count
                    check(totalBytes <= MAX_PACKAGE_BYTES) { "The downloaded client package exceeds the size limit." }
                    digest.update(buffer, 0, count)
                    output.write(buffer, 0, count)
                }
            }
        }
        val actualHash = digest.digest().joinToString("") { "%02x".format(it) }
        check(actualHash.equals(expectedHash, ignoreCase = true)) { "The Astro client package checksum did not match; the file was discarded." }
    }

    private companion object {
        val SHA256_PATTERN = Regex("[a-fA-F0-9]{64}")
        const val MAX_PACKAGE_BYTES = 100L * 1024L * 1024L
        const val CLIENT_RELEASE_TAG = "launcher-v0.2.1"
    }
}
