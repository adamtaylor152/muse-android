package com.muse360.tv

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.muse360.app.playback.DeviceCode
import com.muse360.app.playback.FoundServer
import com.muse360.app.playback.Profile
import com.muse360.app.ui.Muse360Colors
import com.muse360.app.ui.Muse360Lockup
import com.muse360.app.network.Muse360ApiException
import com.muse360.player.deviceName
import com.muse360.player.neighbours
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
fun SignIn(app: MuseTvApp) {
    var server by remember { mutableStateOf<FoundServer?>(null) }
    BackHandler(enabled = server != null) { server = null }
    Box(Modifier.fillMaxSize().padding(horizontal = Edge, vertical = 36.dp)) {
        Muse360Lockup(markSize = 38.dp, fontSize = 25.sp)
        Box(Modifier.fillMaxSize().padding(top = 60.dp)) {
            server?.let { ShowCode(app, it) } ?: FindServer(app) { server = it }
        }
    }
}

@Composable
private fun FindServer(app: MuseTvApp, onFound: (FoundServer) -> Unit) {
    val found = remember { mutableStateListOf<FoundServer>() }
    var looking by remember { mutableStateOf(true) }
    var typed by remember { mutableStateOf("") }
    var problem by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val focus = rememberFocusMemory()
    LaunchedEffect(Unit) {
        app.api.nearby(neighbours(app)).collect {
            found += it
            focus.start(it.info.serverId)
        }
        looking = false
        focus.start("address")
    }
    fun connect() {
        if (busy) return
        busy = true
        problem = null
        scope.launch {
            try {
                onFound(app.api.findServer(typed))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                problem = e.message?.takeIf { it.startsWith("There is no") || it.startsWith("Enter") } ?: "No answer from this address. Check it, and that the server is on."
            }
            busy = false
        }
    }
    Row(Modifier.fillMaxSize(), Arrangement.spacedBy(64.dp), Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Connect to your Muse server", style = Type.Display)
            Text("Muse plays the films and shows on your own server. Choose it here, or type its address as you would in a browser.", Modifier.padding(top = 14.dp), style = Type.Body)
        }
        Column(Modifier.width(400.dp), Arrangement.spacedBy(10.dp)) {
            Text(if (found.isEmpty()) (if (looking) "Looking on your home network" else "No server found on your home network") else "On your home network", style = Type.Small)
            found.forEach { server ->
                Press({ onFound(server) }, Modifier.fillMaxWidth().keepsFocus(focus, server.info.serverId)) { focused ->
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(if (focused) Muse360Colors.PrimaryText else Muse360Colors.Elevated).padding(16.dp)) {
                        Text(server.info.serverName, style = Type.Label, color = if (focused) Muse360Colors.BgBase else Muse360Colors.PrimaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(server.address.substringAfter("://"), style = Type.Small, color = if (focused) Muse360Colors.Highlight else Muse360Colors.SecondaryText)
                    }
                }
            }
            Text("Server address", Modifier.padding(top = 14.dp), style = Type.Small)
            Field(typed, { typed = it; problem = null }, "192.168.1.20", Modifier.fillMaxWidth().keepsFocus(focus, "address"), onDone = ::connect)
            problem?.let { Text(it, style = Type.Small, color = Muse360Colors.Danger) }
            Action(if (busy) "Connecting" else "Connect", main = true) { connect() }
        }
    }
}

@Composable
private fun ShowCode(app: MuseTvApp, server: FoundServer) {
    var code by remember { mutableStateOf<DeviceCode?>(null) }
    var problem by remember { mutableStateOf<String?>(null) }
    var tries by remember { mutableIntStateOf(0) }
    LaunchedEffect(tries) {
        try {
            while (true) { // a code lasts ten minutes; then there is another
                val new = app.api.startSignIn(server, deviceName(app), BuildConfig.PLATFORM, BuildConfig.VERSION_NAME)
                code = new
                app.seen.clear()
                if (app.api.awaitSignIn(server, new) != null) return@LaunchedEffect
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            problem = e.say()
        }
    }
    problem?.let { return Message("That did not work", it, "Try again") { problem = null; tries++ } }
    val now = code ?: return
    val address = server.address.substringAfter("://")
    Row(Modifier.fillMaxSize(), Arrangement.spacedBy(64.dp), Alignment.CenterVertically) {
        Column(Modifier.weight(1f), Arrangement.spacedBy(14.dp)) {
            Text("Sign in with your phone or computer", style = Type.Heading)
            Text(now.userCode, style = Type.Display.copy(fontSize = 84.sp, lineHeight = 92.sp, letterSpacing = 2.sp, fontFamily = FontFamily.Monospace), maxLines = 1)
            Text("Scan the picture, or open $address in a browser, go to Settings, then Devices, and enter this code.", style = Type.Body)
            Text("This page moves on by itself once you approve.", style = Type.Small)
        }
        Qr(server.address.trimEnd('/') + now.approvePath)
    }
}

@Composable
private fun Qr(text: String) {
    val bits = remember(text) { QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 0, 0, mapOf(EncodeHintType.MARGIN to 2)) }
    Canvas(Modifier.size(236.dp).clip(RoundedCornerShape(16.dp)).background(Color.White)) {
        val cell = size.width / bits.width
        for (y in 0 until bits.height) for (x in 0 until bits.width) {
            if (bits[x, y]) drawRect(Color.Black, Offset(x * cell, y * cell), Size(cell + 0.5f, cell + 0.5f))
        }
    }
}

