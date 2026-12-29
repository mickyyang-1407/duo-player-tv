package app.utuvo.duoplayer.core

import java.net.URI

/**
 * Lightweight parser for WebDAV PROPFIND XML responses (no Android dependencies).
 */
object WebDavXmlParser {
    private val responseRegex = Regex("""<(?:[a-zA-Z0-9_-]+:)?response\b[^>]*>(.*?)</(?:[a-zA-Z0-9_-]+:)?response>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
    private val hrefRegex = Regex("""<(?:[a-zA-Z0-9_-]+:)?href\b[^>]*>(.*?)</(?:[a-zA-Z0-9_-]+:)?href>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
    private val collectionRegex = Regex("""<(?:[a-zA-Z0-9_-]+:)?collection\b[^>]*/?>""", RegexOption.IGNORE_CASE)
    private val contentLengthRegex = Regex("""<(?:[a-zA-Z0-9_-]+:)?getcontentlength\b[^>]*>(\d+)</(?:[a-zA-Z0-9_-]+:)?getcontentlength>""", RegexOption.IGNORE_CASE)

    fun parse(
        xml: String,
        profile: ServerProfile,
        requestedRelativePath: String,
    ): List<RemoteEntry> {
        val baseNorm = HostUtils.normalizeRelativePath(requestedRelativePath)
        val entries = mutableListOf<RemoteEntry>()

        for (match in responseRegex.findAll(xml)) {
            val block = match.groupValues[1]
            val rawHref = hrefRegex.find(block)?.groupValues?.get(1)?.trim() ?: continue
            val unescapedHref = rawHref
                .replace("&amp;", "&")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"")

            val hrefPath = try {
                if (unescapedHref.startsWith("http://", true) || unescapedHref.startsWith("https://", true)) {
                    URI(unescapedHref).rawPath ?: unescapedHref
                } else {
                    unescapedHref
                }
            } catch (_: Exception) {
                unescapedHref
            }

            val decodedPath = HostUtils.decodePercentSafe(hrefPath)
            val normPath = HostUtils.normalizeRelativePath(decodedPath)
            if (normPath == baseNorm) continue

            val isDir = unescapedHref.endsWith("/") || collectionRegex.containsMatchIn(block)
            val displayName = normPath.substringAfterLast('/').ifEmpty { normPath }
            if (displayName.isEmpty() || displayName == "." || displayName == "..") continue

            val sizeBytes = contentLengthRegex.find(block)?.groupValues?.get(1)?.toLongOrNull() ?: -1L
            val fullUri = HostUtils.buildServerUri(profile, normPath) + if (isDir) "/" else ""
            val isVideo = !isDir && HostUtils.isVideoFile(displayName)
            val isSub = !isDir && HostUtils.isSubtitleFile(displayName)

            if (isDir || isVideo || isSub) {
                entries.add(
                    RemoteEntry(
                        id = fullUri,
                        name = displayName,
                        uri = fullUri,
                        relativePath = normPath,
                        isDirectory = isDir,
                        sizeBytes = sizeBytes,
                        isVideo = isVideo,
                        isSubtitle = isSub,
                    )
                )
            }
        }

        return entries.sortedWith(compareBy<RemoteEntry>({ !it.isDirectory }, { it.name.lowercase() }))
    }
}
