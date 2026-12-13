package app.surf.tv.ui

import android.util.Log
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.Player
import app.surf.tv.R
import app.surf.tv.data.AppStrings
import app.surf.tv.data.CatalogNames
import app.surf.tv.data.DefaultSources
import app.surf.tv.data.PlaylistRepository
import app.surf.tv.data.PrefsRepository
import app.surf.tv.data.model.Channel
import app.surf.tv.data.model.PlaybackStatus
import app.surf.tv.data.model.Playlist
import app.surf.tv.data.model.Program
import app.surf.tv.data.model.Reminder
import app.surf.tv.data.source.StreamProbe
import app.surf.tv.player.TrackOption
import app.surf.tv.player.TrackPreferences
import app.surf.tv.player.TvPlayerFactory
import dagger.hilt.android.lifecycle.HiltViewModel
import app.surf.tv.ui.list.ChannelGroup
import app.surf.tv.ui.list.ChannelIndex
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException
import javax.inject.Inject

/** Channels of one playlist, tagged so a stale list is never mixed with a newly active playlist. */
private data class Lineup(
    val playlistId: Long?,
    val index: ChannelIndex = ChannelIndex.Empty,
    /** Every channel of the playlist, offline ones included, for the next check. */
    val all: List<Channel> = emptyList(),
    val offlineCount: Int = 0,
) {
    val channels: List<Channel> get() = index.channels
}

/** Short-lived UI state that is not stored anywhere. */
private data class Session(
    val screen: Screen = Screen.Player,
    val overlay: Overlay = Overlay.None,
    val infoVisible: Boolean = false,
    val numberEntry: String = "",
    val message: String? = null,
    val busy: String? = null,
    val currentKey: String? = null,
    val previousKey: String? = null,
    val tunedPlaylist: Long? = null,
    val reminders: Map<String, Reminder> = emptyMap(),
    val alert: Reminder? = null,
    val exitArmed: Boolean = false,
    val starting: Boolean = true,
    val surfGroup: ChannelGroup = ChannelGroup.All,
    val checking: Boolean = false,
)

