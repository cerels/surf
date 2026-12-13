package app.surf.tv.data.parse

import java.util.GregorianCalendar
import java.util.TimeZone

/** Parses XMLTV timestamps such as `20250101203000 +0100` into epoch milliseconds. */
object XmltvTime {
    private val pattern =
        Regex("""^(\d{4})(\d{2})(\d{2})(\d{2})(\d{2})(\d{2})?\s*(?:([+-])(\d{2})(\d{2}))?""")
    private val utc: TimeZone = TimeZone.getTimeZone("UTC")
    private const val MINUTES_PER_HOUR = 60
    private const val MILLIS_PER_MINUTE = 60_000L

    /** Capture groups of [pattern], in order; the ordinal is the group index. */
    private enum class Part { Whole, Year, Month, Day, Hour, Minute, Second, Sign, OffsetHours, OffsetMinutes }

    fun parse(value: String): Long? {
        val groups = pattern.find(value.trim())?.groupValues ?: return null
        fun part(p: Part): String = groups[p.ordinal]
        fun number(p: Part): Int = part(p).ifEmpty { "0" }.toInt()

        val calendar = GregorianCalendar(utc).apply {
            clear()
            set(
                number(Part.Year),
                number(Part.Month) - 1,
                number(Part.Day),
                number(Part.Hour),
                number(Part.Minute),
                number(Part.Second),
            )
        }
        val minutes = number(Part.OffsetHours) * MINUTES_PER_HOUR + number(Part.OffsetMinutes)
        val offset = if (part(Part.Sign) == "-") -minutes else minutes
        return calendar.timeInMillis - offset * MILLIS_PER_MINUTE
    }
}
