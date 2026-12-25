package com.muse360.tv

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.muse360.app.playback.Card
import com.muse360.app.playback.Library
import com.muse360.app.ui.Muse360Colors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

/** The titles of a library fetched so far. */
private class Shelves {
    val items = mutableStateListOf<Card>()
    var next: String? = null
    var complete = false
}

private val sorts = listOf("title" to "By title", "added" to "Newest here", "year" to "Newest made")

@Composable
fun LibraryPage(app: MuseTvApp, library: Library, open: (Screen) -> Unit) {
    var sort by rememberSaveable { mutableStateOf("title") }
    val shelves = remember(library.id, sort) { app.seen.getOrPut("library ${library.id} $sort") { Shelves() } as Shelves }
    var reached by remember(shelves) { mutableIntStateOf(0) }
    var problem by remember(shelves) { mutableStateOf<String?>(null) }
    val focus = rememberFocusMemory()
    var shown by remember { mutableStateOf<Card?>(null) }

    LaunchedEffect(shelves, reached >= shelves.items.size - 15, problem) {
        while (!shelves.complete && problem == null && reached >= shelves.items.size - 15) {
            try {
                val page = app.api.titles(library.id, sort, shelves.next)
                shelves.items += page.items.filter { new -> shelves.items.none { it.id == new.id } }
                shelves.next = page.next
                shelves.complete = page.next == null
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                problem = e.say()
            }
        }
    }
    val first = shelves.items.firstOrNull()
    LaunchedEffect(first == null) { if (first != null) focus.start(first.id) }
    problem?.takeIf { first == null }?.let { return Message("That did not work", it, "Try again") { problem = null } }

    Row(Modifier.fillMaxSize().padding(top = 92.dp)) {
        Column(Modifier.width(276.dp).padding(start = Edge, end = 20.dp)) {
            Text(library.name, style = Type.Heading)
            Text(if (library.titles == 1) "1 title" else "${library.titles} titles", style = Type.Small)
            Column(Modifier.padding(top = 18.dp, bottom = 22.dp)) {
                sorts.forEach { (id, name) ->
                    Choice(name, sort == id) {
                        sort = id
                        focus.key = null // the new order starts at its top
                    }
                }
            }
            shown?.let {
                Text(it.title, style = Type.Label, maxLines = 3, overflow = TextOverflow.Ellipsis)
                Text(it.facts(), style = Type.Small)
            }
        }
        if (shelves.complete && first == null) Message("Nothing here yet", "This library has no titles that can be played.")
        else Posters(shelves.items, 5, focus, onFocus = { i, card -> shown = card; reached = maxOf(reached, i) }) { open(Screen.TitlePage(it.id)) }
    }
}

@Composable
private fun Posters(cards: List<Card>, columns: Int, focus: FocusMemory, onFocus: (Int, Card) -> Unit = { _, _ -> }, onPress: (Card) -> Unit) {
    LazyVerticalGrid(
        GridCells.Fixed(columns), Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 6.dp, end = Edge, top = 6.dp, bottom = Edge),
        horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        itemsIndexed(cards, key = { _, it -> it.id }) { i, card ->
            Press({ onPress(card) }, Modifier.keepsFocus(focus, card.id).onFocusChanged { if (it.hasFocus) onFocus(i, card) }) { focused ->
                val shape = RoundedCornerShape(8.dp)
                Box(Modifier.fillMaxWidth().aspectRatio(2f / 3).clip(shape).then(if (focused) Modifier.border(3.dp, Muse360Colors.PrimaryText, shape) else Modifier)) {
                    Art(card.images.poster, card.title, 124.dp, Modifier.fillMaxSize())
                    card.progress?.fraction?.takeIf { card.progress?.watched != true }?.let { ProgressLine(it, Modifier.align(Alignment.BottomStart).padding(8.dp).fillMaxWidth()) }
                    if (card.progress?.watched == true) Text(
                        "Watched", Modifier.align(Alignment.BottomStart).padding(6.dp).clip(RoundedCornerShape(5.dp)).background(Color(0xCC050509)).padding(horizontal = 7.dp, vertical = 2.dp),
                        style = Type.Small,
                    )
                }
            }
        }
    }
}

