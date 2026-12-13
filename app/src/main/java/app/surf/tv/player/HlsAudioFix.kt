package app.surf.tv.player

import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.hls.playlist.DefaultHlsPlaylistParserFactory
import androidx.media3.exoplayer.hls.playlist.HlsMediaPlaylist
import androidx.media3.exoplayer.hls.playlist.HlsMultivariantPlaylist
import androidx.media3.exoplayer.hls.playlist.HlsPlaylist
import androidx.media3.exoplayer.hls.playlist.HlsPlaylistParserFactory
import androidx.media3.exoplayer.upstream.ParsingLoadable

/**
 * Many public HLS streams declare only their video codec (`CODECS="avc1.64001f"`) although the
 * segments carry AAC audio. ExoPlayer trusts the declaration and skips the audio, so the channel
 * plays silent. Dropping a video-only `CODECS` attribute makes ExoPlayer look at the stream itself.
 */
internal object HlsAudioFix {
    private val codecsAttribute = Regex(""",?CODECS="([^"]*)"""")
    private val audioCodecs = listOf("mp4a", "ac-3", "ec-3", "ac-4", "opus", "flac", "dts", "mha1", "mhm1", "vorbis")

    fun rewrite(playlist: String): String {
        if (!playlist.contains(STREAM_INF)) return playlist
        return playlist.lineSequence().joinToString("\n") { line ->
            if (line.startsWith(STREAM_INF) && declaresOnlyVideo(line)) {
                line.replaceFirst(codecsAttribute, "").replace(":,", ":")
            } else {
                line
            }
        }
    }

    private fun declaresOnlyVideo(line: String): Boolean {
        // A separate audio rendition is announced with AUDIO="group": then video-only is correct.
        if (line.contains("AUDIO=\"")) return false
        val codecs = codecsAttribute.find(line)?.groupValues?.get(1) ?: return false
        return codecs.split(',').map { it.trim().lowercase() }.none { codec ->
            audioCodecs.any(codec::startsWith)
        }
    }

    private const val STREAM_INF = "#EXT-X-STREAM-INF:"
}

/** The stock playlist parsers, fed playlists that went through [HlsAudioFix] first. */
@OptIn(UnstableApi::class)
internal class AudioFixPlaylistParserFactory : HlsPlaylistParserFactory {
    private val base = DefaultHlsPlaylistParserFactory()

    override fun createPlaylistParser(): ParsingLoadable.Parser<HlsPlaylist> = wrap(base.createPlaylistParser())

    override fun createPlaylistParser(
        multivariantPlaylist: HlsMultivariantPlaylist,
        previousMediaPlaylist: HlsMediaPlaylist?,
    ): ParsingLoadable.Parser<HlsPlaylist> =
        wrap(base.createPlaylistParser(multivariantPlaylist, previousMediaPlaylist))

    private fun wrap(parser: ParsingLoadable.Parser<HlsPlaylist>) = ParsingLoadable.Parser { uri, input ->
        val text = input.bufferedReader().readText()
        parser.parse(uri, HlsAudioFix.rewrite(text).byteInputStream())
    }
}
