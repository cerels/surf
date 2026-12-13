package app.surf.tv.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import app.surf.tv.R
import app.surf.tv.data.model.Channel
import app.surf.tv.ui.theme.SurfColors
import coil3.compose.AsyncImage
import java.text.DateFormat
import java.util.Date
import kotlin.math.abs
import kotlin.math.max

private val timeFormat: DateFormat = DateFormat.getTimeInstance(DateFormat.SHORT)

internal fun formatTime(millis: Long): String = timeFormat.format(Date(millis))

@Composable
@ReadOnlyComposable
internal fun formatMinutes(millis: Long): String {
    val minutes = (millis / 60_000L).coerceAtLeast(1).toInt()
    return if (minutes < 60) {
        stringResource(R.string.duration_minutes, minutes)
    } else {
        stringResource(R.string.duration_hours_minutes, minutes / 60, minutes % 60)
    }
}

internal fun progressOf(start: Long, end: Long, now: Long): Float =
    if (end <= start) 0f else ((now - start).toFloat() / (end - start)).coerceIn(0f, 1f)

/** Channel artwork from the playlist, falling back to a coloured tile with initials. */
@Composable
internal fun ChannelLogo(channel: Channel, modifier: Modifier = Modifier, corner: Dp = 6.dp) {
    var loaded by remember(channel.logo) { mutableStateOf(false) }
    val tile = remember(channel.name) { Color.hsl(abs(channel.name.hashCode() % 360).toFloat(), 0.5f, 0.32f) }
    val initials = remember(channel.name) {
        channel.name.split(' ', '-', '.').filter { it.isNotBlank() }.take(3).joinToString("") { it.take(1) }.uppercase()
    }
    Box(
        modifier = modifier.clip(RoundedCornerShape(corner)).background(if (loaded) SurfColors.CardHigh else tile),
        contentAlignment = Alignment.Center,
    ) {
        if (!loaded) Text(initials, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color.White)
        if (channel.logo != null) {
            AsyncImage(
                model = channel.logo,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                onSuccess = { loaded = true },
                modifier = Modifier.fillMaxSize().padding(4.dp),
            )
        }
    }
}

@Composable
internal fun ProgressLine(progress: Float, modifier: Modifier = Modifier, height: Dp = 4.dp) {
    Box(modifier.fillMaxWidth().height(height).clip(RoundedCornerShape(2.dp)).background(Color(0x26FFFFFF))) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(progress).background(SurfColors.Accent))
    }
}

/** Scrolls just enough to keep [index] on screen with one row of context. */
internal suspend fun LazyListState.keepVisible(index: Int) {
    val visible = layoutInfo.visibleItemsInfo
    if (visible.isEmpty()) {
        scrollToItem(max(0, index - 2))
        return
    }
    val first = visible.first().index
    val last = visible.last().index
    when {
        index <= first -> scrollToItem(max(0, index - 1))
        index >= last -> scrollToItem(max(0, index - (last - first) + 2))
    }
}
