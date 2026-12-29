package app.utuvo.duoplayer.data

import android.content.Context
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Local offline cache for M3U playlists stored under `filesDir/iptv/<id>.m3u`.
 * Allows instant loading of 10,000+ channel global IPTV lists without waiting for GitHub on every open.
 */
class IptvCacheStore(context: Context) {
    private val cacheDir = File(context.filesDir, "iptv").apply { mkdirs() }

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
