package app.surf.tv.player

import androidx.media3.common.Format
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExactSizeRenderersFactoryTest {
    private fun video(width: Int, height: Int) = Format.Builder().setWidth(width).setHeight(height).build()

    @Test
    fun keepsDecoderForSameSize() {
        assertTrue(sameSize(video(720, 480), video(720, 480)))
    }

    @Test
    fun dropsDecoderWhenZappingFromHdToSd() {
        assertFalse(sameSize(video(1920, 1080), video(544, 480)))
    }

    @Test
    fun dropsDecoderBetweenSdSizes() {
        assertFalse(sameSize(video(720, 480), video(544, 480)))
    }

    @Test
    fun dropsDecoderWhenSizeUnknown() {
        assertFalse(sameSize(video(Format.NO_VALUE, Format.NO_VALUE), video(720, 480)))
    }
}
