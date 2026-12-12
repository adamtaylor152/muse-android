package com.muse360.app.network

import com.muse360.app.model.CalendarEntryDto
import com.muse360.app.model.ConnectionRoute
import com.muse360.app.model.DroppingTodayReport
import com.muse360.app.model.IndexerReleaseDto
import com.muse360.app.model.LibraryPageResponse
import com.muse360.app.model.MediaIssueDto
import com.muse360.app.model.MediaRequestDto
import com.muse360.app.model.MediaServerDto
import com.muse360.app.model.MobileAuthSessionResponse
import com.muse360.app.model.MobileImageCdnConfig
import com.muse360.app.model.MuseJson
import com.muse360.app.model.NotificationChannelDto
import com.muse360.app.model.NowPlayingSessionDto
import com.muse360.app.model.QualityTargetDto
import com.muse360.app.model.QueueItemDto
import com.muse360.app.model.ReleaseRadarEntryDto
import com.muse360.app.model.ServerDiscoveryInfo
import com.muse360.app.model.SmartCollectionDto
import com.muse360.app.model.StoredServerSession
import com.muse360.app.model.SystemStatusResponse
import com.muse360.app.model.TmdbSearchResponse
import com.muse360.app.model.TmdbSearchResult
import com.muse360.app.model.WorkDetailResponse
import com.muse360.app.model.WorkReleaseDecisionDto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.URI
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

interface SessionStore {
    fun load(): StoredServerSession?
    fun save(session: StoredServerSession)
    fun clear()
}

class Muse360ApiException(val statusCode: Int, message: String) : Exception(message)

