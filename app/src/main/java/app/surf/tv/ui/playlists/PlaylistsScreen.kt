package app.surf.tv.ui.playlists

import android.text.format.DateUtils
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Button
import androidx.tv.material3.OutlinedButton
import androidx.tv.material3.Text
import app.surf.tv.data.CatalogEntry
import app.surf.tv.data.CatalogSection
import app.surf.tv.data.DefaultSources
import app.surf.tv.data.IptvCatalog
import app.surf.tv.data.Preset
import app.surf.tv.data.model.Playlist
import app.surf.tv.ui.TvActions
import app.surf.tv.ui.TvUiState
import app.surf.tv.ui.theme.SurfColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Manage playlists with the D-pad: switch, refresh, delete, add by link or from a free preset. */
@Composable
internal fun PlaylistsScreen(state: TvUiState, actions: TvActions, modifier: Modifier = Modifier) {
    val activity = LocalActivity.current
    BackHandler { if (state.playlists.isEmpty()) activity?.finish() else actions.closePlaylists() }
    val firstFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { firstFocus.requestFocus() }
    val busy = state.busy != null
    val noPlaylists = state.playlists.isEmpty()
    val catalog by rememberCatalog()
    var browsing by rememberSaveable { mutableStateOf<CatalogSection?>(null) }
    val sectionFocus = remember { CatalogSection.entries.associateWith { FocusRequester() } }
    // Back from a section list puts focus on the button that opened it.
    var returnFocus by remember { mutableStateOf<CatalogSection?>(null) }
    LaunchedEffect(browsing) {
        val from = returnFocus
        if (browsing == null && from != null) sectionFocus.getValue(from).requestFocus()
        returnFocus = browsing
    }

    Row(
        modifier.fillMaxSize().background(SurfColors.Background).padding(horizontal = 56.dp, vertical = 40.dp),
        horizontalArrangement = Arrangement.spacedBy(48.dp),
    ) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("Playlists", fontSize = 36.sp, fontWeight = FontWeight.Bold)
            Text(
                state.busy ?: "One playlist plays at a time. Switch any time with the yellow key or the menu.",
                color = if (busy) SurfColors.AccentSoft else SurfColors.Dim,
            )
            if (state.playlists.isEmpty()) {
                Text(
                    "No playlists yet. Add one with a link, or pick a free source on the right.",
                    color = SurfColors.Dim,
                )
            }
            state.playlists.forEachIndexed { index, playlist ->
                PlaylistCard(
                    playlist = playlist,
                    active = playlist.id == state.active?.id,
                    busy = busy,
                    actions = actions,
                    firstButtonModifier = if (index == 0) Modifier.focusRequester(firstFocus) else Modifier,
                )
            }
        }
        val section = browsing
        if (section == null) {
            FreeChannelsColumn(
                state = state,
                actions = actions,
                onBrowse = { browsing = it },
                sectionFocus = sectionFocus,
                firstFocus = if (noPlaylists) firstFocus else null,
                modifier = Modifier.weight(1f),
            )
        } else {
            CatalogBrowser(
                section = section,
                entries = catalog?.get(section).orEmpty(),
                added = remember(state.playlists) { state.playlists.mapTo(HashSet()) { it.url } },
                enabled = !busy,
                onAdd = actions::addPlaylist,
                onClose = { browsing = null },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/** The bundled iptv-org catalog, read off the main thread; null until it is ready. */
@Composable
private fun rememberCatalog(): State<IptvCatalog?> {
    val context = LocalContext.current
    return produceState<IptvCatalog?>(null) {
        value = withContext(Dispatchers.IO) { IptvCatalog.load(context.assets) }
    }
}

@Composable
private fun FreeChannelsColumn(
    state: TvUiState,
    actions: TvActions,
    onBrowse: (CatalogSection) -> Unit,
    sectionFocus: Map<CatalogSection, FocusRequester>,
    firstFocus: FocusRequester?,
    modifier: Modifier = Modifier,
) {
    val busy = state.busy != null
    Column(
        modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("Free public channels", fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text("From the iptv-org project: thousands of publicly available streams.", color = SurfColors.Dim)
        DefaultSources.Presets.forEachIndexed { index, preset ->
            PresetButton(
                preset = preset,
                enabled = !busy,
                onClick = { actions.addPlaylist(preset.name, preset.url, preset.epgUrl) },
                modifier = if (index == 0 && firstFocus != null) Modifier.focusRequester(firstFocus) else Modifier,
            )
        }
        Text(
            "One country, language or region at a time",
            color = SurfColors.Dim,
            modifier = Modifier.padding(top = 6.dp),
        )
        CatalogSection.entries.forEach { section ->
            OutlinedButton(
                onClick = { onBrowse(section) },
                modifier = Modifier.fillMaxWidth().focusRequester(sectionFocus.getValue(section)),
            ) {
                Text("${section.title}  ›", maxLines = 1)
            }
        }
        Text(
            "Add your own",
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(top = 18.dp),
        )
        AddPlaylistForm(enabled = !busy, onAdd = actions::addPlaylist)
    }
}

/** Every playlist in one section, such as each country on its own; BACK returns to the presets. */
@Composable
private fun CatalogBrowser(
    section: CatalogSection,
    entries: List<CatalogEntry>,
    added: Set<String>,
    enabled: Boolean,
    onAdd: (String, String, String?) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onClose)
    val first = remember { FocusRequester() }
    LaunchedEffect(section, entries.isNotEmpty()) { if (entries.isNotEmpty()) first.requestFocus() }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Free public channels  ›  ${section.title}", fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text("${entries.size} playlists. OK adds one, BACK returns.", color = SurfColors.Dim)
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 8.dp),
            modifier = Modifier.fillMaxWidth().weight(1f),
        ) {
            section.everything?.let { preset ->
                item(key = preset.url) {
                    CatalogButton(
                        title = preset.name,
                        detail = if (preset.url in added) "added" else "",
                        enabled = enabled,
                        onClick = { onAdd(preset.name, preset.url, preset.epgUrl) },
                        modifier = Modifier.focusRequester(first),
                    )
                }
            }
            itemsIndexed(entries, key = { _, entry -> entry.url }) { index, entry ->
                val detail = listOfNotNull(
                    entry.channels?.let { "$it channels" },
                    "added".takeIf { entry.url in added },
                ).joinToString("  ·  ")
                CatalogButton(
                    title = entry.name,
                    detail = detail,
                    enabled = enabled,
                    onClick = { onAdd(section.playlistName(entry), entry.url, null) },
                    modifier = if (index == 0 && section.everything == null) {
                        Modifier.focusRequester(first)
                    } else {
                        Modifier
                    },
                )
            }
        }
    }
}

