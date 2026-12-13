package app.surf.tv.data

import app.surf.tv.data.parse.M3uEntry
import org.junit.Assert.assertEquals
import org.junit.Test

class ChannelEntitiesTest {
    private fun entry(name: String, id: String? = null, number: Int? = null) =
        M3uEntry(name = name, url = "http://x/$name", group = null, logo = null, tvgId = id, number = number)

    @Test
    fun `duplicate channels get unique keys but share the guide key`() {
        val rows = listOf(entry("News", "news.one"), entry("News SD", "news.one"), entry("Movies")).toEntities(7)
        assertEquals(listOf("news.one", "news.one#2", "movies"), rows.map { it.key })
        assertEquals(listOf("news.one", "news.one", "movies"), rows.map { it.epgKey })
        assertEquals("Other", rows[2].groupTitle)
    }

    @Test
    fun `numbers come from tvg-chno or playlist position`() {
        val rows = listOf(entry("A", number = 101), entry("B")).toEntities(1)
        assertEquals(listOf(101, 2), rows.map { it.number })
    }
}
