package app.surf.tv.data.source

import android.content.Context
import app.surf.tv.R
import dagger.hilt.android.qualifiers.ApplicationContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.BufferedInputStream
import java.io.IOException
import java.io.InputStream
import java.util.zip.GZIPInputStream
import javax.inject.Inject
import javax.inject.Singleton

/** Opens playlist and guide links: http(s), bundled `asset://` files, gzip detected automatically. */
@Singleton
class SourceOpener @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val client: OkHttpClient,
) {
    fun open(url: String): InputStream {
        val raw = when {
            url.startsWith(ASSET_SCHEME) -> context.assets.open(url.removePrefix(ASSET_SCHEME))
            url.startsWith("http://", ignoreCase = true) || url.startsWith("https://", ignoreCase = true) -> http(url)
            else -> throw IOException(context.getString(R.string.error_link_scheme))
        }
        return gunzipIfNeeded(BufferedInputStream(raw))
    }

    private fun http(url: String): InputStream {
        val request = Request.Builder().url(url).header("User-Agent", USER_AGENT).build()
        val response = client.newCall(request).execute()
        if (!response.isSuccessful) {
            response.close()
            throw IOException(context.getString(R.string.error_server_answered, response.code))
        }
        return checkNotNull(response.body) { "Empty response" }.byteStream()
    }

    private fun gunzipIfNeeded(stream: BufferedInputStream): InputStream {
        stream.mark(2)
        val first = stream.read()
        val second = stream.read()
        stream.reset()
        return if (first == GZIP_MAGIC_1 && second == GZIP_MAGIC_2) GZIPInputStream(stream) else stream
    }

    companion object {
        const val ASSET_SCHEME = "asset://"
        const val USER_AGENT = "Surf/0.1 (Android TV)"
        private const val GZIP_MAGIC_1 = 0x1f
        private const val GZIP_MAGIC_2 = 0x8b
    }
}
