package app.surf.tv.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.tv.material3.Text
import app.surf.tv.R
import app.surf.tv.data.model.Channel
import app.surf.tv.data.model.PlaybackStatus
import app.surf.tv.ui.TvUiState
import app.surf.tv.ui.list.ChannelGroup
import app.surf.tv.ui.list.groupLabel
import app.surf.tv.ui.list.label
import app.surf.tv.ui.components.ChannelLogo
import app.surf.tv.ui.components.ProgressLine
import app.surf.tv.ui.components.StaticNoise
import app.surf.tv.ui.components.formatMinutes
import app.surf.tv.ui.components.formatTime
import app.surf.tv.ui.components.progressOf
import app.surf.tv.ui.theme.SurfColors
import kotlinx.coroutines.delay

/** Static while tuning, a calm notice when a stream fails, or a hint when there is nothing to play. */
@Composable
internal fun PlaybackOverlay(state: TvUiState, modifier: Modifier = Modifier) {
    val channel = state.current
    Box(modifier, contentAlignment = Alignment.Center) {
        when (val playback = state.playback) {
            PlaybackStatus.Tuning -> {
                StaticNoise(Modifier.fillMaxSize())
                if (channel != null) {
                    Text(
                        "${channel.number}  ${channel.name}",
                        fontSize = 44.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        modifier = Modifier.background(Color(0x99000000), RoundedCornerShape(12.dp))
                            .padding(horizontal = 24.dp, vertical = 8.dp),
                    )
                }
            }
            is PlaybackStatus.Failed -> Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.background(SurfColors.Panel, RoundedCornerShape(16.dp)).padding(32.dp),
            ) {
                Text(stringResource(R.string.playback_failed_title), fontSize = 26.sp, fontWeight = FontWeight.Bold)
                Text(
                    stringResource(R.string.playback_failed_hint, playback.reason),
                    color = SurfColors.Dim,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            else -> if (channel == null && state.busy != null) {
                Text(state.busy, fontSize = 22.sp, color = SurfColors.Dim)
            }
        }
    }
}

@Composable
internal fun InfoBar(state: TvUiState, channel: Channel, modifier: Modifier = Modifier) {
    val now = state.nowOn(channel)
    val next = state.nextOn(channel)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(24.dp),
        modifier = modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xD905060A), Color(0xF705060A))))
            .padding(start = 48.dp, end = 48.dp, top = 72.dp, bottom = 32.dp),
    ) {
        Text("${channel.number}", fontSize = 52.sp, fontWeight = FontWeight.ExtraBold)
        ChannelLogo(channel, Modifier.size(width = 96.dp, height = 60.dp), corner = 10.dp)
        Column(Modifier.weight(1f)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(channel.name, color = SurfColors.AccentSoft, fontWeight = FontWeight.Bold, maxLines = 1)
                Text(groupLabel(channel.group), color = SurfColors.Dim, maxLines = 1)
                if (state.surfGroup != ChannelGroup.All) {
                    Text(
                        stringResource(R.string.info_surfing_in, state.surfGroup.label()),
                        color = SurfColors.AccentSoft,
                        maxLines = 1,
                    )
                }
                if (channel.key in state.favorites) Text("★", color = SurfColors.Favorite)
            }
            Text(
                now?.title ?: stringResource(R.string.no_guide),
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (now != null) {
                Text(
                    "${formatTime(now.start)} – ${formatTime(now.end)}   ·   " +
                        stringResource(R.string.info_time_left, formatMinutes(now.end - state.now)),
                    color = SurfColors.Dim,
                    fontSize = 14.sp,
                )
                ProgressLine(progressOf(now.start, now.end, state.now), Modifier.padding(vertical = 8.dp))
            }
            if (next != null) {
                Text(
                    stringResource(R.string.info_next, next.title, formatTime(next.start)),
                    color = SurfColors.Dim,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Column(horizontalAlignment = Alignment.End) {
            Clock()
            state.active?.let { Tag(it.name, Modifier.padding(top = 8.dp)) }
        }
    }
}

@Composable
private fun Clock(modifier: Modifier = Modifier) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1_000)
        }
    }
    Text(formatTime(now), fontSize = 26.sp, fontWeight = FontWeight.Bold, modifier = modifier)
}

@Composable
private fun Tag(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        modifier = modifier
            .border(1.dp, Color(0x59FFFFFF), RoundedCornerShape(4.dp))
            .padding(horizontal = 6.dp, vertical = 1.dp),
    )
}

/** Number entry, reminder alerts and short messages. */
@Composable
internal fun Notices(state: TvUiState, modifier: Modifier = Modifier) {
    Box(modifier.padding(32.dp)) {
        if (state.numberEntry.isNotEmpty()) {
            Text(
                state.numberEntry.padEnd(2, '–'),
                fontSize = 64.sp,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.align(Alignment.TopEnd)
                    .background(Color(0xA6000000), RoundedCornerShape(12.dp))
                    .padding(horizontal = 20.dp),
            )
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            state.alert?.let { alert ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.background(SurfColors.Panel, RoundedCornerShape(14.dp))
                        .border(1.dp, SurfColors.Accent, RoundedCornerShape(14.dp))
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                ) {
                    Text(
                        stringResource(R.string.alert_starting_now),
                        color = SurfColors.AccentSoft,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        stringResource(R.string.alert_title_on_channel, alert.title, alert.channelName),
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.width(16.dp))
                    Text(stringResource(R.string.alert_press_ok), color = SurfColors.Dim)
                }
                Spacer(Modifier.height(12.dp))
            }
            state.message?.let { message ->
                Text(
                    message,
                    color = Color(0xFF111111),
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.background(Color.White, RoundedCornerShape(24.dp))
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                )
            }
        }
    }
}
