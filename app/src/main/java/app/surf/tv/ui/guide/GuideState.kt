package app.surf.tv.ui.guide

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.setValue
import app.surf.tv.data.model.Channel
import app.surf.tv.data.model.Program
import app.surf.tv.ui.TvUiState

internal const val SLOT_MS = 30L * 60 * 1000
internal const val SLOTS = 6
internal const val WINDOW_MS = SLOT_MS * SLOTS
private const val PAST_LIMIT_MS = 3L * 60 * 60 * 1000
private const val FUTURE_LIMIT_MS = 24L * 60 * 60 * 1000

/** Guide cursor: a row (channel) and a point in time; the selected programme is whatever covers it. */
@Stable
internal class GuideState {
    var row by mutableIntStateOf(0)
    var pointer by mutableLongStateOf(0L)
    var windowStart by mutableLongStateOf(0L)

    fun open(rows: List<Channel>, current: Channel?, now: Long) {
        row = rows.indexOfFirst { it.key == current?.key }.coerceAtLeast(0)
        pointer = now
        windowStart = now / SLOT_MS * SLOT_MS
    }

    fun selected(state: TvUiState, rows: List<Channel>): Program? =
        rows.getOrNull(row)?.let { state.programAt(it, pointer) }

    /** Single steps and pages wrap from the last channel to the first and back; pages stop at the ends first. */
    fun moveRow(delta: Int, size: Int) {
        if (size <= 0) return
        val target = row + delta
        row = when {
            target in 0 until size -> target
            delta > 0 -> if (row == size - 1) 0 else size - 1
            else -> if (row == 0) size - 1 else 0
        }
    }

    fun moveTime(forward: Boolean, state: TvUiState, rows: List<Channel>) {
        val program = selected(state, rows)
        val next = when {
            forward -> program?.end ?: (pointer + SLOT_MS)
            else -> (program?.start ?: pointer) - if (program == null) SLOT_MS else 1L
        }
        pointer = next.coerceIn(state.now - PAST_LIMIT_MS, state.now + FUTURE_LIMIT_MS)
        while (pointer < windowStart) windowStart -= SLOT_MS
        while (pointer >= windowStart + WINDOW_MS - SLOT_MS / 2) windowStart += SLOT_MS
    }
}
