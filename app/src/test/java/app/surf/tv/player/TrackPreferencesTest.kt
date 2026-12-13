package app.surf.tv.player

import app.surf.tv.player.TrackPreferences.Subtitles
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TrackPreferencesTest {
    @Test
    fun roundTripsSubtitleChoices() {
        listOf(Subtitles.Off, Subtitles.On("spa"), Subtitles.On(null)).forEach {
            assertEquals(it, TrackPreferences.decode(TrackPreferences.encode(it)))
        }
    }

    @Test
    fun unsetStaysUnset() {
        assertNull(TrackPreferences.decode(null))
        assertNull(TrackPreferences.decode("something else"))
    }
}
