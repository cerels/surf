package app.surf.tv.ui.player

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import app.surf.tv.R
import app.surf.tv.data.model.Channel
import app.surf.tv.ui.Overlay
import app.surf.tv.ui.TvActions
import app.surf.tv.ui.TvUiState
import app.surf.tv.ui.guide.GuideState
import app.surf.tv.ui.list.ChannelGroup
import app.surf.tv.ui.list.ChannelListState
import app.surf.tv.ui.list.channelsIn
import app.surf.tv.ui.menu.MenuItem
import app.surf.tv.ui.menu.TrackKind
import app.surf.tv.ui.menu.menuItems
import app.surf.tv.ui.menu.selectedRow
import app.surf.tv.ui.menu.trackRows
import app.surf.tv.ui.remote.RemoteKey
import app.surf.tv.ui.remote.RemotePress

private const val PAGE = 8

@Stable
internal class CursorState {
    var index by mutableIntStateOf(0)

    fun move(delta: Int, size: Int) {
        if (size > 0) index = (index + delta).coerceIn(0, size - 1)
    }
}

/** Cursor state for every overlay, kept above them so remote handling stays in one place. */
@Stable
internal class OverlayStates {
    val list = ChannelListState()
    val guide = GuideState()
    val menu = CursorState()
    val switcher = CursorState()
    val tracks = CursorState()

    /** Whether the track picker was opened from the quick menu, which BACK then returns to. */
    var tracksFromMenu = false
}

