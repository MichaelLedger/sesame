package dev.sesame

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.Proxy
import java.net.URL

data class Photo(
    val id: String, val title: String, val location: String,
    val alt: String, val image: String, val thumbnail: String
)

object Library {
    private val cache = object : LruCache<String, Bitmap>(24 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }

    private suspend fun <T> read(url: String, decode: (InputStream) -> T): T =
        withContext(Dispatchers.IO) {
            val connection = URL(url).openConnection(Proxy.NO_PROXY) as HttpURLConnection
            try {
                connection.connectTimeout = 5000
                connection.readTimeout = 10000
                connection.instanceFollowRedirects = false
                if (connection.responseCode != 200) throw IOException("Photo service unavailable")
                connection.inputStream.use(decode)
            } finally {
                connection.disconnect()
            }
        }

    suspend fun photos(server: PhotoServer): List<Photo> = read(server.origin + "/api/photos") { stream ->
        val list = JSONObject(stream.bufferedReader().readText()).getJSONArray("photos")
        List(list.length()) { i ->
            val p = list.getJSONObject(i)
            Photo(p.getString("id"), p.getString("title"), p.getString("location"),
                p.getString("alt"), server.imageUrl(p.getString("image")), server.imageUrl(p.getString("thumbnail")))
        }
    }

    suspend fun image(path: String): Bitmap {
        cache.get(path)?.let { return it }
        return read(path) { stream ->
            val bitmap = BitmapFactory.decodeStream(stream) ?: throw IOException("Invalid image")
            cache.put(path, bitmap)
            bitmap
        }
    }
}
