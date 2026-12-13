package app.surf.tv.data

import androidx.room.withTransaction
import app.surf.tv.R
import app.surf.tv.data.db.ChannelEntity
import app.surf.tv.data.db.PlaylistEntity
import app.surf.tv.data.db.ProgramEntity
import app.surf.tv.data.db.SurfDatabase
import app.surf.tv.data.model.Channel
import app.surf.tv.data.model.Playlist
import app.surf.tv.data.model.Program
import app.surf.tv.data.parse.M3uEntry
import app.surf.tv.data.parse.M3uParser
import app.surf.tv.data.parse.M3uPlaylist
import app.surf.tv.data.parse.XmltvParser
import app.surf.tv.data.parse.XmltvProgramme
import app.surf.tv.data.parse.XmltvSink
import app.surf.tv.data.source.SourceOpener
import app.surf.tv.di.IoDispatcher
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.IOException
import java.io.InputStream
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PlaylistRepository @Inject constructor(
    private val db: SurfDatabase,
    private val opener: SourceOpener,
    private val strings: AppStrings,
    @param:IoDispatcher private val io: CoroutineDispatcher,
) {
    fun playlists(): Flow<List<Playlist>> =
        db.playlists().observeAll().map { rows -> rows.map(PlaylistEntity::toModel) }.flowOn(io)

    fun channels(playlistId: Long): Flow<List<Channel>> =
        db.channels().observe(playlistId).map { rows -> rows.map(ChannelEntity::toModel) }.flowOn(io)

    /** Guide rows overlapping [from, to), grouped by EPG key and sorted by start time. */
    fun programs(playlistId: Long, from: Long, to: Long): Flow<Map<String, List<Program>>> =
        db.programs().observeWindow(playlistId, from, to)
            .map { rows -> rows.groupBy(ProgramEntity::epgKey, ProgramEntity::toModel) }
            .flowOn(io)

    suspend fun add(name: String, url: String, epgUrl: String?, progress: (String) -> Unit): Long =
        withContext(io) {
            val parsed = download(url, progress)
            val epg = epgUrl ?: parsed.epgUrl
            val id = db.playlists().insert(
                PlaylistEntity(
                    name = name,
                    url = url,
                    epgUrl = epg,
                    channelCount = parsed.entries.size,
                    updatedAt = System.currentTimeMillis(),
                    error = null,
                ),
            )
            val channels = parsed.entries.toEntities(id)
            db.channels().insertAll(channels)
            val guideError = epg?.let { loadGuide(id, it, channels, progress) }
            if (guideError != null) {
                db.playlists().get(id)?.let { db.playlists().update(it.copy(error = guideError)) }
            }
            id
        }

    suspend fun refresh(playlistId: Long, progress: (String) -> Unit) = withContext(io) {
        val entity = db.playlists().get(playlistId) ?: return@withContext
        val parsed = download(entity.url, progress)
        val channels = parsed.entries.toEntities(playlistId)
        db.withTransaction {
            db.channels().clear(playlistId)
            db.channels().insertAll(channels)
        }
        val epg = entity.epgUrl ?: parsed.epgUrl
        val guideError = epg?.let { loadGuide(playlistId, it, channels, progress) }
        db.playlists().update(
            entity.copy(
                epgUrl = epg,
                channelCount = channels.size,
                updatedAt = System.currentTimeMillis(),
                error = guideError,
            ),
        )
    }

    suspend fun delete(playlistId: Long) = withContext(io) {
        db.withTransaction {
            db.programs().clear(playlistId)
            db.channels().clear(playlistId)
            db.playlists().delete(playlistId)
        }
    }

    private fun download(url: String, progress: (String) -> Unit): M3uPlaylist {
        progress(strings(R.string.busy_downloading_playlist))
        val parsed = opener.open(url).use { M3uParser.parse(it.bufferedReader()) }
        if (parsed.entries.isEmpty()) throw IOException(strings(R.string.error_no_channels))
        progress(strings.count(R.plurals.busy_channels_found, parsed.entries.size))
        return parsed
    }

    private suspend fun loadGuide(
        playlistId: Long,
        url: String,
        channels: List<ChannelEntity>,
        progress: (String) -> Unit,
    ): String? {
        progress(strings(R.string.busy_downloading_guide))
        val rows = try {
            opener.open(url).use { parseGuide(it, playlistId, channels) }
        } catch (e: IOException) {
            return strings(R.string.error_guide_load, e.message.orEmpty())
        } catch (e: org.xmlpull.v1.XmlPullParserException) {
            return strings(R.string.error_guide_invalid, e.message.orEmpty())
        }
        db.withTransaction {
            db.programs().clear(playlistId)
            db.programs().insertAll(rows)
        }
        progress(strings.count(R.plurals.busy_guide_loaded, rows.size))
        return null
    }

    private fun parseGuide(input: InputStream, playlistId: Long, channels: List<ChannelEntity>): List<ProgramEntity> {
        val known = channels.mapTo(HashSet()) { it.epgKey }
        val now = System.currentTimeMillis()
        val from = now - GUIDE_PAST_MS
        val to = now + GUIDE_AHEAD_MS
        val idToKeys = HashMap<String, List<String>>()
        val rows = ArrayList<ProgramEntity>()
        XmltvParser.parse(
            input,
            object : XmltvSink {
                override fun onChannel(id: String, names: List<String>) {
                    idToKeys[id] = (names + id).map(::normalizeKey).filter(known::contains).distinct()
                }

                override fun onProgramme(programme: XmltvProgramme) {
                    if (programme.stop <= from || programme.start >= to) return
                    val targets = idToKeys[programme.channelId]
                        ?: listOf(normalizeKey(programme.channelId)).filter(known::contains)
                    targets.forEach { key ->
                        rows += ProgramEntity(
                            playlistId = playlistId,
                            epgKey = key,
                            start = programme.start,
                            stop = programme.stop,
                            title = programme.title,
                            description = programme.description,
                        )
                    }
                }
            },
        )
        return rows
    }

    private companion object {
        const val GUIDE_PAST_MS = 6L * 60 * 60 * 1000
        const val GUIDE_AHEAD_MS = 3L * 24 * 60 * 60 * 1000
    }
}

internal fun normalizeKey(value: String): String = value.trim().lowercase()

/** Gives every entry a key unique within the playlist while keeping a shared key for guide lookups. */
internal fun List<M3uEntry>.toEntities(playlistId: Long): List<ChannelEntity> {
    val seen = HashMap<String, Int>()
    return mapIndexed { index, entry ->
        val epgKey = normalizeKey(entry.tvgId ?: entry.name)
        val count = (seen[epgKey] ?: 0) + 1
        seen[epgKey] = count
        ChannelEntity(
            playlistId = playlistId,
            key = if (count == 1) epgKey else "$epgKey#$count",
            epgKey = epgKey,
            position = index,
            number = entry.number ?: (index + 1),
            name = entry.name,
            groupTitle = entry.group ?: CatalogNames.OTHER_GROUP,
            logo = entry.logo,
            streamUrl = entry.url,
        )
    }
}
