package com.muse360.app.playback

import com.muse360.app.model.MobileUserDto
import com.muse360.app.model.MuseJson
import com.muse360.app.model.ServerDiscoveryInfo
import com.muse360.app.model.StoredServerSession
import com.muse360.app.network.Muse360ApiException
import com.muse360.app.network.MuseConnection
import com.muse360.app.network.ServerAddress
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.Call
import okhttp3.Request
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

/** A Muse server and the address it answered at. */
data class FoundServer(val address: String, val info: ServerDiscoveryInfo)

/** The Muse Playback API, version 1: sign in, browse, play, report. One function for each documented route. */
class PlaybackApi(val connection: MuseConnection) {
    // Optional request fields are left out, not sent as null: the server refuses a null where it expects an id.
    private val json = Json(MuseJson) { explicitNulls = false }

    private suspend inline fun <reified T> get(path: String): T = MuseJson.decodeFromString(connection.call(path))

    private suspend inline fun <reified B> post(path: String, body: B): String =
        connection.call(path, "POST", json.encodeToString(body))

    private fun q(value: String) = URLEncoder.encode(value, "UTF-8")

    // Sign in

    @Serializable
    private data class StartBody(val clientDeviceId: String, val deviceName: String, val platform: String, val appVersion: String)

    @Serializable
    private data class PollBody(val deviceCode: String)

    /** The first of the addresses [typed] can mean that is a Muse server. */
    suspend fun findServer(typed: String): FoundServer {
        var last: Exception = IOException("Enter your server's address")
        for (address in ServerAddress.candidates(typed)) {
            try {
                return FoundServer(address, connection.discover(address))
            } catch (e: IOException) {
                last = e
            }
        }
        throw last
    }

    /** The Muse servers among [hosts], as they answer, each once. */
    fun nearby(hosts: List<String>): Flow<FoundServer> = channelFlow {
        val seen = ConcurrentHashMap.newKeySet<String>()
        val atOnce = Semaphore(48)
        hosts.forEach { host ->
            launch {
                atOnce.withPermit {
                    val address = "http://$host:${ServerAddress.DEFAULT_PORT}"
                    val info = withTimeoutOrNull(1_500) { try { connection.discover(address) } catch (_: IOException) { null } }
                    if (info != null && seen.add(info.serverId)) send(FoundServer(address, info))
                }
            }
        }
    }

    suspend fun startSignIn(server: FoundServer, deviceName: String, platform: String, appVersion: String): DeviceCode =
        MuseJson.decodeFromString(
            connection.callAt(server.address, "/api/v1/auth/device/start", "POST", json.encodeToString(StartBody(connection.clientDeviceId, deviceName.take(60), platform, appVersion))),
        )

    /** Waits until someone approves [code] and signs in. Null when the code was refused or ran out: show a new one. */
    suspend fun awaitSignIn(server: FoundServer, code: DeviceCode): StoredServerSession? {
        while (true) {
            delay(code.pollSeconds.coerceAtLeast(1) * 1000L)
            val answer = try {
                MuseJson.decodeFromString<DevicePoll>(connection.callAt(server.address, "/api/v1/auth/device/poll", "POST", json.encodeToString(PollBody(code.deviceCode))))
            } catch (e: Muse360ApiException) {
                if (e.statusCode == 410) return null
                if (e.statusCode != 429 && e.statusCode < 500) throw e
                delay((e.retryAfterSeconds ?: 5) * 1000L)
                continue
            } catch (_: IOException) {
                continue // the network blinked; the code is still good
            }
            if (answer.status != "approved") continue
            return StoredServerSession(
                serverId = server.info.serverId,
                serverName = server.info.serverName,
                lanUrl = server.info.lanUrl,
                publicUrl = server.info.publicUrl,
                fallbackUrl = server.address,
                accessToken = answer.accessToken!!,
                refreshToken = answer.refreshToken!!,
                expiresAt = answer.accessExpiresAt!!,
                user = answer.user!!,
                imageCdn = server.info.imageCdn,
                pin = answer.server?.certificate?.spkiSha256,
            ).also(connection::save)
        }
    }

    suspend fun profiles(): List<Profile> = get("/api/v1/profiles")

    @Serializable
    private data class SwitchBody(val pin: String? = null, val password: String? = null)

    /** Moves this device to another profile. 400 or 403 with the server's own words when a PIN or password is missing or wrong. */
    suspend fun switchProfile(profile: Profile, pin: String? = null, password: String? = null) {
        post("/api/v1/profiles/${profile.id}/switch", SwitchBody(pin, password))
        connection.changeUser(MobileUserDto(profile.id, profile.name, avatar = profile.avatar))
    }

    // Browse

    suspend fun home(limit: Int = 20): Home = get("/api/v1/playback/home?limit=$limit")

    suspend fun libraries(): List<Library> = get<Libraries>("/api/v1/playback/libraries").libraries

