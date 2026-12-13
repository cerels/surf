package app.surf.tv.ui.list

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import app.surf.tv.R
import app.surf.tv.data.CatalogNames
import app.surf.tv.data.model.Channel
import app.surf.tv.ui.TvUiState

@Immutable
sealed interface ChannelGroup {
    data object All : ChannelGroup

    data object Favorites : ChannelGroup

    data object Recent : ChannelGroup

    data class Named(val name: String) : ChannelGroup
}

/** The group's name in the app's language; playlist categories iptv-org uses are translated too. */
@Composable
@ReadOnlyComposable
internal fun ChannelGroup.label(): String = when (this) {
    ChannelGroup.All -> stringResource(R.string.group_all)
    ChannelGroup.Favorites -> stringResource(R.string.group_favorites)
    ChannelGroup.Recent -> stringResource(R.string.group_recent)
    is ChannelGroup.Named -> groupLabel(name)
}

/** A playlist group title as shown: known iptv-org categories in the app's language, anything else as is. */
@Composable
@ReadOnlyComposable
internal fun groupLabel(name: String): String = CatalogNames.groupRes(name)?.let { stringResource(it) } ?: name

internal fun TvUiState.channelsIn(group: ChannelGroup): List<Channel> =
    index.channelsIn(group, favorites, recents)

/**
 * Cursor state for the channel list. The groups column has the playlist switcher entry at
 * index 0, then the groups, so [groupCursor] is one ahead of the group's index.
 */
@Stable
internal class ChannelListState {
    var inGroups by mutableStateOf(false)
    var groupCursor by mutableIntStateOf(1)
    var group by mutableStateOf<ChannelGroup>(ChannelGroup.All)
    var cursor by mutableIntStateOf(0)

    /** Opens on the category being surfed, or on All channels once surfing went back to it. */
    fun open(state: TvUiState) {
        inGroups = false
        val key = state.current?.key
        group = state.surfGroup
        var index = state.index.positionIn(state.channelsIn(group), key)
        if (index < 0 && group != ChannelGroup.All) {
            group = ChannelGroup.All
            index = state.index.positionIn(state.channelsIn(group), key)
        }
        groupCursor = state.index.groups.indexOf(group).coerceAtLeast(0) + 1
        cursor = index.coerceAtLeast(0)
    }

    /** Moves inside the groups column; landing on a group filters the channels straight away. */
    fun moveGroup(delta: Int, state: TvUiState) {
        val groups = state.index.groups
        groupCursor = (groupCursor + delta).coerceIn(0, groups.size)
        if (groupCursor == 0) return
        group = groups[groupCursor - 1]
        cursor = state.index.positionIn(state.channelsIn(group), state.current?.key).coerceAtLeast(0)
    }

    /** Single steps and pages wrap from the last channel to the first and back; pages stop at the ends first. */
    fun moveChannel(delta: Int, size: Int) {
        if (size <= 0) return
        val target = cursor + delta
        cursor = when {
            target in 0 until size -> target
            delta > 0 -> if (cursor == size - 1) 0 else size - 1
            else -> if (cursor == 0) size - 1 else 0
        }
    }
}
