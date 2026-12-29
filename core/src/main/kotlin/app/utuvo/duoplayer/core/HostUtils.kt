package app.utuvo.duoplayer.core

import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.Locale

object HostUtils {
    private val videoExtensions = setOf(
        "mp4", "mkv", "mov", "avi", "ts", "m2ts", "mts", "webm", "flv",
        "wmv", "m4v", "mpg", "mpeg", "3gp", "rmvb", "vob", "iso", "ogv", "asf"
    )

    private val subtitleExtensions = setOf(
        "srt", "ass", "ssa", "vtt", "sub", "idx", "sup", "smi"
    )

    private val urlCredsRegex = Regex("""([a-zA-Z][a-zA-Z0-9+.-]*://)([^/\s:@]+):([^/\s@]+)@""")
    private val optionSecretRegex = Regex("""(:?(?:smb|sftp|ftp|http)-pwd=)([^\s'"]+)""", RegexOption.IGNORE_CASE)
    private val authHeaderRegex = Regex("""(Authorization:\s*)([^\r\n]+)""", RegexOption.IGNORE_CASE)
    private val passKvRegex = Regex("""\b(password|passwd|pwd)\s*[:=]\s*([^\s,;'"&]+)""", RegexOption.IGNORE_CASE)

    /**
     * Strips URL schemes, embedded credentials, trailing slashes/paths, and converts spaces to hyphens.
     * Preserves IPv4 literals (including Tailscale 100.x.y.z), IPv6 brackets, and DNS hostnames.
     */
    fun normalizeHost(raw: String): String {
        var value = raw.trim()
        if (value.isEmpty()) return ""

        val schemeIdx = value.indexOf("://")
        if (schemeIdx >= 0) {
            value = value.substring(schemeIdx + 3)
        }
        val atIdx = value.lastIndexOf('@')
        if (atIdx >= 0) {
            value = value.substring(atIdx + 1)
        }
        val slashIdx = value.indexOfAny(charArrayOf('/', '?', '#'))
        if (slashIdx >= 0) {
            value = value.substring(0, slashIdx)
        }
        // Strip port suffix unless inside IPv6 brackets
        if (!value.startsWith("[")) {
            val colonCount = value.count { it == ':' }
            if (colonCount == 1) {
                value = value.substringBefore(':')
            }
        }
        return value.trim().replace(Regex("\\s+"), "-")
    }

    /**
     * Splits "DOMAIN;user" or "DOMAIN\user" into (domain, pureUser).
     */
    fun splitDomainUser(rawUser: String): Pair<String?, String> {
        val trimmed = rawUser.trim()
        if (trimmed.isEmpty()) return null to ""
        val sep = when {
            trimmed.contains(';') -> ';'
            trimmed.contains('\\') -> '\\'
            else -> return null to trimmed
        }
        val domain = trimmed.substringBefore(sep).trim().ifEmpty { null }
        val user = trimmed.substringAfter(sep).trim()
        return domain to user
    }

    /**
     * Percent-encodes a single path segment using RFC 3986 path rules (spaces as %20, UTF-8 CJK safe).
     */
    fun encodePathSegment(segment: String): String {
        return URLEncoder.encode(segment, StandardCharsets.UTF_8.name())
            .replace("+", "%20")
            .replace("%21", "!")
            .replace("%27", "'")
            .replace("%28", "(")
            .replace("%29", ")")
            .replace("%7E", "~")
    }

    fun decodePercentSafe(value: String): String {
        return try {
            URLDecoder.decode(value.replace("+", "%2B"), StandardCharsets.UTF_8.name())
        } catch (_: IllegalArgumentException) {
            value
        }
    }

    fun normalizeRelativePath(raw: String): String {
        val cleaned = raw.trim().replace('\\', '/').trim('/')
        if (cleaned.isEmpty()) return ""
        return cleaned
            .split('/')
            .filter { it.isNotEmpty() && it != "." }
            .joinToString("/")
    }

    /**
     * Builds a clean protocol URI for a server profile and optional relative path.
     * Never embeds passwords in the returned URI.
     */
    fun buildServerUri(profile: ServerProfile, relativePath: String = profile.path): String {
        val host = normalizeHost(profile.host)
        val effectivePort = if (profile.port in 1..65535) profile.port else profile.protocol.defaultPort
        val portPart = if (effectivePort == profile.protocol.defaultPort) "" else ":$effectivePort"
        val normalizedRel = normalizeRelativePath(relativePath)
        val encodedPath = if (normalizedRel.isEmpty()) {
            "/"
        } else {
            "/" + normalizedRel.split('/').joinToString("/") { encodePathSegment(it) }
        }
        return "${profile.protocol.scheme}://$host$portPart$encodedPath"
    }

    fun parentRelativePath(relativePath: String): String {
        val norm = normalizeRelativePath(relativePath)
        val idx = norm.lastIndexOf('/')
        return if (idx < 0) "" else norm.substring(0, idx)
    }

    fun fileExtension(name: String): String {
        val clean = name.substringBefore('?').substringBefore('#')
        val idx = clean.lastIndexOf('.')
        if (idx <= 0 || idx == clean.lastIndex) return ""
        return clean.substring(idx + 1).lowercase(Locale.ROOT)
    }

    fun isVideoFile(name: String): Boolean = fileExtension(name) in videoExtensions

    fun isSubtitleFile(name: String): Boolean = fileExtension(name) in subtitleExtensions

    fun basenameWithoutExtension(name: String): String {
        val idx = name.lastIndexOf('.')
        return if (idx > 0) name.substring(0, idx) else name
    }

    fun formatBytes(bytes: Long): String {
        if (bytes < 0L) return ""
        if (bytes < 1024L) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return String.format(Locale.US, "%.0f KB", kb)
        val mb = kb / 1024.0
        if (mb < 1024.0) return String.format(Locale.US, "%.1f MB", mb)
        val gb = mb / 1024.0
        return String.format(Locale.US, "%.2f GB", gb)
    }

    fun formatDuration(ms: Long): String {
        if (ms <= 0L) return "00:00"
        val totalSeconds = ms / 1000L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    fun redactSensitiveLog(line: String): String {
        var out = urlCredsRegex.replace(line) { m -> "${m.groupValues[1]}${m.groupValues[2]}:***@" }
        out = optionSecretRegex.replace(out) { m -> "${m.groupValues[1]}***" }
        out = authHeaderRegex.replace(out) { m -> "${m.groupValues[1]}***" }
        out = passKvRegex.replace(out) { m -> "${m.groupValues[1]}=***" }
        return out
    }

    fun extractTitleFromUri(uri: String): String {
        val pathPart = uri.substringBefore('?').substringBefore('#').trimEnd('/')
        val last = pathPart.substringAfterLast('/')
        return decodePercentSafe(last).ifBlank { uri }
    }

    fun looksLikePinValid(expectedPin: String, providedPin: String?): Boolean {
        if (expectedPin.isBlank() || providedPin.isNullOrBlank()) return false
        val a = expectedPin.trim()
        val b = providedPin.trim()
        if (a.length != b.length) return false
        var diff = 0
        for (i in a.indices) {
            diff = diff or (a[i].code xor b[i].code)
        }
        return diff == 0
    }
}
