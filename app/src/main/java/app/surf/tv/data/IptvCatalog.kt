package app.surf.tv.data

import android.content.res.Resources
import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import androidx.core.os.ConfigurationCompat
import app.surf.tv.R
import java.text.Collator
import java.util.Locale

/** One iptv-org playlist that can be added on its own, such as a single country or language; [name] is translated. */
@Immutable
data class CatalogEntry(val name: String, val url: String, val channels: Int?)

/** The ways iptv-org splits its channels, each offered as a list of separate playlists. */
enum class CatalogSection(@param:StringRes val title: Int, val folder: String, val everything: Preset?) {
    Countries(
        R.string.catalog_by_country,
        "countries",
        Preset(R.string.catalog_all_countries, "https://iptv-org.github.io/iptv/index.country.m3u"),
    ),
    Languages(
        R.string.catalog_by_language,
        "languages",
        Preset(R.string.catalog_all_languages, "https://iptv-org.github.io/iptv/index.language.m3u"),
    ),
    Regions(R.string.catalog_by_region, "regions", null),
    Categories(R.string.catalog_by_category, "categories", null),
    ;

    /** Name the playlist gets once added: a country stands on its own, the rest read as "Spanish channels". */
    fun playlistName(entry: CatalogEntry, resources: Resources): String =
        if (this == Countries) entry.name else resources.getString(R.string.catalog_playlist_name, entry.name)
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

        /** "co.m3u": a two-letter country code. */
        private const val COUNTRY_FILE_LENGTH = 6

        /** Reads the bundled snapshot, with names in the app's language; call it off the main thread. */
        fun load(resources: Resources): IptvCatalog {
            val locale = ConfigurationCompat.getLocales(resources.configuration)[0] ?: Locale.getDefault()
            val byFolder = CatalogSection.entries.associateBy { it.folder }
            val rows = resources.assets.open(FILE).bufferedReader().useLines { lines ->
                lines.mapNotNull { line ->
                    val fields = line.split('\t')
                    val section = byFolder[fields.first()]
                    if (fields.size < FIELDS || section == null) {
                        null
                    } else {
                        val (_, name, count) = fields
                        val url = fields.last()
                        val code = url.substringAfterLast('/').substringBefore('.')
                        val local = localName(section, name, code, resources, locale)
                        section to CatalogEntry(local, url = url, channels = count.toIntOrNull())
                    }
                }.toList()
            }
            val grouped = rows.groupBy({ it.first }, { it.second }).mapValues { (section, entries) ->
                when (section) {
                    // Languages run into the hundreds: the ones with the most channels come first.
                    CatalogSection.Languages -> entries.sortedByDescending { it.channels ?: 0 }
                    CatalogSection.Countries -> sortCountries(entries, locale)
                    else -> entries
                }
            }
            return IptvCatalog(grouped)
        }

        private fun localName(
            section: CatalogSection,
            name: String,
            code: String,
            resources: Resources,
            locale: Locale,
        ): String {
            val local = when (section) {
                CatalogSection.Countries -> when (code) {
                    "int" -> resources.getString(R.string.catalog_international)
                    "undefined" -> resources.getString(R.string.catalog_undefined)
                    // Keep the flag iptv-org puts in front of the name.
                    else -> CatalogNames.country(code, locale)?.let { "${name.flag()} $it".trim() }
                }
                CatalogSection.Languages -> CatalogNames.language(code, locale)
                CatalogSection.Regions -> CatalogNames.regionRes(code)?.let(resources::getString)
                CatalogSection.Categories -> CatalogNames.groupRes(name)?.let(resources::getString)
            }
            return local ?: name
        }

        /** The flag emoji iptv-org puts before a country's name, or "" when there is none. */
        private fun String.flag(): String =
            substringBefore(' ', "").takeIf { prefix -> prefix.none(Char::isLetter) }.orEmpty()

        /** Alphabetical in the reader's language, ignoring the flag; International and Undefined stay last. */
        private fun sortCountries(entries: List<CatalogEntry>, locale: Locale): List<CatalogEntry> {
            val collator = Collator.getInstance(locale)
            val (countries, rest) = entries.partition { it.url.substringAfterLast('/').length == COUNTRY_FILE_LENGTH }
            return countries.sortedWith(compareBy(collator) { it.name.removePrefix(it.name.flag()).trim() }) + rest
        }
    }
}
