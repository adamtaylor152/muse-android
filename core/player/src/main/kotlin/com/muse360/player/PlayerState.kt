package com.muse360.player

import com.muse360.app.playback.AudioTrack
import com.muse360.app.playback.Markers
import com.muse360.app.playback.NextEpisode
import com.muse360.app.playback.Plan
import com.muse360.app.playback.PlaybackPreferences
import com.muse360.app.playback.ScrubPreviews
import com.muse360.app.playback.Segment
import com.muse360.app.playback.SubtitleTrack

enum class Phase { Loading, Ready, Failed, Finished }

/** Everything a player screen draws except the position, which moves many times a second and has its own flow. */
data class PlayerState(
    val phase: Phase = Phase.Loading,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    /** Why it stopped, in words for the viewer. */
    val problem: String? = null,
    val canRetry: Boolean = false,
    val plan: Plan? = null,
    val subtitles: List<SubtitleTrack> = emptyList(),
    val audioIndex: Int? = null,
    val subtitleId: String? = null,
    /** The most the viewer asked for, or null for the file as it is. */
    val maxKbps: Int? = null,
    val markers: Markers = Markers(),
    val previews: ScrubPreviews = ScrubPreviews(),
    val preferences: PlaybackPreferences = PlaybackPreferences(),
) {
    val title: String get() = plan?.title.orEmpty()
    val episodeLine: String? get() = plan?.episode?.let { "S${it.season} E${it.episode}" + it.title?.let { t -> " · $t" }.orEmpty() }
    val audioTracks: List<AudioTrack> get() = plan?.decision?.audio.orEmpty()

    /** Qualities worth offering for this file: only ones below it, and only when the server may convert it. */
    val qualities: List<Quality>
        get() {
            val decision = plan?.decision ?: return emptyList()
            if (!decision.canEncode || !decision.mayConvert) return emptyList()
            val own = decision.bitrateKbps ?: return emptyList()
            return Quality.entries.filter { it.kbps < own }
        }
}

enum class Quality(val kbps: Int, val label: String) {
    High(12_000, "12 Mbps"),
    Good(8_000, "8 Mbps"),
    Medium(4_000, "4 Mbps"),
    Low(2_000, "2 Mbps"),
    Least(1_000, "1 Mbps"),
}

/** What to put in front of the viewer at a moment of the film. */
sealed interface Prompt {
    /** A button to jump past an intro, recap or the like. */
    data class Skip(val segment: Segment, val label: String) : Prompt

    /** The next episode, once the credits roll. [counts]: it starts by itself. */
    data class UpNext(val next: NextEpisode, val counts: Boolean) : Prompt
}

private const val LAST_STRETCH_MS = 20_000L

/** The prompt for [positionMs], or null. Kept apart from the player so that it can be checked without one. */
fun PlayerState.promptAt(positionMs: Long, dismissedUpNext: Boolean): Prompt? {
    val plan = plan ?: return null
    if (phase != Phase.Ready) return null
    val segment = markers.segments.firstOrNull { positionMs >= it.startMs && positionMs < it.endMs - 1_000 }
    val duration = plan.durationMs ?: 0
    val atTheEnd = segment?.kind == "credits" || (duration > 3 * LAST_STRETCH_MS && positionMs >= duration - LAST_STRETCH_MS)
    val next = plan.next
    if (atTheEnd && next != null) {
        // Only counted down when the credits are known to have begun: without that the last scene may still be on.
        return if (dismissedUpNext) null else Prompt.UpNext(next, preferences.autoPlayNext && segment?.kind == "credits")
    }
    if (segment == null || preferences.skipFor(segment.kind) != "ask") return null
    val label = when (segment.kind) {
        "intro" -> "Skip intro"
        "recap" -> "Skip recap"
        "credits" -> "Skip credits"
        "preview" -> "Skip preview"
        else -> return null
    }
    return Prompt.Skip(segment, label)
}

/** Language and what sets a track apart, in words: "English", "Spanish · for the hard of hearing", "English · 5.1". */
fun AudioTrack.label(): String = listOfNotNull(
    languageName(language) ?: title ?: "Track $index",
    title?.takeIf { languageName(language) != null && !it.equals(languageName(language), ignoreCase = true) },
    when (channels) { null -> null; 1 -> "mono"; 2 -> "stereo"; 6 -> "5.1"; 8 -> "7.1"; else -> "$channels channels" },
).joinToString(" · ")

fun SubtitleTrack.label(): String = listOfNotNull(
    languageName(language) ?: title ?: "Unnamed",
    title?.takeIf { languageName(language) != null && !it.equals(languageName(language), ignoreCase = true) },
    "forced".takeIf { isForced },
    "for the hard of hearing".takeIf { isHearingImpaired },
).joinToString(" · ")

private fun languageName(code: String?): String? {
    if (code.isNullOrBlank() || code == "und") return null
    val name = java.util.Locale.forLanguageTag(code).displayLanguage
    return if (name.isBlank() || name.equals(code, ignoreCase = true)) code.uppercase() else name
}

/** 1:02:03 or 2:03. */
fun clock(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60) else "%d:%02d".format(s / 60, s % 60)
}
