package app.surf.tv.ui.list

import androidx.compose.runtime.Immutable
import app.surf.tv.data.model.Channel

/**
 * One playlist's channels with lookups prepared up front, so key presses never scan a
 * playlist that can hold tens of thousands of channels. Built off the main thread.
 *
 * Channels in [hidden] categories stay reachable by number and through their own group, but are
 * left out of All channels, and so out of the guide's full list and out of zapping.
 */
@Immutable
class ChannelIndex(val channels: List<Channel>, val hidden: Set<String> = emptySet()) {
    private val positions: Map<String, Int> =
        HashMap<String, Int>(channels.size * 2).apply { channels.forEachIndexed { i, c -> put(c.key, i) } }
    private val numbers: Map<Int, Channel> = channels.associateBy { it.number }
    private val members: Map<String, List<Channel>> = channels.groupBy { it.group }

    /** Everything outside hidden categories: what All channels lists and what zapping runs through. */
    val surfable: List<Channel> = if (hidden.isEmpty()) channels else channels.filter { it.group !in hidden }
    private val surfPositions: Map<String, Int> =
        if (hidden.isEmpty()) {
            positions
        } else {
            HashMap<String, Int>(surfable.size * 2).apply { surfable.forEachIndexed { i, c -> put(c.key, i) } }
        }

    /** Fixed groups first, then the playlist's own groups in playlist order, hidden ones last. */
    val groups: List<ChannelGroup> = run {
        val (shown, hiddenNames) = members.keys.partition { it !in hidden }
        listOf(ChannelGroup.All, ChannelGroup.Favorites, ChannelGroup.Recent) +
            (shown + hiddenNames).map(ChannelGroup::Named)
    }

    fun indexOf(key: String?): Int = key?.let(positions::get) ?: -1

    operator fun get(key: String?): Channel? = indexOf(key).takeIf { it >= 0 }?.let(channels::get)

    fun withNumber(number: Int): Channel? = numbers[number]

    fun sizeOf(name: String): Int = members[name]?.size ?: 0

    fun isHidden(name: String): Boolean = name in hidden

    fun channelsIn(group: ChannelGroup, favorites: Set<String>, recents: List<String>): List<Channel> =
        when (group) {
            ChannelGroup.All -> surfable
            ChannelGroup.Favorites -> favorites.mapNotNull(::get).sortedBy { indexOf(it.key) }
            ChannelGroup.Recent -> recents.mapNotNull(::get)
            is ChannelGroup.Named -> members[group.name].orEmpty()
        }

    /** Position of [key] in [rows], a list returned by [channelsIn]; -1 when it is not there. */
    fun positionIn(rows: List<Channel>, key: String?): Int = when {
        key == null -> -1
        rows === surfable -> surfPositions[key] ?: -1
        else -> rows.indexOfFirst { it.key == key }
    }

    fun contains(group: ChannelGroup, channel: Channel, favorites: Set<String>): Boolean = when (group) {
        ChannelGroup.All, ChannelGroup.Recent -> true
        ChannelGroup.Favorites -> channel.key in favorites
        is ChannelGroup.Named -> channel.group == group.name
    }

    /**
     * The channel [delta] steps away from [from] inside [group], wrapping around. An empty group
     * falls back to All channels; a channel outside the group steps to its first or last channel.
     */
    fun step(from: String?, delta: Int, group: ChannelGroup, favorites: Set<String>, recents: List<String>): Channel? {
        val rows = channelsIn(group, favorites, recents).ifEmpty { surfable }.ifEmpty { channels }
        if (rows.isEmpty()) return null
        val at = positionIn(rows, from)
        return when {
            at >= 0 -> rows[(at + delta).mod(rows.size)]
            delta > 0 -> rows.first()
            else -> rows.last()
        }
    }

    companion object {
        val Empty = ChannelIndex(emptyList())
    }
}
