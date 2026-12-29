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
import java.net.URL

data class Photo(
    val id: String, val title: String, val location: String,
    val alt: String, val image: String, val thumbnail: String
)

object Library {
    // The Android emulator maps this address to the host's loopback interface.
    private const val host = "http://10.0.2.2:8787"
    private val cache = object : LruCache<String, Bitmap>(24 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }

    private suspend fun <T> read(path: String, decode: (InputStream) -> T): T =
        withContext(Dispatchers.IO) {
            val connection = URL(host + path).openConnection() as HttpURLConnection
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

    suspend fun photos(): List<Photo> = read("/api/photos") { stream ->
        val list = JSONObject(stream.bufferedReader().readText()).getJSONArray("photos")
        List(list.length()) { i ->
            val p = list.getJSONObject(i)
            Photo(p.getString("id"), p.getString("title"), p.getString("location"),
                p.getString("alt"), p.getString("image"), p.getString("thumbnail"))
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
