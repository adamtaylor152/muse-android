package com.muse360.tv

import android.app.Application
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.crossfade
import com.muse360.app.network.MuseConnection
import com.muse360.app.playback.PlaybackApi
import com.muse360.app.playback.Profile
import com.muse360.player.PrefsSessionStore
import com.muse360.player.followNetwork
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.update

class MuseTvApp : Application(), SingletonImageLoader.Factory {
    val connection by lazy { MuseConnection(PrefsSessionStore(this)) }
    val api by lazy { PlaybackApi(connection) }

    /** Goes up when what is on screen may be out of date. */
    val changes = MutableStateFlow(0)

    /** What the pages showed last, so that going back finds them as they were while they are fetched again. */
    val seen = HashMap<String, Any>()

    override fun onCreate() {
        super.onCreate()
        connection.followNetwork(this)
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader = ImageLoader.Builder(context)
        .components { add(OkHttpNetworkFetcherFactory(callFactory = { connection.http })) }
        .crossfade(true)
        .build()

    fun refresh() = changes.update { it + 1 }

    suspend fun followChanges() {
        api.events().conflate().collect {
            refresh()
            delay(2_000) // a library scan says many things at once
        }
    }

    suspend fun enter(profile: Profile, pin: String? = null, password: String? = null) {
        if (!profile.current || pin != null) api.switchProfile(profile, pin, password)
        seen.clear()
        refresh()
    }

    fun signOut() {
        seen.clear()
        connection.signOut()
    }
}

/** What a page asked the server for. */
sealed interface Load<out T> {
    data object Waiting : Load<Nothing>
    data class Failed(val message: String, val retry: () -> Unit) : Load<Nothing>
    data class Got<T>(val value: T) : Load<T>
}

/** Fetches for a page, and again when something changed. [key] names the thing, for finding it at once on the way back. */
@Composable
fun <T : Any> MuseTvApp.load(key: String, fetch: suspend () -> T): Load<T> {
    @Suppress("UNCHECKED_CAST")
    var now by remember(key) { mutableStateOf(seen[key]?.let { Load.Got(it as T) } ?: Load.Waiting) }
    var tries by remember(key) { mutableIntStateOf(0) }
    val change by changes.collectAsState()
    LaunchedEffect(key, tries, change) {
        try {
            val value = fetch()
            seen[key] = value
            now = Load.Got(value)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (now !is Load.Got) now = Load.Failed(e.say()) { now = Load.Waiting; tries++ }
        }
    }
    return now
}
