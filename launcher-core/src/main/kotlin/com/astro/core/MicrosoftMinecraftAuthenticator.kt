package com.astro.core

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.net.URI
import java.net.URLEncoder
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.charset.StandardCharsets
import java.time.Duration

/** Microsoft device-code sign-in followed by Xbox Live, XSTS, and Minecraft ownership checks. */
class MicrosoftMinecraftAuthenticator(
    private val http: HttpClient = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(20))
        .followRedirects(HttpClient.Redirect.NORMAL)
        .build(),
) {
    data class DeviceChallenge(
        val deviceCode: String,
        val userCode: String,
        val verificationUri: String,
        val expiresInSeconds: Long,
        val intervalSeconds: Long,
        val clientId: String,
    ) {
        override fun toString() = "DeviceChallenge(userCode=$userCode, verificationUri=$verificationUri, expiresInSeconds=$expiresInSeconds)"
    }

    /** In-memory session only: credentials are never written to launcher files or logs. */
    data class MinecraftAccount(val username: String, val uuid: String, val accessToken: String) {
        override fun toString() = "MinecraftAccount(username=$username, uuid=$uuid, accessToken=<redacted>)"
    }

    fun beginDeviceLogin(clientId: String): DeviceChallenge {
        require(clientId.matches(Regex("[A-Za-z0-9-]{20,80}"))) { "Enter a valid Microsoft app client ID." }
        val body = form("client_id" to clientId, "scope" to "XboxLive.signin")
        val result = postForm("$AUTH/devicecode", body)
        return DeviceChallenge(
            deviceCode = result.requiredString("device_code"),
            userCode = result.requiredString("user_code"),
            verificationUri = result.requiredString("verification_uri"),
            expiresInSeconds = result.get("expires_in")?.asLong ?: 900,
            intervalSeconds = result.get("interval")?.asLong ?: 5,
            clientId = clientId,
        )
    }

    fun finishDeviceLogin(challenge: DeviceChallenge, onStatus: (String) -> Unit = {}): MinecraftAccount {
        val expiresAt = System.nanoTime() + Duration.ofSeconds(challenge.expiresInSeconds).toNanos()
        var interval = challenge.intervalSeconds.coerceIn(2, 15)
        var microsoftToken: String? = null
        while (System.nanoTime() < expiresAt) {
            Thread.sleep(interval * 1000)
            val response = postFormAllowingOAuthErrors(
                "$AUTH/token",
                form(
                    "grant_type" to "urn:ietf:params:oauth:grant-type:device_code",
                    "client_id" to challenge.clientId,
                    "device_code" to challenge.deviceCode,
                ),
            )
            when (response.stringOrNull("error")) {
                null -> {
                    microsoftToken = response.requiredString("access_token")
                    break
                }
                "authorization_pending" -> onStatus("Waiting for Microsoft sign-in…")
                "slow_down" -> {
                    interval += 5
                    onStatus("Microsoft asked us to slow down; still waiting for approval…")
                }
                "authorization_declined", "access_denied" -> error("Microsoft sign-in was declined.")
                "expired_token", "device_code_expired" -> error("The sign-in code expired. Start sign-in again.")
                else -> error("Microsoft sign-in failed: ${response.stringOrNull("error_description") ?: response.stringOrNull("error") ?: "unknown response"}")
            }
        }
        val msToken = microsoftToken ?: error("The sign-in code expired. Start sign-in again.")
        onStatus("Checking Xbox and Minecraft account access…")
        val xbox = postJson(
            XBOX_AUTH,
            jsonObject("Properties" to jsonObject("AuthMethod" to "RPS", "SiteName" to "user.auth.xboxlive.com", "RpsTicket" to "d=$msToken"), "RelyingParty" to "http://auth.xboxlive.com", "TokenType" to "JWT"),
        )
        val xboxToken = xbox.requiredString("Token")
        val userHash = xbox.getAsJsonObject("DisplayClaims")?.getAsJsonArray("xui")?.firstOrNull()?.asJsonObject?.get("uhs")?.asString
            ?: error("Xbox Live did not return an account identifier.")
        val xsts = postJson(
            XSTS_AUTH,
            jsonObject("Properties" to jsonObject("SandboxId" to "RETAIL", "UserTokens" to listOf(xboxToken)), "RelyingParty" to "rp://api.minecraftservices.com/", "TokenType" to "JWT"),
        )
        val xstsToken = xsts.requiredString("Token")
        val minecraft = postJson(
            MINECRAFT_LOGIN,
            jsonObject("identityToken" to "XBL3.0 x=$userHash;$xstsToken"),
        )
        val gameToken = minecraft.requiredString("access_token")
        val entitlements = getJson(MINECRAFT_ENTITLEMENTS, gameToken)
        val ownsGame = entitlements.getAsJsonArray("items")?.any { item ->
            item.isJsonObject && item.asJsonObject.get("name")?.takeIf { it.isJsonPrimitive }?.asString in JAVA_EDITION_ENTITLEMENTS
        } == true
        check(ownsGame) { "This Microsoft account does not have Minecraft: Java Edition entitlement." }
        onStatus("Loading your Minecraft profile…")
        val profile = getJson(MINECRAFT_PROFILE, gameToken)
        return MinecraftAccount(profile.requiredString("name"), profile.requiredString("id"), gameToken)
    }

    private fun postForm(url: String, body: String): JsonObject {
        val result = postFormAllowingOAuthErrors(url, body)
        check(result.stringOrNull("error") == null) {
            result.stringOrNull("error_description") ?: "Microsoft sign-in request failed."
        }
        return result
    }

    private fun postFormAllowingOAuthErrors(url: String, body: String): JsonObject = request(
        HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(45))
            .header("Content-Type", "application/x-www-form-urlencoded")
            .POST(HttpRequest.BodyPublishers.ofString(body)).build(),
        allowOAuthError = true,
    )

    private fun postJson(url: String, body: JsonObject): JsonObject = request(
        HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(45))
            .header("Content-Type", "application/json")
            .header("Accept", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(body.toString())).build(),
    )

    private fun getJson(url: String, bearer: String): JsonObject = request(
        HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(45))
            .header("Authorization", "Bearer $bearer").GET().build(),
    )

    private fun request(request: HttpRequest, allowOAuthError: Boolean = false): JsonObject {
        val response = http.send(request, HttpResponse.BodyHandlers.ofString())
        val json = runCatching { JsonParser.parseString(response.body()).asJsonObject }
            .getOrElse { error("Microsoft or Minecraft returned an unreadable response (HTTP ${response.statusCode()}).") }
        check(response.statusCode() in 200..299 || (allowOAuthError && json.stringOrNull("error") != null)) {
            val xboxCode = json.get("XErr")?.takeIf { it.isJsonPrimitive }?.asString
            when (xboxCode) {
                "2148916233" -> "This Microsoft account does not have an Xbox profile."
                "2148916238" -> "This Microsoft account needs an adult to finish Xbox account setup."
                else -> "Sign-in service returned HTTP ${response.statusCode()}: ${json.stringOrNull("errorMessage") ?: json.stringOrNull("error") ?: "request failed"}"
            }
        }
        return json
    }

    private fun form(vararg fields: Pair<String, String>) = fields.joinToString("&") { (key, value) ->
        "${encode(key)}=${encode(value)}"
    }

    private fun encode(value: String) = URLEncoder.encode(value, StandardCharsets.UTF_8)
    private fun JsonObject.requiredString(name: String) = stringOrNull(name)?.takeIf(String::isNotBlank)
        ?: error("The sign-in service did not return $name.")
    private fun JsonObject.stringOrNull(name: String) = get(name)?.takeIf { it.isJsonPrimitive && !it.isJsonNull }?.asString

    private fun jsonObject(vararg fields: Pair<String, Any?>): JsonObject {
        val result = JsonObject()
        fields.forEach { (key, value) ->
            when (value) {
                is String -> result.addProperty(key, value)
                is Number -> result.addProperty(key, value)
                is List<*> -> result.add(key, com.google.gson.Gson().toJsonTree(value))
                is JsonObject -> result.add(key, value)
                null -> result.add(key, null)
                else -> error("Unsupported authentication request value.")
            }
        }
        return result
    }

    private companion object {
        const val AUTH = "https://login.microsoftonline.com/consumers/oauth2/v2.0"
        const val XBOX_AUTH = "https://user.auth.xboxlive.com/user/authenticate"
        const val XSTS_AUTH = "https://xsts.auth.xboxlive.com/xsts/authorize"
        const val MINECRAFT_LOGIN = "https://api.minecraftservices.com/authentication/login_with_xbox"
        const val MINECRAFT_ENTITLEMENTS = "https://api.minecraftservices.com/entitlements/mcstore"
        const val MINECRAFT_PROFILE = "https://api.minecraftservices.com/minecraft/profile"
        val JAVA_EDITION_ENTITLEMENTS = setOf("product_minecraft", "game_minecraft")
    }
}
