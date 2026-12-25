package com.muse360.tv

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.muse360.app.playback.Episode
import com.muse360.app.playback.Title
import com.muse360.app.ui.Muse360Colors

@Composable
fun TitlePage(app: MuseTvApp, id: String, open: (Screen) -> Unit) {
    Page(app.load("title $id") { app.api.title(id) }) { title ->
        val focus = rememberFocusMemory()
        Backdrop(title.images.backdrop, title.title)
        Column(Modifier.fillMaxSize().padding(top = if (title.isSeries) 44.dp else 0.dp), if (title.isSeries) Arrangement.Top else Arrangement.Center) {
            Column(Modifier.width(600.dp).padding(start = Edge)) {
                Text(title.title, style = Type.Display, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(title.facts(), Modifier.padding(top = 8.dp), style = Type.Small)
                title.overview?.let {
                    Text(it, Modifier.padding(top = 12.dp).fillMaxWidth(), style = Type.Body, maxLines = if (title.isSeries) 3 else 7, overflow = TextOverflow.Ellipsis)
                }
                Actions(title, focus, open)
            }
            if (title.isSeries) Seasons(app, title, focus, open)
        }
    }
}

private fun Title.facts(): String = listOfNotNull(
    if (isSeries) "Show" else "Film", year?.toString(), rating, runtimeMinutes?.takeIf { it > 0 }?.let(::length), genres.take(3).joinToString(", ").ifEmpty { null },
).joinToString("  ·  ")

private fun length(minutes: Int) = if (minutes < 60) "$minutes min" else "${minutes / 60} h ${minutes % 60} min"

@Composable
private fun Actions(title: Title, focus: FocusMemory, open: (Screen) -> Unit) {
    val play = title.play
    if (play == null) {
        Text("Nothing of this can be played yet.", Modifier.padding(top = 16.dp), style = Type.Label)
        return
    }
    LaunchedEffect(Unit) { focus.start("play") }
    val where = play.episode?.let { " S${play.season} E$it" }.orEmpty()
    val begun = play.positionMs > 0
    title.progress?.takeIf { !title.isSeries && begun }?.let { progress ->
        progress.fraction?.let {
            Row(Modifier.padding(top = 16.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                ProgressLine(it, Modifier.width(220.dp), tint(false))
                progress.left()?.let { left -> Text(left, style = Type.Small) }
            }
        }
    }
    Row(Modifier.padding(top = 18.dp), Arrangement.spacedBy(12.dp)) {
        Action((if (begun) "Resume" else "Play") + where, Modifier.keepsFocus(focus, "play"), main = true) { open(Screen.Watch(title.id, play.episodeId)) }
        if (begun) Action("Start over", Modifier.keepsFocus(focus, "again")) { open(Screen.Watch(title.id, play.episodeId, fromStart = true)) }
    }
}

@Composable
private fun Seasons(app: MuseTvApp, title: Title, focus: FocusMemory, open: (Screen) -> Unit) {
    var number by rememberSaveable { mutableStateOf(title.play?.season ?: title.seasons.firstOrNull { it.playable > 0 }?.season ?: title.seasons.firstOrNull()?.season) }
    val season = number ?: return
    LazyRow(Modifier.padding(top = 16.dp), contentPadding = PaddingValues(horizontal = Edge - 14.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        items(title.seasons, key = { it.season }) { Choice(if (it.season == 0) "Specials" else "Season ${it.season}", it.season == season, Modifier.keepsFocus(focus, "season ${it.season}")) { number = it.season } }
    }
    Box(Modifier.fillMaxWidth().height(200.dp)) {
        Page(app.load("season ${title.id} $season") { app.api.season(title.id, season) }) { found ->
            val next = found.episodes.indexOfFirst { it.id == title.play?.episodeId }
            val list = rememberLazyListState(next.coerceAtLeast(0))
            LaunchedEffect(Unit) { if (title.play == null) focus.start(found.episodes.firstOrNull()?.id) }
            LazyRow(state = list, contentPadding = PaddingValues(horizontal = Edge, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                itemsIndexed(found.episodes, key = { _, it -> it.id }) { _, episode ->
                    Press({ open(Screen.EpisodePage(episode.id)) }, Modifier.keepsFocus(focus, episode.id)) { focused -> Still(episode, title.title, focused) }
                }
            }
        }
    }
}

@Composable
private fun Still(episode: Episode, show: String, focused: Boolean) {
    val shape = RoundedCornerShape(9.dp)
    Column(Modifier.width(204.dp).alpha(if (episode.playable || focused) 1f else 0.45f)) {
        Box(Modifier.fillMaxWidth().height(115.dp).clip(shape).then(if (focused) Modifier.border(3.dp, Muse360Colors.PrimaryText, shape) else Modifier)) {
            Art(episode.images.still, if (episode.images.still == null) "${episode.episode}" else show, 204.dp, Modifier.fillMaxSize())
            if (!episode.progress.watched) episode.progress.fraction?.let { ProgressLine(it, Modifier.align(Alignment.BottomStart).padding(8.dp).fillMaxWidth(), tint(true)) }
        }
        Text("${episode.episode}. ${episode.title ?: "Episode ${episode.episode}"}", Modifier.padding(top = 7.dp), style = Type.Small.copy(color = Muse360Colors.PrimaryText), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(episode.standing(), style = Type.Small, maxLines = 1)
    }
}

private fun Episode.standing(): String = when {
    !playable -> "Not available"
    progress.watched -> "Watched"
    else -> progress.left() ?: runtimeMinutes?.let(::length) ?: ""
}

@Composable
fun EpisodePage(app: MuseTvApp, id: String, open: (Screen) -> Unit, replace: (Screen) -> Unit) {
    Page(app.load("episode $id") { app.api.episode(id) }) { found ->
        val episode = found.episode
        val focus = rememberFocusMemory()
        LaunchedEffect(Unit) { focus.start(if (episode.playable) "play" else "next") }
        Backdrop(episode.images.still ?: found.title.images.backdrop, found.title.title)
        Column(Modifier.fillMaxSize().width(600.dp).padding(start = Edge), Arrangement.Center) {
            Text(found.title.title, style = Type.Label, color = tint(true))
            Text(episode.title ?: "Episode ${episode.episode}", Modifier.padding(top = 4.dp).width(560.dp), style = Type.Display, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                listOfNotNull("Season ${episode.season}, episode ${episode.episode}", episode.airDate?.take(4), episode.standing().ifEmpty { null }).joinToString("  ·  "),
                Modifier.padding(top = 8.dp), style = Type.Small,
            )
            episode.overview?.let { Text(it, Modifier.padding(top = 12.dp).width(560.dp), style = Type.Body, maxLines = 7, overflow = TextOverflow.Ellipsis) }
            Row(Modifier.padding(top = 18.dp), Arrangement.spacedBy(12.dp)) {
                val begun = episode.progress.positionMs > 0 && !episode.progress.watched
                if (episode.playable) {
                    Action(if (begun) "Resume" else "Play", Modifier.keepsFocus(focus, "play"), main = true) { open(Screen.Watch(found.title.id, id, fromStart = !begun)) }
                    if (begun) Action("Start over", Modifier.keepsFocus(focus, "again")) { open(Screen.Watch(found.title.id, id, fromStart = true)) }
                }
                found.next?.let { Action("Next: S${it.season} E${it.episode}", Modifier.keepsFocus(focus, "next")) { replace(Screen.EpisodePage(it.id)) } }
            }
        }
    }
}
