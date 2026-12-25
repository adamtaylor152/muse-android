package com.muse360.tv

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.muse360.app.playback.Card
import com.muse360.app.playback.HomeRow
import com.muse360.app.playback.Library
import com.muse360.app.playback.Progress
import com.muse360.app.ui.MuseLogoMark
import com.muse360.app.ui.Muse360Colors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val HOME = "home"
private const val SEARCH = "search"
private const val ACCOUNT = "account"

/** Home, the libraries, search and the account, with their names across the top. */
@Composable
fun Tabs(app: MuseTvApp, open: (Screen) -> Unit, chooseProfile: () -> Unit) {
    val session by app.connection.session.collectAsState()
    val libraries = (app.load("libraries") { app.api.libraries() } as? Load.Got)?.value.orEmpty()
    var tab by rememberSaveable { mutableStateOf(HOME) }
    val kept = rememberSaveableStateHolder()
    BackHandler(enabled = tab != HOME) { tab = HOME }

    Box(Modifier.fillMaxSize()) {
        key(tab) {
            kept.SaveableStateProvider(tab) {
                when (tab) {
                    HOME -> Home(app, open)
                    SEARCH -> Search(app, open)
                    ACCOUNT -> Account(app, chooseProfile)
                    else -> libraries.firstOrNull { it.id == tab }?.let { LibraryPage(app, it, open) }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(start = Edge, end = Edge, top = 22.dp), verticalAlignment = Alignment.CenterVertically) {
            MuseLogoMark(34.dp)
            Spacer(Modifier.width(18.dp))
            LazyRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                val tabs = listOf(HOME to "Home") + libraries.map(Library::toTab) + (SEARCH to "Search")
                itemsIndexed(tabs, key = { _, it -> it.first }) { _, (id, name) -> Choice(name, tab == id) { tab = id } }
            }
            Choice(session?.user?.username ?: "Account", tab == ACCOUNT) { tab = ACCOUNT }
        }
    }
}

private fun Library.toTab() = id to name

/** Rows scroll themselves to the tile in focus, see [Shelf]; Compose must not pull them elsewhere at the same time. */
@OptIn(ExperimentalFoundationApi::class)
private object StayPut : BringIntoViewSpec {
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float) = 0f
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Home(app: MuseTvApp, open: (Screen) -> Unit) {
    Page(app.load(HOME) { app.api.home() }) { home ->
        val rows = home.rows.filter { it.items.isNotEmpty() }
        if (rows.isEmpty()) return@Page Message("Nothing to watch yet", "Films and shows appear here as soon as your Muse server has some.")
        val focus = rememberFocusMemory()
        LaunchedEffect(rows) { focus.start(tileKey(rows[0], rows[0].items[0]), rows.flatMap { row -> row.items.map { tileKey(row, it) } }) }
        var shown by remember { mutableStateOf<Card?>(null) }
        val card = shown ?: rows[0].items[0]
        // The big picture follows once the focus rests, not on every tile passed on the way.
        var behind by remember { mutableStateOf(card) }
        LaunchedEffect(card) { delay(180); behind = card }

        Crossfade(behind, animationSpec = tween(450), label = "stage") { Backdrop(it.images.backdrop, it.title) }
        Column(Modifier.fillMaxSize()) {
            Column(Modifier.height(262.dp).width(620.dp).padding(start = Edge, top = 88.dp, bottom = 18.dp), Arrangement.Bottom) {
                Text(card.title, style = Type.Display, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(card.facts(), Modifier.padding(top = 8.dp), style = Type.Body)
            }
            CompositionLocalProvider(LocalBringIntoViewSpec provides StayPut) {
                val list = rememberLazyListState()
                val scope = rememberCoroutineScope()
                LazyColumn(Modifier.fillMaxSize(), list, contentPadding = PaddingValues(bottom = 90.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                    itemsIndexed(rows, key = { _, row -> row.id }) { i, row ->
                        Shelf(row, focus, onFocus = { shown = it; scope.launch { list.animateScrollToItem(i) } }) { card, details ->
                            open(
                                if (!details && row.resumes) Screen.Watch(card.id, card.episode?.id)
                                else Screen.TitlePage(card.id),
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Rows whose titles were begun already: pressing one goes on watching. */
private val HomeRow.resumes get() = id == "continue" || id == "next-up"

private fun tileKey(row: HomeRow, card: Card) = "${row.id} ${card.id} ${card.episode?.id}"

fun Card.facts(): String = listOfNotNull(if (isSeries) "Show" else "Film", year?.toString(), rating).joinToString("  ·  ")

@Composable
private fun Shelf(row: HomeRow, focus: FocusMemory, onFocus: (Card) -> Unit, onPress: (Card, details: Boolean) -> Unit) {
    Column {
        Text(row.title, Modifier.padding(start = Edge, bottom = 10.dp), style = Type.Label)
        val list = rememberLazyListState()
        val scope = rememberCoroutineScope()
        LazyRow(state = list, contentPadding = PaddingValues(horizontal = Edge), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            itemsIndexed(row.items, key = { _, it -> tileKey(row, it) }) { i, card ->
                Slat(
                    card, row.resumes,
                    Modifier.keepsFocus(focus, tileKey(row, card)).onFocusChanged {
                        if (it.hasFocus) {
                            onFocus(card)
                            scope.launch { list.animateScrollToItem(i) }
                        }
                    },
                    onLongClick = { onPress(card, true) },
                    onClick = { onPress(card, false) },
                )
            }
        }
    }
}

/** A poster. Something begun opens like a ticket while it has the focus: what comes next, and how far in you are. */
@Composable
private fun Slat(card: Card, resumes: Boolean, modifier: Modifier, onLongClick: () -> Unit, onClick: () -> Unit) {
    val shape = RoundedCornerShape(10.dp)
    Press(onClick, modifier, onLongClick = onLongClick) { focused ->
        val width by animateDpAsState(if (focused && resumes) 268.dp else 112.dp, tween(220), label = "slat")
        Row(
            Modifier.width(width).height(168.dp).clip(shape).background(Muse360Colors.Elevated)
                .then(if (focused) Modifier.border(2.5.dp, Muse360Colors.PrimaryText, shape) else Modifier),
        ) {
            Box(Modifier.width(112.dp).fillMaxHeight()) {
                Art(card.images.poster, card.title, 112.dp, Modifier.fillMaxSize())
                if (!focused || !resumes) card.progress?.fraction?.let {
                    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.75f to Color.Transparent, 1f to Color(0xCC000000))))
                    ProgressLine(it, Modifier.align(Alignment.BottomStart).padding(8.dp).fillMaxWidth())
                }
            }
            if (width > 116.dp) Leaf(card)
        }
    }
}

@Composable
private fun Leaf(card: Card) {
    val colour = tint(card.isSeries)
    // Laid out at its final width from the start, so that the words do not wrap anew while it opens.
    Box(Modifier.fillMaxHeight().background(Brush.verticalGradient(listOf(colour.copy(alpha = 0.26f), colour.copy(alpha = 0.08f))))) {
        Column(Modifier.width(156.dp).fillMaxHeight().padding(14.dp), Arrangement.SpaceBetween) {
            Column {
                val episode = card.episode
                Text(
                    if (episode != null) "S${episode.season} E${episode.episode}" else if (card.isSeries) "Show" else "Film",
                    style = Type.Small, color = colour, fontWeight = FontWeight.SemiBold,
                )
                Text(
                    episode?.title ?: card.title,
                    style = Type.Label.copy(fontSize = 16.sp, lineHeight = 20.sp), maxLines = 3, overflow = TextOverflow.Ellipsis,
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                card.progress?.let { progress ->
                    progress.fraction?.let { ProgressLine(it, Modifier.fillMaxWidth(), colour) }
                    progress.left()?.let { Text(it, style = Type.Small) }
                }
                Text(if (card.progress?.fraction != null) "Resume" else "Play", style = Type.Label)
            }
        }
    }
}

fun Progress.left(): String? {
    val minutes = ((durationMs ?: return null) - positionMs) / 60_000
    if (fraction == null || minutes < 0) return null
    return when {
        minutes < 1 -> "Less than a minute left"
        minutes < 60 -> "$minutes min left"
        else -> "${minutes / 60} h ${minutes % 60} min left"
    }
}
