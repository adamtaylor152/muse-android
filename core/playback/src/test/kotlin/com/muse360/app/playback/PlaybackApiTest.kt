package com.muse360.app.playback

import com.muse360.app.model.MobileUserDto
import com.muse360.app.model.PairingUriParser
import com.muse360.app.model.StoredServerSession
import com.muse360.app.network.Muse360ApiException
import com.muse360.app.network.MuseConnection
import com.muse360.app.network.ServerAddress
import com.muse360.app.network.SessionStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okhttp3.Request
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import okhttp3.mockwebserver.SocketPolicy
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.TimeUnit

/** The client against answers recorded from a real server (fixtures/playback), served by a stand-in. */
class PlaybackApiTest {
    private class MemoryStore(var session: StoredServerSession? = null) : SessionStore {
        override fun load() = session
        override fun save(session: StoredServerSession) { this.session = session }
        override fun clear() { session = null }
        override fun clientDeviceId() = "test-device"
    }

    private val seen = CopyOnWriteArrayList<Pair<RecordedRequest, String>>()
    private var answer: (method: String, path: String, request: RecordedRequest) -> MockResponse = { _, _, _ -> MockResponse().setResponseCode(404) }
    private var identity = "muse-srv-1"
    private val server = MockWebServer().apply {
        dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                // Every address is asked who it is before it gets a token.
                if (request.path == DISCOVERY) return MockResponse().setBody("""{"serverId":"$identity","serverName":"Home","version":"1"}""")
                seen += request to request.body.clone().readUtf8()
                return answer(request.method!!, request.requestUrl!!.encodedPath, request)
            }
        }
        start()
    }
    private val address = server.url("/").toString().trimEnd('/')
    private val store = MemoryStore()

    private fun signedIn(token: String = "access-1") = StoredServerSession(
        serverId = "muse-srv-1", serverName = "Home", fallbackUrl = address, accessToken = token, refreshToken = "refresh-1",
        expiresAt = "2030-01-01T00:00:00Z", user = MobileUserDto("u1", "viewer"),
    )

    private fun api() = PlaybackApi(MuseConnection(store))

    private fun fixture(name: String): String {
        var dir: File? = File(System.getProperty("user.dir"))
        while (dir != null) {
            File(dir, "fixtures/playback/$name.json").takeIf { it.exists() }?.let { return it.readText() }
            dir = dir.parentFile
        }
        error("No fixture $name")
    }

    private fun json(name: String, status: Int = 200) = MockResponse().setResponseCode(status).setBody(fixture(name))

    private companion object {
        const val DISCOVERY = "/api/v1/music/discovery"
    }

    @After
    fun stop() = server.shutdown()

    @Test
    fun signsInByCode() = runBlocking {
        var polls = 0
        answer = { _, path, _ ->
            when (path) {
                "/api/v1/auth/device/start" -> json("device-start", 201)
                "/api/v1/auth/device/poll" -> if (++polls == 1) json("device-pending", 202) else json("device-approved")
                else -> MockResponse().setResponseCode(404)
            }
        }
        val api = api()
        val found = api.findServer(address)
        val code = api.startSignIn(found, "Living room", "androidtv", "1.0")
        assertEquals("ABCD-2345", code.userCode)
        assertTrue(code.approvePath.contains(code.userCode))
        val session = api.awaitSignIn(found, code.copy(pollSeconds = 1))!!
        assertEquals("example-access", session.accessToken)
        assertEquals("muse-srv-1", session.serverId)
        assertNotNull("the certificate to trust from outside", session.pin)
        assertEquals(session, store.session)
        val start = seen.first { it.first.path == "/api/v1/auth/device/start" }.second
        assertTrue(start, start.contains("\"clientDeviceId\":\"test-device\"") && start.contains("\"platform\":\"androidtv\""))
    }

    @Test
    fun aRefusedCodeAsksForANewOne() = runBlocking {
        answer = { _, _, _ -> json("device-gone", 410) }
        assertNull(api().awaitSignIn(api().findServer(address), DeviceCode("A", "B", "/", "", 1)))
        assertNull(store.session)
    }

    @Test
    fun readsEveryBrowseAnswer() = runBlocking {
        store.session = signedIn()
        answer = { _, path, _ ->
            when {
                path.endsWith("/home") -> json("home")
                path.endsWith("/libraries") -> json("libraries")
                path.endsWith("/L/titles") -> json("library-page")
                path.endsWith("/search") -> json("search")
                path.endsWith("/titles/M") -> json("title-movie")
                path.endsWith("/titles/S") -> json("title-series")
                path.endsWith("/seasons/1") -> json("season")
                path.endsWith("/episodes/E") -> json("episode")
                path.endsWith("/profiles") -> json("profiles")
                else -> MockResponse().setResponseCode(404)
            }
        }
        val api = api()
        val home = api.home()
        assertEquals(listOf("continue", "next-up", "recent-movies", "recent-shows"), home.rows.map { it.id })
        val resume = home.rows.first().items
        assertEquals("Sintel", resume[0].title)
        assertEquals(0.45f, resume[0].progress!!.fraction!!, 0.01f)
        assertEquals("First Proof", resume[1].episode!!.title)
        assertEquals(listOf("movie", "series"), api.libraries().map { it.kind })
        val page = api.titles("L", sort = "added", cursor = "a+b")
        assertEquals(3, page.items.size)
        assertNotNull(page.next)
        assertEquals("added", seen.last().first.requestUrl!!.queryParameter("sort"))
        assertEquals("a+b", seen.last().first.requestUrl!!.queryParameter("cursor"))
        assertEquals("Big Buck Bunny", api.search("big & small").first().title)
        assertEquals("big & small", seen.last().first.requestUrl!!.queryParameter("q"))
        assertTrue(api.title("M").let { !it.isSeries && it.play != null && it.seasons.isEmpty() })
        assertEquals(6, api.title("S").seasons.single().playable)
        assertEquals("Earthfall", api.season("S", 1).episodes.first().title)
        assertEquals("The Man From Mars", api.episode("E").next!!.title)
        assertEquals(listOf(false, true), api.profiles().map { it.hasPin })
        assertTrue(seen.all { it.first.getHeader("Authorization") == "Bearer access-1" })
    }

    @Test
    fun plansPlayingAndReportsIt() = runBlocking {
        store.session = signedIn()
        var plan = "plan-file"
        answer = { method, path, _ ->
            when {
                path.endsWith("/plan") -> json(plan)
                path.endsWith("/subtitles") -> json("subtitles")
                path.endsWith("/markers") -> json("markers")
                path.endsWith("/trickplay") -> json("trickplay")
                path.endsWith("/playback-preferences") -> json("preferences")
                path.endsWith("/sessions") -> json("session", 201)
                path.endsWith("/progress") -> json("session-ended", 409)
                method == "DELETE" -> MockResponse().setResponseCode(204)
                else -> MockResponse().setBody("{}")
            }
        }
        val api = api()
        val ask = PlanRequest("T", DeviceProfile(listOf("mkv"), listOf(VideoSupport("h264")), listOf(AudioSupport("aac"))))
        val file = api.plan(ask)
        assertTrue(file.playable && !file.stream!!.isConverted)
        val sent = seen.last().second
        assertTrue(sent, sent.contains("\"deviceId\":\"test-device\""))
        assertFalse("an unset choice is left out, not null: $sent", sent.contains("null"))

        plan = "plan-hls"
        val converted = api.plan(ask.copy(maxKbps = 2000))
        assertTrue(converted.stream!!.isConverted)
        assertEquals(converted.stream!!.transcodeId, converted.session!!.transcodeId)
        api.stopStream(converted.stream!!)
        assertEquals("DELETE" to converted.stream!!.stopUrl, seen.last().first.let { it.method to it.path })

        plan = "plan-episode"
        val episode = api.plan(ask)
        assertEquals(1, episode.episode!!.episode)
        assertEquals(2, episode.next!!.episode)
        assertEquals(2, episode.decision.audio.size)
        assertEquals(listOf("es", "eng"), api.subtitles(episode).map { it.language })
        val markers = api.markers(episode.fileId!!)
        assertEquals(5, markers.chapters.size)
        assertEquals(6000L, markers.segments.first { it.kind == "intro" }.startMs)
        val previews = api.scrubPreviews(episode.fileId!!)
        assertEquals(480 to 0, previews.tileAt(25_000)!!.let { it.x to it.y })
        assertEquals("the last picture", 6 * 240, previews.tileAt(9_999_999)!!.x)
        assertEquals("ask", api.preferences().skipFor("intro"))
        assertEquals("off", api.preferences().skipFor("something new"))

        val session = api.startSession(episode.session!!.copy(positionMs = 5))
        val ended = runCatching { api.reportProgress(session.id, SessionReport(10, "playing")) }.exceptionOrNull() as Muse360ApiException
        assertEquals(409, ended.statusCode)
        assertEquals("session-ended", ended.code)
        assertEquals("This playback session has ended. Start a new one.", ended.message)
    }

    /** A refresh token works once; using it twice signs the device out. Ten requests at once must renew once. */
    @Test
    fun renewsOnceHoweverManyAsk() = runBlocking {
        store.session = signedIn()
        answer = { _, path, request ->
            when {
                path == "/api/v1/auth/mobile/refresh" -> MockResponse().setBodyDelay(200, TimeUnit.MILLISECONDS)
                    .setBody("""{"accessToken":"access-2","accessExpiresAt":"2030-01-02T00:00:00Z","refreshToken":"refresh-2","user":{"id":"u1","username":"viewer"}}""")
                request.getHeader("Authorization") == "Bearer access-2" -> json("libraries")
                else -> MockResponse().setResponseCode(401).setBody("""{"error":"Sign in"}""")
            }
        }
        val connection = MuseConnection(store)
        val another = MuseConnection(store) // the widget's worker makes its own
        (1..10).map { async(Dispatchers.IO) { PlaybackApi(if (it % 2 == 0) connection else another).libraries() } }.awaitAll()
        assertEquals(1, seen.count { it.first.path == "/api/v1/auth/mobile/refresh" })
        assertEquals("refresh-2", store.session!!.refreshToken)
    }

    @Test
    fun aDeviceSignedOutElsewhereForgetsItsSession() = runBlocking {
        store.session = signedIn()
        answer = { _, _, _ -> MockResponse().setResponseCode(401).setBody("""{"error":"Device session expired or revoked"}""") }
        val connection = MuseConnection(store)
        assertNotNull(connection.session.value)
        assertEquals(401, (runCatching { PlaybackApi(connection).home() }.exceptionOrNull() as Muse360ApiException).statusCode)
        assertNull(connection.session.value)
        assertNull(store.session)
    }

    @Test
    fun aServerThatIsAwayDoesNotSignAnyoneOut() = runBlocking {
        store.session = signedIn()
        answer = { _, path, _ -> MockResponse().setResponseCode(if (path.endsWith("refresh")) 502 else 401) }
        val connection = MuseConnection(store)
        assertNotNull(runCatching { PlaybackApi(connection).home() }.exceptionOrNull())
        assertNotNull(store.session)
        assertNotNull(connection.session.value)
    }

    /** The token goes to the signed-in server only, and a playlist's parts come back through the same door. */
    @Test
    fun keepsTheTokenAtHome() {
        store.session = signedIn()
        answer = { _, _, _ -> MockResponse().setBody("ok") }
        val http = MuseConnection(store).http
        http.newCall(Request.Builder().url("$address/elsewhere").build()).execute().close()
        assertNull(seen.last().first.getHeader("Authorization"))
        val playlist = http.newCall(Request.Builder().url(MuseConnection.url("/api/v1/video/transcodes/x/index.m3u8")).build()).execute()
        playlist.use { assertEquals("${MuseConnection.ORIGIN}/api/v1/video/transcodes/x/1.m4s", it.request.url.resolve("1.m4s").toString()) }
        assertEquals("Bearer access-1", seen.last().first.getHeader("Authorization"))
    }

    /** Another house can have a device at the same private address: only our own server gets the token. */
    @Test
    fun usesTheHomeAddressOnlyWhenItIsOurServer() = runBlocking {
        for ((id, asked) in listOf("muse-srv-other" to false, "muse-srv-1" to true)) {
            MockWebServer().use { home ->
                home.dispatcher = object : Dispatcher() {
                    override fun dispatch(request: RecordedRequest) =
                        if (request.path == "/api/v1/music/discovery") MockResponse().setBody("""{"serverId":"$id","serverName":"x","version":"1"}""")
                        else json("libraries")
                }
                home.start()
                answer = { _, _, _ -> json("libraries") }
                store.session = signedIn().copy(lanUrl = home.url("/").toString())
                api().libraries()
                assertEquals(asked, home.requestCount == 2)
                assertNull(home.takeRequest().getHeader("Authorization"))
            }
        }
    }

    /** On another network the address that was typed can be someone else's device. It must not see a token. */
    @Test
    fun sendsNothingToAServerThatIsNotOurs() = runBlocking {
        store.session = signedIn()
        identity = "muse-srv-other"
        answer = { _, _, _ -> MockResponse().setResponseCode(401) }
        assertTrue(runCatching { api().home() }.exceptionOrNull() is java.io.IOException)
        assertTrue(seen.isEmpty())
        assertNotNull(store.session)
    }

    /** The address was ours, then the network changed under us and someone else refuses the token there. */
    @Test
    fun keepsTheRefreshTokenFromAServerThatIsNotOurs() = runBlocking {
        store.session = signedIn()
        answer = { _, _, _ -> json("libraries") }
        val api = api()
        api.libraries()
        identity = "muse-srv-other"
        answer = { _, _, _ -> MockResponse().setResponseCode(401) }
        assertNotNull(runCatching { api.libraries() }.exceptionOrNull())
        assertTrue(seen.none { it.first.path!!.endsWith("refresh") })
        assertNotNull(store.session)
    }

    @Test
    fun neverUsesAPublicAddressInTheClear() = runBlocking {
        store.session = signedIn().copy(publicUrl = "http://203.0.113.7:4000", fallbackUrl = "http://muse.example.com:4000")
        val error = runCatching { api().home() }.exceptionOrNull()
        assertEquals("Muse can't be reached from here", error!!.message)
    }

    /** The phone left the house: a report fails once, and the next one takes the new way. */
    @Test
    fun aReportThatFailsLooksForAnotherWay() = runBlocking {
        answer = { _, _, _ -> MockResponse().setBody("{}") }
        val home = MockWebServer()
        home.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest) = when {
                request.path == DISCOVERY -> MockResponse().setBody("""{"serverId":"muse-srv-1","serverName":"x","version":"1"}""")
                request.method == "GET" -> json("libraries")
                else -> MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AFTER_REQUEST)
            }
        }
        home.start()
        store.session = signedIn().copy(lanUrl = home.url("/").toString())
        val api = api()
        api.libraries()
        assertTrue(runCatching { api.heartbeat("s") }.isFailure)
        home.shutdown()
        api.heartbeat("s")
        assertEquals("/api/v1/playback/sessions/s/heartbeat", seen.single().first.path)
    }

    @Test
    fun switchingProfileKeepsTheNewestTokens() = runBlocking {
        store.session = signedIn()
        answer = { _, _, _ -> MockResponse().setBody("{}") }
        val connection = MuseConnection(store)
        store.session = signedIn("access-2").copy(refreshToken = "refresh-2") // renewed by the widget's own connection
        PlaybackApi(connection).switchProfile(Profile("u2", "Robin", hasPin = true), pin = "2468")
        assertEquals("refresh-2" to "Robin", store.session!!.let { it.refreshToken to it.user.username })
        assertEquals("""{"pin":"2468"}""", seen.last().second)
    }

    @Test
    fun signingOutWhileRenewingStands() = runBlocking {
        store.session = signedIn()
        val connection = MuseConnection(store)
        answer = { _, path, _ ->
            if (path.endsWith("refresh")) {
                connection.signOut()
                MockResponse().setBody("""{"accessToken":"a","accessExpiresAt":"x","refreshToken":"r"}""")
            } else MockResponse().setResponseCode(401)
        }
        assertNotNull(runCatching { PlaybackApi(connection).home() }.exceptionOrNull())
        assertNull(store.session)
        assertNull(connection.session.value)
    }

    @Test
    fun aPageFromAProxyIsAnErrorNotACrash() = runBlocking {
        store.session = signedIn()
        answer = { _, path, _ -> if (path.endsWith("refresh")) MockResponse().setBody("<html>Sign in to Wi-Fi</html>") else MockResponse().setResponseCode(401) }
        assertTrue(runCatching { api().home() }.exceptionOrNull() is java.io.IOException)
        assertNotNull(store.session)
    }

    @Test
    fun followsEvents() = runBlocking {
        store.session = signedIn()
        answer = { _, _, _ ->
            MockResponse().setHeader("Content-Type", "text/event-stream").setBody(
                ": hello\n\nevent: ready\ndata: {\"keepAliveSeconds\":25}\n\nevent: session.ended\ndata: {\"sessionId\":\"s\",\"reason\":\"ended-by-admin\",\"message\":\"Dinner\"}\n\n",
            )
        }
        val ended = api().events().first { it.name == "session.ended" }
        assertEquals("Dinner", ended.message)
    }

    @Test
    fun knowsWhichAddressesToTry() {
        assertEquals(listOf("http://192.168.1.5:4000", "https://192.168.1.5", "http://192.168.1.5"), ServerAddress.candidates("192.168.1.5"))
        assertEquals(listOf("http://nas.local:8080", "https://nas.local:8080"), ServerAddress.candidates(" nas.local:8080/ "))
        assertEquals(listOf("https://muse.example.com"), ServerAddress.candidates("muse.example.com"))
        assertEquals("never in the clear across the internet", listOf("https://muse.example.com:4000"), ServerAddress.candidates("http://muse.example.com:4000"))
        assertEquals(emptyList<String>(), ServerAddress.candidates("   "))
        for (host in listOf("10.0.2.2", "172.20.1.1", "localhost", "fd00::1", "nas.lan")) assertTrue(host, ServerAddress.isHome(host))
        for (host in listOf("172.32.0.1", "100.64.1.1", "8.8.8.8", "fd7a:115c:a1e0::1", "2001:db8::1", "10.example.com")) assertFalse(host, ServerAddress.isHome(host))
    }

    @Test
    fun readsTheFingerprintFromAPairingCode() {
        val link = "musemusic://pair?server=http%3A%2F%2F192.168.1.5%3A4000&code=ABCDEFGH&pin="
        assertEquals("Pl7AI8ASWfG74VUn0uMXenr1s850t7vdkY9b+mo9+/o=", PairingUriParser.parse(link + "Pl7AI8ASWfG74VUn0uMXenr1s850t7vdkY9b-mo9-_o")!!.pin)
        assertNull(PairingUriParser.parse("$link!!"))
        assertNull(PairingUriParser.parse(link)!!.pin)
    }
}
