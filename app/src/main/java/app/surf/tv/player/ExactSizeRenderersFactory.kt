package app.surf.tv.player

import android.content.Context
import android.os.Handler
import androidx.annotation.OptIn
import androidx.media3.common.Format
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.Renderer
import androidx.media3.exoplayer.mediacodec.MediaCodecInfo
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.video.MediaCodecVideoRenderer
import androidx.media3.exoplayer.video.VideoRendererEventListener

/**
 * Renderers whose video decoder is configured at the stream's real size when the playlist does
 * not declare one.
 *
 * Many IPTV playlists list variants without RESOLUTION. Then ExoPlayer configures the decoder
 * for 1920x1080 to allow later size changes, and the MediaTek decoder of the Google TV Streamer
 * shows SD interlaced video (720x480) in such oversized buffers as a green, garbled picture.
 * A real size change later just re-creates the decoder.
 */
@OptIn(UnstableApi::class)
class ExactSizeRenderersFactory(context: Context) : DefaultRenderersFactory(context) {
    override fun buildVideoRenderers(
        context: Context,
        extensionRendererMode: Int,
        mediaCodecSelector: MediaCodecSelector,
        enableDecoderFallback: Boolean,
        eventHandler: Handler,
        eventListener: VideoRendererEventListener,
        allowedVideoJoiningTimeMs: Long,
        out: ArrayList<Renderer>,
    ) {
        super.buildVideoRenderers(
            context,
            extensionRendererMode,
            mediaCodecSelector,
            enableDecoderFallback,
            eventHandler,
            eventListener,
            allowedVideoJoiningTimeMs,
            out,
        )
        val index = out.indexOfFirst { it is MediaCodecVideoRenderer }
        if (index >= 0) {
            val builder = MediaCodecVideoRenderer.Builder(context)
                .setMediaCodecSelector(mediaCodecSelector)
                .setEnableDecoderFallback(enableDecoderFallback)
                .setEventHandler(eventHandler)
                .setEventListener(eventListener)
                .setAllowedJoiningTimeMs(allowedVideoJoiningTimeMs)
                .setMaxDroppedFramesToNotify(MAX_DROPPED_VIDEO_FRAME_COUNT_TO_NOTIFY)
            out[index] = ExactSizeVideoRenderer(builder)
        }
    }
}

@OptIn(UnstableApi::class)
private class ExactSizeVideoRenderer(builder: Builder) : MediaCodecVideoRenderer(builder) {
    override fun getCodecMaxValues(
        codecInfo: MediaCodecInfo,
        format: Format,
        streamFormats: Array<out Format>,
    ): CodecMaxValues {
        val values = super.getCodecMaxValues(codecInfo, format, streamFormats)
        val sizeUndeclared = streamFormats.any { it.width == Format.NO_VALUE || it.height == Format.NO_VALUE }
        val sizeKnown = format.width != Format.NO_VALUE && format.height != Format.NO_VALUE
        return if (sizeUndeclared && sizeKnown) {
            CodecMaxValues(format.width, format.height, values.inputSize)
        } else {
            values
        }
    }
}
