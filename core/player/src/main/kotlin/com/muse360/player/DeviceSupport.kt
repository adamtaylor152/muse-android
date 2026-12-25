package com.muse360.player

import android.content.Context
import android.hardware.display.DisplayManager
import android.media.MediaCodecInfo
import android.media.MediaCodecInfo.CodecProfileLevel
import android.media.MediaCodecList
import android.os.Build
import android.view.Display
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.audio.AudioCapabilities
import com.muse360.app.playback.AudioSupport
import com.muse360.app.playback.DeviceProfile
import com.muse360.app.playback.VideoSupport

/** What this device and the screen and speakers on it can really play, so that the server converts only what it must. */
@UnstableApi
object DeviceSupport {
    // What ExoPlayer opens by itself, by the names the server uses.
    private val CONTAINERS = listOf("mp4", "m4v", "mov", "mkv", "webm", "ts")

    private val VIDEO = mapOf(
        "video/avc" to "h264",
        "video/hevc" to "hevc",
        "video/av01" to "av1",
        "video/x-vnd.on2.vp9" to "vp9",
        "video/x-vnd.on2.vp8" to "vp8",
        "video/mpeg2" to "mpeg2video",
    )
    private val AUDIO = mapOf(
        "audio/mp4a-latm" to "aac",
        "audio/mpeg" to "mp3",
        "audio/opus" to "opus",
        "audio/vorbis" to "vorbis",
        "audio/flac" to "flac",
        "audio/ac3" to "ac3",
        "audio/eac3" to "eac3",
        "audio/vnd.dts" to "dts",
        "audio/true-hd" to "truehd",
        "audio/alac" to "alac",
    )

    /** Sound a receiver or television decodes itself, sent to it as it is. */
    private val PASSED_ON = mapOf(
        C.ENCODING_AC3 to "ac3",
        C.ENCODING_E_AC3 to "eac3",
        C.ENCODING_DTS to "dts",
        C.ENCODING_DOLBY_TRUEHD to "truehd",
    )
    private val SIZES = listOf(7680 to 4320, 4096 to 2160, 3840 to 2160, 2560 to 1440, 1920 to 1088, 1920 to 1080, 1280 to 720, 720 to 576)

    fun profile(context: Context): DeviceProfile {
        val decoders = MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos.filter { !it.isEncoder }
        val hdr = screenHdr(context)
        val video = VIDEO.mapNotNull { (mime, name) -> video(mime, name, decoders, hdr) }
        val decoded = AUDIO.mapNotNull { (mime, name) ->
            decoders.mapNotNull { runCatching { it.getCapabilitiesForType(mime) }.getOrNull()?.audioCapabilities?.maxInputChannelCount }
                .maxOrNull()?.let { AudioSupport(name, it) }
        }
        val output = AudioCapabilities.getCapabilities(context, AudioAttributes.DEFAULT, null)
        val passedOn = PASSED_ON.filterKeys(output::supportsEncoding).values.map { AudioSupport(it) }
        val plain = listOf("pcm_s16le", "pcm_s24le").map { AudioSupport(it) }
        return DeviceProfile(
            containers = CONTAINERS,
            video = video,
            audio = decoded.filter { d -> passedOn.none { it.codec == d.codec } } + passedOn + plain,
        )
    }

    private fun video(mime: String, name: String, decoders: List<MediaCodecInfo>, hdr: List<String>): VideoSupport? {
        val able = decoders.filter { info -> info.supportedTypes.any { it.equals(mime, ignoreCase = true) } }
        // A chip that decodes this keeps up. Without one, software manages a small picture on the processors in televisions.
        val chips = able.filter(::isHardware)
        val best = chips.ifEmpty { able }.mapNotNull { runCatching { it.getCapabilitiesForType(mime) }.getOrNull() }
        if (best.isEmpty()) return null
        val sizes = if (chips.isEmpty()) SIZES.filter { it.first <= 1280 } else SIZES
        val size = sizes.firstOrNull { (w, h) -> best.any { it.videoCapabilities?.isSizeSupported(w, h) == true } } ?: return null
        val deep = best.any { caps -> caps.profileLevels.any { it.profile in TEN_BIT[name].orEmpty() } }
        return VideoSupport(name, size.first, size.second, if (deep) 10 else 8, hdr.takeIf { deep && it.isNotEmpty() })
    }

    private val TEN_BIT = mapOf(
        "h264" to setOf(CodecProfileLevel.AVCProfileHigh10),
        "hevc" to setOf(CodecProfileLevel.HEVCProfileMain10, CodecProfileLevel.HEVCProfileMain10HDR10, CodecProfileLevel.HEVCProfileMain10HDR10Plus),
        "av1" to setOf(CodecProfileLevel.AV1ProfileMain10, CodecProfileLevel.AV1ProfileMain10HDR10, CodecProfileLevel.AV1ProfileMain10HDR10Plus),
        "vp9" to setOf(CodecProfileLevel.VP9Profile2, CodecProfileLevel.VP9Profile2HDR, CodecProfileLevel.VP9Profile2HDR10Plus),
    )

    private fun isHardware(info: MediaCodecInfo): Boolean =
        if (Build.VERSION.SDK_INT >= 29) info.isHardwareAccelerated
        else !info.name.startsWith("OMX.google.", ignoreCase = true) && !info.name.startsWith("c2.android.", ignoreCase = true)

    @Suppress("DEPRECATION") // the replacement answers for one display mode and needs Android 14
    private fun screenHdr(context: Context): List<String> {
        val screen = context.getSystemService(DisplayManager::class.java)?.getDisplay(Display.DEFAULT_DISPLAY) ?: return emptyList()
        return screen.hdrCapabilities?.supportedHdrTypes.orEmpty().toList().mapNotNull {
            when (it) {
                Display.HdrCapabilities.HDR_TYPE_HDR10 -> "hdr10"
                Display.HdrCapabilities.HDR_TYPE_HDR10_PLUS -> "hdr10plus"
                Display.HdrCapabilities.HDR_TYPE_HLG -> "hlg"
                Display.HdrCapabilities.HDR_TYPE_DOLBY_VISION -> "dv"
                else -> null
            }
        }
    }

    private fun IntArray?.orEmpty() = this ?: IntArray(0)
}
