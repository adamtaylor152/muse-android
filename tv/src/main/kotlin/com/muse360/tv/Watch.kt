package com.muse360.tv

import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.media3.common.util.UnstableApi
import com.muse360.app.ui.Muse360Colors
import com.muse360.player.MusePlayer
import com.muse360.player.Phase
import com.muse360.player.PlayerState
import com.muse360.player.Prompt
import com.muse360.player.ScrubPicture
import com.muse360.player.VideoSurface
import com.muse360.player.clock
import com.muse360.player.label
import com.muse360.player.promptAt
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class Over { Nothing, Controls, Tracks, Quality, Chapters }

/** The film, and what the remote does to it. Nothing here needs more than the ring, OK and Back. */
@OptIn(UnstableApi::class)
@Composable
fun Watch(app: MuseTvApp, what: Screen.Watch, onClose: () -> Unit) {
    val context = LocalContext.current
    val player = remember { MusePlayer(context, app.api) }
    val state by player.state.collectAsState()
    val position by player.position.collectAsState()
    var over by remember { mutableStateOf(Over.Nothing) }
    var touched by remember { mutableIntStateOf(0) } // every key press: the controls stay while there are any
    var upNextRefused by remember(state.plan?.fileId) { mutableStateOf(false) }
    var nudge by remember { mutableStateOf<Nudge?>(null) }
    val focus = rememberFocusMemory()
    val close by rememberUpdatedState(onClose)

    DisposableEffect(Unit) {
        player.play(what.titleId, what.episodeId, what.fromStart)
        onDispose {
            val told = player.release()
            // Where this stopped is on the page underneath: fetch that once the server knows.
            MainScope().launch { told?.join(); app.refresh() }
        }
    }
    // Leaving for another app gives the decoder and the converter back; the place is kept.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { close() }
    LaunchedEffect(state.phase) { if (state.phase == Phase.Finished) close() }

    val prompt = state.promptAt(position, upNextRefused)
    fun show(new: Over) {
        over = new
        focus.wanted = when (new) { Over.Nothing -> "film"; Over.Controls -> "scrubber"; else -> null }
    }
    LaunchedEffect(Unit) { show(Over.Nothing) }
    LaunchedEffect(prompt != null, over) { focus.wanted = if (over != Over.Nothing) return@LaunchedEffect else if (prompt != null) "prompt" else "film" }
    LaunchedEffect(over, touched, state.isPlaying) {
        if (over == Over.Controls && state.isPlaying) {
            delay(5_000)
            show(Over.Nothing)
        }
    }
    LaunchedEffect(nudge) { if (nudge != null) { delay(900); nudge = null } }
    BackHandler {
        when {
            over == Over.Controls -> show(Over.Nothing)
            over != Over.Nothing -> show(Over.Controls)
            prompt is Prompt.UpNext -> upNextRefused = true
            else -> onClose()
        }
    }

    fun jump(seconds: Int) {
        player.seekTo(player.position.value + seconds * 1_000L)
        nudge = Nudge((nudge?.seconds?.takeIf { it > 0 == seconds > 0 } ?: 0) + seconds)
    }
    /** What a key does before anything on the screen gets it. True when that was all. */
    fun key(event: KeyEvent): Boolean {
        val down = event.action == KeyEvent.ACTION_DOWN
        if (down) touched++
        if (state.phase == Phase.Failed) return false
        val prefs = state.preferences
        val act: (() -> Unit)? = when (event.keyCode) {
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_SPACE -> ({ if (event.repeatCount == 0) { player.togglePlay(); if (over == Over.Nothing) show(Over.Controls) } })
            KeyEvent.KEYCODE_MEDIA_PLAY -> ({ player.exo.play() })
            KeyEvent.KEYCODE_MEDIA_PAUSE -> ({ player.exo.pause(); if (over == Over.Nothing) show(Over.Controls) })
            KeyEvent.KEYCODE_MEDIA_STOP -> onClose
            KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> ({ jump(prefs.skipForwardSeconds) })
            KeyEvent.KEYCODE_MEDIA_REWIND -> ({ jump(-prefs.skipBackSeconds) })
            KeyEvent.KEYCODE_MEDIA_NEXT -> ({ if (event.repeatCount == 0) player.playNext() })
            KeyEvent.KEYCODE_MEDIA_PREVIOUS -> ({ player.seekTo(0) })
            KeyEvent.KEYCODE_CAPTIONS -> ({ show(Over.Tracks) })
            else -> if (over != Over.Nothing) null else when (event.keyCode) {
                // The next episode's card has two buttons side by side: then these go from one to the other.
                KeyEvent.KEYCODE_DPAD_LEFT -> if (prompt is Prompt.UpNext) null else ({ jump(-prefs.skipBackSeconds) })
                KeyEvent.KEYCODE_DPAD_RIGHT -> if (prompt is Prompt.UpNext) null else ({ jump(prefs.skipForwardSeconds) })
                KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_MENU -> ({ show(Over.Controls) })
                KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER ->
                    if (prompt != null) null else ({ if (event.repeatCount == 0) { player.togglePlay(); show(Over.Controls) } })
                else -> null
            }
        }
        if (act != null && down) act()
        return act != null
    }

    Box(Modifier.fillMaxSize().background(Color.Black).onPreviewKeyEvent { key(it.nativeKeyEvent) }) {
        VideoSurface(player, state, raised = over != Over.Nothing, Modifier.fillMaxSize())
        // Holds the focus while there is nothing to choose, so that keys come here.
        Box(Modifier.fillMaxSize().keepsFocus(focus, "film").focusable(over == Over.Nothing && prompt == null))
        if (state.phase == Phase.Loading) Box(Modifier.fillMaxSize().background(Color.Black))
        if (state.phase == Phase.Loading || (state.isBuffering && state.phase == Phase.Ready)) CircularProgressIndicator(Modifier.align(Alignment.Center), color = Muse360Colors.PrimaryText)
        nudge?.takeIf { over == Over.Nothing }?.let { Text(it.text, Modifier.align(if (it.seconds < 0) Alignment.CenterStart else Alignment.CenterEnd).padding(horizontal = 80.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xB3050509)).padding(16.dp, 10.dp), style = Type.Heading) }

        AnimatedVisibility(over == Over.Controls && state.phase == Phase.Ready, enter = fadeIn(), exit = fadeOut()) {
            Controls(player, state, position, focus, onTouched = { touched++ }, show = ::show)
        }
        if (state.phase == Phase.Ready) when (over) {
            Over.Tracks -> Tracks(player, state)
            Over.Quality -> QualityPanel(player, state) { show(Over.Controls) }
            Over.Chapters -> Panel("Chapters") {
                val now = state.markers.chapters.indexOfLast { position >= it.startMs }
                Options(state.markers.chapters.mapIndexed { i, it -> Option("$i", it.title ?: "Chapter ${i + 1}", i == now, clock(it.startMs)) { player.seekTo(it.startMs); show(Over.Nothing) } })
            }
            else -> Unit
        }
        if (over == Over.Nothing) when (prompt) {
            is Prompt.Skip -> Box(Modifier.align(Alignment.BottomEnd).padding(Edge)) { Action(prompt.label, Modifier.keepsFocus(focus, "prompt")) { player.skip(prompt) } }
            is Prompt.UpNext -> UpNext(prompt, state.isPlaying, focus, onStay = { upNextRefused = true }) { player.playNext() }
            null -> Unit
        }
        if (state.phase == Phase.Failed) {
            Box(Modifier.fillMaxSize().background(Muse360Colors.BgBase)) {
                Message(state.title.ifEmpty { "This can't be played" }, state.problem.orEmpty(), if (state.canRetry) "Try again" else "Go back") { if (state.canRetry) player.retry() else onClose() }
            }
        }
    }
}

