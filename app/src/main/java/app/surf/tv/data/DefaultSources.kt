package app.surf.tv.data

import androidx.compose.runtime.Immutable
import app.surf.tv.data.source.SourceOpener

@Immutable
data class Preset(val name: String, val url: String, val epgUrl: String? = null)

/** Free, publicly listed sources from https://github.com/iptv-org/iptv plus a tiny offline-safe demo. */
object DefaultSources {
    /** Loaded automatically on first launch so the app opens on live TV. */
    val FirstRun = Preset(
        name = "Free public channels",
        url = "https://iptv-org.github.io/iptv/index.category.m3u",
    )

    /** Single-playlist presets; countries, languages, regions and categories live in [IptvCatalog]. */
    val Presets: List<Preset> = listOf(
        FirstRun,
        Preset("Public news channels", "https://iptv-org.github.io/iptv/categories/news.m3u"),
        Preset("Demo test streams", "${SourceOpener.ASSET_SCHEME}demo.m3u"),
    )
}
