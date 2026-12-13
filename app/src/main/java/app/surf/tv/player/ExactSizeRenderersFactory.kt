package app.surf.tv.player

import android.content.Context
import android.os.Handler
import androidx.annotation.OptIn
import androidx.media3.common.Format
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DecoderReuseEvaluation
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.Renderer
import androidx.media3.exoplayer.mediacodec.MediaCodecInfo
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.video.MediaCodecVideoRenderer
import androidx.media3.exoplayer.video.VideoRendererEventListener

/**
 * Renderers whose video decoder always matches the picture size it decodes.
 *
 * The MediaTek decoder of the Google TV Streamer shows SD interlaced video (720x480, 544x480)
 * as a green, garbled picture, or no picture at all, whenever its output buffers are larger than
 * the picture. ExoPlayer makes them larger in two ways: it configures the decoder for 1920x1080
 * when a playlist does not declare RESOLUTION, and it keeps the decoder of the previous channel
 * when zapping, so a channel tuned after an HD one decodes into the HD buffers. Here the decoder
 * is configured at the picture's own size and re-created whenever that size changes.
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
        val sizeKnown = format.width != Format.NO_VALUE && format.height != Format.NO_VALUE
        return if (sizeKnown) CodecMaxValues(format.width, format.height, values.inputSize) else values
    }

    override fun canReuseCodec(
        codecInfo: MediaCodecInfo,
        oldFormat: Format,
        newFormat: Format,
    ): DecoderReuseEvaluation {
        val evaluation = super.canReuseCodec(codecInfo, oldFormat, newFormat)
        val sizeChanged = !sameSize(oldFormat, newFormat)
        return if (sizeChanged && evaluation.result != DecoderReuseEvaluation.REUSE_RESULT_NO) {
            DecoderReuseEvaluation(
                codecInfo.name,
                oldFormat,
                newFormat,
                DecoderReuseEvaluation.REUSE_RESULT_NO,
                DecoderReuseEvaluation.DISCARD_REASON_VIDEO_RESOLUTION_CHANGED,
            )
        } else {
            evaluation
        }
    }
}

/** True when both formats have the same picture size, which a decoder can be kept for. */
internal fun sameSize(old: Format, new: Format): Boolean =
    old.width == new.width && old.height == new.height
