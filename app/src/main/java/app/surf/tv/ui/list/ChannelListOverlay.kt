package app.surf.tv.ui.list

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import androidx.tv.material3.Text
import app.surf.tv.R
import app.surf.tv.data.model.Channel
import app.surf.tv.data.model.Program
import app.surf.tv.ui.TvUiState
import app.surf.tv.ui.components.ChannelLogo
import app.surf.tv.ui.components.ProgressLine
import app.surf.tv.ui.components.formatTime
import app.surf.tv.ui.components.keepVisible
import app.surf.tv.ui.components.progressOf
import app.surf.tv.ui.theme.SurfColors

/** Groups, channels and details side by side, sliding in over the live picture. */
@Composable
internal fun ChannelListOverlay(state: TvUiState, list: ChannelListState, modifier: Modifier = Modifier) {
    val groups = state.index.groups
    // While the remote runs through the groups column, wait for it to settle before swapping the
    // channel column: rebuilding a full column on every step is what makes browsing groups stutter.
    var shown by remember { mutableStateOf(list.group) }
    LaunchedEffect(list.group, list.inGroups) {
        if (list.inGroups && shown != list.group) delay(GROUP_SETTLE_MS)
        shown = list.group
    }
    val rows = remember(state.index, state.favorites, state.recents, shown) { state.channelsIn(shown) }
    val cursor = if (shown == list.group) list.cursor else -1
    Row(
        modifier
            .fillMaxHeight()
            .width(900.dp)
            .background(Brush.horizontalGradient(listOf(Color(0xFA08090D), Color(0xF208090D), Color(0xD908090D)))),
    ) {
        GroupColumn(state, groups, list, Modifier.width(210.dp).fillMaxHeight())
        ChannelColumn(state, rows, shown, cursor, list.inGroups, Modifier.weight(1f).fillMaxHeight())
        rows.getOrNull(cursor)?.let { DetailsColumn(state, it, Modifier.width(280.dp).fillMaxHeight()) }
    }
}

@Composable
private fun GroupColumn(
    state: TvUiState,
    groups: List<ChannelGroup>,
    list: ChannelListState,
    modifier: Modifier = Modifier,
) {
    val lazy = rememberLazyListState()
    LaunchedEffect(list.groupCursor) { lazy.keepVisible(list.groupCursor) }
    LazyColumn(state = lazy, modifier = modifier.padding(vertical = 24.dp, horizontal = 10.dp)) {
        item {
            GroupRow(
                label = state.active?.name ?: stringResource(R.string.list_playlist_fallback),
                count = "⇄",
                focused = list.inGroups && list.groupCursor == 0,
                selected = false,
                accent = true,
            )
            Spacer(Modifier.height(14.dp))
        }
        itemsIndexed(groups) { index, group ->
            val count = when (group) {
                ChannelGroup.All -> state.index.surfable.size
                ChannelGroup.Favorites -> state.favorites.size
                ChannelGroup.Recent -> state.recents.size
                is ChannelGroup.Named -> state.index.sizeOf(group.name)
            }
            val hidden = group is ChannelGroup.Named && state.index.isHidden(group.name)
            GroupRow(
                label = group.label(),
                count = if (hidden) stringResource(R.string.list_hidden_count, count) else "$count",
                focused = list.inGroups && list.groupCursor == index + 1,
                selected = group == list.group,
                dimmed = hidden,
            )
        }
    }
}

@Composable
private fun GroupRow(
    label: String,
    count: String,
    focused: Boolean,
    selected: Boolean,
    modifier: Modifier = Modifier,
    accent: Boolean = false,
    dimmed: Boolean = false,
) {
    val background = when {
        focused -> SurfColors.Accent
        selected -> Color(0x12FFFFFF)
        accent -> Color(0x1F3D8BFF)
        else -> Color.Transparent
    }
    val color = when {
        focused -> Color.White
        accent -> SurfColors.AccentSoft
        selected -> SurfColors.Ink
        else -> SurfColors.Dim
    }.let { if (dimmed && !focused) it.copy(alpha = 0.45f) else it }
    Row(
        modifier.fillMaxWidth().background(
            background,
            RoundedCornerShape(8.dp),
        ).padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            label,
            color = color,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Text(count, color = color.copy(alpha = 0.7f), fontSize = 13.sp)
    }
}

