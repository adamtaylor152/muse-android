package com.muse360.app.network

import com.muse360.app.model.MobileUserDto
import com.muse360.app.model.PairingUriParser
import com.muse360.app.model.StoredServerSession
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
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.TimeUnit

/** Sign-in and the connection to the server, against a stand-in. */
class MuseConnectionTest {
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

    private fun connection() = MuseConnection(store)

    private companion object {
        const val DISCOVERY = "/api/v1/music/discovery"
        const val PATH = "/api/library/page"
        const val REPORT = "/api/queue/1/retry"
    }

    @After
    fun stop() = server.shutdown()

    @Test
    fun signsInAndKeepsTheSession() = runBlocking {
        answer = { _, _, _ ->
            MockResponse().setBody("""{"accessToken":"a","refreshToken":"r","accessExpiresAt":"2030-01-01T00:00:00Z","user":{"id":"u1","username":"viewer"},"certificate":{"sha256":"x","spkiSha256":"from-answer"}}""")
        }
        val client = Muse360ApiClient(store)
        assertEquals("from-answer", client.login(address, "viewer", "example").pin)
        assertEquals("/api/v1/auth/mobile/login", seen.last().first.path)
        assertTrue(seen.last().second.contains("\"clientDeviceId\":\"test-device\""))
        assertEquals("the one read off the code did not cross the network", "from-code", client.redeemPairingCode(address, "ABCDEFGH", "from-code").pin)
        assertEquals("/api/v1/auth/mobile/pair/redeem", seen.last().first.path)
        assertEquals("muse-srv-1" to "from-code", store.session!!.let { it.serverId to it.pin })
    }

    /** The app shows these words to the person. */
    @Test
    fun aRefusalKeepsTheServersOwnWords() = runBlocking {
        store.session = signedIn()
        answer = { _, _, _ -> MockResponse().setResponseCode(409).setBody("""{"error":"This title is already in the library.","code":"exists"}""") }
        val refused = runCatching { connection().call(PATH, "POST") }.exceptionOrNull() as Muse360ApiException
        assertEquals(409 to "This title is already in the library.", refused.statusCode to refused.message)
    }

    /** A refresh token works once; using it twice signs the device out. Ten requests at once must renew once. */
    @Test
    fun renewsOnceHoweverManyAsk() = runBlocking {
        store.session = signedIn()
        answer = { _, path, request ->
            when {
                path == "/api/v1/auth/mobile/refresh" -> MockResponse().setBodyDelay(200, TimeUnit.MILLISECONDS)
                    .setBody("""{"accessToken":"access-2","accessExpiresAt":"2030-01-02T00:00:00Z","refreshToken":"refresh-2","user":{"id":"u1","username":"viewer"}}""")
                request.getHeader("Authorization") == "Bearer access-2" -> MockResponse().setBody("{}")
                else -> MockResponse().setResponseCode(401).setBody("""{"error":"Sign in"}""")
            }
        }
        val connection = MuseConnection(store)
        val another = MuseConnection(store) // the widget's worker makes its own
        (1..10).map { async(Dispatchers.IO) { (if (it % 2 == 0) connection else another).call(PATH) } }.awaitAll()
        assertEquals(1, seen.count { it.first.path == "/api/v1/auth/mobile/refresh" })
        assertEquals("refresh-2", store.session!!.refreshToken)
    }

    @Test
    fun aDeviceSignedOutElsewhereForgetsItsSession() = runBlocking {
        store.session = signedIn()
        answer = { _, _, _ -> MockResponse().setResponseCode(401).setBody("""{"error":"Device session expired or revoked"}""") }
        val connection = MuseConnection(store)
        assertNotNull(connection.session.value)
        assertEquals(401, (runCatching { connection.call(PATH) }.exceptionOrNull() as Muse360ApiException).statusCode)
        assertNull(connection.session.value)
        assertNull(store.session)
    }

