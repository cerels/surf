package app.surf.tv.ui.list

import org.junit.Assert.assertEquals
import org.junit.Test

class ChannelListStateTest {
    private val size = 20

    @Test
    fun downFromLastWrapsToFirst() {
        val list = ChannelListState().apply { cursor = size - 1 }
        list.moveChannel(1, size)
        assertEquals(0, list.cursor)
    }

    @Test
    fun upFromFirstWrapsToLast() {
        val list = ChannelListState()
        list.moveChannel(-1, size)
        assertEquals(size - 1, list.cursor)
    }

    @Test
    fun pageStopsAtTheEndBeforeWrapping() {
        val list = ChannelListState().apply { cursor = size - 3 }
        list.moveChannel(8, size)
        assertEquals(size - 1, list.cursor)
        list.moveChannel(8, size)
        assertEquals(0, list.cursor)
    }
}
