package app.surf.tv.data.source

import app.surf.tv.data.model.Channel
import app.surf.tv.di.IoDispatcher
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject
import javax.inject.Singleton

/** Asks each channel's stream server whether it answers, many at a time and with short timeouts. */
@Singleton
class StreamProbe @Inject constructor(
    client: OkHttpClient,
    @param:IoDispatcher private val io: CoroutineDispatcher,
) {
    private val quick = client.newBuilder()
        .connectTimeout(TIMEOUT_S, TimeUnit.SECONDS)
        .readTimeout(TIMEOUT_S, TimeUnit.SECONDS)
        .callTimeout(CALL_TIMEOUT_S, TimeUnit.SECONDS)
        .retryOnConnectionFailure(false)
        .build()

    /** Keys of the channels that did not answer. [progress] gets the number checked so far. */
    suspend fun offline(channels: List<Channel>, progress: (Int) -> Unit): Set<String> = withContext(io) {
        val gate = Semaphore(PARALLEL)
        val done = AtomicInteger()
        coroutineScope {
            channels.map { channel ->
                async {
                    val alive = gate.withPermit { answers(channel.streamUrl) }
                    progress(done.incrementAndGet())
                    channel.key.takeUnless { alive }
                }
            }.awaitAll().filterNotNull().toSet()
        }
    }

    private fun answers(url: String): Boolean {
        // Only http(s) can be checked cheaply; anything else is left alone.
        val http = url.startsWith("http://", ignoreCase = true) || url.startsWith("https://", ignoreCase = true)
        if (!http) return true
        return try {
            val request = Request.Builder().url(url)
                .header("User-Agent", SourceOpener.USER_AGENT)
                .header("Range", "bytes=0-1023")
                .build()
            quick.newCall(request).execute().use { it.isSuccessful }
        } catch (_: IOException) {
            false
        } catch (_: IllegalArgumentException) {
            false
        }
    }

    private companion object {
        const val PARALLEL = 24
        const val TIMEOUT_S = 6L
        const val CALL_TIMEOUT_S = 10L
    }
}