    @Test
    fun aServerThatIsAwayDoesNotSignAnyoneOut() = runBlocking {
        store.session = signedIn()
        answer = { _, path, _ -> MockResponse().setResponseCode(if (path.endsWith("refresh")) 502 else 401) }
        val connection = MuseConnection(store)
        assertNotNull(runCatching { connection.call(PATH) }.exceptionOrNull())
        assertNotNull(store.session)
        assertNotNull(connection.session.value)
    }

    /** The token goes to the signed-in server only, and an address relative to an answer comes back through the same door. */
    @Test
    fun keepsTheTokenAtHome() {
        store.session = signedIn()
        answer = { _, _, _ -> MockResponse().setBody("ok") }
        val http = MuseConnection(store).http
        http.newCall(Request.Builder().url("$address/elsewhere").build()).execute().close()
        assertNull(seen.last().first.getHeader("Authorization"))
        val list = http.newCall(Request.Builder().url(MuseConnection.url("/api/a/list")).build()).execute()
        list.use { assertEquals("${MuseConnection.ORIGIN}/api/a/item", it.request.url.resolve("item").toString()) }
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
                        else MockResponse().setBody("{}")
                }
                home.start()
                answer = { _, _, _ -> MockResponse().setBody("{}") }
                store.session = signedIn().copy(lanUrl = home.url("/").toString())
                connection().call(PATH)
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
        assertTrue(runCatching { connection().call(PATH) }.exceptionOrNull() is java.io.IOException)
        assertTrue(seen.isEmpty())
        assertNotNull(store.session)
    }

    /** The address was ours, then the network changed under us and someone else refuses the token there. */
    @Test
    fun keepsTheRefreshTokenFromAServerThatIsNotOurs() = runBlocking {
        store.session = signedIn()
        answer = { _, _, _ -> MockResponse().setBody("{}") }
        val connection = connection()
        connection.call(PATH)
        identity = "muse-srv-other"
        answer = { _, _, _ -> MockResponse().setResponseCode(401) }
        assertNotNull(runCatching { connection.call(PATH) }.exceptionOrNull())
        assertTrue(seen.none { it.first.path!!.endsWith("refresh") })
        assertNotNull(store.session)
    }

    @Test
    fun neverUsesAPublicAddressInTheClear() = runBlocking {
        store.session = signedIn().copy(publicUrl = "http://203.0.113.7:4000", fallbackUrl = "http://muse.example.com:4000")
        val error = runCatching { connection().call(PATH) }.exceptionOrNull()
        assertEquals("Muse can't be reached from here", error!!.message)
    }

    /** The phone left the house: a change fails once, and the next one takes the new way. */
    @Test
    fun aChangeThatFailsLooksForAnotherWay() = runBlocking {
        answer = { _, _, _ -> MockResponse().setBody("{}") }
        val home = MockWebServer()
        home.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest) = when {
                request.path == DISCOVERY -> MockResponse().setBody("""{"serverId":"muse-srv-1","serverName":"x","version":"1"}""")
                request.method == "GET" -> MockResponse().setBody("{}")
                else -> MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AFTER_REQUEST)
            }
        }
        home.start()
        store.session = signedIn().copy(lanUrl = home.url("/").toString())
        val connection = connection()
        connection.call(PATH)
        assertTrue(runCatching { connection.call(REPORT, "POST") }.isFailure)
        home.shutdown()
        connection.call(REPORT, "POST")
        assertEquals(REPORT, seen.single().first.path)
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
        assertNotNull(runCatching { connection.call(PATH) }.exceptionOrNull())
        assertNull(store.session)
        assertNull(connection.session.value)
    }

    @Test
    fun aPageFromAProxyIsAnErrorNotACrash() = runBlocking {
        store.session = signedIn()
        answer = { _, path, _ -> if (path.endsWith("refresh")) MockResponse().setBody("<html>Sign in to Wi-Fi</html>") else MockResponse().setResponseCode(401) }
        assertTrue(runCatching { connection().call(PATH) }.exceptionOrNull() is java.io.IOException)
        assertNotNull(store.session)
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