/** Who is watching. Goes by itself when there is only one person and nothing to ask. */
@Composable
fun Profiles(app: MuseTvApp, onEntered: () -> Unit) {
    var asked by remember { mutableStateOf<Profile?>(null) }
    var problem by remember { mutableStateOf<String?>(null) }
    val focus = rememberFocusMemory()
    val scope = rememberCoroutineScope()
    BackHandler(enabled = asked != null) { asked = null; problem = null; focus.wanted = focus.key }

    val load = app.load("profiles") { app.api.profiles() }
    if (load is Load.Failed) {
        Box(Modifier.fillMaxSize()) {
            Message("Muse can't be reached", load.message, "Try again", load.retry)
            Action("Sign out", Modifier.align(Alignment.BottomStart).padding(Edge)) { app.signOut() }
        }
        return
    }
    Page(load) { profiles ->
        val current = profiles.firstOrNull { it.current }
        fun enter(profile: Profile, pin: String? = null, password: String? = null) {
            scope.launch {
                try {
                    app.enter(profile, pin, password)
                    onEntered()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    problem = e.say()
                    // The server knows better than the list whether something has to be asked.
                    if (e is Muse360ApiException && e.statusCode == 400) asked = profile
                }
            }
        }
        LaunchedEffect(Unit) {
            focus.start(current?.id ?: profiles.firstOrNull()?.id)
            profiles.singleOrNull()?.takeIf { !it.hasPin }?.let(::enter)
        }
        if (profiles.size == 1 && !profiles[0].hasPin && problem == null) return@Page

        asked?.let { profile ->
            Unlock(profile, problem, onChange = { problem = null }) { said -> if (profile.hasPin) enter(profile, pin = said) else enter(profile, password = said) }
            return@Page
        }
        Column(Modifier.fillMaxSize(), Arrangement.Center, Alignment.CenterHorizontally) {
            Text("Who's watching?", style = Type.Display)
            Row(Modifier.padding(top = 40.dp), Arrangement.spacedBy(28.dp)) {
                profiles.forEach { profile ->
                    Press(
                        {
                            problem = null
                            // From a managed profile back to the account's own, a password is asked when there is no PIN.
                            if (profile.hasPin || (!profile.managed && !profile.current && current?.managed == true)) asked = profile else enter(profile)
                        },
                        Modifier.keepsFocus(focus, profile.id),
                    ) { focused -> Face(profile, focused) }
                }
            }
            problem?.let { Text(it, Modifier.padding(top = 24.dp), style = Type.Body, color = Muse360Colors.Danger) }
        }
    }
}

