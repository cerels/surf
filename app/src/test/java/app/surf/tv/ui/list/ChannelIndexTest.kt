package app.surf.tv.ui.list

import app.surf.tv.data.model.Channel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ChannelIndexTest {
    private fun channel(n: Int, group: String) =
        Channel(key = "k$n", epgKey = "e$n", number = n, name = "Ch $n", group = group, logo = null, streamUrl = "u$n")

    private val index = ChannelIndex(listOf(channel(1, "News"), channel(2, "Kids"), channel(3, "News")))

    @Test
    fun `groups keep playlist order after the fixed ones`() {
        assertEquals(
            listOf(ChannelGroup.All, ChannelGroup.Favorites, ChannelGroup.Recent) +
                listOf(ChannelGroup.Named("News"), ChannelGroup.Named("Kids")),
            index.groups,
        )
        val news = index.channelsIn(ChannelGroup.Named("News"), emptySet(), emptyList())
        assertEquals(listOf(1, 3), news.map { it.number })
    }

    @Test
    fun `favorites follow playlist order and recents keep their own`() {
        val favorites = index.channelsIn(ChannelGroup.Favorites, linkedSetOf("k3", "k1", "gone"), emptyList())
        assertEquals(listOf(1, 3), favorites.map { it.number })
        val recents = index.channelsIn(ChannelGroup.Recent, emptySet(), listOf("k3", "k1"))
        assertEquals(listOf(3, 1), recents.map { it.number })
    }

    @Test
    fun `lookups by key and number`() {
        assertEquals(1, index.indexOf("k2"))
        assertEquals("k3", index.withNumber(3)?.key)
        assertNull(index["missing"])
        assertEquals(-1, index.indexOf(null))
    }
}

class ChannelIndexSurfTest {
    private fun channel(n: Int, group: String) =
        Channel(key = "k$n", epgKey = "e$n", number = n, name = "Ch $n", group = group, logo = null, streamUrl = "u$n")

    private val all = listOf(channel(1, "News"), channel(2, "Movies"), channel(3, "Shop"), channel(4, "Movies"))
    private val index = ChannelIndex(all, hidden = setOf("Shop"))

    @Test
    fun `hidden categories leave all channels and sort last`() {
        assertEquals(listOf(1, 2, 4), index.channelsIn(ChannelGroup.All, emptySet(), emptyList()).map { it.number })
        assertEquals(ChannelGroup.Named("Shop"), index.groups.last())
        assertEquals(listOf(3), index.channelsIn(ChannelGroup.Named("Shop"), emptySet(), emptyList()).map { it.number })
        assertEquals("k3", index.withNumber(3)?.key)
    }

    @Test
    fun `zapping stays inside the surfed group and wraps`() {
        val movies = ChannelGroup.Named("Movies")
        assertEquals("k4", index.step("k2", 1, movies, emptySet(), emptyList())?.key)
        assertEquals("k2", index.step("k4", 1, movies, emptySet(), emptyList())?.key)
        assertEquals("k4", index.step("k2", -1, movies, emptySet(), emptyList())?.key)
    }

    @Test
    fun `zapping in all channels skips hidden ones`() {
        assertEquals("k4", index.step("k2", 1, ChannelGroup.All, emptySet(), emptyList())?.key)
        // Watching a hidden channel: the next press lands back in the surfable list.
        assertEquals("k1", index.step("k3", 1, ChannelGroup.All, emptySet(), emptyList())?.key)
    }

    @Test
    fun `an empty group falls back to all channels`() {
        assertEquals("k2", index.step("k1", 1, ChannelGroup.Favorites, emptySet(), emptyList())?.key)
    }
}
