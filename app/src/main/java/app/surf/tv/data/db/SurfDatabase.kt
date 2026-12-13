package app.surf.tv.data.db

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [PlaylistEntity::class, ChannelEntity::class, ProgramEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class SurfDatabase : RoomDatabase() {
    abstract fun playlists(): PlaylistDao
    abstract fun channels(): ChannelDao
    abstract fun programs(): ProgramDao
}