@Composable
private fun ChannelColumn(
    state: TvUiState,
    rows: List<Channel>,
    group: ChannelGroup,
    cursor: Int,
    inGroups: Boolean,
    modifier: Modifier = Modifier,
) {
    val lazy = rememberLazyListState()
    LaunchedEffect(cursor, group) { if (cursor >= 0) lazy.keepVisible(cursor) }
    if (rows.isEmpty()) {
        Box(modifier.padding(32.dp)) {
            Text(
                if (group == ChannelGroup.Favorites) {
                    stringResource(R.string.list_no_favorites)
                } else {
                    stringResource(R.string.list_no_recents)
                },
                color = SurfColors.Dim,
            )
        }
        return
    }
    LazyColumn(state = lazy, modifier = modifier.padding(vertical = 16.dp)) {
        // No item keys on purpose: when the group changes, rows at the same position are refilled
        // with the new channels instead of being torn down and rebuilt.
        itemsIndexed(rows, contentType = { _, _ -> CHANNEL_ROW }) { index, channel ->
            val program = state.nowOn(channel)
            ChannelRow(
                channel = channel,
                program = program,
                progress = program?.let { progressOf(it.start, it.end, state.now) },
                favorite = channel.key in state.favorites,
                focused = !inGroups && index == cursor,
                current = channel.key == state.current?.key,
            )
        }
    }
}

@Composable
private fun ChannelRow(
    channel: Channel,
    program: Program?,
    progress: Float?,
    favorite: Boolean,
    focused: Boolean,
    current: Boolean,
    modifier: Modifier = Modifier,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxWidth()
            .background(if (focused) SurfColors.Focus else Color.Transparent)
            .padding(horizontal = 14.dp, vertical = 7.dp),
    ) {
        Box(Modifier.width(3.dp).height(40.dp).background(if (current) SurfColors.Accent else Color.Transparent))
        Text(
            "${channel.number}",
            color = SurfColors.Dim,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.width(44.dp),
            maxLines = 1,
        )
        ChannelLogo(channel, Modifier.size(width = 56.dp, height = 36.dp))
        Column(Modifier.weight(1f)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    channel.name,
                    fontWeight = FontWeight.Bold,
                    color = if (current) SurfColors.AccentSoft else SurfColors.Ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (favorite) Text("★", color = SurfColors.Favorite)
            }
            Text(
                program?.title ?: groupLabel(channel.group),
                color = SurfColors.Dim,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (progress != null) {
                ProgressLine(
                    progress,
                    Modifier.padding(top = 4.dp),
                    height = 3.dp,
                )
            }
        }
    }
}

@Composable
private fun DetailsColumn(state: TvUiState, channel: Channel, modifier: Modifier = Modifier) {
    val now = state.nowOn(channel)
    val upcoming = remember(channel, state.programs, now) {
        state.programsFor(channel).filter { it.start >= (now?.end ?: state.now) }.take(4)
    }
    Column(modifier.padding(24.dp)) {
        Text("${channel.number}  ${channel.name}", color = SurfColors.Dim, fontSize = 13.sp, maxLines = 1)
        if (now == null) {
            Text(
                stringResource(R.string.list_no_guide_for_channel),
                color = SurfColors.Dim,
                modifier = Modifier.padding(top = 12.dp),
            )
            return@Column
        }
        Text(
            "${formatTime(now.start)} – ${formatTime(now.end)}",
            color = SurfColors.Dim,
            fontSize = 13.sp,
            modifier = Modifier.padding(top = 12.dp),
        )
        Text(now.title, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 3, overflow = TextOverflow.Ellipsis)
        ProgressLine(progressOf(now.start, now.end, state.now), Modifier.padding(vertical = 8.dp))
        Text(now.description, color = SurfColors.Dim, fontSize = 14.sp, maxLines = 6, overflow = TextOverflow.Ellipsis)
        if (upcoming.isNotEmpty()) {
            Text(
                stringResource(R.string.list_up_next),
                color = SurfColors.Dim,
                fontSize = 13.sp,
                modifier = Modifier.padding(top = 18.dp, bottom = 6.dp),
            )
            upcoming.forEach { program ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(vertical = 2.dp)) {
                    Text(formatTime(program.start), color = SurfColors.Dim, fontSize = 14.sp)
                    Text(program.title, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

private const val GROUP_SETTLE_MS = 180L
private const val CHANNEL_ROW = "channel"
