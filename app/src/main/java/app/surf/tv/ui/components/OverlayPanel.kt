package app.surf.tv.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer

private const val SHOW_MS = 160
private const val SLIDE_FRACTION = 0.2f

/**
 * Shows and hides an overlay without throwing it away. Building a list of channels or a guide
 * from scratch costs a TV box more than a frame, so after the first show (or once [warm] asks
 * for it ahead of time) the content stays composed and closing only hides it. A hidden panel
 * has zero alpha, which the renderer skips entirely.
 *
 * The fade multiplies each draw by the alpha instead of rendering the whole panel into an
 * off-screen buffer first, which TV GPUs are slow at.
 */
@Composable
internal fun OverlayPanel(
    visible: Boolean,
    modifier: Modifier = Modifier,
    from: SlideFrom = SlideFrom.Nowhere,
    warm: Boolean = false,
    content: @Composable () -> Unit,
) {
    val seen = remember { BooleanArray(1) }
    if (visible || warm) seen[0] = true
    if (!seen[0]) return
    val shown by animateFloatAsState(if (visible) 1f else 0f, tween(SHOW_MS), label = "overlay")
    Box(
        modifier.graphicsLayer {
            alpha = shown
            compositingStrategy = CompositingStrategy.ModulateAlpha
            val hiddenBy = (1f - shown) * size.width * SLIDE_FRACTION
            translationX = when (from) {
                SlideFrom.Left -> -hiddenBy
                SlideFrom.Right -> hiddenBy
                SlideFrom.Nowhere -> 0f
            }
        },
    ) {
        content()
    }
}

/**
 * Returns [value] while [visible], and the last visible value while hidden, so a hidden
 * overlay does not recompose for clock ticks or channel changes nobody can see.
 */
@Composable
internal fun <T> heldWhileHidden(visible: Boolean, value: T): T {
    val held = remember { arrayOfNulls<Any?>(1) }
    if (visible || held[0] == null) held[0] = value
    @Suppress("UNCHECKED_CAST")
    return held[0] as T
}