class Muse360ApiClient(
    private val store: SessionStore,
    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build(),
) {
    private val jsonType = "application/json; charset=utf-8".toMediaType()
    @Volatile
    private var activeBaseUrl: String? = null
    @Volatile
    var activeRoute: ConnectionRoute = ConnectionRoute.DIRECT
        private set

    companion object {
        private val EDGE_HOSTS = setOf(
            "image.tmdb.org",
            "coverartarchive.org",
            "assets.fanart.tv",
            "upload.wikimedia.org",
        )

        fun normalizeBaseUrl(raw: String): String {
            var trimmed = raw.trim().trimEnd('/')
            if (!trimmed.startsWith("http://") && !trimmed.startsWith("https://")) {
                trimmed = "http://$trimmed"
            }
            return trimmed
        }

        fun resolvePosterUrl(
            posterPath: String?,
            width: Int = 500,
            imageCdn: MobileImageCdnConfig?,
        ): String? {
            if (posterPath.isNullOrBlank()) return null
            val rawUrl = if (posterPath.startsWith("https://") || posterPath.startsWith("http://")) {
                posterPath
            } else {
                val size = when {
                    width <= 342 -> "w342"
                    width <= 500 -> "w500"
                    else -> "w780"
                }
                val clean = if (posterPath.startsWith("/")) posterPath else "/$posterPath"
                "https://image.tmdb.org/t/p/$size$clean"
            }
            return resolveEdgeArtworkUrl(rawUrl, width, imageCdn)
        }

        fun resolveEdgeArtworkUrl(
            rawUrl: String,
            width: Int = 500,
            imageCdn: MobileImageCdnConfig?,
        ): String {
            if (imageCdn == null || !imageCdn.enabled) return rawUrl
            val base = imageCdn.aggregatorUrl?.trimEnd('/') ?: return rawUrl
            if (base.isEmpty()) return rawUrl
            val host = runCatching { URI(rawUrl).host?.lowercase() }.getOrNull() ?: return rawUrl
            if (!rawUrl.startsWith("https://") || host !in EDGE_HOSTS) return rawUrl
            val enc = URLEncoder.encode(rawUrl, "UTF-8")
            return "$base/v1/img?u=$enc&w=$width"
        }
    }

    fun currentSession(): StoredServerSession? = store.load()

    fun signOut() {
        store.clear()
        activeBaseUrl = null
        activeRoute = ConnectionRoute.DIRECT
    }

    // MARK: - Discovery & Auth

    suspend fun discoverServer(rawUrl: String): ServerDiscoveryInfo {
        val base = normalizeBaseUrl(rawUrl)
        val body = executeRaw("$base/api/v1/music/discovery", "GET", null, null)
        return MuseJson.decodeFromString(body)
    }

    @Serializable
    private data class LoginBody(
        val username: String,
        val password: String,
        val deviceName: String,
        val platform: String = "android",
    )

    @Serializable
    private data class PairRedeemBody(
        val code: String,
        val deviceName: String,
        val platform: String = "android",
    )

    @Serializable
    private data class RefreshBody(val refreshToken: String)

    suspend fun login(
        serverUrl: String,
        username: String,
        password: String,
        deviceName: String = "Muse 360 Android",
    ): StoredServerSession {
        val base = normalizeBaseUrl(serverUrl)
        val discovery = runCatching { discoverServer(base) }.getOrNull()
        val raw = executeRaw(
            "$base/api/v1/music/auth/login",
            "POST",
            null,
            MuseJson.encodeToString(LoginBody(username, password, deviceName)),
        )
        val auth = MuseJson.decodeFromString<MobileAuthSessionResponse>(raw)
        return persistSession(base, discovery, auth)
    }

    suspend fun redeemPairingCode(
        serverUrl: String,
        code: String,
        deviceName: String = "Muse 360 Android",
    ): StoredServerSession {
        val base = normalizeBaseUrl(serverUrl)
        val discovery = runCatching { discoverServer(base) }.getOrNull()
        val raw = executeRaw(
            "$base/api/v1/music/auth/pair/redeem",
            "POST",
            null,
            MuseJson.encodeToString(PairRedeemBody(code, deviceName)),
        )
        val auth = MuseJson.decodeFromString<MobileAuthSessionResponse>(raw)
        return persistSession(base, discovery, auth)
    }

    private fun persistSession(
        base: String,
        discovery: ServerDiscoveryInfo?,
        auth: MobileAuthSessionResponse,
    ): StoredServerSession {
        val stored = StoredServerSession(
            serverId = discovery?.serverId ?: base,
            serverName = discovery?.serverName ?: "Muse 360",
            lanUrl = discovery?.lanUrl,
            publicUrl = discovery?.publicUrl,
            fallbackUrl = base,
            accessToken = auth.accessToken,
            refreshToken = auth.refreshToken,
            expiresAt = auth.expiresAt,
            user = auth.user,
            imageCdn = discovery?.imageCdn,
        )
        store.save(stored)
        activeBaseUrl = base
        activeRoute = ConnectionRoute.DIRECT
        return stored
    }

    // MARK: - Library & Works

    suspend fun fetchLibraryPage(type: String, query: String? = null, status: String? = null, limit: Int = 80): LibraryPageResponse {
        val parts = mutableListOf("type=$type", "sort=added", "dir=desc", "limit=$limit")
        if (!query.isNullOrBlank()) parts.add("q=${URLEncoder.encode(query.trim(), "UTF-8")}")
        if (!status.isNullOrBlank()) parts.add("status=$status")
        return MuseJson.decodeFromString(request("/api/library/page?${parts.joinToString("&")}"))
    }

    suspend fun fetchWorkDetail(id: String): WorkDetailResponse =
        MuseJson.decodeFromString(request("/api/works/$id"))

    @Serializable
    private data class MonitorBody(val monitored: Boolean)

    suspend fun toggleMonitor(workId: String, monitored: Boolean) {
        request("/api/works/$workId", "PATCH", MuseJson.encodeToString(MonitorBody(monitored)))
    }

    suspend fun triggerWorkSearch(workId: String) {
        request("/api/works/$workId/search", "POST", "{}")
    }

    @Serializable
    private data class AddLibraryBody(val type: String, val tmdbId: Int)

    suspend fun addToLibrary(type: String, tmdbId: Int) {
        request("/api/library", "POST", MuseJson.encodeToString(AddLibraryBody(type, tmdbId)))
    }

    // MARK: - Discover & Requests

    suspend fun fetchTrending(): List<TmdbSearchResult> =
        MuseJson.decodeFromString<TmdbSearchResponse>(request("/api/tmdb/trending/all/week"))
            .results.filter { it.mediaType != "person" }

    suspend fun searchTmdb(query: String): List<TmdbSearchResult> {
        val enc = URLEncoder.encode(query.trim(), "UTF-8")
        return MuseJson.decodeFromString<TmdbSearchResponse>(request("/api/tmdb/search/multi?query=$enc"))
            .results.filter { it.mediaType != "person" }
    }

    suspend fun fetchRequests(): List<MediaRequestDto> =
        MuseJson.decodeFromString(request("/api/requests"))

    @Serializable
    private data class RequestCreateBody(val type: String, val tmdbId: Int, val is4k: Boolean = false)

    suspend fun createRequest(type: String, tmdbId: Int, is4k: Boolean = false) {
        request("/api/requests", "POST", MuseJson.encodeToString(RequestCreateBody(type, tmdbId, is4k)))
    }

    suspend fun approveRequest(id: String) {
        request("/api/requests/$id/approve", "POST", "{}")
    }

    suspend fun declineRequest(id: String) {
        request("/api/requests/$id/decline", "POST", "{}")
    }

    suspend fun voteRequest(id: String) {
        request("/api/requests/$id/vote", "POST", "{}")
    }

    // MARK: - Queue, Calendar, Dropping Today & System Health

    suspend fun fetchQueue(): List<QueueItemDto> =
        MuseJson.decodeFromString(request("/api/queue"))

    suspend fun retryQueueItem(id: String) {
        request("/api/queue/$id/retry", "POST", "{}")
    }

    suspend fun deleteQueueItem(id: String) {
        request("/api/queue/$id", "DELETE")
    }

    suspend fun fetchCalendar(): List<CalendarEntryDto> =
        MuseJson.decodeFromString(request("/api/calendar"))

    suspend fun fetchDroppingToday(): DroppingTodayReport =
        MuseJson.decodeFromString(request("/api/household/dropping-today"))

    suspend fun fetchSystemStatus(): SystemStatusResponse =
        MuseJson.decodeFromString(request("/api/system/status"))

    suspend fun triggerBackgroundTask(kind: String) {
        request("/api/system/tasks/$kind/run", "POST", "{}")
    }

    // MARK: - Milestone 2: Interactive Releases, Release Radar & Media Issues

    suspend fun fetchWorkReleases(workId: String, fresh: Boolean = false): List<WorkReleaseDecisionDto> {
        val qs = if (fresh) "?fresh=1" else ""
        return MuseJson.decodeFromString(request("/api/works/$workId/releases$qs"))
    }

    @Serializable
    private data class GrabBody(
        val release: IndexerReleaseDto,
        val unitIds: List<String>? = null,
        val verdict: String? = null,
    )

    suspend fun grabRelease(workId: String, decision: WorkReleaseDecisionDto) {
        val body = GrabBody(
            release = decision.release,
            unitIds = decision.unitIds.takeIf { it.isNotEmpty() },
            verdict = decision.verdict.takeIf { it.isNotBlank() },
        )
        request("/api/works/$workId/grab", "POST", MuseJson.encodeToString(body))
    }

    @Serializable
    private data class BlocklistBody(val title: String, val guid: String? = null, val reason: String? = null)

    suspend fun blocklistRelease(workId: String, title: String, guid: String? = null, reason: String? = null) {
        request("/api/works/$workId/blocklist", "POST", MuseJson.encodeToString(BlocklistBody(title, guid, reason)))
    }

    suspend fun fetchReleaseRadar(daysAhead: Int = 120, daysBehind: Int = 14): List<ReleaseRadarEntryDto> =
        MuseJson.decodeFromString(request("/api/release-radar?daysAhead=$daysAhead&daysBehind=$daysBehind"))

    suspend fun fetchIssues(status: String? = null): List<MediaIssueDto> {
        val qs = if (!status.isNullOrBlank()) "?status=$status" else ""
        return MuseJson.decodeFromString(request("/api/issues$qs"))
    }

    @Serializable
    private data class CreateIssueBody(val workId: String, val kind: String, val message: String)

    suspend fun createIssue(workId: String, kind: String, message: String) {
        request("/api/issues", "POST", MuseJson.encodeToString(CreateIssueBody(workId, kind, message)))
    }

    suspend fun resolveIssue(id: String) {
        request("/api/issues/$id/resolve", "POST", "{}")
    }

    suspend fun replaceIssue(id: String) {
        request("/api/issues/$id/replace", "POST", "{}")
    }

    // MARK: - Milestone 3: Smart Collections, Quality Targets, Media Servers, Now Playing & Notifications

    suspend fun fetchSmartCollections(): List<SmartCollectionDto> =
        MuseJson.decodeFromString(request("/api/smart-collections"))

    suspend fun syncSmartCollections() {
        request("/api/smart-collections/sync", "POST", "{}")
    }

    suspend fun fetchQualityTargets(): List<QualityTargetDto> =
        MuseJson.decodeFromString(request("/api/quality/targets"))

    @Serializable
    private data class UpdateTargetBody(val targetId: String?)

    suspend fun updateWorkTarget(workId: String, targetId: String?) {
        request("/api/works/$workId", "PATCH", MuseJson.encodeToString(UpdateTargetBody(targetId)))
    }

    suspend fun fetchMediaServers(): List<MediaServerDto> =
        MuseJson.decodeFromString(request("/api/media-servers"))

    suspend fun syncMediaServers() {
        request("/api/media-servers/sync", "POST", "{}")
    }

    suspend fun fetchNowPlaying(): List<NowPlayingSessionDto> =
        MuseJson.decodeFromString(request("/api/now-playing"))

    @Serializable
    private data class StopSessionBody(val session: String, val reason: String? = null)

    suspend fun stopPlaybackSession(serverId: String, sessionId: String, reason: String? = null) {
        request("/api/now-playing/$serverId/stop", "POST", MuseJson.encodeToString(StopSessionBody(sessionId, reason)))
    }

    suspend fun fetchNotifications(): List<NotificationChannelDto> =
        MuseJson.decodeFromString(request("/api/notifications"))

    // MARK: - Dual LAN/WAN Routing + Silent Refresh

    private suspend fun resolveBaseUrl(session: StoredServerSession): String {
        activeBaseUrl?.let { return it }
        if (!session.lanUrl.isNullOrBlank() && probeHealth(session.lanUrl!!)) {
            activeBaseUrl = normalizeBaseUrl(session.lanUrl!!)
            activeRoute = ConnectionRoute.LAN
            return activeBaseUrl!!
        }
        if (!session.publicUrl.isNullOrBlank() && probeHealth(session.publicUrl!!)) {
            activeBaseUrl = normalizeBaseUrl(session.publicUrl!!)
            activeRoute = ConnectionRoute.WAN
            return activeBaseUrl!!
        }
        val fb = normalizeBaseUrl(session.fallbackUrl)
        activeBaseUrl = fb
        activeRoute = ConnectionRoute.DIRECT
        return fb
    }

    private suspend fun probeHealth(baseUrl: String): Boolean = withContext(Dispatchers.IO) {
        val probeClient = http.newBuilder().connectTimeout(1500, TimeUnit.MILLISECONDS).readTimeout(1500, TimeUnit.MILLISECONDS).build()
        val req = Request.Builder().url("${normalizeBaseUrl(baseUrl)}/api/health").get().build()
        runCatching { probeClient.newCall(req).execute().use { it.code == 200 } }.getOrDefault(false)
    }

    suspend fun request(path: String, method: String = "GET", jsonBody: String? = null): String {
        val session = store.load() ?: throw Muse360ApiException(401, "Not connected to Muse 360")
        val base = resolveBaseUrl(session)
        return try {
            executeRaw("$base$path", method, session.accessToken, jsonBody)
        } catch (err: Muse360ApiException) {
            if (err.statusCode != 401) throw err
            val refreshedRaw = executeRaw(
                "$base/api/v1/music/auth/refresh",
                "POST",
                null,
                MuseJson.encodeToString(RefreshBody(session.refreshToken)),
            )
            val refreshed = MuseJson.decodeFromString<MobileAuthSessionResponse>(refreshedRaw)
            val updated = session.copy(
                accessToken = refreshed.accessToken,
                refreshToken = refreshed.refreshToken,
                expiresAt = refreshed.expiresAt,
            )
            store.save(updated)
            executeRaw("$base$path", method, updated.accessToken, jsonBody)
        }
    }

    private suspend fun executeRaw(url: String, method: String, token: String?, jsonBody: String?): String =
        withContext(Dispatchers.IO) {
            val builder = Request.Builder()
                .url(url)
                .header("Accept", "application/json")
            if (token != null) builder.header("Authorization", "Bearer $token")
            val body = jsonBody?.toRequestBody(jsonType)
            when (method.uppercase()) {
                "GET" -> builder.get()
                "POST" -> builder.post(body ?: "{}".toRequestBody(jsonType))
                "PATCH" -> builder.patch(body ?: "{}".toRequestBody(jsonType))
                "PUT" -> builder.put(body ?: "{}".toRequestBody(jsonType))
                "DELETE" -> if (body != null) builder.delete(body) else builder.delete()
                else -> builder.method(method, body)
            }
            http.newCall(builder.build()).execute().use { resp ->
                val text = resp.body?.string() ?: ""
                if (resp.code !in 200..299) {
                    throw Muse360ApiException(resp.code, text.ifBlank { "HTTP ${resp.code}" })
                }
                text
            }
        }
}
