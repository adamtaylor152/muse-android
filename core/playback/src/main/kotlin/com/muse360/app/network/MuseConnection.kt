package com.muse360.app.network

import com.muse360.app.model.ConnectionRoute
import com.muse360.app.model.MobileUserDto
import com.muse360.app.model.MuseJson
import com.muse360.app.model.ServerDiscoveryInfo
import com.muse360.app.model.StoredServerSession
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Where the sign-in is kept. [save] must have reached the disk when it returns: a refresh token works only once. */
interface SessionStore {
    fun load(): StoredServerSession?
    fun save(session: StoredServerSession)
    fun clear()

    /** An id this installation makes once and keeps, also after signing out. */
    fun clientDeviceId(): String
}

/** An answer that was not a success. [message] is the server's own sentence, written for the viewer. */
class Muse360ApiException(
    val statusCode: Int,
    message: String,
    val code: String? = null,
    val retryAfterSeconds: Int? = null,
) : IOException(message)

/**
 * The one way to the signed-in server, for the API, artwork and video alike.
 *
 * Addresses are written against [ORIGIN], a name that is never looked up. [http] sends each request to whichever of the
 * server's addresses answers, with the token, and answers as if [ORIGIN] had: so a picture stays cached and a film keeps
 * playing when the way to the server changes, and the token goes nowhere else.
 */
