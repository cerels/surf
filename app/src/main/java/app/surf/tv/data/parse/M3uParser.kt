package app.surf.tv.data.parse

import java.io.BufferedReader

data class M3uEntry(
    val name: String,
    val url: String,
    val group: String?,
    val logo: String?,
    val tvgId: String?,
    val number: Int?,
)

data class M3uPlaylist(val epgUrl: String?, val entries: List<M3uEntry>)

/** Streaming parser for extended M3U playlists (#EXTM3U / #EXTINF / #EXTGRP). */
object M3uParser {
    private val attribute = Regex("""([A-Za-z0-9_-]+)\s*=\s*"([^"]*)"""")

    private class Info(val name: String, val attrs: Map<String, String>)

    fun parse(reader: BufferedReader): M3uPlaylist {
        var epgUrl: String? = null
        var info: Info? = null
        var extGroup: String? = null
        val entries = ArrayList<M3uEntry>()
        reader.lineSequence().map(String::trim).filter(String::isNotEmpty).forEach { line ->
            when {
                line.startsWith("#EXTM3U", ignoreCase = true) -> epgUrl = headerEpg(line) ?: epgUrl
                line.startsWith("#EXTINF", ignoreCase = true) -> {
                    info = parseInfo(line)
                    extGroup = null
                }
                line.startsWith("#EXTGRP:", ignoreCase = true) ->
                    extGroup = line.substringAfter(':').trim().ifEmpty { null }
                line.startsWith("#") -> Unit
                else -> {
                    val current = info ?: Info(fallbackName(line), emptyMap())
                    entries += current.toEntry(line, extGroup)
                    info = null
                    extGroup = null
                }
            }
        }
        return M3uPlaylist(epgUrl, entries)
    }

    private fun headerEpg(line: String): String? {
        val attrs = attributes(line)
        val raw = attrs["url-tvg"] ?: attrs["x-tvg-url"] ?: return null
        return raw.substringBefore(',').trim().ifEmpty { null }
    }

    private fun parseInfo(line: String): Info {
        val body = line.substringAfter(':')
        var inQuotes = false
        var split = -1
        for (i in body.indices) {
            when (body[i]) {
                '"' -> inQuotes = !inQuotes
                ',' -> if (!inQuotes) {
                    split = i
                    break
                }
            }
        }
        val attrPart = if (split >= 0) body.substring(0, split) else body
        val attrs = attributes(attrPart)
        val title = if (split >= 0) body.substring(split + 1).trim() else ""
        return Info(title.ifEmpty { attrs["tvg-name"].orEmpty().ifEmpty { "Channel" } }, attrs)
    }

    private fun attributes(text: String): Map<String, String> =
        attribute.findAll(text).associate { it.groupValues[1].lowercase() to it.groupValues[2].trim() }

    private fun fallbackName(url: String): String =
        url.substringBefore('?').trimEnd('/').substringAfterLast('/').ifEmpty { url }

    private fun Info.toEntry(url: String, extGroup: String?) = M3uEntry(
        name = name,
        url = url,
        group = attrs["group-title"]?.substringBefore(';')?.trim()?.ifEmpty { null } ?: extGroup,
        logo = attrs["tvg-logo"]?.ifBlank { null },
        tvgId = attrs["tvg-id"]?.ifBlank { null },
        number = (attrs["tvg-chno"] ?: attrs["channel-number"])?.toIntOrNull(),
    )
}
