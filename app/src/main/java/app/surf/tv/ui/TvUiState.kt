package app.surf.tv.ui

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import app.surf.tv.data.model.Channel
import app.surf.tv.data.model.PlaybackStatus
import app.surf.tv.data.model.Playlist
import app.surf.tv.data.model.Program
import app.surf.tv.data.model.Reminder
import app.surf.tv.player.MediaTracks
import app.surf.tv.player.TrackOption
import app.surf.tv.ui.list.ChannelGroup
import app.surf.tv.ui.list.ChannelIndex

enum class Overlay { None, ChannelList, Guide, Menu, Switcher, Audio, Subtitles }

enum class Screen { Player, Playlists }

@Immutable
data class TvUiState(
    val ready: Boolean = false,
    val screen: Screen = Screen.Player,
    val playlists: List<Playlist> = emptyList(),
    val active: Playlist? = null,
    val index: ChannelIndex = ChannelIndex.Empty,
    val current: Channel? = null,
    val favorites: Set<String> = emptySet(),
    val recents: List<String> = emptyList(),
    val programs: Map<String, List<Program>> = emptyMap(),
    val playback: PlaybackStatus = PlaybackStatus.Idle,
    val overlay: Overlay = Overlay.None,
    val infoVisible: Boolean = false,
    val numberEntry: String = "",
    val message: String? = null,
    val busy: String? = null,
    val reminderIds: Set<String> = emptySet(),
    val alert: Reminder? = null,
    /** The category CH+/CH− runs through; back to All after a few quiet minutes. */
    val surfGroup: ChannelGroup = ChannelGroup.All,
    val now: Long = 0L,
    /** Channels of the active playlist hidden by the last offline check. */
    val offlineCount: Int = 0,
    val checking: Boolean = false,
    /** Audio and subtitle tracks of the channel playing now. */
    val tracks: MediaTracks = MediaTracks.None,
) {
    val channels: List<Channel> get() = index.channels

    fun programsFor(channel: Channel): List<Program> = programs[channel.epgKey].orEmpty()

    fun programAt(
        channel: Channel,
        time: Long,
    ): Program? = programsFor(channel).firstOrNull { time in it.start until it.end }

    fun nowOn(channel: Channel): Program? = programAt(channel, now)

    fun nextOn(channel: Channel): Program? {
        val current = nowOn(channel)
        val after = current?.end ?: now
        return programsFor(channel).firstOrNull { it.start >= after }
    }
}

/** Managing playlists from the Playlists screen. */
interface PlaylistActions {
    fun openPlaylists()
    fun closePlaylists()
    fun addPlaylist(name: String, url: String, epgUrl: String?)
    fun refreshPlaylist(playlistId: Long)
    fun deletePlaylist(playlistId: Long)
}

/** Picking the audio and subtitle tracks of the channel playing now. */
interface TrackActions {
    /** Switches the audio track of the channel playing now and remembers its language. */
    fun selectAudio(option: TrackOption)

    /** Shows [option] as subtitles, or turns them off when it is null; remembered for every channel. */
    fun selectSubtitles(option: TrackOption?)
}

/** Everything the screens can ask for; implemented by [TvViewModel]. */
interface TvActions : PlaylistActions, TrackActions {
    fun zap(delta: Int)
    /** Tunes [channel]; [group] is the category it was picked from, which zapping then stays in. */
    fun tune(channel: Channel, group: ChannelGroup? = null)

    /** Called on every remote press, to keep category surfing alive while someone is at the remote. */
    fun onRemoteKey()
    fun toggleHidden(group: String)
    fun recall()
    fun toggleFavorite(channel: Channel)
    fun toggleInfo()
    fun digit(value: Int)
    fun openOverlay(overlay: Overlay)
    fun closeOverlay()
    fun switchPlaylist(playlistId: Long)
    fun cyclePlaylist(delta: Int)
    fun toggleReminder(channel: Channel, program: Program)
    fun watchAlert()
    fun showMessage(text: String)
    fun showMessage(@StringRes text: Int)

    /** Checks every channel of the active playlist and hides the ones not answering; again to stop. */
    fun checkChannels()

    /** Returns true when the app should close. */
    fun back(): Boolean
}
