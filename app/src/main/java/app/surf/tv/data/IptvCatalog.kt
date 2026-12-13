package app.surf.tv.data

import android.content.res.AssetManager
import androidx.compose.runtime.Immutable

/** One iptv-org playlist that can be added on its own, such as a single country or language. */
@Immutable
data class CatalogEntry(val name: String, val url: String, val channels: Int?)

/** The ways iptv-org splits its channels, each offered as a list of separate playlists. */
enum class CatalogSection(val title: String, val folder: String, val everything: Preset?) {
    Countries(
        "By country",
        "countries",
        Preset("All countries in one playlist", "https://iptv-org.github.io/iptv/index.country.m3u"),
    ),
    Languages(
        "By language",
        "languages",
        Preset("All languages in one playlist", "https://iptv-org.github.io/iptv/index.language.m3u"),
    ),
    Regions("By region", "regions", null),
    Categories("By category", "categories", null),
    ;

    /** Name the playlist gets once added: a country stands on its own, the rest read as "Spanish channels". */
    fun playlistName(entry: CatalogEntry): String = if (this == Countries) entry.name else "${entry.name} channels"
}

/**
 * Snapshot of iptv-org's playlist index, bundled as `assets/iptv_catalog.tsv` so it opens instantly and
 * offline. Rebuild it with `scripts/update_iptv_catalog.py`.
 */
@Immutable
class IptvCatalog(private val sections: Map<CatalogSection, List<CatalogEntry>>) {
    operator fun get(section: CatalogSection): List<CatalogEntry> = sections[section].orEmpty()

    companion object {
        private const val FILE = "iptv_catalog.tsv"
        private const val FIELDS = 4

        /** Reads the bundled snapshot; call it off the main thread. */
        fun load(assets: AssetManager): IptvCatalog {
            val byFolder = CatalogSection.entries.associateBy { it.folder }
            val rows = assets.open(FILE).bufferedReader().useLines { lines ->
                lines.mapNotNull { line ->
                    val fields = line.split('\t')
                    val section = byFolder[fields.first()]
                    if (fields.size < FIELDS || section == null) {
                        null
                    } else {
                        val (_, name, count) = fields
                        section to CatalogEntry(name, url = fields.last(), channels = count.toIntOrNull())
                    }
                }.toList()
            }
            val grouped = rows.groupBy({ it.first }, { it.second }).mapValues { (section, entries) ->
                // Languages run into the hundreds: the ones with the most channels come first.
                if (section == CatalogSection.Languages) entries.sortedByDescending { it.channels ?: 0 } else entries
            }
            return IptvCatalog(grouped)
        }
    }
}