@Composable
fun Search(app: MuseTvApp, open: (Screen) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    var found by remember { mutableStateOf<List<Card>?>(null) }
    var problem by remember { mutableStateOf<String?>(null) }
    val keys = rememberFocusMemory()
    LaunchedEffect(Unit) { keys.start("key a") }
    LaunchedEffect(text) {
        problem = null
        if (text.isBlank()) { found = null; return@LaunchedEffect }
        if (found != null) delay(300)
        try {
            found = app.api.search(text)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            problem = e.say()
        }
    }
    Row(Modifier.fillMaxSize().padding(top = 92.dp)) {
        Column(Modifier.width(356.dp).padding(start = Edge, end = 28.dp)) {
            Field(text, { text = it }, "Film, show or episode", Modifier.fillMaxWidth())
            Column(Modifier.padding(top = 14.dp), Arrangement.spacedBy(6.dp)) {
                ("abcdefghijklmnopqrstuvwxyz0123456789".chunked(6)).forEach { line ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        line.forEach { c -> Key("$c", Modifier.weight(1f).keepsFocus(keys, "key $c")) { text += c } }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Key("Space", Modifier.weight(1f)) { if (text.isNotEmpty()) text += " " }
                    Key("Delete", Modifier.weight(1f)) { text = text.dropLast(1) }
                    Key("Clear", Modifier.weight(1f)) { text = "" }
                }
            }
        }
        val cards = found
        when {
            problem != null -> Message("That did not work", problem!!)
            cards == null -> Unit
            cards.isEmpty() -> Message("Nothing found", "No film or show in your libraries matches \"$text\".")
            else -> Posters(cards, 4, keys) { open(Screen.TitlePage(it.id)) }
        }
    }
}

@Composable
fun Key(text: String, modifier: Modifier = Modifier, height: Dp = 42.dp, onClick: () -> Unit) {
    Press(onClick, modifier) { focused ->
        Box(
            Modifier.fillMaxWidth().height(height).clip(RoundedCornerShape(8.dp)).background(if (focused) Muse360Colors.PrimaryText else Color(0x14FFFFFF)),
            Alignment.Center,
        ) { Text(text, style = Type.Label, color = if (focused) Muse360Colors.BgBase else Muse360Colors.PrimaryText, maxLines = 1) }
    }
}

/** A line of text. Passing over it does nothing; pressing it brings up the TV's own keyboard. */
@Composable
fun Field(
    value: String,
    onChange: (String) -> Unit,
    hint: String,
    modifier: Modifier = Modifier,
    secret: Boolean = false,
    onDone: () -> Unit = {},
) {
    val focus = rememberFocusMemory()
    var typing by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(12.dp)
    val style = Type.Label.copy(fontWeight = FontWeight.Normal)
    fun frame(focused: Boolean) = Modifier.fillMaxWidth().clip(shape).background(Color(0x14FFFFFF))
        .border(2.dp, if (focused) Muse360Colors.PrimaryText else Muse360Colors.Stroke, shape).padding(horizontal = 16.dp, vertical = 11.dp)
    fun stop() {
        typing = false
        focus.wanted = "line"
    }
    Box(modifier) {
        if (typing) {
            val keyboard = LocalSoftwareKeyboardController.current
            var line by remember { mutableStateOf(TextFieldValue(value, TextRange(value.length))) }
            var entered by remember { mutableStateOf(false) }
            BasicTextField(
                line, { line = it; onChange(it.text) },
                Modifier.keepsFocus(focus, "typing").onFocusChanged {
                    if (it.isFocused) { entered = true; keyboard?.show() } else if (entered) typing = false
                }.then(frame(true)),
                singleLine = true,
                textStyle = style,
                cursorBrush = SolidColor(Muse360Colors.PrimaryText),
                visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
                keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, keyboardType = if (secret) KeyboardType.Password else KeyboardType.Uri, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { keyboard?.hide(); stop(); onDone() }),
            )
        } else Press({ typing = true; focus.wanted = "typing" }, Modifier.fillMaxWidth().keepsFocus(focus, "line")) { focused ->
            Text(
                when { value.isEmpty() -> hint; secret -> "•".repeat(value.length); else -> value },
                frame(focused), style = style, color = if (value.isEmpty()) Muse360Colors.SecondaryText else Muse360Colors.PrimaryText, maxLines = 1,
            )
        }
    }
}
