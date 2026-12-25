package com.muse360.player

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.os.Build
import android.provider.Settings
import com.muse360.app.model.MuseJson
import com.muse360.app.model.StoredServerSession
import com.muse360.app.network.MuseConnection
import com.muse360.app.network.SessionStore
import kotlinx.serialization.encodeToString
import java.net.Inet4Address
import java.util.UUID

/** The sign-in, in this app's private storage. */
class PrefsSessionStore(context: Context) : SessionStore {
    private val prefs = context.getSharedPreferences("muse360_session", Context.MODE_PRIVATE)

    override fun load(): StoredServerSession? {
        val raw = prefs.getString("active_session", null) ?: return null
        return runCatching { MuseJson.decodeFromString<StoredServerSession>(raw) }.getOrNull()
    }

    override fun save(session: StoredServerSession) {
        prefs.edit().putString("active_session", MuseJson.encodeToString(session)).commit()
    }

    override fun clear() {
        prefs.edit().remove("active_session").commit()
    }

    @Synchronized
    override fun clientDeviceId(): String = prefs.getString("client_device_id", null)
        ?: UUID.randomUUID().toString().also { prefs.edit().putString("client_device_id", it).commit() }
}

/** Looks for the server again whenever this device changes networks. For the life of the app. */
fun MuseConnection.followNetwork(context: Context) {
    context.getSystemService(ConnectivityManager::class.java)?.registerDefaultNetworkCallback(
        object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) = networkChanged()
            override fun onLost(network: Network) = networkChanged()
        },
    )
}

/** The name its owner gave this device, or the maker's. */
fun deviceName(context: Context): String =
    Settings.Global.getString(context.contentResolver, Settings.Global.DEVICE_NAME)?.takeIf { it.isNotBlank() }
        ?: "${Build.MANUFACTURER} ${Build.MODEL}"

/**
 * The other addresses on this device's home network, nearest first.
 * ponytail: the last 254 only; a wider network, or a server on another port, is typed by hand.
 */
fun neighbours(context: Context): List<String> {
    val network = context.getSystemService(ConnectivityManager::class.java) ?: return emptyList()
    val own = network.getLinkProperties(network.activeNetwork)?.linkAddresses
        ?.map { it.address }?.filterIsInstance<Inet4Address>()?.firstOrNull { it.isSiteLocalAddress }?.hostAddress ?: return emptyList()
    val last = own.substringAfterLast('.').toInt()
    return (1..254).filter { it != last }.sortedBy { kotlin.math.abs(it - last) }.map { "${own.substringBeforeLast('.')}.$it" }
}
