package com.astro.core

import com.astro.models.VanillaRelease
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.time.Duration

/** Downloads Mojang's official client JAR into an isolated version folder and verifies its SHA-1 and size. */
class VanillaVersionInstaller(
    private val catalog: VanillaVersionCatalog = VanillaVersionCatalog(),
    private val httpClient: HttpClient = HttpClient.newBuilder()
        .followRedirects(HttpClient.Redirect.NORMAL)
        .connectTimeout(Duration.ofSeconds(20))
        .build(),
) {
    fun downloadClientJar(release: VanillaRelease, vanillaRoot: Path): Path {
        require(release.id.matches(Regex("[A-Za-z0-9._-]{1,64}"))) { "Invalid Minecraft version identifier." }
        val download = catalog.fetchClientDownload(release)
        val versionDirectory = vanillaRoot.resolve(release.id).resolve("versions").resolve(release.id)
        Files.createDirectories(versionDirectory)
        val target = versionDirectory.resolve("${release.id}.jar")
        val temporary = Files.createTempFile(versionDirectory, ".${release.id}-", ".part")
        try {
            val request = HttpRequest.newBuilder(URI.create(download.url)).timeout(Duration.ofMinutes(5)).GET().build()
            val response = httpClient.send(request, HttpResponse.BodyHandlers.ofInputStream())
            check(response.statusCode() == 200) {
                response.body().close()
                "Minecraft ${release.id} download failed (HTTP ${response.statusCode()})."
            }
            val digest = MessageDigest.getInstance("SHA-1")
            var bytes = 0L
            response.body().use { input ->
                Files.newOutputStream(temporary).use { output ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        bytes += count
                        check(bytes <= download.size) { "Minecraft ${release.id} download exceeded its metadata size." }
                        digest.update(buffer, 0, count)
                        output.write(buffer, 0, count)
                    }
                }
            }
            val actualHash = digest.digest().joinToString("") { "%02x".format(it) }
            check(bytes == download.size && actualHash.equals(download.sha1, ignoreCase = true)) {
                "Minecraft ${release.id} client JAR failed its official size or checksum check."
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
}
