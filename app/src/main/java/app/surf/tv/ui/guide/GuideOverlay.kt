package app.surf.tv.ui.guide

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import app.surf.tv.R
import app.surf.tv.data.model.Channel
import app.surf.tv.data.model.Program
import app.surf.tv.data.model.Reminder
import app.surf.tv.ui.TvUiState
import app.surf.tv.ui.components.ChannelLogo
import app.surf.tv.ui.components.formatMinutes
import app.surf.tv.ui.components.formatTime
import app.surf.tv.ui.components.keepVisible
import app.surf.tv.ui.list.ChannelGroup
import app.surf.tv.ui.list.label
import app.surf.tv.ui.list.channelsIn
import app.surf.tv.ui.theme.SurfColors
import java.text.DateFormat
import java.util.Date

private val ChannelColumnWidth = 240.dp
private val RowHeight = 60.dp

@Composable
internal fun GuideOverlay(state: TvUiState, group: ChannelGroup, guide: GuideState, modifier: Modifier = Modifier) {
    val rows = remember(state.channels, state.favorites, state.recents, group) { state.channelsIn(group) }
    val selectedChannel = rows.getOrNull(guide.row)
    val selected = guide.selected(state, rows)
    Column(modifier.fillMaxSize().background(SurfColors.Panel)) {
        GuideHeader(state, group, selectedChannel, selected, Modifier.fillMaxWidth().height(170.dp))
        TimeRuler(guide.windowStart, Modifier.fillMaxWidth())
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val timelineWidth = maxWidth - ChannelColumnWidth - 48.dp
            val lazy = rememberLazyListState()
            LaunchedEffect(guide.row) { lazy.keepVisible(guide.row) }
            LazyColumn(state = lazy, modifier = Modifier.fillMaxSize().padding(end = 48.dp, bottom = 24.dp)) {
                itemsIndexed(
                    rows,
                    key = { _, channel -> channel.key },
                    contentType = { _, _ -> "guide-row" },
                ) { index, channel ->
                    GuideRow(
                        state = state,
                        channel = channel,
                        focusedRow = index == guide.row,
                        selected = if (index == guide.row) selected else null,
                        windowStart = guide.windowStart,
                        timelineWidth = timelineWidth,
                    )
                }
            }
        }
    }
}

@Composable
private fun GuideHeader(
    state: TvUiState,
    group: ChannelGroup,
    channel: Channel?,
    program: Program?,
    modifier: Modifier = Modifier,
) {
    Column(modifier.padding(start = 48.dp, end = 48.dp, top = 28.dp)) {
        Text(
            listOfNotNull(channel?.let { "${it.number}  ${it.name}" }, group.label()).joinToString("   ·   "),
            color = SurfColors.AccentSoft,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
        )
        Text(
            program?.title ?: stringResource(R.string.no_guide),
            fontSize = 30.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        val hint = when {
            program == null -> stringResource(R.string.guide_hint_watch)
            program.isLive(state.now) ->
                stringResource(R.string.guide_hint_live, formatMinutes(program.end - state.now))
            program.start > state.now -> {
                val set = channel != null && Reminder.idOf(channel.key, program.start) in state.reminderIds
                val hint = if (set) R.string.guide_hint_remove_reminder else R.string.guide_hint_set_reminder
                stringResource(hint, formatMinutes(program.start - state.now))
            }
            else -> stringResource(R.string.guide_hint_aired)
        }
        Text(
            listOfNotNull(
                program?.let { "${formatTime(it.start)} – ${formatTime(it.end)}" },
                hint,
            ).joinToString("   ·   "),
            color = SurfColors.Dim,
            fontSize = 14.sp,
        )
        if (!program?.description.isNullOrBlank()) {
            Text(
                program?.description.orEmpty(),
                color = SurfColors.Dim,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 8.dp).fillMaxWidth(0.7f),
            )
        }
    }
}

@Composable
private fun TimeRuler(windowStart: Long, modifier: Modifier = Modifier) {
    val day = remember(windowStart) { DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(windowStart)) }
    Row(modifier.padding(end = 48.dp).height(36.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            day,
            color = SurfColors.Dim,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.width(ChannelColumnWidth).padding(start = 48.dp),
        )
        repeat(SLOTS) { slot ->
            Text(
                formatTime(windowStart + slot * SLOT_MS),
                color = SurfColors.Dim,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f).padding(start = 8.dp),
            )
        }
    }
}

@Composable
private fun GuideRow(
    state: TvUiState,
    channel: Channel,
    focusedRow: Boolean,
    selected: Program?,
    windowStart: Long,
    timelineWidth: Dp,
    modifier: Modifier = Modifier,
) {
    val windowEnd = windowStart + WINDOW_MS
    val programs = remember(channel, state.programs, windowStart) {
        state.programsFor(channel).filter { it.end > windowStart && it.start < windowEnd }
    }
    fun x(time: Long): Dp {
        val offset = time.coerceIn(windowStart, windowEnd) - windowStart
        return timelineWidth * (offset.toFloat() / WINDOW_MS)
    }
    Row(modifier.fillMaxWidth().height(RowHeight)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.width(ChannelColumnWidth).fillMaxHeight()
                .background(if (focusedRow) SurfColors.Focus else Color.Transparent)
                .padding(start = 48.dp, end = 10.dp),
        ) {
            Text(
                "${channel.number}",
                color = SurfColors.Dim,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
            ChannelLogo(channel, Modifier.size(width = 44.dp, height = 28.dp))
            Text(
                channel.name,
                fontWeight = FontWeight.Bold,
                color = if (channel.key == state.current?.key) SurfColors.AccentSoft else SurfColors.Ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box(Modifier.width(timelineWidth).fillMaxHeight()) {
            if (programs.isEmpty()) {
                Cell(
                    stringResource(R.string.no_guide),
                    "",
                    focusedRow,
                    live = false,
                    reminder = false,
                    Modifier.fillMaxSize(),
                )
            }
            programs.forEach { program ->
                val left = x(program.start)
                Cell(
                    title = (if (program.start < windowStart) "‹ " else "") + program.title,
                    time = formatTime(program.start),
                    highlighted = program == selected,
                    live = program.isLive(state.now),
                    reminder = Reminder.idOf(channel.key, program.start) in state.reminderIds,
                    modifier = Modifier.offset(x = left).width(x(program.end) - left).fillMaxHeight(),
                )
            }
            if (state.now in windowStart until windowEnd) {
                Box(Modifier.offset(x = x(state.now)).width(2.dp).fillMaxHeight().background(SurfColors.Live))
            }
        }
    }
}

@Composable
private fun Cell(
    title: String,
    time: String,
    highlighted: Boolean,
    live: Boolean,
    reminder: Boolean,
    modifier: Modifier = Modifier,
) {
    val background = when {
        highlighted -> SurfColors.Accent
        live -> SurfColors.CardHigh
        else -> SurfColors.Card
    }
    Column(
        modifier.padding(end = 3.dp, top = 3.dp, bottom = 3.dp)
            .background(background, RoundedCornerShape(6.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        Text(
            (if (reminder) "● " else "") + title,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            color = if (reminder && !highlighted) SurfColors.Favorite else SurfColors.Ink,
        )
        if (time.isNotEmpty()) {
            Text(time, fontSize = 12.sp, color = if (highlighted) Color(0xFFDFE9FF) else SurfColors.Dim, maxLines = 1)
        }
    }
}
