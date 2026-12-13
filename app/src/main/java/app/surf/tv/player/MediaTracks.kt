package app.surf.tv.player

import androidx.annotation.OptIn
import androidx.compose.runtime.Immutable
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi

/** One audio or subtitle track the viewer can pick. */
@Immutable
data class TrackOption(
    /** Media3's id of the track group, to find it again when the viewer picks this track. */
    val groupId: String,
    val track: Int,
    /** ISO 639 code as the stream declares it, or null when it does not say. */
    val language: String?,
    /** The stream's own name for the track, often just "spa a1"; used only when there is no language. */
    val label: String?,
    /** Short format name such as AAC, AC-3 or MP2; null when not known yet. */
    val codec: String?,
    val channels: Int,
    /** Closed captions carried inside the video (CEA-608/708) rather than a separate subtitle track. */
    val closedCaptions: Boolean,
    val forced: Boolean,
    val selected: Boolean,
)

/** The audio and subtitle choices of the channel playing now. */
@Immutable
data class MediaTracks(val audio: List<TrackOption> = emptyList(), val text: List<TrackOption> = emptyList()) {
    /** Worth a menu entry only when there is something to switch between. */
    val hasAudioChoice: Boolean get() = audio.size > 1
    val hasSubtitles: Boolean get() = text.isNotEmpty()

    val selectedAudio: TrackOption? get() = audio.firstOrNull { it.selected }
    val selectedText: TrackOption? get() = text.firstOrNull { it.selected }

    companion object {
        val None = MediaTracks()

        @OptIn(UnstableApi::class)
        fun of(tracks: Tracks): MediaTracks {
            val audio = mutableListOf<TrackOption>()
            val text = mutableListOf<TrackOption>()
            for (group in tracks.groups) {
                val target = when (group.type) {
                    C.TRACK_TYPE_AUDIO -> audio
                    C.TRACK_TYPE_TEXT -> text
                    else -> continue
                }
                for (index in 0 until group.length) {
                    val format = group.getTrackFormat(index)
                    // A format not known yet may still play; one the TV and FFmpeg both refuse never will.
                    if (format.sampleMimeType != null && !group.isTrackSupported(index, true)) continue
                    target += option(group.mediaTrackGroup.id, index, format, group.isTrackSelected(index))
                }
            }
            return MediaTracks(audio, text)
        }

        @OptIn(UnstableApi::class)
        private fun option(groupId: String, index: Int, format: Format, selected: Boolean): TrackOption {
            val mimeTypes = listOfNotNull(format.sampleMimeType, format.codecs?.let(MimeTypes::getMediaMimeType))
            return TrackOption(
                groupId = groupId,
                track = index,
                language = format.language?.takeUnless { it.isBlank() || it == C.LANGUAGE_UNDETERMINED },
                label = format.label?.takeUnless(String::isBlank),
                codec = mimeTypes.firstNotNullOfOrNull(::codecName),
                channels = format.channelCount.takeIf { it > 0 } ?: 0,
                closedCaptions = mimeTypes.any { it in captionMimeTypes } ||
                    format.codecs.orEmpty().contains("cea-", ignoreCase = true),
                forced = format.selectionFlags and C.SELECTION_FLAG_FORCED != 0,
                selected = selected,
            )
        }

        private val captionMimeTypes = setOf(MimeTypes.APPLICATION_CEA608, MimeTypes.APPLICATION_CEA708)

        internal fun codecName(mimeType: String): String? = when (mimeType) {
            MimeTypes.AUDIO_AAC -> "AAC"
            MimeTypes.AUDIO_AC3 -> "AC-3"
            MimeTypes.AUDIO_E_AC3 -> "E-AC-3"
            MimeTypes.AUDIO_E_AC3_JOC -> "Dolby Atmos"
            MimeTypes.AUDIO_AC4 -> "AC-4"
            MimeTypes.AUDIO_MPEG_L2 -> "MP2"
            MimeTypes.AUDIO_MPEG -> "MP3"
            MimeTypes.AUDIO_OPUS -> "Opus"
            MimeTypes.AUDIO_VORBIS -> "Vorbis"
            MimeTypes.AUDIO_FLAC -> "FLAC"
            MimeTypes.AUDIO_DTS, MimeTypes.AUDIO_DTS_EXPRESS, MimeTypes.AUDIO_DTS_HD -> "DTS"
            else -> null
        }
    }
}
