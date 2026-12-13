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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalResources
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
import app.surf.tv.R
import app.surf.tv.data.CatalogEntry
import app.surf.tv.data.CatalogSection
import app.surf.tv.data.DefaultSources
import app.surf.tv.data.IptvCatalog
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
            Text(stringResource(R.string.playlists_title), fontSize = 36.sp, fontWeight = FontWeight.Bold)
            Text(
                state.busy ?: stringResource(R.string.playlists_intro),
                color = if (busy) SurfColors.AccentSoft else SurfColors.Dim,
            )
            if (state.playlists.isEmpty()) {
                Text(
                    stringResource(R.string.playlists_empty),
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
    val resources = LocalResources.current
    return produceState<IptvCatalog?>(null, resources) {
        value = withContext(Dispatchers.IO) { IptvCatalog.load(resources) }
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
        Text(stringResource(R.string.free_title), fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text(stringResource(R.string.free_intro), color = SurfColors.Dim)
        DefaultSources.Presets.forEachIndexed { index, preset ->
            val name = stringResource(preset.name)
            PresetButton(
                name = name,
                enabled = !busy,
                onClick = { actions.addPlaylist(name, preset.url, preset.epgUrl) },
                modifier = if (index == 0 && firstFocus != null) Modifier.focusRequester(firstFocus) else Modifier,
            )
        }
        Text(
            stringResource(R.string.free_one_at_a_time),
            color = SurfColors.Dim,
            modifier = Modifier.padding(top = 6.dp),
        )
        CatalogSection.entries.forEach { section ->
            OutlinedButton(
                onClick = { onBrowse(section) },
                modifier = Modifier.fillMaxWidth().focusRequester(sectionFocus.getValue(section)),
            ) {
                Text(stringResource(R.string.free_section_button, stringResource(section.title)), maxLines = 1)
            }
        }
        Text(
            stringResource(R.string.add_own_title),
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
        Text(
            stringResource(R.string.free_section_title, stringResource(section.title)),
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
        )
        Text(pluralStringResource(R.plurals.free_section_count, entries.size, entries.size), color = SurfColors.Dim)
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 8.dp),
            modifier = Modifier.fillMaxWidth().weight(1f),
        ) {
            section.everything?.let { preset ->
                item(key = preset.url) {
                    val name = stringResource(preset.name)
                    CatalogButton(
                        title = name,
                        detail = if (preset.url in added) stringResource(R.string.free_added) else "",
                        enabled = enabled,
                        onClick = { onAdd(name, preset.url, preset.epgUrl) },
                        modifier = Modifier.focusRequester(first),
                    )
                }
            }
            itemsIndexed(entries, key = { _, entry -> entry.url }) { index, entry ->
                val resources = LocalResources.current
                val detail = listOfNotNull(
                    entry.channels?.let { pluralStringResource(R.plurals.channel_count, it, it) },
                    stringResource(R.string.free_added).takeIf { entry.url in added },
                ).joinToString("  ·  ")
                CatalogButton(
                    title = entry.name,
                    detail = detail,
                    enabled = enabled,
                    onClick = { onAdd(section.playlistName(entry, resources), entry.url, null) },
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
        Text(
            if (active) stringResource(R.string.playlist_playing, playlist.name) else playlist.name,
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp,
        )
        Text(playlist.url, color = SurfColors.Dim, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        val updated = DateUtils.getRelativeTimeSpanString(playlist.updatedAt).toString()
        val channels = pluralStringResource(R.plurals.channel_count, playlist.channelCount, playlist.channelCount)
        val details = if (playlist.epgUrl != null) {
            R.string.playlist_details_guide
        } else {
            R.string.playlist_details_no_guide
        }
        Text(stringResource(details, channels, updated), color = SurfColors.Dim, fontSize = 13.sp)
        playlist.error?.let { Text(it, color = SurfColors.Live, fontSize = 13.sp) }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 10.dp)) {
            Button(
                onClick = { if (active) actions.closePlaylists() else actions.switchPlaylist(playlist.id) },
                modifier = firstButtonModifier,
            ) {
                Text(stringResource(if (active) R.string.playlist_watch else R.string.playlist_switch))
            }
            OutlinedButton(onClick = { actions.refreshPlaylist(playlist.id) }, enabled = !busy) {
                Text(stringResource(R.string.playlist_refresh))
            }
            OutlinedButton(
                onClick = {
                    if (confirmDelete) actions.deletePlaylist(playlist.id) else confirmDelete = true
                },
                modifier = Modifier.onFocusChanged { if (!it.isFocused) confirmDelete = false },
            ) {
                Text(stringResource(if (confirmDelete) R.string.playlist_delete_confirm else R.string.playlist_delete))
            }
        }
    }
}

@Composable
private fun PresetButton(name: String, enabled: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    OutlinedButton(onClick = onClick, enabled = enabled, modifier = modifier.fillMaxWidth()) {
        Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun AddPlaylistForm(enabled: Boolean, onAdd: (String, String, String?) -> Unit, modifier: Modifier = Modifier) {
    var name by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var epg by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<Int?>(null) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TvTextField(stringResource(R.string.add_name), name, { name = it }, KeyboardType.Text, ImeAction.Next)
        TvTextField(stringResource(R.string.add_playlist_link), url, { url = it }, KeyboardType.Uri, ImeAction.Next)
        TvTextField(stringResource(R.string.add_guide_link), epg, { epg = it }, KeyboardType.Uri, ImeAction.Done)
        error?.let { Text(stringResource(it), color = SurfColors.Live, fontSize = 14.sp) }
        Button(
            enabled = enabled,
            onClick = {
                val link = url.trim()
                val guide = epg.trim()
                error = when {
                    !link.isWebLink() -> R.string.error_playlist_link
                    guide.isNotEmpty() && !guide.isWebLink() -> R.string.error_guide_link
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
            Text(stringResource(R.string.add_button))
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
