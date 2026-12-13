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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import app.surf.tv.ui.TvUiState
import app.surf.tv.ui.theme.SurfColors

/** Right-hand panel reached with RIGHT, MENU or a long press of OK. */
@Composable
internal fun QuickMenu(state: TvUiState, cursor: Int, modifier: Modifier = Modifier) {
    val favorite = state.current?.key in state.favorites
    Column(
        modifier.fillMaxHeight().width(380.dp).background(SurfColors.Panel).padding(28.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(state.current?.name ?: "Menu", fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Text(state.active?.name.orEmpty(), color = SurfColors.Dim, modifier = Modifier.padding(bottom = 18.dp))
        menuItems().forEachIndexed { index, item ->
            val label = when (item) {
                MenuItem.Channels -> "Channel list"
                MenuItem.Guide -> "TV guide"
                MenuItem.Switcher -> "Switch playlist"
                MenuItem.Favorite -> if (favorite) "Remove from favorites" else "Add to favorites"
                MenuItem.Last -> "Last channel"
                MenuItem.CheckChannels -> when {
                    state.checking -> "Stop checking channels"
                    state.offlineCount > 0 -> "Recheck channels (${state.offlineCount} hidden)"
                    else -> "Hide offline channels"
                }
                MenuItem.Playlists -> "Playlists and settings"
            }
            MenuRow(label, index == cursor)
        }
        Text(
            "Shortcuts: OK channel list  ·  GUIDE  ·  number keys  ·  colour keys",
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
            "Switch playlist",
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 10.dp),
        )
        state.playlists.forEachIndexed { index, playlist ->
            SwitcherRow(
                badge = "${index + 1}",
                title = playlist.name,
                detail = "${playlist.channelCount} channels" + if (playlist.epgUrl != null) ", with guide" else "",
                focused = index == cursor,
                playing = playlist.id == state.active?.id,
            )
        }
        SwitcherRow("+", "Add or manage playlists", "", focused = cursor == state.playlists.size, playing = false)
        Text(
            "▲ ▼ choose · OK switch · 1–9 jump · ⏮ ⏭ flip from anywhere",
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
        if (playing) Text("Playing", color = SurfColors.AccentSoft, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
}