// One override per remote action in TvActions; splitting them up would scatter the session state.
@Suppress("TooManyFunctions")
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class TvViewModel @Inject constructor(
    private val repo: PlaylistRepository,
    private val prefs: PrefsRepository,
    private val probe: StreamProbe,
    private val strings: AppStrings,
    playerFactory: TvPlayerFactory,
) : ViewModel(), TvActions {

    private val tvPlayer = playerFactory.create()
    val player: Player get() = tvPlayer.player

    private val session = MutableStateFlow(Session())
    private var infoJob: Job? = null
    private var numberJob: Job? = null
    private var messageJob: Job? = null
    private var exitJob: Job? = null
    private var alertJob: Job? = null
    private var surfJob: Job? = null
    private var checkJob: Job? = null

    private val clock: StateFlow<Long> = flow {
        while (true) {
            emit(System.currentTimeMillis())
            delay(CLOCK_TICK_MS)
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, System.currentTimeMillis())

    private val playlists: StateFlow<List<Playlist>?> =
        repo.playlists().stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val activeId: StateFlow<Long?> = combine(playlists, prefs.activePlaylist) { list, saved ->
        list?.let { all -> all.firstOrNull { it.id == saved }?.id ?: all.firstOrNull()?.id }
    }.distinctUntilChanged().stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val lineup: StateFlow<Lineup> = activeId.flatMapLatest { id ->
        if (id == null) {
            flowOf(Lineup(null))
        } else {
            combine(repo.channels(id), prefs.hiddenGroups(id), prefs.offlineChannels(id)) { channels, hidden, offline ->
                val shown = if (offline.isEmpty()) channels else channels.filter { it.key !in offline }
                Lineup(id, ChannelIndex(shown, hidden), channels, channels.size - shown.size)
            }.flowOn(Dispatchers.Default)
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, Lineup(null))

    private val favorites = activeId.flatMapLatest { id -> id?.let(prefs::favorites) ?: flowOf(emptySet()) }
    private val recents = activeId.flatMapLatest { id -> id?.let(prefs::recents) ?: flowOf(emptyList()) }

    private val programs = combine(activeId, clock.map { it / HOUR_MS * HOUR_MS }.distinctUntilChanged(), ::Pair)
        .flatMapLatest { (id, hour) ->
            if (id == null) flowOf(emptyMap()) else repo.programs(id, hour - GUIDE_BACK_MS, hour + GUIDE_AHEAD_MS)
        }

    val state: StateFlow<TvUiState> = combine(
        combine(playlists, activeId, lineup, ::Triple),
        combine(favorites, recents, programs, ::Triple),
        session,
        combine(tvPlayer.status, tvPlayer.tracks, ::Pair),
        clock,
    ) { (all, id, line), (fav, rec, guide), s, (status, tracks), now ->
        val fresh = line.playlistId == id
        val index = if (fresh) line.index else ChannelIndex.Empty
        TvUiState(
            ready = all != null && !s.starting,
            screen = s.screen,
            playlists = all.orEmpty(),
            active = all?.firstOrNull { it.id == id },
            index = index,
            current = index[s.currentKey],
            favorites = fav,
            recents = rec,
            programs = guide,
            playback = status,
            overlay = s.overlay,
            infoVisible = s.infoVisible,
            numberEntry = s.numberEntry,
            message = s.message,
            busy = s.busy,
            reminderIds = s.reminders.keys,
            alert = s.alert,
            surfGroup = s.surfGroup,
            now = now,
            offlineCount = if (fresh) line.offlineCount else 0,
            checking = s.checking,
            tracks = tracks,
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, TvUiState())

    init {
        viewModelScope.launch { tvPlayer.applyPreferences(prefs.trackPreferences()) }
        viewModelScope.launch { lineup.collect(::onLineup) }
        viewModelScope.launch { clock.collect(::checkReminders) }
        viewModelScope.launch {
            seedDefaults()
            refreshIfStale()
        }
    }

    /** First launch with nothing set up: load the free public channel list so there is TV to watch. */
    private suspend fun seedDefaults() {
        val all = playlists.filterNotNull().first()
        val seed = all.isEmpty() && !prefs.isSeeded()
        val preset = DefaultSources.FirstRun
        val name = strings(preset.name)
        if (seed) setBusy(strings(R.string.busy_loading, name))
        session.update { it.copy(starting = false) }
        // Only remembered on success, so an offline first launch tries again next time.
        if (seed && loadPlaylist(name, preset.url, preset.epgUrl)) prefs.markSeeded()
    }

    private suspend fun onLineup(line: Lineup) {
        val id = line.playlistId
        val s = session.value
        if (id == null || line.channels.isEmpty()) {
            if (id == null && s.tunedPlaylist != null) {
                tvPlayer.stop()
                session.update { it.copy(tunedPlaylist = null, currentKey = null, previousKey = null) }
            }
            return
        }
        val stillThere = line.index.indexOf(s.currentKey) >= 0
        if (s.tunedPlaylist == id && stillThere) return
        val last = prefs.lastChannel(id)
        val channel = line.index[last] ?: line.channels.first()
        session.update {
            it.copy(tunedPlaylist = id, currentKey = null, previousKey = null, surfGroup = ChannelGroup.All)
        }
        startChannel(channel, id)
        showInfo()
    }

    private suspend fun refreshIfStale() {
        val all = playlists.filterNotNull().first()
        val id = activeId.filterNotNull().first()
        val playlist = all.firstOrNull { it.id == id } ?: return
        if (System.currentTimeMillis() - playlist.updatedAt > STALE_MS) {
            runRefresh(playlist.id, quiet = true)
        }
    }

    /** Steps through the category being surfed: the one the last channel was picked from. */
    override fun zap(delta: Int) {
        val ui = state.value
        val next = ui.index.step(session.value.currentKey, delta, session.value.surfGroup, ui.favorites, ui.recents)
        next?.let(::tune)
    }

    override fun tune(channel: Channel, group: ChannelGroup?) {
        val s = session.value
        val id = s.tunedPlaylist ?: return
        val surf = when {
            // Recent reorders itself on every tune, so surfing it would bounce between two channels.
            group == ChannelGroup.Recent -> ChannelGroup.All
            group != null -> group
            state.value.index.contains(s.surfGroup, channel, state.value.favorites) -> s.surfGroup
            else -> ChannelGroup.All
        }
        if (surf != s.surfGroup) session.update { it.copy(surfGroup = surf) }
        onRemoteKey()
        if (s.currentKey == channel.key && state.value.playback !is PlaybackStatus.Failed) {
            showInfo()
            return
        }
        session.update { it.copy(previousKey = it.currentKey ?: it.previousKey) }
        startChannel(channel, id)
        showInfo()
    }

    private fun startChannel(channel: Channel, playlistId: Long) {
        session.update { it.copy(currentKey = channel.key) }
        tvPlayer.play(channel.streamUrl)
        viewModelScope.launch {
            prefs.setLastChannel(playlistId, channel.key)
            prefs.pushRecent(playlistId, channel.key)
        }
    }

    override fun recall() {
        val previous = state.value.index[session.value.previousKey]
        if (previous == null) showMessage(R.string.msg_no_previous_channel) else tune(previous)
    }

    /** Any press of the remote keeps surfing in the chosen category; a long quiet spell goes back to All. */
    override fun onRemoteKey() {
        surfJob?.cancel()
        if (session.value.surfGroup == ChannelGroup.All) return
        surfJob = viewModelScope.launch {
            delay(SURF_RESET_MS)
            session.update { it.copy(surfGroup = ChannelGroup.All) }
        }
    }

    override fun toggleHidden(group: String) {
        val id = session.value.tunedPlaylist ?: return
        viewModelScope.launch {
            val hidden = prefs.toggleHidden(id, group)
            val label = CatalogNames.groupRes(group)?.let { strings(it) } ?: group
            showMessage(strings(if (hidden) R.string.msg_group_hidden else R.string.msg_group_shown, label))
        }
    }

    override fun toggleFavorite(channel: Channel) {
        val id = session.value.tunedPlaylist ?: return
        viewModelScope.launch {
            val added = prefs.toggleFavorite(id, channel.key)
            val text = if (added) R.string.msg_favorite_added else R.string.msg_favorite_removed
            showMessage(strings(text, channel.name))
        }
    }

    private fun showInfo() {
        if (session.value.overlay != Overlay.None) return
        session.update { it.copy(infoVisible = true) }
        infoJob?.cancel()
        infoJob = viewModelScope.launch {
            delay(INFO_MS)
            session.update { it.copy(infoVisible = false) }
        }
    }

    private fun hideInfo() {
        infoJob?.cancel()
        session.update { it.copy(infoVisible = false) }
    }

    override fun toggleInfo() {
        if (session.value.infoVisible) hideInfo() else showInfo()
    }

    override fun digit(value: Int) {
        val entry = (session.value.numberEntry + value).takeLast(MAX_DIGITS)
        session.update { it.copy(numberEntry = entry) }
        numberJob?.cancel()
        numberJob = viewModelScope.launch {
            delay(if (entry.length >= MAX_DIGITS) SHORT_ENTRY_MS else NUMBER_ENTRY_MS)
            session.update { it.copy(numberEntry = "") }
            val number = entry.toInt()
            val channel = state.value.index.withNumber(number)
            if (channel == null) showMessage(strings(R.string.msg_no_channel_number, number)) else tune(channel)
        }
    }

    override fun openOverlay(overlay: Overlay) {
        hideInfo()
        session.update { it.copy(overlay = overlay) }
    }

    override fun closeOverlay() {
        session.update { it.copy(overlay = Overlay.None) }
    }

    override fun switchPlaylist(playlistId: Long) {
        val target = state.value.playlists.firstOrNull { it.id == playlistId } ?: return
        if (playlistId == activeId.value) {
            showMessage(strings(R.string.msg_already_watching, target.name))
            return
        }
        session.update { it.copy(overlay = Overlay.None) }
        viewModelScope.launch { prefs.setActive(playlistId) }
        showMessage(
            strings.plural(R.plurals.msg_switched_playlist, target.channelCount, target.name, target.channelCount),
        )
    }

    override fun cyclePlaylist(delta: Int) {
        val all = state.value.playlists
        if (all.size < 2) {
            showMessage(R.string.msg_add_another_playlist)
            return
        }
        val index = all.indexOfFirst { it.id == activeId.value }
        switchPlaylist(all[(index + delta).mod(all.size)].id)
    }

    override fun toggleReminder(channel: Channel, program: Program) {
        val id = Reminder.idOf(channel.key, program.start)
        val existing = session.value.reminders
        if (id in existing) {
            session.update { it.copy(reminders = existing - id) }
            showMessage(R.string.msg_reminder_removed)
        } else {
            val reminder = Reminder(channel.key, channel.name, program.title, program.start)
            session.update { it.copy(reminders = existing + (id to reminder)) }
            showMessage(strings(R.string.msg_reminder_set, program.title))
        }
    }

    private fun checkReminders(now: Long) {
        val due = session.value.reminders.values.firstOrNull { now >= it.start - REMINDER_LEAD_MS } ?: return
        session.update { it.copy(reminders = it.reminders - due.id, alert = due) }
        alertJob?.cancel()
        alertJob = viewModelScope.launch {
            delay(ALERT_MS)
            session.update { it.copy(alert = null) }
        }
    }

    override fun watchAlert() {
        val alert = session.value.alert ?: return
        alertJob?.cancel()
        session.update { it.copy(alert = null) }
        state.value.index[alert.channelKey]?.let(::tune)
    }

    override fun showMessage(@StringRes text: Int) = showMessage(strings(text))

    override fun showMessage(text: String) {
        session.update { it.copy(message = text) }
        messageJob?.cancel()
        messageJob = viewModelScope.launch {
            delay(MESSAGE_MS)
            session.update { it.copy(message = null) }
        }
    }

    override fun back(): Boolean {
        val s = session.value
        when {
            s.numberEntry.isNotEmpty() -> {
                numberJob?.cancel()
                session.update { it.copy(numberEntry = "") }
            }
            s.alert != null -> session.update { it.copy(alert = null) }
            s.overlay != Overlay.None -> closeOverlay()
            s.infoVisible -> hideInfo()
            s.exitArmed -> return true
            else -> {
                session.update { it.copy(exitArmed = true) }
                showMessage(R.string.msg_press_back_to_exit)
                exitJob?.cancel()
                exitJob = viewModelScope.launch {
                    delay(MESSAGE_MS)
                    session.update { it.copy(exitArmed = false) }
                }
            }
        }
        return false
    }

    override fun selectAudio(option: TrackOption) {
        tvPlayer.selectAudio(option)
        option.language?.let { viewModelScope.launch { prefs.setAudioLanguage(it) } }
    }

    override fun selectSubtitles(option: TrackOption?) {
        tvPlayer.selectSubtitles(option)
        val choice = option?.let { TrackPreferences.Subtitles.On(it.language) } ?: TrackPreferences.Subtitles.Off
        viewModelScope.launch { prefs.setSubtitles(choice) }
    }

    override fun checkChannels() {
        if (checkJob?.isActive == true) {
            checkJob?.cancel()
            return
        }
        val line = lineup.value
        val id = line.playlistId ?: return
        val total = line.all.size
        if (total == 0) return
        checkJob = viewModelScope.launch {
            session.update { it.copy(checking = true) }
            try {
                var shownAt = 0L
                showMessage(strings.count(R.plurals.msg_checking_start, total))
                val dead = probe.offline(line.all) { done ->
                    val now = System.currentTimeMillis()
                    if (now - shownAt >= PROGRESS_MS) {
                        shownAt = now
                        viewModelScope.launch { showMessage(strings(R.string.msg_checking_progress, done, total)) }
                    }
                }.toMutableSet()
                if (dead.size == total) {
                    showMessage(R.string.msg_no_channel_answered)
                    return@launch
                }
                // The channel on screen is clearly working, whatever the check says.
                val playing = session.value.currentKey
                if (playing != null && state.value.playback == PlaybackStatus.Playing) dead -= playing
                prefs.setOfflineChannels(id, dead)
                showMessage(
                    if (dead.isEmpty()) {
                        strings.count(R.plurals.msg_all_channels_answered, total)
                    } else {
                        strings.count(R.plurals.msg_offline_hidden, dead.size)
                    },
                )
            } finally {
                session.update { it.copy(checking = false) }
            }
        }
    }

    override fun openPlaylists() {
        session.update { it.copy(screen = Screen.Playlists, overlay = Overlay.None, infoVisible = false) }
    }

    override fun closePlaylists() {
        session.update { it.copy(screen = Screen.Player) }
    }

    override fun addPlaylist(name: String, url: String, epgUrl: String?) {
        if (session.value.busy == null) viewModelScope.launch { loadPlaylist(name, url, epgUrl) }
    }

    private suspend fun loadPlaylist(name: String, url: String, epgUrl: String?): Boolean {
        setBusy(strings(R.string.busy_loading, name))
        return try {
            val id = repo.add(name, url, epgUrl, ::setBusy)
            prefs.setActive(id)
            session.update { it.copy(screen = Screen.Player) }
            showMessage(strings(R.string.msg_playlist_added, name))
            true
        } catch (e: IOException) {
            Log.w(TAG, "Loading playlist $url failed", e)
            showMessage(strings(R.string.msg_playlist_load_failed, e.message.orEmpty()))
            false
        } finally {
            setBusy(null)
        }
    }

    override fun refreshPlaylist(playlistId: Long) {
        if (session.value.busy == null) viewModelScope.launch { runRefresh(playlistId, quiet = false) }
    }

    private suspend fun runRefresh(playlistId: Long, quiet: Boolean) {
        setBusy(strings(R.string.busy_refreshing))
        try {
            repo.refresh(playlistId, ::setBusy)
            if (!quiet) showMessage(R.string.msg_playlist_refreshed)
        } catch (e: IOException) {
            Log.w(TAG, "Refreshing playlist $playlistId failed", e)
            showMessage(strings(R.string.msg_refresh_failed, e.message.orEmpty()))
        } finally {
            setBusy(null)
        }
    }

    override fun deletePlaylist(playlistId: Long) {
        viewModelScope.launch {
            repo.delete(playlistId)
            prefs.forget(playlistId)
            showMessage(R.string.msg_playlist_removed)
        }
    }

    private fun setBusy(text: String?) {
        session.update { it.copy(busy = text) }
    }

    fun onStart() {
        tvPlayer.resume()
        // A first launch while the device was asleep or offline leaves nothing to watch; try again.
        if (!session.value.starting && session.value.busy == null && state.value.playlists.isEmpty()) {
            viewModelScope.launch { seedDefaults() }
        }
    }

    fun onStop() = tvPlayer.pause()

    override fun onCleared() {
        tvPlayer.release()
    }

    private companion object {
        const val TAG = "Surf"
        const val CLOCK_TICK_MS = 15_000L
        const val HOUR_MS = 60L * 60 * 1000
        const val GUIDE_BACK_MS = 3 * HOUR_MS
        const val GUIDE_AHEAD_MS = 26 * HOUR_MS
        const val STALE_MS = 24 * HOUR_MS
        const val INFO_MS = 5_000L
        const val MESSAGE_MS = 2_500L
        const val NUMBER_ENTRY_MS = 1_400L
        const val SHORT_ENTRY_MS = 500L
        const val MAX_DIGITS = 4
        const val REMINDER_LEAD_MS = 30_000L
        const val ALERT_MS = 30_000L
        const val SURF_RESET_MS = 5 * 60_000L
        const val PROGRESS_MS = 400L
    }
}
