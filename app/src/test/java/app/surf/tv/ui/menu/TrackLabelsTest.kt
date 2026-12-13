package app.surf.tv.ui.menu

import app.surf.tv.player.TrackOption
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class TrackLabelsTest {
    private val words = TrackWords({ "Track $it" }, "Mono", "Stereo", "CC", "Forced")

    private fun track(
        language: String?,
        label: String? = null,
        codec: String? = null,
        channels: Int = 0,
        cc: Boolean = false,
    ) = TrackOption("g", 0, language, label, codec, channels, cc, forced = false, selected = false)

    @Test
    fun namesLanguagesInTheViewersLanguage() {
        val labels = trackLabels(listOf(track("spa"), track("eng")), Locale.forLanguageTag("es"), words)
        assertEquals(listOf("Español", "Inglés"), labels.map { it.title })
    }

    @Test
    fun describesFormat() {
        val labels = trackLabels(listOf(track("en", codec = "AC-3", channels = 6)), Locale.ENGLISH, words)
        assertEquals(TrackLabel("English", "AC-3 · 5.1"), labels.single())
    }

    @Test
    fun numbersTracksThatReadTheSame() {
        val tracks = listOf(track("eng"), track("eng"), track("spa"), track("spa", channels = 2))
        val labels = trackLabels(tracks, Locale.ENGLISH, words)
        assertEquals(listOf("English 1", "English 2", "Spanish", "Spanish"), labels.map { it.title })
        assertEquals("Stereo", labels[3].detail)
    }

    @Test
    fun fallsBackToStreamNameThenNumber() {
        val labels = trackLabels(listOf(track(null, label = "Director"), track(null, cc = true)), Locale.ENGLISH, words)
        assertEquals(TrackLabel("Director", ""), labels[0])
        assertEquals(TrackLabel("Track 2", "CC"), labels[1])
    }
}
