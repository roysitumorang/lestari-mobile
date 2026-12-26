package id.lestari.mobile.data.remote

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.util.LruCache
import id.lestari.mobile.data.local.Session
import id.lestari.mobile.data.local.map
import java.nio.ByteBuffer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import org.json.JSONObject

class Rows(val rows: List<JSONObject>, val total: Int, val summary: JSONObject?)

/** What the owner manages. Always on the server and never kept on the phone, so it needs the internet. */
class ManageApi(private val api: Api, private val session: Session) {

    private val mutableChanges = MutableStateFlow(0)

    /** Goes up with everything that is saved, so lists read again. */
    val changes: StateFlow<Int> = mutableChanges.asStateFlow()

    private val pictures = object : LruCache<String, Bitmap>(24 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.allocationByteCount
    }

    suspend fun rows(path: String): Rows = online {
        val data = call("GET", path)
        val rows = data.optJSONArray("rows").map { it }
        Rows(rows, data.optJSONObject("info")?.optInt("total") ?: rows.size, data.optJSONObject("summary"))
    }

    private val lookups = mutableMapOf<String, Pair<Int, List<JSONObject>>>()

    /** Records to choose from, kept until something is saved. */
    suspend fun lookup(path: String): List<JSONObject> {
        val version = changes.value
        lookups[path]?.let { (at, rows) -> if (at == version) return rows }
        return rows(path).rows.also { lookups[path] = version to it }
    }

    suspend fun get(path: String): JSONObject = online { call("GET", path) }

    suspend fun write(method: String, path: String, body: JSONObject? = null): JSONObject = online { call(method, path, body ?: JSONObject().takeIf { method != "DELETE" }) }.also { changed() }

    suspend fun upload(path: String, file: ApiFile, fields: Map<String, String> = emptyMap()): JSONObject = online { upload(path, file, fields) }

    suspend fun download(path: String, name: String): ApiFile = online { download(path, name) }

    fun changed() = mutableChanges.update { it + 1 }

    /** A picture made small enough for the screen, or null when it can't be had. */
    suspend fun picture(url: String): Bitmap? = pictures.get(url) ?: withContext(Dispatchers.IO) {
        runCatching {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(ByteBuffer.wrap(api.picture(url)))) { decoder, info, _ -> decoder.setTargetSampleSize(maxOf(1, maxOf(info.size.width, info.size.height) / 512)) }
        }.getOrNull()?.also { pictures.put(url, it) }
    }

    private suspend fun <T> online(request: Api.() -> T): T = withContext(Dispatchers.IO) {
        try {
            api.request()
        } catch (e: SessionExpiredException) {
            session.signOut()
            throw e
        }
    }
}