private class Nudge(val seconds: Int) {
    val text get() = if (seconds < 0) "Back ${-seconds} s" else "Forward $seconds s"
}

@OptIn(UnstableApi::class)
@Composable
private fun Controls(player: MusePlayer, state: PlayerState, position: Long, focus: FocusMemory, onTouched: () -> Unit, show: (Over) -> Unit) {
    val scrim = Color(0xFF050509)
    val length = state.plan?.durationMs ?: 0
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to scrim.copy(alpha = 0.7f), 0.28f to Color.Transparent, 0.5f to Color.Transparent, 1f to scrim.copy(alpha = 0.96f)))) {
        Column(Modifier.padding(start = Edge, top = 34.dp).width(620.dp)) {
            Text(state.title, style = Type.Heading, maxLines = 1, overflow = TextOverflow.Ellipsis)
            state.episodeLine?.let { Text(it, style = Type.Body, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
        EndsAt(length - position, state.isPlaying, Modifier.align(Alignment.TopEnd).padding(end = Edge, top = 40.dp))
        Column(Modifier.align(Alignment.BottomStart).padding(horizontal = Edge).padding(bottom = 30.dp)) {
            Scrubber(state, position, length, focus, onTouched, onPress = player::togglePlay, onSeek = player::seekTo)
            Row(Modifier.padding(top = 14.dp), Arrangement.spacedBy(10.dp)) {
                Action(if (state.isPlaying) "Pause" else "Play") { player.togglePlay() }
                if (state.subtitles.isNotEmpty() || state.audioTracks.size > 1) Action("Audio and subtitles", Modifier.keepsFocus(focus, "tracks")) { show(Over.Tracks) }
                if (state.markers.chapters.size > 1) Action("Chapters") { show(Over.Chapters) }
                if (state.qualities.isNotEmpty()) Action("Quality") { show(Over.Quality) }
                Action("Start over") { player.seekTo(0) }
                if (state.plan?.next != null) Action("Next episode") { player.playNext() }
            }
        }
    }
}

@Composable
private fun EndsAt(left: Long, playing: Boolean, modifier: Modifier) {
    if (left <= 0) return
    val context = LocalContext.current
    // While it is paused the end moves away with the clock, so it is worked out only for a film that runs.
    val minute = (System.currentTimeMillis() + left) / 60_000
    Text(if (playing) "Ends at " + android.text.format.DateFormat.getTimeFormat(context).format(java.util.Date(minute * 60_000)) else "Paused", modifier, style = Type.Body)
}

/** The line of the film. Left and right look for a place; it goes there on OK, or when the remote rests. */
@Composable
private fun Scrubber(state: PlayerState, position: Long, length: Long, focus: FocusMemory, onTouched: () -> Unit, onPress: () -> Unit, onSeek: (Long) -> Unit) {
    var looking by remember { mutableStateOf<Long?>(null) }
    var focused by remember { mutableStateOf(false) }
    fun go() {
        looking?.let(onSeek)
        looking = null
    }
    LaunchedEffect(looking) { if (looking != null) { delay(900); go() } }
    val at = looking ?: position
    val part = if (length > 0) (at.toFloat() / length).coerceIn(0f, 1f) else 0f

    BoxWithConstraints(
        Modifier.fillMaxWidth().keepsFocus(focus, "scrubber")
            .onFocusChanged { focused = it.isFocused; if (!it.isFocused) go() }
            .semantics { contentDescription = "Position in the film"; stateDescription = clock(at) }
            .onKeyEvent {
                val event = it.nativeKeyEvent
                val step = when { event.repeatCount > 30 -> 60_000L; event.repeatCount > 8 -> 30_000L; else -> 10_000L }
                val way = when (event.keyCode) {
                    KeyEvent.KEYCODE_DPAD_LEFT -> -1
                    KeyEvent.KEYCODE_DPAD_RIGHT -> 1
                    KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> 0
                    else -> return@onKeyEvent false
                }
                if (event.action == KeyEvent.ACTION_DOWN) {
                    onTouched()
                    if (way != 0) looking = (at + way * step).coerceIn(0, (length - 1_000).coerceAtLeast(0))
                    else if (event.repeatCount == 0) if (looking != null) go() else onPress()
                }
                true
            }
            .focusable(),
    ) {
        val whole = maxWidth
        val along = whole * part
        Column {
            Box(Modifier.fillMaxWidth().height(126.dp), Alignment.BottomStart) {
                if (looking != null && state.previews.ready) {
                    val wide = 192.dp
                    Column(Modifier.offset(x = (along - wide / 2).coerceIn(0.dp, whole - wide)).width(wide), horizontalAlignment = Alignment.CenterHorizontally) {
                        ScrubPicture(state.previews, at, Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).border(2.dp, Muse360Colors.PrimaryText, RoundedCornerShape(8.dp)))
                    }
                }
            }
            Box(Modifier.fillMaxWidth().height(26.dp), Alignment.CenterStart) {
                val thick = if (focused) 8.dp else 5.dp
                Box(Modifier.fillMaxWidth().height(thick).clip(CircleShape).background(Color(0x47FFFFFF)))
                Box(Modifier.width(along).height(thick).clip(CircleShape).background(Muse360Colors.PrimaryText))
                if (length > 0) state.markers.chapters.drop(1).forEach {
                    Box(Modifier.offset(x = whole * (it.startMs.toFloat() / length).coerceIn(0f, 1f)).width(2.dp).height(thick).background(Muse360Colors.BgBase))
                }
                if (focused) Box(Modifier.offset(x = (along - 11.dp).coerceIn(0.dp, whole - 22.dp)).size(22.dp).clip(CircleShape).background(Muse360Colors.PrimaryText))
            }
            Row {
                Text(clock(at), style = Type.Label)
                state.markers.chapters.lastOrNull { at >= it.startMs }?.title?.let { Text("  ·  $it", style = Type.Label, color = Muse360Colors.SecondaryText, maxLines = 1) }
                Spacer(Modifier.weight(1f))
                Text("−" + clock(length - at), style = Type.Label)
            }
        }
    }
}

private class Option(val id: String, val text: String, val chosen: Boolean, val note: String? = null, val onPick: () -> Unit)

@Composable
private fun Panel(title: String, content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(0.35f to Color.Transparent, 0.7f to Color(0xE6050509)))) {
        Column(Modifier.align(Alignment.CenterEnd).width(400.dp).fillMaxHeight().background(Muse360Colors.Surface).padding(top = 34.dp, start = 22.dp, end = 34.dp)) {
            Text(title, Modifier.padding(start = 14.dp, bottom = 12.dp), style = Type.Heading)
            content()
        }
    }
}

