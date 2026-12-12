package com.muse360.app.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.net.URI
import java.net.URLDecoder

const val MUSE_360_PROTOCOL_VERSION = 1

val MuseJson: Json = Json {
    ignoreUnknownKeys = true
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
    val expiresAt: String,
    val deviceId: String? = null,
    val user: MobileUserDto,
)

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
)

data class PairingPayload(
    val serverUrl: String,
    val code: String,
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
        return PairingPayload(serverUrl = server, code = code)
    }
}

// MARK: - Library & Works

@Serializable
data class EpisodeProgress(
    val have: Int = 0,
    val total: Int = 0,
)

@Serializable
data class LibraryEntry(
    val id: String,
    val type: String,
    val kind: String,
    val tmdbId: Int? = null,
    val title: String,
    val year: Int? = null,
    val monitored: Boolean = true,
    val addedAt: String? = null,
    val status: String = "wanted",
    val overview: String? = null,
    val posterPath: String? = null,
    val backdropPath: String? = null,
    val path: String? = null,
    val targetId: String? = null,
    val ordering: String? = null,
    val versions: List<String> = emptyList(),
    val sizeOnDisk: Double? = null,
    val episodes: EpisodeProgress? = null,
    val resolution: String? = null,
)

@Serializable
data class LibraryPageResponse(
    val total: Int = 0,
    val items: List<LibraryEntry> = emptyList(),
    val decades: List<Int> = emptyList(),
    val genres: List<String> = emptyList(),
    val tags: List<String> = emptyList(),
)

@Serializable
data class WorkFileDto(
    val id: String,
    val path: String,
    val size: Double? = null,
    val releaseTitle: String? = null,
    val importedAt: String? = null,
)

@Serializable
data class EpisodeNumberingAired(
    val season: Int? = null,
    val episode: Int? = null,
)

@Serializable
data class EpisodeNumbering(
    val aired: EpisodeNumberingAired? = null,
)

@Serializable
data class WorkUnitDto(
    val id: String,
    val kind: String,
    val title: String? = null,
    val airDate: String? = null,
    val numbering: EpisodeNumbering? = null,
    val monitored: Boolean? = null,
    val status: String? = null,
    val hasFile: Boolean? = null,
)

@Serializable
data class WorkDetailResponse(
    val id: String,
    val type: String? = null,
    val kind: String? = null,
    val tmdbId: Int? = null,
    val title: String,
    val year: Int? = null,
    val monitored: Boolean = true,
    val status: String = "wanted",
    val overview: String? = null,
    val posterPath: String? = null,
    val backdropPath: String? = null,
    val sizeOnDisk: Double? = null,
    val resolution: String? = null,
    val files: List<WorkFileDto> = emptyList(),
    val units: List<WorkUnitDto> = emptyList(),
)

// MARK: - Discover & Requests

@Serializable
data class TmdbSearchResult(
    val id: Int,
    @SerialName("media_type") val mediaType: String? = null,
    val title: String? = null,
    val name: String? = null,
    val overview: String? = null,
    @SerialName("poster_path") val posterPath: String? = null,
    @SerialName("backdrop_path") val backdropPath: String? = null,
    @SerialName("release_date") val releaseDate: String? = null,
    @SerialName("first_air_date") val firstAirDate: String? = null,
    @SerialName("vote_average") val voteAverage: Double? = null,
) {
    val displayTitle: String get() = title ?: name ?: "Untitled"
    val displayYear: String?
        get() {
            val raw = releaseDate ?: firstAirDate ?: return null
            return if (raw.length >= 4) raw.substring(0, 4) else null
        }
    val resolvedMediaType: String
        get() = when {
            mediaType == "movie" || mediaType == "tv" -> mediaType
            title != null -> "movie"
            else -> "tv"
        }
}

@Serializable
data class TmdbSearchResponse(
    val results: List<TmdbSearchResult> = emptyList(),
)

@Serializable
data class MediaRequestDto(
    val id: String,
    val status: String = "pending",
    val seasons: List<Int>? = null,
    val is4k: Boolean? = null,
    val note: String? = null,
    val createdAt: String? = null,
    val workId: String? = null,
    val title: String,
    val year: Int? = null,
    val kind: String? = null,
    val tmdbId: String? = null,
    val posterPath: String? = null,
    val username: String? = null,
    val voteCount: Int? = null,
    val votedByMe: Boolean? = null,
    val autoApproveVotes: Int? = null,
)

