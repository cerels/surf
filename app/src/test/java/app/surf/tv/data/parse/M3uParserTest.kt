package app.surf.tv.data.parse

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class M3uParserTest {
    private fun parse(text: String) = M3uParser.parse(text.trimIndent().reader().buffered())

    @Test
    fun `reads attributes, name and url`() {
        val result = parse(
            """
            #EXTM3U url-tvg="http://example.com/guide.xml.gz,http://backup/guide.xml"
            #EXTINF:-1 tvg-id="news.one" tvg-chno="12" tvg-logo="http://i/l.png" group-title="News;Local",News One HD
            http://example.com/news.m3u8
            """,
        )
        assertEquals("http://example.com/guide.xml.gz", result.epgUrl)
        val entry = result.entries.single()
        assertEquals("News One HD", entry.name)
        assertEquals("http://example.com/news.m3u8", entry.url)
        assertEquals("News", entry.group)
        assertEquals("news.one", entry.tvgId)
        assertEquals(12, entry.number)
        assertEquals("http://i/l.png", entry.logo)
    }

    @Test
    fun `commas inside quoted attributes do not split the name`() {
        val entry = parse(
            """
            #EXTINF:-1 tvg-name="A, B" group-title="Movies, Classic",Classic Movies
            http://x/1.ts
            """,
        ).entries.single()
        assertEquals("Classic Movies", entry.name)
        assertEquals("Movies, Classic", entry.group)
    }

    @Test
    fun `uses EXTGRP and skips comments and blank lines`() {
        val entries = parse(
            """
            #EXTM3U

            #EXTINF:-1,Plain Channel
            #EXTGRP:Sports
            #EXTVLCOPT:http-user-agent=Foo
            http://x/plain.m3u8
            http://x/bare-stream.ts
            """,
        ).entries
        assertEquals(2, entries.size)
        assertEquals("Sports", entries[0].group)
        assertNull(entries[0].tvgId)
        assertEquals("bare-stream.ts", entries[1].name)
        assertNull(entries[1].group)
    }

    @Test
    fun `falls back to tvg-name when the title is empty`() {
        val entry = parse(
            """
            #EXTINF:-1 tvg-name="Backup Name",
            http://x/2.ts
            """,
        ).entries.single()
        assertEquals("Backup Name", entry.name)
    }
}