class MuseConnection(
    private val store: SessionStore,
    base: OkHttpClient = OkHttpClient(),
) {
    /** Requests to anything but the signed-in server, and to it before there is a token. */
    private val plain = base.newBuilder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS) // a part of a converted film is made as it is asked for
        .build()
    private val probe = plain.newBuilder().callTimeout(1500, TimeUnit.MILLISECONDS).build()

    val http: OkHttpClient = plain.newBuilder().addInterceptor(Interceptor(::send)).build()

    private val _session = MutableStateFlow(store.load())

    /** Who is signed in, or null. Turns null when the server says this device was signed out. */
    val session: StateFlow<StoredServerSession?> = _session.asStateFlow()

    private class Route(val base: HttpUrl, val kind: ConnectionRoute)

    @Volatile
    private var route: Route? = null

    val activeRoute: ConnectionRoute get() = route?.kind ?: ConnectionRoute.DIRECT

    /** Every change to the stored sign-in happens under this. Held for a moment only: the main thread takes it too. */
    private val changing = Any()

    fun save(session: StoredServerSession) = synchronized(changing) {
        store.save(session)
        route = null
        _session.value = session
    }

    fun signOut() = synchronized(changing) {
        store.clear()
        route = null
        _session.value = null
    }

    /** This device now belongs to someone else in the household; its tokens stay the ones that are stored. */
    fun changeUser(user: MobileUserDto) = synchronized(renewing) {
        synchronized(changing) { store.load()?.let { save(it.copy(user = user)) } }
    }

    /** The device is on another network: what answered at an address before may not be our server now. */
    fun networkChanged() {
        route = null
    }

    val clientDeviceId: String get() = store.clientDeviceId()

    // The signed-in server

    suspend fun call(path: String, method: String = "GET", body: String? = null): String =
        http.newCall(request(url(path), method, body)).text()

    /** A request to an address of the server before anyone is signed in. */
    suspend fun callAt(base: String, path: String, method: String = "GET", body: String? = null): String =
        plain.newCall(request(base.trimEnd('/') + path, method, body)).text()

    /** What the server at [base] says about itself. Fails with an [IOException] when it is not a Muse server. */
    suspend fun discover(base: String): ServerDiscoveryInfo = try {
        MuseJson.decodeFromString(callAt(base, DISCOVERY))
    } catch (e: IllegalArgumentException) {
        throw IOException("There is no Muse server at this address", e)
    }

    private fun request(url: String, method: String, body: String?) = Request.Builder()
        .url(url)
        .header("Accept", "application/json")
        .method(method, body?.toRequestBody(JSON) ?: if (method == "GET" || method == "DELETE") null else EMPTY)
        .build()

    private fun send(chain: Interceptor.Chain): Response {
        val asked = chain.request()
        if (asked.url.host != HOST) return chain.proceed(asked)
        val session = store.load() ?: throw Muse360ApiException(401, "Sign in to Muse first")
        var answer = sendOnBestRoute(chain, asked, session)
        if (answer.code == 401) {
            val renewed = try {
                renew(session)
            } catch (e: Exception) {
                answer.close()
                throw e
            }
            if (renewed != null) {
                answer.close()
                answer = sendOnBestRoute(chain, asked, renewed)
            }
        }
        // Answer from the address that was asked, so that names beside it (the parts of an HLS playlist) come back here.
        return answer.newBuilder().request(asked).build()
    }

    private fun sendOnBestRoute(chain: Interceptor.Chain, asked: Request, session: StoredServerSession): Response {
        val known = route
        val current = known ?: findRoute(session)
        try {
            return chain.proceed(asked.on(current, session))
        } catch (e: IOException) {
            if (chain.call().isCanceled()) throw e
            // The address that worked a moment ago may be the wrong one now (the phone left the house): look again, once.
            // Something that may have reached the server and changes things there is not sent twice.
            route = null
            val safeToRepeat = asked.method == "GET" || asked.method == "HEAD" || e is ConnectException || e is NoRouteToHostException
            if (known == null || !safeToRepeat) throw e
            return chain.proceed(asked.on(findRoute(session), session))
        }
    }

    private fun Request.on(route: Route, session: StoredServerSession): Request = newBuilder()
        .url(url.newBuilder().scheme(route.base.scheme).host(route.base.host).port(route.base.port).build())
        .header("Authorization", "Bearer ${session.accessToken}")
        .build()

    /**
     * The first of the server's addresses where our server answers. One that another device has taken, or that would carry
     * the token across the internet in the clear, is no address of ours.
     */
    @Synchronized
    private fun findRoute(session: StoredServerSession): Route {
        route?.let { return it }
        val found = listOf(session.lanUrl to ConnectionRoute.LAN, session.publicUrl to ConnectionRoute.WAN, session.fallbackUrl to ConnectionRoute.DIRECT)
            .firstNotNullOfOrNull { (address, kind) ->
                address?.let(ServerAddress::normalize)?.toHttpUrlOrNull()
                    ?.takeIf { (it.isHttps || ServerAddress.isHome(it.host)) && isServer(it, session.serverId) }
                    ?.let { Route(it, kind) }
            } ?: throw IOException("Muse can't be reached from here")
        return found.also { route = it }
    }

    /** Whether this address is our server, and not another device that has the same address on another network. */
    private fun isServer(address: HttpUrl, serverId: String): Boolean = runCatching {
        probe.newCall(request(address.newBuilder().encodedPath(DISCOVERY).build().toString(), "GET", null)).execute().use { answer ->
            answer.isSuccessful && MuseJson.decodeFromString<ServerDiscoveryInfo>(answer.body!!.string()).serverId == serverId
        }
    }.getOrDefault(false)

    @Serializable
    private data class Refresh(val refreshToken: String)

    @Serializable
    private data class Refreshed(val accessToken: String, val refreshToken: String, val accessExpiresAt: String)

    /**
     * New tokens after a 401, or null when this device has been signed out. A refresh token works once, and using one
     * twice signs the device out, so all of the app takes turns here and uses what the one before got.
     */
    private fun renew(stale: StoredServerSession): StoredServerSession? = synchronized(renewing) {
        val now = store.load()
        if (now == null || now.accessToken != stale.accessToken) return now.also { _session.value = it }
        route = null // whoever refused the token must prove to be our server before it is shown the other one
        val target = findRoute(now).base.newBuilder().encodedPath("/api/v1/auth/mobile/refresh").build()
        val fresh = plain.newCall(request(target.toString(), "POST", MuseJson.encodeToString(Refresh(now.refreshToken)))).execute().use {
            if (it.code == 401) null
            else try {
                MuseJson.decodeFromString<Refreshed>(it.textOrThrow())
            } catch (e: IllegalArgumentException) {
                throw IOException("The answer was not from Muse", e)
            }
        }
        synchronized(changing) {
            // Someone signed out, or in to another server, while we waited: that stands.
            val current = store.load()
            if (current?.refreshToken != now.refreshToken) return current
            if (fresh == null) {
                signOut()
                return null
            }
            val updated = now.copy(accessToken = fresh.accessToken, refreshToken = fresh.refreshToken, expiresAt = fresh.accessExpiresAt)
            store.save(updated)
            _session.value = updated
            return updated
        }
    }

    companion object {
        private const val HOST = "muse.invalid"
        const val ORIGIN = "https://$HOST"
        private const val DISCOVERY = "/api/v1/music/discovery"
        private val JSON = "application/json; charset=utf-8".toMediaType()
        private val EMPTY = "{}".toRequestBody(JSON)
        private val renewing = Any()

        /** An address on the server, as the API gives them (`/api/...`), for [http]. */
        fun url(path: String): String = if (path.startsWith("/")) ORIGIN + path else path

        /** A picture on the server at the width it will be drawn. */
        fun image(path: String?, width: Int): String? = path?.let { "${url(it)}&w=${width.coerceIn(64, 1200)}" }
    }
}

@Serializable
private data class ErrorBody(val error: String? = null, val code: String? = null)

private fun Response.textOrThrow(): String {
    val text = body?.string().orEmpty()
    if (isSuccessful) return text
    val said = runCatching { MuseJson.decodeFromString<ErrorBody>(text) }.getOrNull()
    throw Muse360ApiException(code, said?.error ?: "The server answered $code", said?.code, header("Retry-After")?.toIntOrNull())
}

/** Sends the call and reads its answer; cancelling the coroutine cancels the call. */
private suspend fun Call.text(): String = suspendCancellableCoroutine { waiting ->
    waiting.invokeOnCancellation { cancel() }
    enqueue(object : Callback {
        override fun onFailure(call: Call, e: IOException) = waiting.resumeWithException(e)

        override fun onResponse(call: Call, response: Response) {
            try {
                waiting.resume(response.use { it.textOrThrow() })
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                waiting.resumeWithException(e)
            }
        }
    })
}
