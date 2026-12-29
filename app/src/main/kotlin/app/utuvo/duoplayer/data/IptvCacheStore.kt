package app.utuvo.duoplayer.data

import android.content.Context
import app.utuvo.duoplayer.core.IptvChannel
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Local offline cache + in-memory parsed cache for M3U playlists stored under `filesDir/iptv/<id>.m3u`.
 * Allows instant 0ms restoration when pressing Back from PlayerScreen on 10,000+ channel lists.
 */
class IptvCacheStore(context: Context) {
    private val cacheDir = File(context.filesDir, "iptv").apply { mkdirs() }
    private val parsedCache = object : LinkedHashMap<String, List<IptvChannel>>(8, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, List<IptvChannel>>?): Boolean = size > 4
    }

    @Synchronized
    fun getParsed(id: String): List<IptvChannel>? = parsedCache[id]

    @Synchronized
    fun putParsed(id: String, channels: List<IptvChannel>) {
        parsedCache[id] = channels
    }

    @Synchronized
    fun invalidateParsed(id: String) {
        parsedCache.remove(id)
    }

    private fun fileFor(id: String): File {
        val safe = id.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        return File(cacheDir, "$safe.m3u")
    }

    fun hasCached(id: String): Boolean {
        val f = fileFor(id)
        return f.exists() && f.length() > 16L
    }

    fun loadCached(id: String): String? {
        val f = fileFor(id)
        if (!f.exists() || f.length() == 0L) return null
        return runCatching { f.readText(Charsets.UTF_8) }.getOrNull()
    }

    fun saveCached(id: String, content: String) {
        invalidateParsed(id)
        runCatching {
            if (!cacheDir.exists()) cacheDir.mkdirs()
            val target = fileFor(id)
            val tmp = File(cacheDir, "${target.name}.tmp")
            tmp.writeText(content, Charsets.UTF_8)
            if (target.exists() && !tmp.renameTo(target)) {
                tmp.copyTo(target, overwrite = true)
                tmp.delete()
            } else if (!target.exists()) {
                tmp.renameTo(target)
            }
        }
    }

    fun downloadAndCache(id: String, url: String): Result<String> = runCatching {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 30_000
            setRequestProperty("User-Agent", "DuoPlayerTV/1.0")
        }
        try {
            val code = conn.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("HTTP $code")
            }
            val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            if (!body.contains("#EXTM3U") && !body.contains("#EXTINF")) {
                throw IllegalStateException("下載內容不是有效的 M3U 播放清單")
            }
            saveCached(id, body)
            body
        } finally {
            conn.disconnect()
        }
    }
}