// MARK: - Queue, Calendar & Dropping Today

@Serializable
data class QueueItemDto(
    val id: String,
    val workId: String,
    val title: String,
    val release: String? = null,
    val status: String = "downloading",
    val error: String? = null,
    val verdict: String? = null,
    val grabbedAt: String? = null,
    val client: String? = null,
    val progress: Double = 0.0,
    val etaSeconds: Int? = null,
    val state: String? = null,
    val sizeBytes: Double? = null,
)

@Serializable
data class CalendarEntryDto(
    val id: String,
    val workId: String,
    val kind: String,
    val seriesTitle: String,
    val title: String? = null,
    val airDate: String? = null,
    val numbering: EpisodeNumbering? = null,
    val monitored: Boolean = true,
    val tmdbId: String? = null,
    val hasFile: Boolean = false,
    val downloading: Boolean = false,
    val posterPath: String? = null,
    val releaseKind: String? = null,
) {
    val episodeCode: String?
        get() {
            val s = numbering?.aired?.season ?: return null
            val e = numbering.aired.episode ?: return null
            return "S${s.toString().padStart(2, '0')}E${e.toString().padStart(2, '0')}"
        }
}

@Serializable
data class DroppingTodayMovieDto(
    val id: String,
    val title: String,
    val year: Int? = null,
    val releaseType: String = "digital",
)

@Serializable
data class DroppingTodayEpisodeDto(
    val workId: String,
    val showTitle: String,
    val season: Int,
    val episode: Int,
    val episodeTitle: String? = null,
    val isSeasonPremiere: Boolean = false,
)

@Serializable
data class DroppingTodayAlbumDto(
    val id: String,
    val title: String,
    val artistName: String? = null,
)

@Serializable
data class DroppingTodayReport(
    val date: String,
    val movies: List<DroppingTodayMovieDto> = emptyList(),
    val episodes: List<DroppingTodayEpisodeDto> = emptyList(),
    val albums: List<DroppingTodayAlbumDto> = emptyList(),
    val total: Int = 0,
)

// MARK: - System Health

@Serializable
data class SystemRuntimeDto(
    val museVersion: String,
    val nodeVersion: String,
    val platform: String,
    val uptimeSeconds: Int = 0,
    val memoryRssBytes: Double = 0.0,
    val ffprobeAvailable: Boolean = false,
    val workerEnabled: Boolean = true,
    val pendingReleases: Int = 0,
)

@Serializable
data class DiskStatusDto(
    val id: String,
    val path: String,
    val kind: String,
    val works: Int = 0,
    val exists: Boolean = true,
    val totalBytes: Double? = null,
    val freeBytes: Double? = null,
    val usedBytes: Double? = null,
    val usedPct: Int? = null,
    val lowSpace: Boolean? = null,
)

@Serializable
data class IndexerStatusDto(
    val id: String,
    val name: String,
    val implementation: String,
    val enabled: Boolean = true,
    val inCooldown: Boolean? = null,
)

@Serializable
data class DownloadClientStatusDto(
    val id: String,
    val name: String,
    val implementation: String,
    val enabled: Boolean = true,
    val category: String? = null,
)

@Serializable
data class BackgroundTaskStatusDto(
    val kind: String,
    val label: String,
    val lastStatus: String? = null,
    val lastFinishedAt: String? = null,
    val lastError: String? = null,
    val queued: Int = 0,
    val running: Int = 0,
)

@Serializable
data class SystemStatusResponse(
    val runtime: SystemRuntimeDto,
    val disks: List<DiskStatusDto> = emptyList(),
    val indexers: List<IndexerStatusDto> = emptyList(),
    val clients: List<DownloadClientStatusDto> = emptyList(),
    val tasks: List<BackgroundTaskStatusDto> = emptyList(),
)

// MARK: - Milestone 2: Interactive Releases, Release Radar, Issues & Offline Snapshot

@Serializable
data class IndexerReleaseDto(
    val title: String,
    val downloadUrl: String,
    @SerialName("protocol") val protocolName: String = "torrent",
    val guid: String? = null,
    val indexer: String? = null,
    val size: Double? = null,
    val seeders: Int? = null,
    val ageDays: Double? = null,
)