@Composable
private fun Face(profile: Profile, focused: Boolean) {
    Column(Modifier.width(132.dp), Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally) {
        Box(
            Modifier.size(116.dp).clip(CircleShape).background(if (focused) SolidColor(Muse360Colors.PrimaryText) else SolidColor(Color.Transparent)).padding(4.dp),
        ) {
            Box(Modifier.fillMaxSize().clip(CircleShape).background(Muse360Colors.BgBase).padding(4.dp).clip(CircleShape).background(ownColour(profile.name)), Alignment.Center) {
                Text(profile.name.take(1).uppercase(), style = Type.Display)
            }
        }
        Text(profile.name, style = Type.Label, color = if (focused) Muse360Colors.PrimaryText else Muse360Colors.SecondaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(if (profile.hasPin) "PIN" else " ", style = Type.Small)
    }
}

@Composable
private fun Unlock(profile: Profile, problem: String?, onChange: () -> Unit, onDone: (String) -> Unit) {
    var typed by remember { mutableStateOf("") }
    val focus = rememberFocusMemory()
    LaunchedEffect(Unit) { focus.start(if (profile.hasPin) "5" else "password") }
    LaunchedEffect(problem) { if (problem != null) typed = "" }
    fun press(key: String) {
        onChange()
        when (key) {
            "Delete" -> typed = typed.dropLast(1)
            "OK" -> if (typed.length >= 4) onDone(typed)
            else -> if (typed.length < 8) typed += key
        }
    }
    // Some remotes have number keys.
    val digits = Modifier.onPreviewKeyEvent {
        val digit = it.nativeKeyEvent.keyCode - android.view.KeyEvent.KEYCODE_0
        if (!profile.hasPin || digit !in 0..9) return@onPreviewKeyEvent false
        if (it.nativeKeyEvent.action == android.view.KeyEvent.ACTION_DOWN) press("$digit")
        true
    }
    Row(digits.fillMaxSize().padding(horizontal = 120.dp), Arrangement.spacedBy(72.dp), Alignment.CenterVertically) {
        Column(Modifier.weight(1f), Arrangement.spacedBy(10.dp)) {
            Text(profile.name, style = Type.Display)
            Text(if (profile.hasPin) "Enter the PIN for this profile." else "Enter the account password to use this profile.", style = Type.Body)
            if (profile.hasPin) Row(Modifier.padding(top = 14.dp), Arrangement.spacedBy(12.dp)) {
                repeat(maxOf(4, typed.length)) {
                    Box(Modifier.size(16.dp).clip(CircleShape).background(if (it < typed.length) Muse360Colors.PrimaryText else Color(0x33FFFFFF)))
                }
            }
            problem?.let { Text(it, style = Type.Body, color = Muse360Colors.Danger) }
        }
        if (profile.hasPin) Column(Modifier.width(252.dp), Arrangement.spacedBy(8.dp)) {
            listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("Delete", "0", "OK")).forEach { line ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    line.forEach { key -> Key(key, Modifier.weight(1f).keepsFocus(focus, key), 56.dp) { press(key) } }
                }
            }
        } else Column(Modifier.width(340.dp), Arrangement.spacedBy(14.dp)) {
            Field(typed, { typed = it; onChange() }, "Password", Modifier.fillMaxWidth().keepsFocus(focus, "password"), secret = true, onDone = { if (typed.isNotEmpty()) onDone(typed) })
            Action("Continue", main = true) { if (typed.isNotEmpty()) onDone(typed) }
        }
    }
}

@Composable
fun Account(app: MuseTvApp, chooseProfile: () -> Unit) {
    val session = app.connection.session.value ?: return
    val focus = rememberFocusMemory()
    var sure by remember { mutableStateOf(false) }
    BackHandler(enabled = sure) { sure = false; focus.wanted = "out" }
    LaunchedEffect(Unit) { focus.start("switch") }
    Row(Modifier.fillMaxSize().padding(start = Edge, end = Edge, top = 92.dp), Arrangement.spacedBy(64.dp), Alignment.CenterVertically) {
        Column(Modifier.weight(1f), Arrangement.spacedBy(10.dp)) {
            Text(session.user.username, style = Type.Display)
            Text("Connected to ${session.serverName}, ${app.connection.activeRoute.said()}.", style = Type.Body)
            Text("Subtitle style, skipping and languages follow your playback settings in Muse on the web.", style = Type.Small)
            Text("Muse 360 for TV ${BuildConfig.VERSION_NAME}", Modifier.padding(top = 10.dp), style = Type.Small)
        }
        Column(Modifier.width(360.dp), Arrangement.spacedBy(12.dp)) {
            if (sure) {
                Text("Sign this TV out? You will need a new code to sign in again.", style = Type.Body)
                Action("Stay signed in", Modifier.keepsFocus(focus, "stay")) { sure = false; focus.wanted = "out" }
                Action("Sign out") { app.signOut() }
            } else {
                Action("Switch profile", Modifier.keepsFocus(focus, "switch"), onClick = chooseProfile)
                Action("Sign out", Modifier.keepsFocus(focus, "out")) { sure = true; focus.wanted = "stay" }
            }
        }
    }
}

private fun com.muse360.app.model.ConnectionRoute.said() = when (this) {
    com.muse360.app.model.ConnectionRoute.LAN -> "on your home network"
    com.muse360.app.model.ConnectionRoute.WAN -> "over the internet"
    else -> "at the address you entered"
}