/** A list to pick from. The focus starts on what is chosen now. A [Option] without an id is a heading. */
@Composable
private fun Options(options: List<Option>) {
    val focus = rememberFocusMemory()
    val start = options.indexOfFirst { it.chosen }.takeIf { it >= 0 } ?: options.indexOfFirst { it.id.isNotEmpty() }
    LaunchedEffect(Unit) { focus.start(options.getOrNull(start)?.id) }
    LazyColumn(state = androidx.compose.foundation.lazy.rememberLazyListState((start - 2).coerceAtLeast(0)), contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = Edge)) {
        items(options) { option ->
            if (option.id.isEmpty()) Text(option.text, Modifier.padding(start = 14.dp, top = 16.dp, bottom = 6.dp), style = Type.Small)
            else Press(option.onPick, Modifier.fillMaxWidth().keepsFocus(focus, option.id)) { focused ->
                val ink = if (focused) Muse360Colors.BgBase else Muse360Colors.PrimaryText
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(if (focused) Muse360Colors.PrimaryText else Color.Transparent).padding(14.dp, 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(9.dp).clip(CircleShape).background(if (option.chosen) (if (focused) ink else Muse360Colors.MoviesCyan) else Color.Transparent))
                    Text(option.text, Modifier.padding(start = 12.dp).weight(1f), style = Type.Label, color = ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    option.note?.let { Text(it, style = Type.Small, color = if (focused) ink else Muse360Colors.SecondaryText) }
                }
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun Tracks(player: MusePlayer, state: PlayerState) = Panel("Audio and subtitles") {
    val options = buildList {
        if (state.audioTracks.size > 1) {
            add(Option("", "Audio", false) {})
            state.audioTracks.forEach { add(Option("audio ${it.index}", it.label(), it.index == state.audioIndex) { player.chooseAudio(it) }) }
        }
        add(Option("", "Subtitles", false) {})
        add(Option("off", "Off", state.subtitleId == null) { player.chooseSubtitle(null) })
        state.subtitles.forEach { add(Option("sub ${it.id}", it.label(), it.id == state.subtitleId) { player.chooseSubtitle(it) }) }
    }
    Options(options)
}

@OptIn(UnstableApi::class)
@Composable
private fun QualityPanel(player: MusePlayer, state: PlayerState, onDone: () -> Unit) = Panel("Quality") {
    fun pick(kbps: Int?) { player.chooseQuality(kbps); onDone() }
    Options(
        listOf(Option("own", "Original", state.maxKbps == null, state.plan?.decision?.bitrateKbps?.let { "%.1f Mbps".format(it / 1000f) }) { pick(null) }) +
            state.qualities.map { Option("${it.kbps}", it.label, state.maxKbps == it.kbps) { pick(it.kbps) } },
    )
}

@Composable
private fun BoxScope.UpNext(prompt: Prompt.UpNext, playing: Boolean, focus: FocusMemory, onStay: () -> Unit, onNext: () -> Unit) {
    var left by remember(prompt.next.episodeId) { mutableIntStateOf(10) }
    LaunchedEffect(prompt.counts, playing, prompt.next.episodeId) {
        while (prompt.counts && playing) {
            delay(1_000)
            if (--left <= 0) return@LaunchedEffect onNext()
        }
    }
    Column(
        Modifier.align(Alignment.BottomEnd).padding(Edge).width(430.dp).clip(RoundedCornerShape(16.dp)).background(Color(0xF20C0C14)).padding(20.dp),
        Arrangement.spacedBy(4.dp),
    ) {
        Text(if (prompt.counts) "Next episode in $left" else "Next episode", style = Type.Small)
        Text("S${prompt.next.season} E${prompt.next.episode}" + prompt.next.title?.let { "  ·  $it" }.orEmpty(), style = Type.Label, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Row(Modifier.padding(top = 12.dp), Arrangement.spacedBy(10.dp)) {
            Action("Play now", Modifier.keepsFocus(focus, "prompt"), main = true, onClick = onNext)
            Action("Watch credits", onClick = onStay)
        }
    }
}
