package app.surf.tv.data.parse

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class XmltvTimeTest {
    @Test
    fun `parses utc and offsets`() {
        assertEquals(1_735_734_600_000L, XmltvTime.parse("20250101123000 +0000"))
        assertEquals(1_735_734_600_000L, XmltvTime.parse("20250101133000 +0100"))
        assertEquals(1_735_734_600_000L, XmltvTime.parse("20250101070000 -0530"))
    }

    @Test
    fun `missing seconds and zone default to zero`() {
        assertEquals(1_735_734_600_000L, XmltvTime.parse("202501011230"))
    }

    @Test
    fun `rejects garbage`() {
        assertNull(XmltvTime.parse("tomorrow"))
    }
}
