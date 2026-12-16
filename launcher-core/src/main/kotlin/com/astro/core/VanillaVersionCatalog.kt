package com.astro.core

import com.astro.models.VanillaRelease
import com.google.gson.JsonParser
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration

/** Reads released Minecraft Java versions from Mojang's official launcher manifest. */
class VanillaVersionCatalog(
    private val httpClient: HttpClient = HttpClient.newBuilder()
        .followRedirects(HttpClient.Redirect.NORMAL)
        .connectTimeout(Duration.ofSeconds(20))
        .build(),
) {
    fun fetchReleases(): List<VanillaRelease> {
        val manifest = getJson(MANIFEST_URL)
        val versions = manifest.getAsJsonArray("versions")
            ?: error("Mojang's version manifest did not contain a versions list.")
        return versions.mapNotNull { item ->
            val entry = item.takeIf { it.isJsonObject }?.asJsonObject ?: return@mapNotNull null
            if (entry.get("type")?.asString != "release") return@mapNotNull null
            val id = entry.get("id")?.asString ?: return@mapNotNull null
            val url = entry.get("url")?.asString ?: return@mapNotNull null
            val releaseTime = entry.get("releaseTime")?.asString.orEmpty()
            VanillaRelease(id, releaseTime, url)
        }
    }

    fun fetchClientDownload(release: VanillaRelease): OfficialDownload {
        require(release.metadataUrl.startsWith("https://piston-meta.mojang.com/")) {
            "The version metadata URL is outside Mojang's official metadata host."
        }
        val metadata = getJson(release.metadataUrl)
        val client = metadata.getAsJsonObject("downloads")?.getAsJsonObject("client")
            ?: error("Minecraft ${release.id} metadata did not include a client download.")
        val url = client.get("url")?.asString ?: error("Minecraft ${release.id} metadata did not include a download URL.")
        val sha1 = client.get("sha1")?.asString ?: error("Minecraft ${release.id} metadata did not include a SHA-1 checksum.")
        val size = client.get("size")?.asLong ?: error("Minecraft ${release.id} metadata did not include a file size.")
        require(url.startsWith("https://")) { "Mojang's client download URL must use HTTPS." }
        require(sha1.matches(Regex("[a-fA-F0-9]{40}"))) { "Minecraft ${release.id} metadata contained an invalid checksum." }
        require(size in 1..MAX_CLIENT_JAR_BYTES) { "Minecraft ${release.id} metadata contained an invalid client size." }
        return OfficialDownload(url, sha1, size)
    }

    private fun getJson(url: String) = run {
        val request = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(60)).GET().build()
        val response = httpClient.send(request, HttpResponse.BodyHandlers.ofString())
        check(response.statusCode() == 200) { "Mojang metadata request failed (HTTP ${response.statusCode()})." }
        JsonParser.parseString(response.body()).asJsonObject
    }

    companion object {
        const val MANIFEST_URL = "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json"
        const val MAX_CLIENT_JAR_BYTES = 100L * 1024L * 1024L
    }
}

data class OfficialDownload(val url: String, val sha1: String, val size: Long)
