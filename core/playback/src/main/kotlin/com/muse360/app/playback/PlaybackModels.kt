package com.muse360.app.playback

import com.muse360.app.model.CertificatePin
import com.muse360.app.model.MobileUserDto
import kotlinx.serialization.Serializable

// The Muse Playback API, version 1, as docs/API.md in the server repository describes it. Lists that may grow
// (row ids, reasons, states) are plain strings: a value this app does not know must not break it.

// Sign in

@Serializable
data class DeviceCode(
    val userCode: String,
    val deviceCode: String,
    val approvePath: String,
    val expiresAt: String,
    val pollSeconds: Int = 5,
)

@Serializable
data class DevicePoll(
    val status: String,
    val accessToken: String? = null,
    val accessExpiresAt: String? = null,
    val refreshToken: String? = null,
    val user: MobileUserDto? = null,
    val server: PairedServer? = null,
)

@Serializable
data class PairedServer(val certificate: CertificatePin? = null)

@Serializable
data class Profile(
    val id: String,
    val name: String,
    val avatar: String? = null,
    val hasPin: Boolean = false,
    val managed: Boolean = false,
    val current: Boolean = false,
)

// Browse

@Serializable
data class Images(val poster: String? = null, val backdrop: String? = null, val still: String? = null)

@Serializable
data class Progress(val positionMs: Long = 0, val durationMs: Long? = null, val watched: Boolean = false) {
    /** How far in, 0 to 1, or null when there is nothing worth drawing. */
    val fraction: Float?
        get() = durationMs?.takeIf { it > 0 && positionMs > 0 }?.let { (positionMs.toFloat() / it).coerceIn(0f, 1f) }
}

@Serializable
data class EpisodeRef(val id: String, val season: Int, val episode: Int, val title: String? = null)

@Serializable
data class Card(
    val id: String,
    val kind: String,
    val title: String,
    val year: Int? = null,
    val rating: String? = null,
    val images: Images = Images(),
    val progress: Progress? = null,
    val episode: EpisodeRef? = null,
) {
    val isSeries: Boolean get() = kind == "series"
}

@Serializable
data class HomeRow(val id: String, val title: String, val items: List<Card> = emptyList())

@Serializable
data class Home(val rows: List<HomeRow> = emptyList())

@Serializable
data class Library(val id: String, val name: String, val kind: String, val titles: Int = 0)

@Serializable
data class Libraries(val libraries: List<Library> = emptyList())

@Serializable
data class CardPage(val items: List<Card> = emptyList(), val next: String? = null)

@Serializable
data class SeasonSummary(val season: Int, val episodes: Int = 0, val playable: Int = 0, val watched: Int = 0)

@Serializable
data class PlayTarget(val episodeId: String? = null, val season: Int? = null, val episode: Int? = null, val positionMs: Long = 0)

@Serializable
data class Title(
    val id: String,
    val kind: String,
    val title: String,
    val year: Int? = null,
    val rating: String? = null,
    val images: Images = Images(),
    val progress: Progress? = null,
    val overview: String? = null,
    val genres: List<String> = emptyList(),
    val runtimeMinutes: Int? = null,
    val seasons: List<SeasonSummary> = emptyList(),
    val play: PlayTarget? = null,
) {
    val isSeries: Boolean get() = kind == "series"
}

@Serializable
data class Episode(
    val id: String,
    val season: Int,
    val episode: Int,
    val title: String? = null,
    val overview: String? = null,
    val airDate: String? = null,
    val runtimeMinutes: Int? = null,
    val images: Images = Images(),
    val playable: Boolean = false,
    val progress: Progress = Progress(),
)

@Serializable
data class Season(val title: Card, val season: Int, val episodes: List<Episode> = emptyList())

@Serializable
data class EpisodeDetail(val title: Card, val episode: Episode, val next: Episode? = null)

// Play

@Serializable
data class VideoSupport(
    val codec: String,
    val maxWidth: Int? = null,
    val maxHeight: Int? = null,
    val maxBitDepth: Int? = null,
    val hdr: List<String>? = null,
)

@Serializable
data class AudioSupport(val codec: String, val maxChannels: Int? = null)

/** What this device plays by itself. The server converts only what is not on it. */
@Serializable
data class DeviceProfile(
    val containers: List<String>,
    val video: List<VideoSupport>,
    val audio: List<AudioSupport>,
    val audioTrackSwitching: Boolean = true,
)

@Serializable
data class PlanRequest(
    val titleId: String,
    val profile: DeviceProfile,
    val episodeId: String? = null,
    val audioStreamIndex: Int? = null,
    val burnSubtitleStreamIndex: Int? = null,
    val maxKbps: Int? = null,
    val startMs: Long? = null,
    val deviceId: String? = null,
)

@Serializable
data class PlannedEpisode(val id: String, val season: Int, val episode: Int, val title: String? = null)

@Serializable
data class NextEpisode(val episodeId: String, val season: Int, val episode: Int, val title: String? = null)

@Serializable
data class AudioTrack(
    val index: Int,
    val codec: String? = null,
    val language: String? = null,
    val title: String? = null,
    val channels: Int? = null,
    val isDefault: Boolean = false,
    val playable: Boolean = true,
)

