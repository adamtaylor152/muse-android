package com.muse360.tv

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.muse360.app.network.Muse360ApiException
import com.muse360.app.network.MuseConnection
import com.muse360.app.ui.Muse360Colors

/** Kept clear on every side: many TVs cut off the edge of the picture. */
val Edge = 48.dp

object Type {
    val Display = TextStyle(fontSize = 44.sp, lineHeight = 46.sp, fontWeight = FontWeight.Bold, letterSpacing = (-1.2).sp, color = Muse360Colors.PrimaryText)
    val Heading = TextStyle(fontSize = 26.sp, lineHeight = 32.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.4).sp, color = Muse360Colors.PrimaryText)
    val Label = TextStyle(fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold, color = Muse360Colors.PrimaryText)
    val Body = TextStyle(fontSize = 16.sp, lineHeight = 23.sp, color = Color(0xFFD5D5DD))
    val Small = TextStyle(fontSize = 14.sp, lineHeight = 19.sp, color = Color(0xFFB4B4C0))
}

fun tint(series: Boolean) = if (series) Muse360Colors.TvIndigo else Muse360Colors.MoviesCyan

fun Exception.say(): String =
    if (this is Muse360ApiException) message.orEmpty() else "Muse can't be reached. Check that the server is on and this TV is connected."

/** Which thing on a page has the focus, kept while another page is on top so that Back lands on it again. */
class FocusMemory(key: String?) {
    var key: String? = key
    var wanted by mutableStateOf(key)

    /** Focus goes to [first] when there is nothing to go back to, or what there was is not in [among] any more. */
    fun start(first: String?, among: Collection<String>? = null) {
        if (key == null || (among != null && key !in among)) {
            key = first
            wanted = first
        }
    }
}

@Composable
fun rememberFocusMemory(): FocusMemory =
    rememberSaveable(saver = Saver({ it.key.orEmpty() }, { FocusMemory(it.ifEmpty { null }) })) { FocusMemory(null) }

@Composable
fun Modifier.keepsFocus(memory: FocusMemory, key: String): Modifier {
    val requester = remember { FocusRequester() }
    if (memory.wanted == key) {
        LaunchedEffect(Unit) {
            repeat(20) { // it may not be laid out in the first frames
                withFrameNanos { }
                if (runCatching { requester.requestFocus() }.getOrDefault(false)) {
                    memory.wanted = null
                    return@LaunchedEffect
                }
            }
            memory.wanted = null
        }
    }
    return focusRequester(requester).onFocusChanged { if (it.hasFocus) memory.key = key }
}

/** Anything that can be pressed. Its [content] shows the focus. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Press(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onLongClick: (() -> Unit)? = null,
    content: @Composable BoxScope.(focused: Boolean) -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    Box(
        modifier.combinedClickable(interactionSource = source, indication = null, enabled = enabled, onLongClick = onLongClick, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { content(focused) }
}

/** A button. The one [main] action of a page wears the brand's colours while it has the focus; the others turn white. */
@Composable
fun Action(text: String, modifier: Modifier = Modifier, main: Boolean = false, enabled: Boolean = true, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Press(onClick, modifier, enabled) { focused ->
        val fill: Brush = when {
            focused && main -> Muse360Colors.SpectrumBrush
            focused -> SolidColor(Muse360Colors.PrimaryText)
            else -> SolidColor(Color(0x1FFFFFFF))
        }
        Box(
            Modifier.clip(shape).background(fill)
                .then(if (main && !focused) Modifier.border(1.5.dp, Muse360Colors.SpectrumBrush, shape) else Modifier)
                .padding(horizontal = 24.dp, vertical = 12.dp),
        ) {
            Text(text, style = Type.Label, color = if (focused) Muse360Colors.BgBase else Muse360Colors.PrimaryText.copy(alpha = if (enabled) 1f else 0.4f), maxLines = 1)
        }
    }
}

