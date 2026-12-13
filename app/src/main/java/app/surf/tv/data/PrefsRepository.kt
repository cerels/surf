package app.surf.tv.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import app.surf.tv.player.TrackPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.surfPrefs: DataStore<Preferences> by preferencesDataStore(name = "surf")

/** Small per-playlist memory: active playlist, last channel, favorites, hidden categories and recently watched. */
@Singleton
class PrefsRepository @Inject constructor(@ApplicationContext context: Context) {
    private val store = context.surfPrefs

    val activePlaylist: Flow<Long?> = store.data.map { it[ACTIVE] }.distinctUntilChanged()

    suspend fun setActive(playlistId: Long) {
        store.edit { it[ACTIVE] = playlistId }
    }

    /** Whether the default playlist was ever loaded, so deleting it is respected. */
    suspend fun isSeeded(): Boolean = store.data.first()[SEEDED] == true

    suspend fun markSeeded() {
        store.edit { it[SEEDED] = true }
    }

    fun favorites(playlistId: Long): Flow<Set<String>> =
        store.data.map { it[favoritesKey(playlistId)].orEmpty() }.distinctUntilChanged()

    /** Returns true when the channel was added. */
    suspend fun toggleFavorite(playlistId: Long, channelKey: String): Boolean {
        var added = false
        store.edit { prefs ->
            val current = prefs[favoritesKey(playlistId)].orEmpty()
            added = channelKey !in current
            prefs[favoritesKey(playlistId)] = if (added) current + channelKey else current - channelKey
        }
        return added
    }

    /** Categories left out of All channels, the guide and zapping. */
    fun hiddenGroups(playlistId: Long): Flow<Set<String>> =
        store.data.map { it[hiddenKey(playlistId)].orEmpty() }.distinctUntilChanged()

    /** Returns true when the category is now hidden. */
    suspend fun toggleHidden(playlistId: Long, group: String): Boolean {
        var hidden = false
        store.edit { prefs ->
            val current = prefs[hiddenKey(playlistId)].orEmpty()
            hidden = group !in current
            prefs[hiddenKey(playlistId)] = if (hidden) current + group else current - group
        }
        return hidden
    }

    /** Channels the last manual check found not answering; left out of the playlist until checked again. */
    fun offlineChannels(playlistId: Long): Flow<Set<String>> =
        store.data.map { it[offlineKey(playlistId)].orEmpty() }.distinctUntilChanged()

    suspend fun setOfflineChannels(playlistId: Long, keys: Set<String>) {
        store.edit { it[offlineKey(playlistId)] = keys }
    }

    fun recents(playlistId: Long): Flow<List<String>> =
        store.data.map { prefs ->
            prefs[recentsKey(playlistId)]?.split(SEPARATOR)?.filter(String::isNotEmpty).orEmpty()
        }.distinctUntilChanged()

    suspend fun pushRecent(playlistId: Long, channelKey: String) {
        store.edit { prefs ->
            val current = prefs[recentsKey(playlistId)]?.split(SEPARATOR).orEmpty()
            val next = (listOf(channelKey) + current.filter { it.isNotEmpty() && it != channelKey }).take(MAX_RECENTS)
            prefs[recentsKey(playlistId)] = next.joinToString(SEPARATOR)
        }
    }

    suspend fun lastChannel(playlistId: Long): String? = store.data.first()[lastKey(playlistId)]

    suspend fun setLastChannel(playlistId: Long, channelKey: String) {
        store.edit { it[lastKey(playlistId)] = channelKey }
    }

    /** Audio language and subtitles last picked, for every playlist alike. */
    suspend fun trackPreferences(): TrackPreferences {
        val prefs = store.data.first()
        return TrackPreferences(prefs[AUDIO_LANGUAGE], TrackPreferences.decode(prefs[SUBTITLES]))
    }

    suspend fun setAudioLanguage(language: String) {
        store.edit { it[AUDIO_LANGUAGE] = language }
    }

    suspend fun setSubtitles(subtitles: TrackPreferences.Subtitles) {
        store.edit { it[SUBTITLES] = TrackPreferences.encode(subtitles) }
    }

    suspend fun forget(playlistId: Long) {
        store.edit { prefs ->
            prefs.remove(favoritesKey(playlistId))
            prefs.remove(recentsKey(playlistId))
            prefs.remove(lastKey(playlistId))
            prefs.remove(hiddenKey(playlistId))
            prefs.remove(offlineKey(playlistId))
        }
    }

    private companion object {
        val ACTIVE = longPreferencesKey("active_playlist")
        val SEEDED = booleanPreferencesKey("seeded_defaults")
        val AUDIO_LANGUAGE = stringPreferencesKey("audio_language")
        val SUBTITLES = stringPreferencesKey("subtitles")
        const val SEPARATOR = "\u0001"
        const val MAX_RECENTS = 20
        fun favoritesKey(id: Long) = stringSetPreferencesKey("fav_$id")
        fun recentsKey(id: Long) = stringPreferencesKey("recent_$id")
        fun lastKey(id: Long) = stringPreferencesKey("last_$id")
        fun hiddenKey(id: Long) = stringSetPreferencesKey("hidden_$id")
        fun offlineKey(id: Long) = stringSetPreferencesKey("offline_$id")
    }
}