@Serializable
data class ReleaseFactsDto(
    val quality: String? = null,
    val resolution: String? = null,
    val source: String? = null,
    val codec: String? = null,
    val hdr: List<String> = emptyList(),
    val audio: List<String> = emptyList(),
    val edition: String? = null,
    val service: String? = null,
    val proper: Boolean? = null,
    val languages: List<String> = emptyList(),
    val group: String? = null,
    val season: Int? = null,
    val episodes: List<Int>? = null,
    val seasonPack: Boolean? = null,
)

@Serializable
data class WorkReleaseDecisionDto(
    val rank: Int,
    val release: IndexerReleaseDto,
    val accepted: Boolean = false,
    val verdict: String = "",
    val rejections: List<String> = emptyList(),
    val matches: List<String> = emptyList(),
    val misses: List<String> = emptyList(),
    val unitIds: List<String> = emptyList(),
    val facts: ReleaseFactsDto? = null,
)

@Serializable
data class ReleaseRadarEntryDto(
    val workId: String? = null,
    val tmdbId: String,
    val title: String,
    val year: Int? = null,
    val posterPath: String? = null,
    val inLibrary: Boolean = false,
    val monitored: Boolean = false,
    val hasFile: Boolean = false,
    val onWatchlist: Boolean = false,
    val theatrical: String? = null,
    val digital: String? = null,
    val physical: String? = null,
    val nextDate: String = "",
    val nextKind: String = "digital",
    val daysUntil: Int = 0,
)

@Serializable
data class MediaIssueDto(
    val id: String,
    val kind: String,
    val message: String,
    val status: String = "open",
    val createdAt: String? = null,
    val resolvedAt: String? = null,
    val workId: String,
    val title: String,
    val username: String? = null,
    val filePath: String? = null,
    val releaseTitle: String? = null,
    val comments: Int? = null,
)

@Serializable
data class AppOfflineSnapshot(
    val serverName: String = "Muse 360",
    val totalMovies: Int = 0,
    val totalTvShows: Int = 0,
    val movies: List<LibraryEntry> = emptyList(),
    val tvShows: List<LibraryEntry> = emptyList(),
    val queue: List<QueueItemDto> = emptyList(),
    val calendar: List<CalendarEntryDto> = emptyList(),
    val releaseRadar: List<ReleaseRadarEntryDto> = emptyList(),
    val requests: List<MediaRequestDto> = emptyList(),
    val issues: List<MediaIssueDto> = emptyList(),
    val droppingToday: DroppingTodayReport? = null,
)

// MARK: - Milestone 3: Smart Collections, Quality Targets, Media Servers, Now Playing & Notifications

@Serializable
data class SmartCollectionDto(
    val id: String,
    val name: String,
    val description: String? = null,
    val mediaType: String? = null,
    val enabled: Boolean = true,
    val inSeason: Boolean = true,
    val matchCount: Int = 0,
    val previewPosters: List<String> = emptyList(),
)

@Serializable
data class QualityTargetDto(
    val id: String,
    val name: String,
    val isDefault: Boolean = false,
    val titles: Int = 0,
)

@Serializable
data class MediaServerUnmatchedDto(
    val movie: Int = 0,
    val show: Int = 0,
)

@Serializable
data class MediaServerDto(
    val id: String,
    val kind: String,
    val name: String,
    val unmatched: MediaServerUnmatchedDto? = null,
)

@Serializable
data class NowPlayingSessionDto(
    val id: String,
    val serverId: String,
    val serverName: String,
    val serverKind: String,
    val name: String? = null,
    val mediaType: String? = null,
    val title: String,
    val showTitle: String? = null,
    val season: Int? = null,
    val episode: Int? = null,
    val state: String = "playing",
    val positionMs: Double? = null,
    val durationMs: Double? = null,
    val decision: String? = null,
    val player: String? = null,
) {
    val progress: Float
        get() {
            val pos = positionMs ?: return 0f
            val dur = durationMs ?: return 0f
            return if (dur > 0) (pos / dur).toFloat().coerceIn(0f, 1f) else 0f
        }

    val displayTitle: String
        get() = if (showTitle != null && season != null && episode != null) {
            "$showTitle · S${season.toString().padStart(2, '0')}E${episode.toString().padStart(2, '0')}"
        } else title
}

@Serializable
data class NotificationChannelDto(
    val id: String,
    val name: String,
    val kind: String,
    val eventTypes: List<String> = emptyList(),
    val enabled: Boolean = true,
)