/** A choice in a list or among tabs: quiet, a line under the chosen one, white while it has the focus. */
@Composable
fun Choice(text: String, chosen: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Press(onClick, modifier) { focused ->
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier.clip(RoundedCornerShape(10.dp)).background(if (focused) Muse360Colors.PrimaryText else Color.Transparent)
                    .padding(horizontal = 14.dp, vertical = 7.dp),
            ) {
                Text(
                    text, style = Type.Label, maxLines = 1,
                    color = if (focused) Muse360Colors.BgBase else if (chosen) Muse360Colors.PrimaryText else Muse360Colors.SecondaryText,
                )
            }
            Box(Modifier.padding(top = 3.dp).height(3.dp).widthIn(min = 22.dp, max = 22.dp).clip(RoundedCornerShape(2.dp)).background(if (chosen && !focused) Muse360Colors.PrimaryText else Color.Transparent))
        }
    }
}

/** Artwork, or for a title without any its name set large on a colour of its own. */
@Composable
fun Art(path: String?, title: String, width: Dp, modifier: Modifier = Modifier) {
    val pixels = with(androidx.compose.ui.platform.LocalDensity.current) { width.roundToPx() }
    Box(modifier.background(ownColour(title))) {
        if (path == null) {
            Text(
                title, Modifier.align(Alignment.BottomStart).padding(10.dp), maxLines = 4, overflow = TextOverflow.Ellipsis,
                style = Type.Label.copy(fontSize = if (width < 160.dp) 17.sp else 24.sp, lineHeight = if (width < 160.dp) 19.sp else 27.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp),
            )
        } else {
            AsyncImage(MuseConnection.image(path, pixels), title, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
    }
}

/** Between the brand's cyan and violet, always the same for the same title. */
fun ownColour(title: String): Brush {
    val hue = 195f + title.hashCode().mod(100)
    return Brush.linearGradient(listOf(Color.hsl(hue, 0.45f, 0.30f), Color.hsl(hue, 0.55f, 0.10f)))
}

/** The picture behind a page, darkened where words stand on it. */
@Composable
fun Backdrop(path: String?, title: String, strength: Float = 1f) {
    Box(Modifier.fillMaxSize()) {
        if (path != null) {
            AsyncImage(
                MuseConnection.image(path, 1200), null,
                Modifier.align(Alignment.TopEnd).fillMaxWidth(0.82f).fillMaxHeight(0.86f), contentScale = ContentScale.Crop, alignment = Alignment.TopCenter, alpha = strength,
            )
        } else Box(Modifier.align(Alignment.TopEnd).fillMaxWidth(0.82f).fillMaxHeight(0.86f).graphicsLayer { alpha = 0.7f * strength }.background(ownColour(title)))
        val base = Muse360Colors.BgBase
        Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(0.18f to base, 0.45f to base.copy(alpha = 0.72f), 0.85f to Color.Transparent)))
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to base.copy(alpha = 0.65f), 0.22f to Color.Transparent, 0.45f to base.copy(alpha = 0.25f), 0.86f to base)))
    }
}

@Composable
fun ProgressLine(fraction: Float, modifier: Modifier = Modifier, colour: Color = Muse360Colors.PrimaryText) {
    Box(modifier.height(4.dp).clip(RoundedCornerShape(2.dp)).background(Color(0x40FFFFFF))) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(fraction).background(colour))
    }
}

/** What stands where a page will be, or could not be. */
@Composable
fun <T> Page(load: Load<T>, content: @Composable (T) -> Unit) {
    when (load) {
        is Load.Got -> content(load.value)
        is Load.Failed -> Message("That did not work", load.message, "Try again", load.retry)
        Load.Waiting -> {
            val shown by animateFloatAsState(if (rememberLate()) 1f else 0f, label = "wait")
            Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator(Modifier.graphicsLayer { alpha = shown }, color = Muse360Colors.SecondaryText) }
        }
    }
}

/** False for the first moment, so that a quick answer does not flash a spinner. */
@Composable
private fun rememberLate(): Boolean {
    var late by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { kotlinx.coroutines.delay(400); late = true }
    return late
}

@Composable
fun Message(title: String, text: String, action: String? = null, onAction: () -> Unit = {}) {
    val focus = rememberFocusMemory()
    LaunchedEffect(Unit) { focus.start("action") }
    Box(Modifier.fillMaxSize(), Alignment.Center) {
        Column(Modifier.widthIn(max = 520.dp), Arrangement.spacedBy(12.dp)) {
            Text(title, style = Type.Heading)
            Text(text, style = Type.Body)
            if (action != null) Action(action, Modifier.padding(top = 8.dp).keepsFocus(focus, "action"), onClick = onAction)
        }
    }
}