/** Routes one remote press to the player or whichever overlay is open. 100% remote: no touch paths. */
internal class KeyDispatcher(
    private val actions: TvActions,
    private val ui: OverlayStates,
    private val exit: () -> Unit,
) {
    fun dispatch(press: RemotePress, state: TvUiState) {
        actions.onRemoteKey()
        when (state.overlay) {
            Overlay.None -> player(press, state)
            Overlay.ChannelList -> list(press, state)
            Overlay.Guide -> guide(press, state)
            Overlay.Menu -> menu(press, state)
            Overlay.Switcher -> switcher(press, state)
            Overlay.Audio -> tracks(press, state, TrackKind.Audio)
            Overlay.Subtitles -> tracks(press, state, TrackKind.Subtitles)
        }
    }

    private fun openList(state: TvUiState) {
        ui.list.open(state)
        actions.openOverlay(Overlay.ChannelList)
    }

    private fun openGuide(state: TvUiState) {
        ui.list.open(state) // makes sure the guide's group contains the current channel
        ui.guide.open(state.channelsIn(ui.list.group), state.current, state.now)
        actions.openOverlay(Overlay.Guide)
    }

    private fun openMenu() {
        ui.menu.index = 0
        actions.openOverlay(Overlay.Menu)
    }

    private fun openSwitcher(state: TvUiState) {
        ui.switcher.index = state.playlists.indexOfFirst { it.id == state.active?.id }.coerceAtLeast(0)
        actions.openOverlay(Overlay.Switcher)
    }

    private fun openTracks(state: TvUiState, kind: TrackKind, fromMenu: Boolean) {
        val tracks = state.tracks
        val available = if (kind == TrackKind.Audio) tracks.hasAudioChoice else tracks.hasSubtitles
        if (!available) {
            actions.showMessage(
                if (kind == TrackKind.Audio) R.string.msg_no_audio_choice else R.string.msg_no_subtitles,
            )
            return
        }
        ui.tracks.index = selectedRow(tracks, kind)
        ui.tracksFromMenu = fromMenu
        actions.openOverlay(if (kind == TrackKind.Audio) Overlay.Audio else Overlay.Subtitles)
    }

    private fun player(press: RemotePress, state: TvUiState) {
        val key = press.key
        when {
            key.isDigit -> actions.digit(key.digit)
            // Same direction as the channel list: down goes to the next number, up to the previous one.
            key in setOf(RemoteKey.Up, RemoteKey.ChannelUp, RemoteKey.PageUp) -> if (!press.repeat) actions.zap(-1)
            key in setOf(
                RemoteKey.Down,
                RemoteKey.ChannelDown,
                RemoteKey.PageDown,
            ) -> if (!press.repeat) actions.zap(1)
            key == RemoteKey.Ok -> when {
                press.long -> openMenu()
                state.alert != null -> actions.watchAlert()
                else -> openList(state)
            }
            key == RemoteKey.Back -> if (actions.back()) exit()
            else -> playerShortcut(key, state)
        }
    }

    private fun playerShortcut(key: RemoteKey, state: TvUiState) {
        when (key) {
            RemoteKey.Left -> openList(state)
            RemoteKey.Right, RemoteKey.Menu -> openMenu()
            RemoteKey.Guide, RemoteKey.Green -> openGuide(state)
            RemoteKey.Info -> actions.toggleInfo()
            RemoteKey.Last, RemoteKey.Blue -> actions.recall()
            RemoteKey.Red -> state.current?.let(actions::toggleFavorite)
            RemoteKey.Yellow -> openSwitcher(state)
            RemoteKey.NextPlaylist -> actions.cyclePlaylist(1)
            RemoteKey.PreviousPlaylist -> actions.cyclePlaylist(-1)
            RemoteKey.Audio -> openTracks(state, TrackKind.Audio, fromMenu = false)
            RemoteKey.Captions -> openTracks(state, TrackKind.Subtitles, fromMenu = false)
            else -> Unit
        }
    }

    private fun list(press: RemotePress, state: TvUiState) {
        val list = ui.list
        if (list.inGroups) {
            when (press.key) {
                RemoteKey.Up -> list.moveGroup(-1, state)
                RemoteKey.Down -> list.moveGroup(1, state)
                RemoteKey.Ok, RemoteKey.Right -> {
                    val onPlaylistEntry = list.groupCursor == 0 && press.key == RemoteKey.Ok
                    when {
                        onPlaylistEntry -> openSwitcher(state)
                        press.long -> toggleHidden(list.groupCursor, state)
                        else -> list.inGroups = false
                    }
                }
                RemoteKey.Back -> actions.closeOverlay()
                RemoteKey.Menu, RemoteKey.Red -> toggleHidden(list.groupCursor, state)
                else -> commonListKey(press.key, state)
            }
            return
        }
        val rows = state.channelsIn(list.group)
        val focused = rows.getOrNull(list.cursor)
        when (press.key) {
            RemoteKey.Up -> list.moveChannel(-1, rows.size)
            RemoteKey.Down -> list.moveChannel(1, rows.size)
            RemoteKey.ChannelUp, RemoteKey.PageUp -> list.moveChannel(-PAGE, rows.size)
            RemoteKey.ChannelDown, RemoteKey.PageDown -> list.moveChannel(PAGE, rows.size)
            RemoteKey.Left -> list.inGroups = true
            RemoteKey.Right, RemoteKey.Back -> actions.closeOverlay()
            RemoteKey.Ok -> when {
                focused == null -> list.inGroups = true
                press.long -> actions.toggleFavorite(focused)
                focused.key == state.current?.key -> actions.closeOverlay()
                else -> actions.tune(focused, list.group)
            }
            RemoteKey.Menu, RemoteKey.Red -> focused?.let(actions::toggleFavorite)
            else -> commonListKey(press.key, state)
        }
    }

    /** Hides or shows the playlist category under the groups cursor; the fixed groups stay. */
    private fun toggleHidden(groupCursor: Int, state: TvUiState) {
        val group = state.index.groups.getOrNull(groupCursor - 1)
        if (group is ChannelGroup.Named) {
            actions.toggleHidden(group.name)
        } else {
            actions.showMessage(R.string.msg_only_categories_hide)
        }
    }

    private fun commonListKey(key: RemoteKey, state: TvUiState) {
        when (key) {
            RemoteKey.Guide, RemoteKey.Green -> openGuide(state)
            RemoteKey.Yellow -> openSwitcher(state)
            RemoteKey.NextPlaylist -> actions.cyclePlaylist(1)
            RemoteKey.PreviousPlaylist -> actions.cyclePlaylist(-1)
            else -> Unit
        }
    }

    private fun guide(press: RemotePress, state: TvUiState) {
        val guide = ui.guide
        val rows = state.channelsIn(ui.list.group)
        when (press.key) {
            RemoteKey.Up -> guide.moveRow(-1, rows.size)
            RemoteKey.Down -> guide.moveRow(1, rows.size)
            RemoteKey.ChannelUp, RemoteKey.PageUp -> guide.moveRow(-PAGE, rows.size)
            RemoteKey.ChannelDown, RemoteKey.PageDown -> guide.moveRow(PAGE, rows.size)
            RemoteKey.Left -> guide.moveTime(forward = false, state, rows)
            RemoteKey.Right -> guide.moveTime(forward = true, state, rows)
            RemoteKey.Ok -> guideSelect(state, rows)
            RemoteKey.Back, RemoteKey.Guide, RemoteKey.Green -> actions.closeOverlay()
            RemoteKey.Red -> rows.getOrNull(guide.row)?.let(actions::toggleFavorite)
            RemoteKey.Yellow -> openSwitcher(state)
            else -> Unit
        }
    }

    private fun guideSelect(state: TvUiState, rows: List<Channel>) {
        val channel = rows.getOrNull(ui.guide.row) ?: return
        val program = ui.guide.selected(state, rows)
        when {
            program == null || program.isLive(state.now) -> {
                actions.closeOverlay()
                actions.tune(channel, ui.list.group)
            }
            program.start > state.now -> actions.toggleReminder(channel, program)
            else -> actions.showMessage(R.string.msg_already_aired)
        }
    }

    private fun menu(press: RemotePress, state: TvUiState) {
        val items = menuItems(state)
        when (press.key) {
            RemoteKey.Up -> ui.menu.move(-1, items.size)
            RemoteKey.Down -> ui.menu.move(1, items.size)
            RemoteKey.Back, RemoteKey.Left, RemoteKey.Menu -> actions.closeOverlay()
            RemoteKey.Ok -> items.getOrNull(ui.menu.index)?.let { runMenu(it, state) }
            else -> Unit
        }
    }

    private fun runMenu(item: MenuItem, state: TvUiState) {
        when (item) {
            MenuItem.Guide -> openGuide(state)
            MenuItem.Channels -> openList(state)
            MenuItem.Switcher -> openSwitcher(state)
            MenuItem.Audio -> openTracks(state, TrackKind.Audio, fromMenu = true)
            MenuItem.Subtitles -> openTracks(state, TrackKind.Subtitles, fromMenu = true)
            MenuItem.Favorite -> {
                actions.closeOverlay()
                state.current?.let(actions::toggleFavorite)
            }
            MenuItem.Last -> {
                actions.closeOverlay()
                actions.recall()
            }
            MenuItem.Playlists -> actions.openPlaylists()
            MenuItem.CheckChannels -> {
                actions.closeOverlay()
                actions.checkChannels()
            }
        }
    }

    private fun tracks(press: RemotePress, state: TvUiState, kind: TrackKind) {
        val rows = trackRows(state.tracks, kind)
        when (press.key) {
            RemoteKey.Up -> ui.tracks.move(-1, rows.size)
            RemoteKey.Down -> ui.tracks.move(1, rows.size)
            RemoteKey.Back, RemoteKey.Left -> closeTracks()
            RemoteKey.Menu -> actions.closeOverlay()
            RemoteKey.Ok -> {
                if (ui.tracks.index in rows.indices) {
                    val option = rows[ui.tracks.index]
                    if (kind == TrackKind.Audio) option?.let(actions::selectAudio) else actions.selectSubtitles(option)
                }
                actions.closeOverlay()
            }
            else -> Unit
        }
    }

    /** Back to the quick menu, cursor where it was, when the picker was opened from there. */
    private fun closeTracks() {
        if (ui.tracksFromMenu) actions.openOverlay(Overlay.Menu) else actions.closeOverlay()
    }

    private fun switcher(press: RemotePress, state: TvUiState) {
        val size = state.playlists.size + 1
        val key = press.key
        when {
            key == RemoteKey.Up -> ui.switcher.move(-1, size)
            key == RemoteKey.Down -> ui.switcher.move(1, size)
            key == RemoteKey.Back || key == RemoteKey.Yellow -> actions.closeOverlay()
            key == RemoteKey.Ok -> pickPlaylist(ui.switcher.index, state)
            key.isDigit && key.digit in 1..state.playlists.size -> pickPlaylist(key.digit - 1, state)
        }
    }

    private fun pickPlaylist(index: Int, state: TvUiState) {
        val playlist = state.playlists.getOrNull(index)
        if (playlist == null) actions.openPlaylists() else actions.switchPlaylist(playlist.id)
    }
}
