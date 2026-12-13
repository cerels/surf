package app.surf.tv.player

import org.junit.Assert.assertEquals
import org.junit.Test

class HlsAudioFixTest {
    @Test
    fun dropsVideoOnlyCodecs() {
        val input = "#EXTM3U\n#EXT-X-STREAM-INF:BANDWIDTH=800000,CODECS=\"avc1.64001f\",RESOLUTION=1280x720\nhi.m3u8"
        val expected = "#EXTM3U\n#EXT-X-STREAM-INF:BANDWIDTH=800000,RESOLUTION=1280x720\nhi.m3u8"
        assertEquals(expected, HlsAudioFix.rewrite(input))
    }

    @Test
    fun dropsLeadingVideoOnlyCodecs() {
        val input = "#EXT-X-STREAM-INF:CODECS=\"avc1.4d401f\",BANDWIDTH=1\nlow.m3u8"
        assertEquals("#EXT-X-STREAM-INF:BANDWIDTH=1\nlow.m3u8", HlsAudioFix.rewrite(input))
    }

    @Test
    fun keepsCodecsThatIncludeAudio() {
        val input = "#EXT-X-STREAM-INF:BANDWIDTH=1,CODECS=\"avc1.64001f,mp4a.40.2\"\nhi.m3u8"
        assertEquals(input, HlsAudioFix.rewrite(input))
    }

    @Test
    fun keepsVideoOnlyCodecsWithSeparateAudio() {
        val input = "#EXT-X-STREAM-INF:BANDWIDTH=1,CODECS=\"avc1.64001f\",AUDIO=\"aac\"\nhi.m3u8"
        assertEquals(input, HlsAudioFix.rewrite(input))
    }

    @Test
    fun leavesMediaPlaylistsAlone() {
        val input = "#EXTM3U\n#EXTINF:6.0,\nseg1.ts"
        assertEquals(input, HlsAudioFix.rewrite(input))
    }
}
