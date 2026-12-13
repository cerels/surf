package app.surf.tv.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface PlaylistDao {
    @Query("SELECT * FROM playlists ORDER BY id")
    fun observeAll(): Flow<List<PlaylistEntity>>

    @Query("SELECT * FROM playlists WHERE id = :id")
    suspend fun get(id: Long): PlaylistEntity?

    @Insert
    suspend fun insert(entity: PlaylistEntity): Long

    @Update
    suspend fun update(entity: PlaylistEntity)

    @Query("DELETE FROM playlists WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface ChannelDao {
    @Query("SELECT * FROM channels WHERE playlistId = :playlistId ORDER BY position")
    fun observe(playlistId: Long): Flow<List<ChannelEntity>>

    @Insert
    suspend fun insertAll(items: List<ChannelEntity>)

    @Query("DELETE FROM channels WHERE playlistId = :playlistId")
    suspend fun clear(playlistId: Long)
}

@Dao
interface ProgramDao {
    @Query(
        "SELECT * FROM programs WHERE playlistId = :playlistId AND stop > :from AND start < :to " +
            "ORDER BY epgKey, start",
    )
    fun observeWindow(playlistId: Long, from: Long, to: Long): Flow<List<ProgramEntity>>

    @Insert
    suspend fun insertAll(items: List<ProgramEntity>)

    @Query("DELETE FROM programs WHERE playlistId = :playlistId")
    suspend fun clear(playlistId: Long)
}
