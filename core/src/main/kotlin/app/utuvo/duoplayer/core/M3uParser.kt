package app.utuvo.duoplayer.core

object M3uParser {
    private val groupRegex = Regex("""group-title="([^"]*)"""")
    private val logoRegex = Regex("""tvg-logo="([^"]*)"""")

    fun parse(content: String): List<IptvChannel> {
        val channels = mutableListOf<IptvChannel>()
        var pendingName = ""
        var pendingGroup = "未分類"
        var pendingLogo: String? = null
        var index = 0

        for (rawLine in content.lineSequence()) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue
            if (line.startsWith("#EXTINF", ignoreCase = true)) {
                pendingGroup = groupRegex.find(line)?.groupValues?.get(1)?.trim().orEmpty().ifEmpty { "未分類" }
                pendingLogo = logoRegex.find(line)?.groupValues?.get(1)?.trim()?.ifEmpty { null }
                val commaIdx = line.lastIndexOf(',')
                pendingName = if (commaIdx >= 0) line.substring(commaIdx + 1).trim() else ""
            } else if (!line.startsWith("#")) {
                if (line.startsWith("http://", true) ||
                    line.startsWith("https://", true) ||
                    line.startsWith("rtsp://", true) ||
                    line.startsWith("rtmp://", true) ||
                    line.startsWith("udp://", true) ||
                    line.startsWith("smb://", true)
                ) {
                    val name = pendingName.ifEmpty { HostUtils.extractTitleFromUri(line) }
                    channels.add(
                        IptvChannel(
                            id = "ch_${index++}_${line.hashCode()}",
                            name = name,
                            group = pendingGroup,
                            url = line,
                            logoUrl = pendingLogo,
                        )
                    )
                    pendingName = ""
                    pendingGroup = "未分類"
                    pendingLogo = null
                }
            }
        }
        return channels
    }
}
