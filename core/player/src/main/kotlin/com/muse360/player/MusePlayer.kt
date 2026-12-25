package com.muse360.player

import android.content.Context
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaSession
import com.muse360.app.network.Muse360ApiException
import com.muse360.app.network.MuseConnection
import com.muse360.app.playback.AudioTrack
import com.muse360.app.playback.DeviceProfile
import com.muse360.app.playback.Plan
import com.muse360.app.playback.PlanRequest
import com.muse360.app.playback.PlaybackApi
import com.muse360.app.playback.PlaybackSession
import com.muse360.app.playback.SessionReport
import com.muse360.app.playback.SubtitleTrack
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

/**
 * Plays one title after another through the Muse Playback API: asks the server how, plays what it says, reports where
 * the viewer is, and asks again when the answer no longer holds. The TV and phone screens draw [state] and [position].
 * Use it from the main thread, and [release] it.
 */
@UnstableApi
class MusePlayer(
    private val context: Context,
    private val api: PlaybackApi,
    /** Forces what the device says it plays; used to check conversion on a device that plays everything. */
    private val profile: DeviceProfile = DeviceSupport.profile(context),
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val exo: ExoPlayer = ExoPlayer.Builder(context, DefaultRenderersFactory(context).setEnableDecoderFallback(true))
        .setMediaSourceFactory(DefaultMediaSourceFactory(OkHttpDataSource.Factory(api.connection.http)))
        .setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(), true)
        .setHandleAudioBecomingNoisy(true)
        .build()
    private val media = MediaSession.Builder(context, exo).setId("muse-video-${System.nanoTime()}").build()

    private val _state = MutableStateFlow(PlayerState())
    val state: StateFlow<PlayerState> = _state.asStateFlow()
    private val _position = MutableStateFlow(0L)

    /** Where the film is, in milliseconds, a few times a second. */
    val position: StateFlow<Long> = _position.asStateFlow()

    private var titleId = ""
    private var episodeId: String? = null
    private var session: PlaybackSession? = null

    private var loading: Job? = null
    private var playing: PlayProfile = PlayProfile(profile)
    private var recoveries = 0
    private var skipped = mutableSetOf<Long>()
    private var burned: Int? = null

    private data class PlayProfile(val device: DeviceProfile, val reduced: Boolean = false)

    init {
        exo.addListener(object : Player.Listener {
            override fun onEvents(player: Player, events: Player.Events) {
                _state.update {
                    it.copy(isPlaying = exo.playWhenReady && exo.playbackState != Player.STATE_ENDED, isBuffering = exo.playbackState == Player.STATE_BUFFERING)
                }
            }

            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                if (!playWhenReady) report { api.reportPause(it, exo.currentPosition) }
                else reportProgress("playing")
            }

            override fun onPositionDiscontinuity(old: Player.PositionInfo, new: Player.PositionInfo, reason: Int) {
                _position.value = exo.currentPosition
                if (reason == Player.DISCONTINUITY_REASON_SEEK) reportProgress(if (exo.playWhenReady) "playing" else "paused")
            }

            override fun onTracksChanged(tracks: Tracks) = applyTracks(tracks)

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) finished()
            }

            override fun onPlayerError(error: PlaybackException) = recover(error)
        })
        scope.launch {
            while (isActive) {
                if (exo.playbackState == Player.STATE_READY) {
                    _position.value = exo.currentPosition
                    if (exo.isPlaying) skipAutomatically()
                }
                delay(250)
            }
        }
        scope.launch {
            var ticks = 0
            while (isActive) {
                delay(10_000)
                ticks++
                if (exo.playWhenReady) {
                    if (exo.isPlaying) recoveries = 0
                    reportProgress(if (exo.isPlaying) "playing" else "buffering")
                } else if (ticks % 4 == 0) {
                    report { api.heartbeat(it) }
                }
            }
        }
    }

    // What the viewer asks for

    /** Starts a film, an episode, or for a show without [episodeId] whatever comes next. */
    fun play(titleId: String, episodeId: String? = null, fromStart: Boolean = false) {
        endSession()
        this.titleId = titleId
        this.episodeId = episodeId
        playing = PlayProfile(profile)
        recoveries = 0
        burned = null
        exo.playWhenReady = true
        _state.update { PlayerState(preferences = it.preferences, maxKbps = it.maxKbps) }
        load(if (fromStart) 0 else null, first = true)
    }

    fun playNext() {
        val next = _state.value.plan?.next ?: return
        play(titleId, next.episodeId, fromStart = true)
    }

    fun retry() {
        recoveries = 0
        _state.update { it.copy(phase = Phase.Loading, problem = null) }
        load(_position.value, first = session == null)
    }

    fun togglePlay() {
        exo.playWhenReady = !exo.playWhenReady
    }

    fun seekTo(ms: Long) {
        val end = _state.value.plan?.durationMs ?: exo.duration.coerceAtLeast(0)
        val to = ms.coerceIn(0, (end - 1_000).coerceAtLeast(0))
        _position.value = to
        exo.seekTo(to)
    }

    fun skip(prompt: Prompt.Skip) = seekTo(prompt.segment.endMs)

    fun chooseAudio(track: AudioTrack) {
        if (track.index == _state.value.audioIndex) return
        _state.update { it.copy(audioIndex = track.index) }
        remember(audio = track.language)
        val stream = _state.value.plan?.stream ?: return
        if (stream.isConverted || !track.playable || audioGroup(exo.currentTracks, track.index) == null) load(exo.currentPosition)
        else applyTracks(exo.currentTracks)
    }

    /** Shows a subtitle track, or none. A track that is pictures is drawn into the film by the server. */
    fun chooseSubtitle(track: SubtitleTrack?) {
        if (track?.id == _state.value.subtitleId) return
        _state.update { it.copy(subtitleId = track?.id) }
        remember(subtitle = track?.language ?: "off".takeIf { track == null })
        val burn = track?.idx?.takeIf { track.isImage }
        if (burn != burned) {
            burned = burn
            load(exo.currentPosition)
        } else applyTracks(exo.currentTracks)
    }

    /** The most to stream at, or null for the file as it is. */
    fun chooseQuality(maxKbps: Int?) {
        if (maxKbps == _state.value.maxKbps) return
        _state.update { it.copy(maxKbps = maxKbps) }
        load(exo.currentPosition)
    }

    /** Ends playback and tells the server where. What this returns is done once the server knows. */
    fun release(): Job? {
        val told = endSession()
        media.release()
        exo.release()
        scope.cancel()
        return told
    }

    // Asking the server and playing its answer

    private fun load(fromMs: Long?, first: Boolean = false) {
        loading?.cancel()
        loading = scope.launch {
            val before = _state.value
            var planned: Plan? = null
            try {
                if (first) _state.update { it.copy(preferences = runCatching { api.preferences() }.getOrDefault(it.preferences)) }
                val plan = api.plan(
                    PlanRequest(
                        titleId = titleId,
                        episodeId = episodeId,
                        profile = playing.device,
                        audioStreamIndex = before.audioIndex.takeIf { !first },
                        burnSubtitleStreamIndex = burned,
                        maxKbps = before.maxKbps,
                        startMs = fromMs,
                    ),
                )
                planned = plan
                val stream = plan.stream
                if (!plan.playable || stream == null) return@launch fail(plan.message ?: "Muse cannot play this here.", retry = false)
                val start = fromMs ?: plan.startPositionMs
                val live = session
                if (live == null) session = api.startSession(plan.session!!.copy(positionMs = start))
                else if (stream.transcodeId != null) api.reportProgress(live.id, SessionReport(start, "buffering", stream.transcodeId))
                // Back to the file itself: nothing names a new stream, so the old one is ended by hand.
                else before.plan?.stream?.takeIf { it.isConverted }?.let { old -> scope.launch { runCatching { api.stopStream(old) } } }
                planned = null
                val subtitles = if (first) runCatching { api.subtitles(plan) }.getOrDefault(emptyList()) else before.subtitles
                val chosen = plan.decision.selected
                val subtitle = if (first) subtitles.firstOrNull { it.idx != null && it.idx == chosen.subtitleStreamIndex }?.takeIf { !it.isImage }?.id else _state.value.subtitleId
                episodeId = plan.episode?.id ?: episodeId
                _state.update {
                    it.copy(
                        phase = Phase.Ready, problem = null, plan = plan, subtitles = subtitles, subtitleId = subtitle,
                        audioIndex = stream.audioStreamIndex ?: it.audioIndex.takeIf { _ -> !first } ?: chosen.audioStreamIndex,
                    )
                }
                _position.value = start
                exo.setMediaItem(mediaItem(plan, subtitles), start)
                exo.prepare()
                if (first) extras(plan)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Muse360ApiException) {
                if (e.code == "transcode-busy" && recoveries++ < MAX_RECOVERIES) {
                    _state.update { it.copy(isBuffering = true) }
                    delay((e.retryAfterSeconds ?: 5) * 1000L)
                    load(fromMs, first)
                } else if (e.statusCode == 409 || (e.statusCode == 404 && session != null)) {
                    ended(e.message)
                } else fail(e.message.orEmpty(), retry = e.statusCode >= 500)
            } catch (_: IOException) {
                fail("Muse can't be reached. Check that the server is on and this device is connected.", retry = true)
            } finally {
                // Planned and then not played: do not leave the server converting for nobody.
                planned?.stream?.takeIf { it.isConverted }?.let { withContext(NonCancellable) { runCatching { api.stopStream(it) } } }
            }
        }
    }

    private fun mediaItem(plan: Plan, subtitles: List<SubtitleTrack>): MediaItem {
        val stream = plan.stream!!
        return MediaItem.Builder()
            .setUri(MuseConnection.url(stream.url))
            .setMimeType(if (stream.isConverted) MimeTypes.APPLICATION_M3U8 else null)
            .setSubtitleConfigurations(
                subtitles.filter { it.url != null }.map {
                    MediaItem.SubtitleConfiguration.Builder(android.net.Uri.parse(MuseConnection.url(it.url!!)))
                        .setId(SUBTITLE + it.id).setMimeType(MimeTypes.TEXT_VTT).setLanguage(it.language).build()
                },
            )
            .setMediaMetadata(
                MediaMetadata.Builder().setTitle(plan.episode?.title ?: plan.title).setArtist(plan.title.takeIf { plan.episode != null }).build(),
            )
            .build()
    }

    /** What makes the player nicer and may come late or not at all. */
    private fun extras(plan: Plan) {
        val file = plan.fileId ?: return
        fun PlayerState.ifStill(change: PlayerState.() -> PlayerState) = if (this.plan?.fileId == file) change() else this
        scope.launch {
            runCatching { api.markers(file) }.onSuccess { found -> _state.update { it.ifStill { copy(markers = found) } } }
        }
        scope.launch {
            repeat(10) {
                val found = runCatching { api.scrubPreviews(file) }.getOrNull() ?: return@launch
                _state.update { it.ifStill { copy(previews = found) } }
                if (found.ready || !found.pending || _state.value.plan?.fileId != file) return@launch
                delay(15_000)
            }
        }
        skipped.clear()
    }

    /** The viewer's audio and subtitle tracks among the ones ExoPlayer found. */
    private fun applyTracks(tracks: Tracks) {
        val now = _state.value
        val plan = now.plan ?: return
        val change = exo.trackSelectionParameters.buildUpon()
        if (plan.stream?.isConverted == false) {
            now.audioIndex?.let { audioGroup(tracks, it) }?.let { change.setOverrideForType(TrackSelectionOverride(it.mediaTrackGroup, 0)) }
        } else change.clearOverridesOfType(C.TRACK_TYPE_AUDIO)
        // Only the server's own WebVTT is shown, so every file looks the same and a track in the file never turns itself on.
        val text = tracks.groups.firstOrNull { g ->
            g.type == C.TRACK_TYPE_TEXT && now.subtitleId != null && g.getTrackFormat(0).id?.endsWith(SUBTITLE + now.subtitleId) == true
        }
        change.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, text == null)
        if (text != null) change.setOverrideForType(TrackSelectionOverride(text.mediaTrackGroup, 0))
        val wanted = change.build()
        if (wanted != exo.trackSelectionParameters) exo.trackSelectionParameters = wanted
    }

    /** ExoPlayer lists a file's audio in the file's order, so the nth there is the nth in the plan, when it found them all. */
    private fun audioGroup(tracks: Tracks, index: Int): Tracks.Group? {
        val inPlan = _state.value.audioTracks
        val found = tracks.groups.filter { it.type == C.TRACK_TYPE_AUDIO }
        return if (found.size == inPlan.size) found.getOrNull(inPlan.indexOfFirst { it.index == index }) else null
    }

    // When it does not go as planned

    private fun recover(error: PlaybackException) {
        val answer = generateSequence<Throwable>(error) { it.cause }.filterIsInstance<HttpDataSource.InvalidResponseCodeException>().firstOrNull()
        val at = exo.currentPosition.takeIf { it > 0 } ?: _position.value
        if (recoveries++ >= MAX_RECOVERIES) return fail("This stopped playing and could not be started again.", retry = true)
        when {
            // The session timed out while the device slept, or the owner ended it: a report says which.
            answer?.responseCode == 409 -> report(onFine = { load(at) }) { api.reportProgress(it, SessionReport(at, "buffering")) }
            // The converted stream has ended, the converter stopped, or the address no longer holds: ask how to play it again.
            answer != null -> load(at)
            error.errorCode in PlaybackException.ERROR_CODE_IO_UNSPECIFIED until 3000 -> fail("The connection to Muse was lost.", retry = true)
            // The device said it could play this and could not. Ask once for something every device plays.
            !playing.reduced -> {
                playing = PlayProfile(
                    profile.copy(containers = listOf("mp4"), video = profile.video.filter { it.codec == "h264" }.map { it.copy(maxWidth = 1920, maxHeight = 1088, maxBitDepth = 8) }, audio = profile.audio.filter { it.codec == "aac" }.map { it.copy(maxChannels = 2) }),
                    reduced = true,
                )
                load(at)
            }
            else -> fail("This device could not play the file.", retry = false)
        }
    }

    private fun fail(message: String, retry: Boolean) {
        exo.stop()
        _state.update { it.copy(phase = Phase.Failed, problem = message, canRetry = retry) }
    }

    /** The server says the session is over, usually because its owner stopped it. */
    private fun ended(message: String?) {
        session = null
        fail(message ?: "Playback was stopped from Muse.", retry = true)
    }

    private fun finished() {
        val now = _state.value
        if (now.phase != Phase.Ready) return
        if (now.preferences.autoPlayNext && now.plan?.next != null) playNext()
        else {
            endSession()
            _state.update { it.copy(phase = Phase.Finished) }
        }
    }

    private fun skipAutomatically() {
        val now = _state.value
        val at = exo.currentPosition
        val segment = now.markers.segments.firstOrNull { at >= it.startMs && at < it.endMs - 1_000 } ?: return
        if (now.preferences.skipFor(segment.kind) != "auto") return
        if (segment.kind == "credits" && now.plan?.next != null) return // up next takes it from there
        if (skipped.add(segment.startMs)) seekTo(segment.endMs) // once: going back into it is on purpose
    }

    // Reporting

    private fun reportProgress(state: String) = report { api.reportProgress(it, SessionReport(exo.currentPosition, state)) }

    private fun report(onFine: () -> Unit = {}, send: suspend (sessionId: String) -> Unit) {
        val id = session?.id ?: return
        scope.launch {
            try {
                send(id)
                onFine()
            } catch (e: Muse360ApiException) {
                if (session?.id != id) return@launch
                when {
                    e.code == "transcode-gone" -> load(exo.currentPosition)
                    e.statusCode == 404 || e.statusCode == 409 -> ended(e.message)
                    e.statusCode == 401 -> ended("This device was signed out.")
                }
            } catch (_: IOException) {
                // The next report says the same and more.
            }
        }
    }

    private fun remember(audio: String? = null, subtitle: String? = null) {
        if (audio == null && subtitle == null) return
        val id = titleId
        scope.launch { runCatching { api.rememberTracks(id, audio, subtitle) } }
    }

    private fun endSession(): Job? {
        loading?.cancel()
        val id = session?.id ?: return null
        session = null
        val at = if (exo.playbackState == Player.STATE_ENDED) _state.value.plan?.durationMs ?: exo.currentPosition else exo.currentPosition
        // Outlives this player: the place to resume from depends on it.
        return goodbyes.launch { runCatching { api.stopSession(id, at) } }
    }

    companion object {
        private const val SUBTITLE = "muse:"
        private const val MAX_RECOVERIES = 4
        private val goodbyes = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
}
