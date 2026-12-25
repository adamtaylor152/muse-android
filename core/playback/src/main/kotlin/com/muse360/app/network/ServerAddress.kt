package com.muse360.app.network

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/** What a person types for their server, and which addresses it can mean. */
object ServerAddress {
    const val DEFAULT_PORT = 4000

    fun normalize(raw: String): String {
        val trimmed = raw.trim().trimEnd('/')
        return if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) trimmed else "http://$trimmed"
    }

    /**
     * The addresses to try, in order. At home the server answers plain HTTP. Anything with a public name or address is
     * tried over HTTPS only, whatever was typed: a password or token must not cross the internet in the clear.
     */
    fun candidates(raw: String): List<String> {
        val typed = raw.trim().trimEnd('/')
        if (typed.isEmpty()) return emptyList()
        val scheme = Regex("^(https?)://", RegexOption.IGNORE_CASE).find(typed)?.groupValues?.get(1)?.lowercase()
        val url = (if (scheme == null) "http://$typed" else typed).toHttpUrlOrNull() ?: return emptyList()
        val typedPort = Regex(":\\d+$").containsMatchIn(typed.substringAfter("://").substringBefore('/'))
        fun at(newScheme: String, port: Int?) = url.newBuilder().scheme(newScheme)
            .port(port ?: HttpUrl.defaultPort(newScheme)).encodedPath("/").query(null).build().toString().trimEnd('/')
        val port = url.port.takeIf { typedPort }
        return when {
            scheme == "https" -> listOf(at("https", port))
            !isHome(url.host) -> listOf(at("https", port))
            scheme == "http" -> listOf(at("http", port))
            port != null -> listOf(at("http", port), at("https", port))
            else -> listOf(at("http", DEFAULT_PORT), at("https", null), at("http", null))
        }
    }

    /** A name or address that only exists on a home network. When unsure, no. */
    fun isHome(host: String): Boolean {
        val h = host.lowercase().trim('[', ']')
        val v4 = h.split('.').map { it.toIntOrNull() }
        if (v4.size == 4 && v4.all { it != null && it in 0..255 }) {
            val (a, b) = v4.map { it!! }
            return a == 10 || a == 127 || (a == 172 && b in 16..31) || (a == 192 && b == 168) || (a == 169 && b == 254)
        }
        if (h.contains(':')) return h == "::1" || Regex("^(fc|fd|fe[89ab])").containsMatchIn(h) && !h.startsWith("fd7a:115c:a1e0:")
        return !h.contains('.') || h.endsWith(".local") || h.endsWith(".lan") || h.endsWith(".home.arpa")
    }
}
