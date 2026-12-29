package app.utuvo.duoplayer.core

import kotlinx.serialization.Serializable

@Serializable
enum class ServerProtocol(
    val scheme: String,
    val defaultPort: Int,
    val displayLabel: String,
    val supportsDirectoryBrowse: Boolean,
) {
    SMB("smb", 445, "SMB (Windows / Mac / NAS)", true),
    SFTP("sftp", 22, "SFTP (SSH)", true),
    FTP("ftp", 21, "FTP", true),
    WEBDAV("http", 80, "WebDAV", true),
    WEBDAVS("https", 443, "WebDAV (HTTPS)", true),
    HTTP("http", 80, "HTTP / HLS", false),
}

/**
 * Saved remote server profile.
 * Passwords are NEVER stored here; they live exclusively in Android Keystore via SecretVault.
 */
@Serializable
data class ServerProfile(
    val id: String,
    val name: String,
    val protocol: ServerProtocol,
    val host: String,
    val port: Int = protocol.defaultPort,
    val path: String = "",
    val username: String = "",
    val lastUsedEpochMs: Long = 0L,
)

@Serializable
data class RemoteEntry(
    val id: String,
    val name: String,
    val uri: String,
    val relativePath: String,
    val isDirectory: Boolean,
    val sizeBytes: Long = -1L,
    val isVideo: Boolean = false,
    val isSubtitle: Boolean = false,
)

@Serializable
enum class AspectMode(
    val labelZh: String,
    val labelEn: String,
) {
    FIT("原比例", "Original"),
    FILL_CROP("滿版無黑邊", "Fill Crop"),
    STRETCH("拉伸滿版", "Stretch");

    fun next(): AspectMode = when (this) {
        FIT -> FILL_CROP
        FILL_CROP -> STRETCH
        STRETCH -> FIT
    }
}

@Serializable
data class PlaybackHistoryItem(
    val uri: String,
    val title: String,
    val positionMs: Long,
    val durationMs: Long,
    val serverId: String? = null,
    val updatedAtMs: Long,
) {
    val progressFraction: Float
        get() = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
}

@Serializable
data class IptvSubscription(
    val id: String,
    val name: String,
    val url: String,
    val channelCount: Int = 0,
    val updatedAtMs: Long = 0L,
)

@Serializable
data class IptvChannel(
    val id: String,
    val name: String,
    val group: String,
    val url: String,
    val logoUrl: String? = null,
)

@Serializable
data class DiscoveredHost(
    val id: String,
    val name: String,
    val host: String,
    val port: Int,
    val protocol: ServerProtocol,
)

@Serializable
data class PlayerSettings(
    val defaultAspectMode: AspectMode = AspectMode.FIT,
    val hardwareDecoding: Boolean = true,
    val networkCachingMs: Int = 500,
    val subtitleScale: Float = 1.0f,
    val audioBoostPercent: Int = 100,
    val eqPresetIndex: Int = 0,
    val eqBands: List<Float> = List(10) { 0f },
    val autoPlayNext: Boolean = true,
)

object FastSpeeds {
    val forwardSteps: List<Float> = listOf(2f, 4f, 8f, 16f, 32f)
    val rewindSteps: List<Float> = listOf(-2f, -4f, -8f, -16f, -32f)

    fun nextForwardSpeed(current: Float): Float {
        if (current < 1.5f) return 2f
        val idx = forwardSteps.indexOfFirst { it > current + 0.1f }
        return if (idx >= 0) forwardSteps[idx] else 1f
    }

    fun nextRewindSpeed(current: Float): Float {
        if (current > -1.5f) return -2f
        val idx = rewindSteps.indexOfFirst { it < current - 0.1f }
        return if (idx >= 0) rewindSteps[idx] else 1f
    }

    fun formatSpeed(speed: Float): String {
        val abs = kotlin.math.abs(speed)
        val rounded = abs.toInt()
        val num = if (kotlin.math.abs(abs - rounded) < 0.05f) "$rounded" else String.format("%.2g", abs)
        return if (speed < 0f) "-${num}x" else "${num}x"
    }
}

@Serializable
data class TrackOption(
    val id: Int,
    val name: String,
    val selected: Boolean,
)

@Serializable
data class EqPreset(
    val nameZh: String,
    val nameEn: String,
    val bands: List<Float>,
) {
    companion object {
        val presets: List<EqPreset> = listOf(
            EqPreset("關閉", "Off", listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f)),
            EqPreset("電影人聲", "Cinema", listOf(-1f, 0f, 1f, 2f, 3f, 3f, 2f, 1f, 0f, -1f)),
            EqPreset("夜間清楚", "Night", listOf(-3f, -2f, 0f, 2f, 3f, 3f, 1f, -1f, -2f, -3f)),
            EqPreset("低音加強", "Bass", listOf(5f, 4f, 3f, 1f, 0f, 0f, 0f, 0f, 1f, 1f)),
            EqPreset("高音通透", "Crisp", listOf(0f, 0f, 0f, 0f, 1f, 2f, 3f, 4f, 4f, 3f)),
        )
    }
}

@Serializable
data class PersistedAppState(
    val servers: List<ServerProfile> = emptyList(),
    val history: List<PlaybackHistoryItem> = emptyList(),
    val iptvSubscriptions: List<IptvSubscription> = emptyList(),
    val recentUrls: List<String> = emptyList(),
    val settings: PlayerSettings = PlayerSettings(),
)