    suspend fun titles(libraryId: String, sort: String = "title", cursor: String? = null, limit: Int = 60): CardPage =
        get("/api/v1/playback/libraries/$libraryId/titles?limit=$limit&sort=$sort${cursor?.let { "&cursor=${q(it)}" }.orEmpty()}")

    suspend fun search(text: String): List<Card> = get<CardPage>("/api/v1/playback/search?q=${q(text.trim().take(100))}&limit=50").items

    suspend fun title(id: String): Title = get("/api/v1/playback/titles/$id")

    suspend fun season(titleId: String, season: Int): Season = get("/api/v1/playback/titles/$titleId/seasons/$season")

    suspend fun episode(id: String): EpisodeDetail = get("/api/v1/playback/episodes/$id")

    // Play

    /** How to play a title here. This starts the server's converter when one is needed: ask when Play is pressed, not before. */
    suspend fun plan(request: PlanRequest): Plan =
        MuseJson.decodeFromString(post("/api/v1/playback/plan", request.copy(deviceId = connection.clientDeviceId)))

    suspend fun subtitles(plan: Plan): List<SubtitleTrack> = plan.subtitlesUrl?.let { get(it) } ?: emptyList()

    suspend fun markers(fileId: String): Markers = get("/api/v1/video/files/$fileId/markers")

    suspend fun scrubPreviews(fileId: String): ScrubPreviews = get("/api/v1/video/files/$fileId/trickplay")

    suspend fun preferences(): PlaybackPreferences =
        get<PreferencesAnswer>("/api/v1/me/playback-preferences?device=${q(connection.clientDeviceId)}").preferences

    @Serializable
    private data class TrackChoice(val audioLanguage: String? = null, val subtitleLanguage: String? = null)

    /** Keeps what the viewer picked for this film or show, so that the next episode starts with it. [subtitle] may be `off`. */
    suspend fun rememberTracks(titleId: String, audio: String?, subtitle: String?) {
        connection.call("/api/v1/works/$titleId/playback-choice", "PUT", json.encodeToString(TrackChoice(audio, subtitle)))
    }

    /** Ends a converted stream that was planned and is not going to be played. */
    suspend fun stopStream(stream: PlannedStream) {
        stream.stopUrl?.let { connection.call(it, "DELETE") }
    }

    // Report

    suspend fun startSession(start: SessionStart): PlaybackSession =
        MuseJson.decodeFromString(post("/api/v1/playback/sessions", start))

    suspend fun reportProgress(sessionId: String, report: SessionReport) {
        post("/api/v1/playback/sessions/$sessionId/progress", report)
    }

    suspend fun reportPause(sessionId: String, positionMs: Long) {
        post("/api/v1/playback/sessions/$sessionId/pause", SessionReport(positionMs))
    }

    suspend fun heartbeat(sessionId: String) {
        connection.call("/api/v1/playback/sessions/$sessionId/heartbeat", "POST")
    }

    suspend fun stopSession(sessionId: String, positionMs: Long) {
        post("/api/v1/playback/sessions/$sessionId/stop", SessionReport(positionMs))
    }

    // Follow changes

    /**
     * What changes on the server, for as long as this is collected. It reconnects by itself; every `ready` means
     * something may have been missed, so fetch again what is on screen.
     */
    fun events(): Flow<ServerEvent> = callbackFlow {
        val client = connection.http.newBuilder().readTimeout(70, TimeUnit.SECONDS).build()
        val open = AtomicReference<Call?>()
        val reading = launch(Dispatchers.IO) {
            var wait = 2_000L
            while (connection.session.value != null) {
                try {
                    val call = client.newCall(Request.Builder().url(MuseConnection.url("/api/v1/playback/events")).header("Accept", "text/event-stream").build())
                    open.set(call)
                    ensureActive() // closed in between: awaitClose had no call to cancel yet
                    call.execute().use { answer ->
                        if (!answer.isSuccessful) return@use
                        wait = 2_000L
                        val source = answer.body!!.source()
                        val lines = EventLines()
                        while (true) lines.take(source.readUtf8Line() ?: break)?.let { send(it) }
                    }
                } catch (_: IOException) {
                    // Gone quiet or cut off: connect again below.
                }
                delay(wait)
                wait = (wait * 2).coerceAtMost(60_000)
            }
            close()
        }
        awaitClose {
            reading.cancel()
            open.get()?.cancel()
        }
    }
}

/** Puts the lines of a `text/event-stream` together into events. */
internal class EventLines {
    private var name = ""
    private val data = StringBuilder()

    fun take(line: String): ServerEvent? {
        when {
            line.startsWith("event:") -> name = line.substring(6).trim()
            line.startsWith("data:") -> data.append(line.substring(5).trim())
            line.isEmpty() -> {
                val event = if (name.isEmpty()) null
                else runCatching { MuseJson.decodeFromString<ServerEvent>(data.ifEmpty { "{}" }.toString()).copy(name = name) }.getOrNull()
                name = ""
                data.clear()
                return event
            }
        }
        return null
    }
}
