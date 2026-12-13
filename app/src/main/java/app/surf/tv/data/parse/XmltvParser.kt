package app.surf.tv.data.parse

import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import java.io.InputStream

data class XmltvProgramme(
    val channelId: String,
    val start: Long,
    val stop: Long,
    val title: String,
    val description: String,
)

interface XmltvSink {
    fun onChannel(id: String, names: List<String>)
    fun onProgramme(programme: XmltvProgramme)
}

/** Pull parser for XMLTV guides; streams results to a [XmltvSink] so large guides never sit in memory. */
object XmltvParser {
    fun parse(input: InputStream, sink: XmltvSink) {
        val parser = Xml.newPullParser().apply {
            setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
            setInput(input, null)
        }
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG) {
                when (parser.name) {
                    "channel" -> readChannel(parser, sink)
                    "programme" -> readProgramme(parser, sink)
                }
            }
            event = parser.next()
        }
    }

    private fun readChannel(parser: XmlPullParser, sink: XmltvSink) {
        val id = parser.getAttributeValue(null, "id")
        val names = ArrayList<String>()
        parser.forEachChild { tag ->
            if (tag == "display-name") names += parser.nextText().trim()
        }
        if (!id.isNullOrBlank()) sink.onChannel(id, names)
    }

    private fun readProgramme(parser: XmlPullParser, sink: XmltvSink) {
        val channel = parser.getAttributeValue(null, "channel")
        val start = parser.getAttributeValue(null, "start")?.let(XmltvTime::parse)
        val stop = parser.getAttributeValue(null, "stop")?.let(XmltvTime::parse)
        var title = ""
        var description = ""
        parser.forEachChild { tag ->
            when (tag) {
                "title" -> if (title.isEmpty()) title = parser.nextText().trim()
                "desc" -> if (description.isEmpty()) description = parser.nextText().trim()
            }
        }
        if (channel == null || start == null || stop == null) return
        if (stop > start) {
            sink.onProgramme(XmltvProgramme(channel, start, stop, title.ifEmpty { "Untitled" }, description))
        }
    }

    private inline fun XmlPullParser.forEachChild(block: (String) -> Unit) {
        val parentDepth = depth
        while (true) {
            val event = next()
            if (event == XmlPullParser.END_DOCUMENT) return
            if (event == XmlPullParser.END_TAG && depth == parentDepth) return
            if (event == XmlPullParser.START_TAG) block(name)
        }
    }
}
