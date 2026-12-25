package com.muse360.app.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.net.URI
import java.net.URLDecoder
import java.util.Base64

const val MUSE_360_PROTOCOL_VERSION = 1

val MuseJson: Json = Json {
    ignoreUnknownKeys = true
    coerceInputValues = true
    isLenient = true
    encodeDefaults = true
}

// MARK: - Discovery & Auth

@Serializable
data class AuthMethodsDto(
    val local: Boolean = true,
    val plex: Boolean = false,
    val jellyfin: Boolean = false,
    val oidc: Boolean = false,
)

@Serializable
data class MobileImageCdnConfig(
    val enabled: Boolean = false,
    val aggregatorUrl: String? = null,
    val webpSupported: Boolean? = true,
)

@Serializable
data class ServerDiscoveryInfo(
    val protocolVersion: Int = MUSE_360_PROTOCOL_VERSION,
    val serverId: String,
    val serverName: String,
    val version: String,
    val lanUrl: String? = null,
    val publicUrl: String? = null,
    val authRequired: Boolean = true,
    val authMethods: AuthMethodsDto = AuthMethodsDto(),
    val imageCdn: MobileImageCdnConfig? = null,
)

@Serializable
data class MobileUserDto(
    val id: String,
    val username: String,
    val role: String = "member",
    val avatar: String? = null,
)

@Serializable
data class MobileAuthSessionResponse(
    val accessToken: String,
    val refreshToken: String,
    val accessExpiresAt: String,
    val deviceId: String? = null,
    val user: MobileUserDto,
    val certificate: CertificatePin? = null,
)

/** The fingerprint of the server's own certificate, learned at sign-in. [spkiSha256] is what a connection is checked against. */
@Serializable
data class CertificatePin(val sha256: String = "", val spkiSha256: String)

enum class ConnectionRoute { LAN, WAN, DIRECT }

@Serializable
data class StoredServerSession(
    val serverId: String,
    val serverName: String,
    val lanUrl: String? = null,
    val publicUrl: String? = null,
    val fallbackUrl: String,
    val accessToken: String,
    val refreshToken: String,
    val expiresAt: String,
    val user: MobileUserDto,
    val imageCdn: MobileImageCdnConfig? = null,
    /** SHA-256 of the server's public key, base64. Null when the server gave none: then nothing outside the home is trusted by address. */
    val pin: String? = null,
)

data class PairingPayload(
    val serverUrl: String,
    val code: String,
    /** The server's fingerprint as the QR code carries it, turned into the usual base64. */
    val pin: String? = null,
)

object PairingUriParser {
    fun parse(raw: String): PairingPayload? {
        val uri = runCatching { URI(raw.trim()) }.getOrNull() ?: return null
        val scheme = uri.scheme?.lowercase() ?: return null
        if (scheme !in setOf("muse360", "musemusic", "http", "https")) return null
        val query = uri.rawQuery ?: return null
        val params = query.split("&").mapNotNull { part ->
            val idx = part.indexOf('=')
            if (idx <= 0) null
            else URLDecoder.decode(part.substring(0, idx), "UTF-8") to URLDecoder.decode(part.substring(idx + 1), "UTF-8")
        }.toMap()
        val server = params["server"] ?: params["url"] ?: return null
        val code = params["code"] ?: return null
        if (server.isBlank() || code.isBlank()) return null
        val pin = params["pin"]?.takeIf { it.isNotBlank() }?.let { raw ->
            runCatching { Base64.getEncoder().encodeToString(Base64.getUrlDecoder().decode(raw.trimEnd('='))) }.getOrNull()
                ?: return null // a damaged fingerprint is not the same as none
        }
        return PairingPayload(serverUrl = server, code = code, pin = pin)
    }
}
