package app.surf.tv.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import app.surf.tv.data.model.Channel
import app.surf.tv.data.model.Playlist
import app.surf.tv.data.model.Program

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val url: String,
    val epgUrl: String?,
    val channelCount: Int,
    val updatedAt: Long,
    val error: String?,
) {
    fun toModel() = Playlist(id, name, url, epgUrl, channelCount, updatedAt, error)
}

@Entity(
    tableName = "channels",
    primaryKeys = ["playlistId", "key"],
    foreignKeys = [
        ForeignKey(
            entity = PlaylistEntity::class,
            parentColumns = ["id"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class ChannelEntity(
    val playlistId: Long,
    val key: String,
    val epgKey: String,
    val position: Int,
    val number: Int,
    val name: String,
    val groupTitle: String,
    val logo: String?,
    val streamUrl: String,
) {
    fun toModel() = Channel(key, epgKey, number, name, groupTitle, logo, streamUrl)
}

@Entity(
    tableName = "programs",
    foreignKeys = [
        ForeignKey(
            entity = PlaylistEntity::class,
            parentColumns = ["id"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["playlistId", "epgKey", "start"])],
)
data class ProgramEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val playlistId: Long,
    val epgKey: String,
    val start: Long,
    val stop: Long,
    val title: String,
    val description: String,
) {
    fun toModel() = Program(start, stop, title, description)
}
