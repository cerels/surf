package app.surf.tv.ui.menu

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import app.surf.tv.R
import app.surf.tv.player.MediaTracks
import app.surf.tv.player.TrackOption
import app.surf.tv.ui.theme.SurfColors

/** The rows of the picker: every audio track, or Off followed by every subtitle track. */
internal fun trackRows(tracks: MediaTracks, kind: TrackKind): List<TrackOption?> = when (kind) {
    TrackKind.Audio -> tracks.audio
    TrackKind.Subtitles -> listOf(null) + tracks.text
}

/** Where the picker cursor starts: on the track playing now, or on Off. */
internal fun selectedRow(tracks: MediaTracks, kind: TrackKind): Int =
    trackRows(tracks, kind).indexOfFirst { it?.selected ?: (tracks.selectedText == null) }.coerceAtLeast(0)

/** Right-hand panel, in place of the quick menu, listing the audio or subtitle tracks of the channel. */
@Composable
internal fun TrackPicker(tracks: MediaTracks, kind: TrackKind, cursor: Int, modifier: Modifier = Modifier) {
    val options = if (kind == TrackKind.Audio) tracks.audio else tracks.text
    val labels = rememberTrackLabels(options)
    Column(
        modifier.fillMaxHeight().width(380.dp).background(SurfColors.Panel).padding(28.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            stringResource(
                if (kind == TrackKind.Audio) R.string.picker_audio_title else R.string.picker_subtitles_title,
            ),
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 18.dp),
        )
        trackRows(tracks, kind).forEachIndexed { row, option ->
            val label = option?.let { labels.getOrNull(options.indexOf(it)) }
            TrackRow(
                title = label?.title ?: stringResource(R.string.subtitles_off),
                detail = label?.detail.orEmpty(),
                checked = option?.selected ?: (tracks.selectedText == null),
                focused = row == cursor,
            )
        }
        Text(
            stringResource(R.string.picker_hint),
            color = SurfColors.Dim,
            fontSize = 13.sp,
            modifier = Modifier.padding(top = 24.dp),
        )
    }
}

@Composable
private fun TrackRow(title: String, detail: String, checked: Boolean, focused: Boolean, modifier: Modifier = Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.fillMaxWidth()
            .background(if (focused) SurfColors.Accent else Color.Transparent, RoundedCornerShape(10.dp))
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                title,
                fontWeight = FontWeight.SemiBold,
                fontSize = 17.sp,
                color = if (focused) Color.White else SurfColors.Ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (detail.isNotEmpty()) {
                Text(detail, fontSize = 13.sp, color = if (focused) Color.White else SurfColors.Dim, maxLines = 1)
            }
        }
        if (checked) {
            Text(
                "✓",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = if (focused) Color.White else SurfColors.AccentSoft,
            )
        }
    }
}
