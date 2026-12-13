package app.surf.tv.ui.menu

import app.surf.tv.ui.TvUiState

/** Which list the track picker shows. */
internal enum class TrackKind { Audio, Subtitles }

internal enum class MenuItem { Channels, Guide, Audio, Subtitles, Switcher, Favorite, Last, CheckChannels, Playlists }

/** Audio and Subtitles only show up on channels that have something to choose. */
internal fun menuItems(state: TvUiState): List<MenuItem> = MenuItem.entries.filter { item ->
    when (item) {
        MenuItem.Audio -> state.tracks.hasAudioChoice
        MenuItem.Subtitles -> state.tracks.hasSubtitles
        else -> true
    }
}
