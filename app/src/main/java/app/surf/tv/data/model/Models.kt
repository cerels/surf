package app.surf.tv.data.model

import androidx.compose.runtime.Immutable

@Immutable
data class Playlist(
    val id: Long,
    val name: String,
    val url: String,
    val epgUrl: String?,
    val channelCount: Int,
    val updatedAt: Long,
    val error: String?,
)

/**
 * One playable channel. [key] is unique inside its playlist; [epgKey] links it to guide data
 * and may be shared by duplicates (for example an HD and an SD feed of the same channel).
 */
@Immutable
data class Channel(
    val key: String,
    val epgKey: String,
    val number: Int,
    val name: String,
    val group: String,
    val logo: String?,
    val streamUrl: String,
)

@Immutable
data class Program(
    val start: Long,
    val end: Long,
    val title: String,
    val description: String,
) {
    fun isLive(now: Long): Boolean = now in start until end
}

@Immutable
data class Reminder(
    val channelKey: String,
    val channelName: String,
    val title: String,
    val start: Long,
) {
    val id: String get() = idOf(channelKey, start)

    companion object {
        fun idOf(channelKey: String, start: Long): String = "$channelKey|$start"
    }
}

@Immutable
sealed interface PlaybackStatus {
    data object Idle : PlaybackStatus
    data object Tuning : PlaybackStatus
    data object Playing : PlaybackStatus
    data class Failed(val reason: String) : PlaybackStatus
}