@Composable
private fun CatalogButton(
    title: String,
    detail: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedButton(onClick = onClick, enabled = enabled, modifier = modifier.fillMaxWidth()) {
        Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        if (detail.isNotEmpty()) Text(detail, fontSize = 13.sp, maxLines = 1)
    }
}

@Composable
private fun PlaylistCard(
    playlist: Playlist,
    active: Boolean,
    busy: Boolean,
    actions: TvActions,
    modifier: Modifier = Modifier,
    firstButtonModifier: Modifier = Modifier,
) {
    var confirmDelete by remember(playlist.id) { mutableStateOf(false) }
    Column(
        modifier.fillMaxWidth()
            .background(SurfColors.Card, RoundedCornerShape(14.dp))
            .border(1.dp, if (active) SurfColors.Accent else Color.Transparent, RoundedCornerShape(14.dp))
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(playlist.name + if (active) "   ·   Playing" else "", fontWeight = FontWeight.Bold, fontSize = 18.sp)
        Text(playlist.url, color = SurfColors.Dim, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        val updated = DateUtils.getRelativeTimeSpanString(playlist.updatedAt).toString()
        val guide = if (playlist.epgUrl != null) "with guide" else "no guide"
        Text("${playlist.channelCount} channels, $guide, updated $updated", color = SurfColors.Dim, fontSize = 13.sp)
        playlist.error?.let { Text(it, color = SurfColors.Live, fontSize = 13.sp) }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 10.dp)) {
            Button(
                onClick = { if (active) actions.closePlaylists() else actions.switchPlaylist(playlist.id) },
                modifier = firstButtonModifier,
            ) {
                Text(if (active) "Watch" else "Switch")
            }
            OutlinedButton(onClick = { actions.refreshPlaylist(playlist.id) }, enabled = !busy) { Text("Refresh") }
            OutlinedButton(
                onClick = {
                    if (confirmDelete) actions.deletePlaylist(playlist.id) else confirmDelete = true
                },
                modifier = Modifier.onFocusChanged { if (!it.isFocused) confirmDelete = false },
            ) {
                Text(if (confirmDelete) "Press again to delete" else "Delete")
            }
        }
    }
}

@Composable
private fun PresetButton(preset: Preset, enabled: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    OutlinedButton(onClick = onClick, enabled = enabled, modifier = modifier.fillMaxWidth()) {
        Text(preset.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun AddPlaylistForm(enabled: Boolean, onAdd: (String, String, String?) -> Unit, modifier: Modifier = Modifier) {
    var name by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var epg by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TvTextField("Name", name, { name = it }, KeyboardType.Text, ImeAction.Next)
        TvTextField("Playlist link (M3U)", url, { url = it }, KeyboardType.Uri, ImeAction.Next)
        TvTextField("Guide link (XMLTV, optional)", epg, { epg = it }, KeyboardType.Uri, ImeAction.Done)
        error?.let { Text(it, color = SurfColors.Live, fontSize = 14.sp) }
        Button(
            enabled = enabled,
            onClick = {
                val link = url.trim()
                val guide = epg.trim()
                error = when {
                    !link.isWebLink() -> "The playlist link must start with http:// or https://"
                    guide.isNotEmpty() && !guide.isWebLink() -> "The guide link must start with http:// or https://"
                    else -> null
                }
                if (error == null) {
                    onAdd(
                        name.trim().ifEmpty { link.substringAfter("://").substringBefore('/') },
                        link,
                        guide.ifEmpty { null },
                    )
                }
            },
        ) {
            Text("Add playlist")
        }
    }
}

private fun String.isWebLink(): Boolean {
    val scheme = listOf("http://", "https://").firstOrNull { startsWith(it, ignoreCase = true) }
    return scheme != null && length > scheme.length
}

@Composable
private fun TvTextField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    keyboardType: KeyboardType,
    imeAction: ImeAction,
    modifier: Modifier = Modifier,
) {
    var focused by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, color = SurfColors.Dim, fontSize = 14.sp)
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = TextStyle(color = SurfColors.Ink, fontSize = 18.sp),
            cursorBrush = SolidColor(SurfColors.Accent),
            keyboardOptions = KeyboardOptions(
                keyboardType = keyboardType,
                imeAction = imeAction,
                autoCorrectEnabled = false,
            ),
            keyboardActions = KeyboardActions(onAny = { focusManager.moveFocus(FocusDirection.Down) }),
            modifier = Modifier.fillMaxWidth()
                .onFocusChanged { focused = it.isFocused }
                .background(Color(0xFF0B0D12), RoundedCornerShape(10.dp))
                .border(2.dp, if (focused) SurfColors.Accent else Color(0xFF333B4A), RoundedCornerShape(10.dp))
                .padding(14.dp),
        )
    }
}
