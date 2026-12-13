package app.surf.tv.ui.menu

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import app.surf.tv.R
import app.surf.tv.ui.TvUiState
import app.surf.tv.ui.theme.SurfColors

/** Right-hand panel reached with RIGHT, MENU or a long press of OK. */
@Composable
internal fun QuickMenu(state: TvUiState, cursor: Int, modifier: Modifier = Modifier) {
    val favorite = state.current?.key in state.favorites
    val tracks = state.tracks
    val audioLabels = rememberTrackLabels(tracks.audio)
    val textLabels = rememberTrackLabels(tracks.text)
    Column(
        modifier.fillMaxHeight().width(380.dp).background(SurfColors.Panel).padding(28.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            state.current?.name ?: stringResource(R.string.menu_title),
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
        Text(state.active?.name.orEmpty(), color = SurfColors.Dim, modifier = Modifier.padding(bottom = 18.dp))
        menuItems(state).forEachIndexed { index, item ->
            val label = when (item) {
                MenuItem.Channels -> stringResource(R.string.menu_channel_list)
                MenuItem.Guide -> stringResource(R.string.menu_tv_guide)
                MenuItem.Audio -> stringResource(
                    R.string.menu_audio,
                    audioLabels.getOrNull(tracks.audio.indexOfFirst { it.selected })?.title
                        ?: stringResource(R.string.track_automatic),
                )
                MenuItem.Subtitles -> stringResource(
                    R.string.menu_subtitles,
                    textLabels.getOrNull(tracks.text.indexOfFirst { it.selected })?.title
                        ?: stringResource(R.string.subtitles_off),
                )
                MenuItem.Switcher -> stringResource(R.string.menu_switch_playlist)
                MenuItem.Favorite -> stringResource(
                    if (favorite) R.string.menu_remove_favorite else R.string.menu_add_favorite,
                )
                MenuItem.Last -> stringResource(R.string.menu_last_channel)
                MenuItem.CheckChannels -> when {
                    state.checking -> stringResource(R.string.menu_stop_checking)
                    state.offlineCount > 0 -> {
                        val hidden = state.offlineCount
                        pluralStringResource(R.plurals.menu_recheck_channels, hidden, hidden)
                    }
                    else -> stringResource(R.string.menu_hide_offline)
                }
                MenuItem.Playlists -> stringResource(R.string.menu_playlists)
            }
            MenuRow(label, index == cursor)
        }
        Text(
            stringResource(R.string.menu_shortcuts),
            color = SurfColors.Dim,
            fontSize = 13.sp,
            modifier = Modifier.padding(top = 24.dp),
        )
    }
}

@Composable
private fun MenuRow(label: String, focused: Boolean, modifier: Modifier = Modifier) {
    Text(
        label,
        fontWeight = FontWeight.SemiBold,
        fontSize = 17.sp,
        color = if (focused) Color.White else SurfColors.Ink,
        modifier = modifier.fillMaxWidth()
            .background(if (focused) SurfColors.Accent else Color.Transparent, RoundedCornerShape(10.dp))
            .padding(horizontal = 16.dp, vertical = 12.dp),
    )
}

/** Quick playlist switcher: one playlist at a time, digits jump straight to one. */
@Composable
internal fun PlaylistSwitcher(state: TvUiState, cursor: Int, modifier: Modifier = Modifier) {
    Column(
        modifier.width(520.dp)
            .background(Color(0xFF10131A), RoundedCornerShape(18.dp))
            .border(1.dp, SurfColors.Line, RoundedCornerShape(18.dp))
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            stringResource(R.string.switcher_title),
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 10.dp),
        )
        state.playlists.forEachIndexed { index, playlist ->
            val channels = pluralStringResource(R.plurals.channel_count, playlist.channelCount, playlist.channelCount)
            SwitcherRow(
                badge = "${index + 1}",
                title = playlist.name,
                detail = if (playlist.epgUrl != null) {
                    stringResource(R.string.switcher_with_guide, channels)
                } else {
                    channels
                },
                focused = index == cursor,
                playing = playlist.id == state.active?.id,
            )
        }
        SwitcherRow(
            "+",
            stringResource(R.string.switcher_manage),
            "",
            focused = cursor == state.playlists.size,
            playing = false,
        )
        Text(
            stringResource(R.string.switcher_hint),
            color = SurfColors.Dim,
            fontSize = 13.sp,
            modifier = Modifier.padding(top = 12.dp),
        )
    }
}

@Composable
private fun SwitcherRow(
    badge: String,
    title: String,
    detail: String,
    focused: Boolean,
    playing: Boolean,
    modifier: Modifier = Modifier,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier.fillMaxWidth()
            .background(if (focused) SurfColors.Focus else Color.Transparent, RoundedCornerShape(12.dp))
            .padding(10.dp),
    ) {
        Box(
            Modifier.size(42.dp).background(
                if (playing) SurfColors.Accent else SurfColors.CardHigh,
                RoundedCornerShape(10.dp),
            ),
            contentAlignment = Alignment.Center,
        ) {
            Text(badge, fontWeight = FontWeight.Bold, fontSize = 17.sp)
        }
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (detail.isNotEmpty()) Text(detail, color = SurfColors.Dim, fontSize = 13.sp)
        }
        if (playing) {
            Text(
                stringResource(R.string.playing),
                color = SurfColors.AccentSoft,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}
