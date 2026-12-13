package app.surf.tv.player

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.util.Util
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import app.surf.tv.data.model.PlaybackStatus
import app.surf.tv.data.source.SourceOpener
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.OkHttpClient
import javax.inject.Inject

class TvPlayerFactory @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val client: OkHttpClient,
) {
    fun create(): TvPlayer = TvPlayer(context, client)
}

/** One ExoPlayer for live channels, reporting a simple tuning / playing / failed status. */
@OptIn(UnstableApi::class)
class TvPlayer(context: Context, client: OkHttpClient) {
    private val mutableStatus = MutableStateFlow<PlaybackStatus>(PlaybackStatus.Idle)
    val status: StateFlow<PlaybackStatus> = mutableStatus.asStateFlow()

    private val mutableTracks = MutableStateFlow(MediaTracks.None)

    /** Audio and subtitle tracks of the channel playing now. */
    val tracks: StateFlow<MediaTracks> = mutableTracks.asStateFlow()

    private var url: String? = null

    private val listener = object : Player.Listener {
        override fun onRenderedFirstFrame() {
            mutableStatus.value = PlaybackStatus.Playing
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            // Radio and other audio-only streams never render a frame.
            if (playbackState == Player.STATE_READY && !player.currentTracks.isTypeSelected(C.TRACK_TYPE_VIDEO)) {
                mutableStatus.value = PlaybackStatus.Playing
            }
        }

        override fun onTracksChanged(tracks: Tracks) {
            mutableTracks.value = MediaTracks.of(tracks)
        }

        override fun onPlayerError(error: PlaybackException) {
            if (error.errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW) {
                player.seekToDefaultPosition()
                player.prepare()
            } else {
                mutableStatus.value = PlaybackStatus.Failed(error.errorCodeName)
            }
        }
    }

    private val dataSource: DataSource.Factory =
        OkHttpDataSource.Factory(client).setUserAgent(SourceOpener.USER_AGENT)
    private val defaultSources = DefaultMediaSourceFactory(context).setDataSourceFactory(dataSource)
    private val hlsSources = HlsMediaSource.Factory(dataSource)
        .setPlaylistParserFactory(AudioFixPlaylistParserFactory())

    val player: ExoPlayer = ExoPlayer.Builder(
        context,
        // FFmpeg decoders step in for audio the TV cannot decode itself, such as the MP2 audio of
        // broadcast feeds, which the Google TV Streamer lacks. The TV's own decoders stay first.
        ExactSizeRenderersFactory(context)
            .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON)
            .setEnableDecoderFallback(true),
    )
        .setLoadControl(
            // Start showing a channel after one second of video instead of the default 2.5 s:
            // zapping speed matters more here than resilience on the very first segment.
            DefaultLoadControl.Builder()
                .setBufferDurationsMs(MIN_BUFFER_MS, MAX_BUFFER_MS, START_BUFFER_MS, REBUFFER_MS)
                .build(),
        )
        .setMediaSourceFactory(defaultSources)
        .build()
        .apply {
            playWhenReady = true
            addListener(listener)
        }

    fun play(streamUrl: String) {
        url = streamUrl
        mutableStatus.value = PlaybackStatus.Tuning
        mutableTracks.value = MediaTracks.None
        // A pick made on the last channel points at its tracks; the remembered languages carry over.
        updateParameters {
            clearOverridesOfType(C.TRACK_TYPE_AUDIO)
            clearOverridesOfType(C.TRACK_TYPE_TEXT)
        }
        val item = MediaItem.fromUri(streamUrl)
        val hls = Util.inferContentType(Uri.parse(streamUrl)) == C.CONTENT_TYPE_HLS
        player.setMediaSource(if (hls) hlsSources.createMediaSource(item) else defaultSources.createMediaSource(item))
        player.prepare()
    }

    /** Applies the languages remembered from earlier picks to every channel from now on. */
    fun applyPreferences(preferences: TrackPreferences) {
        updateParameters {
            preferences.audioLanguage?.let(::setPreferredAudioLanguage)
            when (val subtitles = preferences.subtitles) {
                null -> Unit
                TrackPreferences.Subtitles.Off -> setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                is TrackPreferences.Subtitles.On -> subtitlesOn(subtitles.language)
            }
        }
    }

    /** Plays [option] on this channel, and prefers its language on the next ones. */
    fun selectAudio(option: TrackOption) {
        val group = groupOf(option) ?: return
        updateParameters {
            setOverrideForType(TrackSelectionOverride(group, option.track))
            option.language?.let(::setPreferredAudioLanguage)
        }
    }

    /** Shows [option], or turns subtitles off when it is null. */
    fun selectSubtitles(option: TrackOption?) {
        if (option == null) {
            updateParameters {
                clearOverridesOfType(C.TRACK_TYPE_TEXT)
                setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
            }
            return
        }
        val group = groupOf(option) ?: return
        updateParameters {
            subtitlesOn(option.language)
            setOverrideForType(TrackSelectionOverride(group, option.track))
        }
    }

    private fun TrackSelectionParameters.Builder.subtitlesOn(language: String?) {
        setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
        setPreferredTextLanguage(language)
        // Closed captions often carry no language; with none asked for, any track will do.
        setSelectUndeterminedTextLanguage(language == null)
    }

    private fun groupOf(option: TrackOption) =
        player.currentTracks.groups.firstOrNull { it.mediaTrackGroup.id == option.groupId }?.mediaTrackGroup

    private inline fun updateParameters(change: TrackSelectionParameters.Builder.() -> Unit) {
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon().apply(change).build()
    }

    fun stop() {
        url = null
        player.stop()
        player.clearMediaItems()
        mutableStatus.value = PlaybackStatus.Idle
        mutableTracks.value = MediaTracks.None
    }

    /** Frees the connection while the app is in the background, keeping the channel to resume. */
    fun pause() {
        player.stop()
    }

    fun resume() {
        url?.let(::play)
    }

    fun release() {
        player.removeListener(listener)
        player.release()
    }

    private companion object {
        const val MIN_BUFFER_MS = 15_000
        const val MAX_BUFFER_MS = 50_000
        const val START_BUFFER_MS = 1_000
        const val REBUFFER_MS = 2_000
    }
}
