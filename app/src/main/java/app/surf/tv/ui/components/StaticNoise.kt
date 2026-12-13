package app.surf.tv.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.random.Random

private const val NOISE_W = 160
private const val NOISE_H = 90

/** Analog-style static shown while a channel tunes in. */
@Composable
internal fun StaticNoise(modifier: Modifier = Modifier) {
    val bitmap = remember { Bitmap.createBitmap(NOISE_W, NOISE_H, Bitmap.Config.ARGB_8888) }
    val image = remember(bitmap) { bitmap.asImageBitmap() }
    val pixels = remember { IntArray(NOISE_W * NOISE_H) }
    var frame by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        while (true) withFrameMillis { frame = it }
    }
    Canvas(modifier) {
        if (frame >= 0) {
            for (i in pixels.indices) {
                val v = Random.nextInt(256)
                pixels[i] = (0xFF shl 24) or (v shl 16) or (v shl 8) or v
            }
            bitmap.setPixels(pixels, 0, NOISE_W, 0, 0, NOISE_W, NOISE_H)
            drawImage(
                image = image,
                srcOffset = IntOffset.Zero,
                srcSize = IntSize(NOISE_W, NOISE_H),
                dstSize = IntSize(size.width.toInt(), size.height.toInt()),
                filterQuality = FilterQuality.None,
            )
        }
    }
}