/** A subtitle track inside the file, as the plan lists it. */
@Serializable
data class EmbeddedSubtitle(
    val index: Int,
    val codec: String? = null,
    val language: String? = null,
    val title: String? = null,
    val isForced: Boolean = false,
    val isHearingImpaired: Boolean = false,
    val isText: Boolean = false,
    val isImage: Boolean = false,
)

@Serializable
data class SelectedTracks(val audioStreamIndex: Int? = null, val subtitleStreamIndex: Int? = null)

@Serializable
data class Decision(
    val audio: List<AudioTrack> = emptyList(),
    val subtitles: List<EmbeddedSubtitle> = emptyList(),
    val selected: SelectedTracks = SelectedTracks(),
    val bitrateKbps: Int? = null,
    val videoHeight: Int? = null,
    val canEncode: Boolean = false,
    val mayConvert: Boolean = false,
)

@Serializable
data class PlannedStream(
    val type: String,
    val url: String,
    val transcodeId: String? = null,
    val stopUrl: String? = null,
    val how: String? = null,
    val height: Int? = null,
    val videoKbps: Int? = null,
    val audioStreamIndex: Int? = null,
    val burnSubtitleStreamIndex: Int? = null,
) {
    val isConverted: Boolean get() = type == "hls"
}

@Serializable
data class SessionStart(val fileId: String, val unitId: String? = null, val transcodeId: String? = null, val positionMs: Long? = null)

@Serializable
data class Plan(
    val titleId: String,
    val kind: String,
    val title: String,
    val episode: PlannedEpisode? = null,
    val next: NextEpisode? = null,
    val playable: Boolean = false,
    val reason: String? = null,
    val message: String? = null,
    val fileId: String? = null,
    val durationMs: Long? = null,
    val startPositionMs: Long = 0,
    val decision: Decision = Decision(),
    val stream: PlannedStream? = null,
    val subtitlesUrl: String? = null,
    val session: SessionStart? = null,
)

@Serializable
data class PlaybackSession(val id: String, val endMessage: String? = null)

@Serializable
data class SessionReport(val positionMs: Long, val state: String? = null, val transcodeId: String? = null)

/** One subtitle track the viewer can pick. [url] is its WebVTT, or null when it has to be drawn into the picture. */
@Serializable
data class SubtitleTrack(
    val id: String,
    val source: String = "embedded",
    val idx: Int? = null,
    val language: String? = null,
    val title: String? = null,
    val isForced: Boolean = false,
    val isHearingImpaired: Boolean = false,
    val isImage: Boolean = false,
    val url: String? = null,
)

@Serializable
data class Chapter(val startMs: Long, val endMs: Long, val title: String? = null)

@Serializable
data class Segment(val kind: String, val startMs: Long, val endMs: Long)

@Serializable
data class Markers(val chapters: List<Chapter> = emptyList(), val segments: List<Segment> = emptyList())

@Serializable
data class ScrubPreviews(
    val ready: Boolean = false,
    val pending: Boolean = false,
    val intervalSec: Double = 0.0,
    val width: Int = 0,
    val height: Int = 0,
    val cols: Int = 0,
    val rows: Int = 0,
    val count: Int = 0,
    val sheetUrl: String? = null,
) {
    data class Tile(val sheetUrl: String, val x: Int, val y: Int)

    /** Where the picture for a moment is: a sheet's address and the pixel its tile starts at. */
    fun tileAt(positionMs: Long): Tile? {
        val sheets = sheetUrl ?: return null
        if (!ready || intervalSec <= 0 || cols <= 0 || rows <= 0 || count <= 0) return null
        val i = (positionMs / 1000.0 / intervalSec).toInt().coerceIn(0, count - 1)
        val onSheet = i % (cols * rows)
        return Tile(sheets.replace("{n}", "${i / (cols * rows)}"), (onSheet % cols) * width, (onSheet / cols) * height)
    }
}

@Serializable
data class PlaybackPreferences(
    val subtitleSize: String = "medium",
    val subtitleColor: String = "white",
    val subtitleBackground: String = "shadow",
    val autoPlayNext: Boolean = true,
    val skipBackSeconds: Int = 10,
    val skipForwardSeconds: Int = 30,
    val skipIntro: String = "ask",
    val skipCredits: String = "ask",
    val skipRecap: String = "ask",
    val skipPreview: String = "off",
) {
    /** What to do when a part of this kind begins: `off`, `ask` or `auto`. */
    fun skipFor(kind: String): String = when (kind) {
        "intro" -> skipIntro
        "credits" -> skipCredits
        "recap" -> skipRecap
        "preview" -> skipPreview
        else -> "off"
    }
}

@Serializable
data class PreferencesAnswer(val preferences: PlaybackPreferences = PlaybackPreferences())

// Events

/** A hint from the server that something changed. Only the ids are certain; fetch the rest again. */
@Serializable
data class ServerEvent(
    val name: String = "",
    val titleId: String? = null,
    val episodeId: String? = null,
    val sessionId: String? = null,
    val downloadId: String? = null,
    val reason: String? = null,
    val message: String? = null,
    val keepAliveSeconds: Int? = null,
)
