package app.surf.tv.data

import androidx.annotation.StringRes
import app.surf.tv.R
import java.util.Locale
import java.util.MissingResourceException

/**
 * Names in the reader's language for what iptv-org labels in English. Regions and categories are app
 * strings; countries and languages come from the system's own locale data, so they need no translating.
 */
object CatalogNames {
    private val groups: Map<String, Int> = mapOf(
        "Animation" to R.string.category_animation,
        "Auto" to R.string.category_auto,
        "Business" to R.string.category_business,
        "Classic" to R.string.category_classic,
        "Comedy" to R.string.category_comedy,
        "Cooking" to R.string.category_cooking,
        "Culture" to R.string.category_culture,
        "Documentary" to R.string.category_documentary,
        "Education" to R.string.category_education,
        "Entertainment" to R.string.category_entertainment,
        "Family" to R.string.category_family,
        "General" to R.string.category_general,
        "Interactive" to R.string.category_interactive,
        "Kids" to R.string.category_kids,
        "Legislative" to R.string.category_legislative,
        "Lifestyle" to R.string.category_lifestyle,
        "Movies" to R.string.category_movies,
        "Music" to R.string.category_music,
        "News" to R.string.category_news,
        "Outdoor" to R.string.category_outdoor,
        "Public" to R.string.category_public,
        "Relax" to R.string.category_relax,
        "Religious" to R.string.category_religious,
        "Science" to R.string.category_science,
        "Series" to R.string.category_series,
        "Shop" to R.string.category_shop,
        "Sports" to R.string.category_sports,
        "Travel" to R.string.category_travel,
        "Weather" to R.string.category_weather,
        "Woman" to R.string.category_woman,
        "Undefined" to R.string.catalog_undefined,
        OTHER_GROUP to R.string.group_other,
    )

    private val regions: Map<String, Int> = mapOf(
        "afr" to R.string.region_afr,
        "amer" to R.string.region_amer,
        "noram" to R.string.region_noram,
        "cenamer" to R.string.region_cenamer,
        "carib" to R.string.region_carib,
        "southam" to R.string.region_southam,
        "latam" to R.string.region_latam,
        "eur" to R.string.region_eur,
        "asia" to R.string.region_asia,
        "mideast" to R.string.region_mideast,
        "oce" to R.string.region_oce,
    )

    /** iptv-org writes three-letter language codes; the system names most languages by their two-letter code. */
    private val twoLetterCodes: Map<String, String> by lazy {
        Locale.getISOLanguages().mapNotNull { code ->
            try {
                Locale.forLanguageTag(code).isO3Language to code
            } catch (_: MissingResourceException) {
                null
            }
        }.toMap()
    }

    /** A playlist group or iptv-org category, such as "News"; null for names the playlist made up. */
    @StringRes
    fun groupRes(name: String): Int? = groups[name]

    /** An iptv-org region by the code in its playlist link, such as "latam". */
    @StringRes
    fun regionRes(code: String): Int? = regions[code]

    /** A country by iptv-org's code, such as "co"; null when the system has no name for it. */
    fun country(code: String, locale: Locale): String? {
        // iptv-org follows the common "uk" rather than ISO's "GB".
        val region = if (code.equals("uk", ignoreCase = true)) "GB" else code.uppercase(Locale.ROOT)
        if (region.length != 2) return null
        val name = Locale.forLanguageTag("und-$region").getDisplayCountry(locale)
        return name.takeUnless { it.isBlank() || it.equals(region, ignoreCase = true) }
    }

    /** A language by iptv-org's three-letter code, such as "spa", capitalised to head a list entry. */
    fun language(code: String, locale: Locale): String? {
        val tag = twoLetterCodes[code] ?: code
        val name = Locale.forLanguageTag(tag).getDisplayLanguage(locale)
        if (name.isBlank() || name.equals(tag, ignoreCase = true) || name.equals(code, ignoreCase = true)) return null
        return name.replaceFirstChar { it.titlecase(locale) }
    }

    /** Group title given to channels whose playlist names no group. Stored as is, translated when shown. */
    const val OTHER_GROUP = "Other"
}
