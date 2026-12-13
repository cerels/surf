package app.surf.tv.ui.player

import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.media3.common.Player
import app.surf.tv.ui.Overlay
import app.surf.tv.ui.TvActions
import app.surf.tv.ui.TvUiState
import app.surf.tv.ui.components.OverlayPanel
import app.surf.tv.ui.components.SlideFrom
import app.surf.tv.ui.components.heldWhileHidden
import app.surf.tv.ui.guide.GuideOverlay
import app.surf.tv.ui.list.ChannelListOverlay
import app.surf.tv.ui.menu.QuickMenu
import app.surf.tv.ui.menu.PlaylistSwitcher
import app.surf.tv.ui.menu.TrackKind
import app.surf.tv.ui.menu.TrackPicker
import app.surf.tv.ui.remote.RemoteKeyReader
import kotlinx.coroutines.delay

/**
 * The TV itself: full-screen video with every overlay on top. One focus target owns the remote,
 * so D-pad focus can never get lost between overlays.
 */
@Composable
internal fun PlayerScreen(state: TvUiState, player: Player, actions: TvActions, modifier: Modifier = Modifier) {
    val activity = LocalActivity.current
    val focus = remember { FocusRequester() }
    val overlays = remember { OverlayStates() }
    val reader = remember { RemoteKeyReader() }
    val dispatcher = remember(actions) { KeyDispatcher(actions, overlays) { activity?.finish() } }
    val latest by rememberUpdatedState(state)

    LaunchedEffect(Unit) { focus.requestFocus() }

    // Build the channel list once the picture is up, so the first press of OK opens it at once.
    var warmList by remember { mutableStateOf(false) }
    val hasChannels = state.channels.isNotEmpty()
    LaunchedEffect(hasChannels) {
        if (hasChannels) {
            delay(WARM_UP_DELAY_MS)
            warmList = true
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(focus)
            .focusable()
            .onPreviewKeyEvent { event ->
                reader.read(event)?.let { dispatcher.dispatch(it, latest) }
                reader.handles(event)
            },
    ) {
        VideoSurface(player, Modifier.fillMaxSize())
        PlaybackOverlay(state, Modifier.fillMaxSize())

        AnimatedVisibility(
            visible = state.infoVisible && state.overlay == Overlay.None && state.current != null,
            enter = slideInVertically { it / 3 } + fadeIn(),
            exit = slideOutVertically { it / 3 } + fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            state.current?.let { InfoBar(state, it) }
        }

        val listOpen = state.overlay == Overlay.ChannelList
        OverlayPanel(listOpen, from = SlideFrom.Left, warm = warmList) {
            ChannelListOverlay(heldWhileHidden(listOpen, state), overlays.list)
        }
        val guideOpen = state.overlay == Overlay.Guide
        OverlayPanel(guideOpen) {
            GuideOverlay(heldWhileHidden(guideOpen, state), overlays.list.group, overlays.guide)
        }
        val menuOpen = state.overlay == Overlay.Menu
        OverlayPanel(menuOpen, Modifier.align(Alignment.CenterEnd), from = SlideFrom.Right) {
            QuickMenu(heldWhileHidden(menuOpen, state), overlays.menu.index)
        }
        val tracksOpen = state.overlay == Overlay.Audio || state.overlay == Overlay.Subtitles
        OverlayPanel(tracksOpen, Modifier.align(Alignment.CenterEnd), from = SlideFrom.Right) {
            val held = heldWhileHidden(tracksOpen, state)
            val kind = if (held.overlay == Overlay.Subtitles) TrackKind.Subtitles else TrackKind.Audio
            TrackPicker(held.tracks, kind, overlays.tracks.index)
        }
        val switcherOpen = state.overlay == Overlay.Switcher
        OverlayPanel(switcherOpen, Modifier.align(Alignment.Center)) {
            PlaylistSwitcher(heldWhileHidden(switcherOpen, state), overlays.switcher.index)
        }

        Notices(state, Modifier.fillMaxSize())
    }
}

private const val WARM_UP_DELAY_MS = 1_500L
