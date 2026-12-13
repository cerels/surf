package app.surf.tv.data

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import app.surf.tv.R
import app.surf.tv.data.source.SourceOpener

/** A ready-made playlist; [name] is a string resource, so it reads in the app's language. */
@Immutable
data class Preset(@param:StringRes val name: Int, val url: String, val epgUrl: String? = null)

/** Free, publicly listed sources from https://github.com/iptv-org/iptv plus a tiny offline-safe demo. */
object DefaultSources {
    /** Loaded automatically on first launch so the app opens on live TV. */
    val FirstRun = Preset(
        name = R.string.preset_free_public,
        url = "https://iptv-org.github.io/iptv/index.category.m3u",
    )

    /** Single-playlist presets; countries, languages, regions and categories live in [IptvCatalog]. */
    val Presets: List<Preset> = listOf(
        FirstRun,
        Preset(R.string.preset_news, "https://iptv-org.github.io/iptv/categories/news.m3u"),
        Preset(R.string.preset_demo, "${SourceOpener.ASSET_SCHEME}demo.m3u"),
    )
}
