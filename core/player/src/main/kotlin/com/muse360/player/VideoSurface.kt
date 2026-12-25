package com.muse360.player

import android.graphics.Color
import android.view.ViewGroup
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.PlayerView
import coil3.compose.rememberAsyncImagePainter
import coil3.request.ImageRequest
import com.muse360.app.network.MuseConnection
import com.muse360.app.playback.PlaybackPreferences
import com.muse360.app.playback.ScrubPreviews

/** The picture and its subtitles, and nothing to press. [raised] lifts the subtitles above the controls. */
@UnstableApi
@Composable
fun VideoSurface(player: MusePlayer, state: PlayerState, raised: Boolean, modifier: Modifier = Modifier) {
    AndroidView(
        factory = {
            PlayerView(it).apply {
                useController = false
                isFocusable = false
                descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
                setShutterBackgroundColor(Color.BLACK)
                setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                this.player = player.exo
            }
        },
        update = { view ->
            view.keepScreenOn = state.isPlaying
            view.subtitleView?.apply {
                val look = state.preferences
                setApplyEmbeddedStyles(false)
                setStyle(look.captions())
                setFractionalTextSize(when (look.subtitleSize) { "small" -> 0.042f; "large" -> 0.07f; else -> 0.054f })
                setBottomPaddingFraction(if (raised) 0.32f else 0.07f)
            }
        },
        onRelease = { it.player = null },
        modifier = modifier,
    )
}

@UnstableApi
private fun PlaybackPreferences.captions() = CaptionStyleCompat(
    if (subtitleColor == "yellow") 0xFFFFE066.toInt() else Color.WHITE,
    if (subtitleBackground == "box") 0xCC000000.toInt() else Color.TRANSPARENT,
    Color.TRANSPARENT,
    if (subtitleBackground == "shadow") CaptionStyleCompat.EDGE_TYPE_DROP_SHADOW else CaptionStyleCompat.EDGE_TYPE_NONE,
    Color.BLACK,
    null,
)

/** The small picture of a moment in the film, cut from the server's sheet of them. Draws nothing when there is none. */
@Composable
fun ScrubPicture(previews: ScrubPreviews, positionMs: Long, modifier: Modifier = Modifier) {
    val tile = previews.tileAt(positionMs) ?: return
    val sheet = rememberAsyncImagePainter(
        ImageRequest.Builder(LocalContext.current).data(MuseConnection.url(tile.sheetUrl)).size(coil3.size.Size.ORIGINAL).build(),
    )
    Canvas(modifier.aspectRatio(previews.width.toFloat() / previews.height)) {
        val scale = size.width / previews.width
        clipRect {
            translate(-tile.x * scale, -tile.y * scale) {
                with(sheet) { draw(Size(previews.cols * previews.width * scale, previews.rows * previews.height * scale)) }
            }
        }
    }
}
