package app.utuvo.duoplayer.network

import android.content.Context
import android.net.Uri
import android.util.Base64
import app.utuvo.duoplayer.core.HostUtils
import app.utuvo.duoplayer.core.RemoteEntry
import app.utuvo.duoplayer.core.ServerProfile
import app.utuvo.duoplayer.core.ServerProtocol
import app.utuvo.duoplayer.core.WebDavXmlParser
import app.utuvo.duoplayer.player.VlcEngineHolder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.videolan.libvlc.Media
import org.videolan.libvlc.interfaces.IMedia
import java.net.HttpURLConnection
import java.net.Inet4Address
import java.net.InetAddress
import java.net.URL
import java.nio.charset.StandardCharsets
import kotlin.coroutines.resume

/**
 * Browses SMB2/3, SFTP, FTP (via LibVLC) and WebDAV/WebDAVS (via PROPFIND XML) directories.
 */
class RemoteBrowserService(private val context: Context) {

    suspend fun browse(
        profile: ServerProfile,
        password: String?,
        relativePath: String,
    ): Result<List<RemoteEntry>> = withContext(Dispatchers.IO) {
        val resolvedHost = resolveIpv4IfPossible(HostUtils.normalizeHost(profile.host))
        val targetProfile = profile.copy(host = resolvedHost)

        when (targetProfile.protocol) {
            ServerProtocol.WEBDAV, ServerProtocol.WEBDAVS -> browseWebDav(targetProfile, password, relativePath)
            ServerProtocol.SMB, ServerProtocol.SFTP, ServerProtocol.FTP -> browseViaLibVlc(targetProfile, password, relativePath)
            ServerProtocol.HTTP -> Result.failure(IllegalArgumentException("HTTP 串流不支援資料夾瀏覽，請直接貼上影片網址播放"))
        }
    }

    private fun resolveIpv4IfPossible(host: String): String {
        if (host.matches(Regex("""^\d{1,3}(\.\d{1,3}){3}$"""))) return host
        return runCatching {
            val all = InetAddress.getAllByName(host)
            all.firstOrNull { it is Inet4Address }?.hostAddress ?: host
        }.getOrDefault(host)
    }

    private fun browseWebDav(
        profile: ServerProfile,
        password: String?,
        relativePath: String,
    ): Result<List<RemoteEntry>> {
        return runCatching {
            val urlStr = HostUtils.buildServerUri(profile, relativePath).let {
                if (it.endsWith("/")) it else "$it/"
            }
            val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "PROPFIND"
                connectTimeout = 12_000
                readTimeout = 15_000
                setRequestProperty("Depth", "1")
                setRequestProperty("Content-Type", "application/xml; charset=utf-8")
                if (profile.username.isNotBlank()) {
                    val token = Base64.encodeToString(
                        "${profile.username}:${password.orEmpty()}".toByteArray(StandardCharsets.UTF_8),
                        Base64.NO_WRAP,
                    )
                    setRequestProperty("Authorization", "Basic $token")
                }
            }
            try {
                val code = conn.responseCode
                if (code == 401 || code == 403) {
                    throw IllegalStateException("帳號或密碼錯誤，無法讀取 WebDAV 目錄（HTTP $code）")
                }
                if (code !in 200..299) {
                    throw IllegalStateException("WebDAV 伺服器回應異常（HTTP $code）")
                }
                val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                WebDavXmlParser.parse(body, profile, relativePath)
            } finally {
                conn.disconnect()
            }
        }
    }

    private suspend fun browseViaLibVlc(
        profile: ServerProfile,
        password: String?,
        relativePath: String,
    ): Result<List<RemoteEntry>> {
        val libVlc = VlcEngineHolder.get(context)
        val uriString = HostUtils.buildServerUri(profile, relativePath)
        val (domain, pureUser) = HostUtils.splitDomainUser(profile.username)

        VlcEngineHolder.prepareCredentials(
            username = if (domain != null) "$domain;$pureUser" else pureUser,
            password = password,
        )

        val media = Media(libVlc, Uri.parse(uriString))
        when (profile.protocol) {
            ServerProtocol.SMB -> {
                if (!domain.isNullOrBlank()) media.addOption(":smb-domain=$domain")
                if (pureUser.isNotBlank()) media.addOption(":smb-user=$pureUser")
                if (!password.isNullOrEmpty()) media.addOption(":smb-pwd=$password")
            }
            ServerProtocol.SFTP -> {
                if (pureUser.isNotBlank()) media.addOption(":sftp-user=$pureUser")
                if (!password.isNullOrEmpty()) media.addOption(":sftp-pwd=$password")
            }
            ServerProtocol.FTP -> {
                if (pureUser.isNotBlank()) media.addOption(":ftp-user=$pureUser")
                if (!password.isNullOrEmpty()) media.addOption(":ftp-pwd=$password")
            }
            else -> {}
        }

        val parsed = withTimeoutOrNull(16_000L) {
            suspendCancellableCoroutine<Boolean> { cont ->
                media.setEventListener { event ->
                    if (event.type == IMedia.Event.ParsedChanged) {
                        val status = event.parsedStatus
                        if (status == IMedia.ParsedStatus.Done ||
                            status == IMedia.ParsedStatus.Failed ||
                            status == IMedia.ParsedStatus.Timeout
                        ) {
                            if (cont.isActive) cont.resume(status == IMedia.ParsedStatus.Done)
                        }
                    }
                }
                val flags = IMedia.Parse.ParseNetwork or IMedia.Parse.FetchNetwork
                if (!media.parseAsync(flags, 15_000)) {
                    if (cont.isActive) cont.resume(false)
                }
                cont.invokeOnCancellation {
                    media.setEventListener(null)
                }
            }
        } ?: false

        return try {
            val subItems = media.subItems()
            val entries = mutableListOf<RemoteEntry>()
            val baseNorm = HostUtils.normalizeRelativePath(relativePath)

            try {
                for (i in 0 until subItems.count) {
                    val child = subItems.getMediaAt(i) ?: continue
                    try {
                        val childUri = child.uri?.toString().orEmpty()
                        val rawName = child.getMeta(IMedia.Meta.Title)
                            ?.takeIf { it.isNotBlank() }
                            ?: HostUtils.extractTitleFromUri(childUri)
                        val decodedName = HostUtils.decodePercentSafe(rawName).trimEnd('/')
                        if (decodedName.isEmpty() || decodedName == "." || decodedName == "..") continue

                        val isDir = child.type == IMedia.Type.Directory || childUri.endsWith("/")
                        val isVideo = !isDir && HostUtils.isVideoFile(decodedName)
                        val isSub = !isDir && HostUtils.isSubtitleFile(decodedName)
                        if (!isDir && !isVideo && !isSub) continue

                        val childRel = if (baseNorm.isEmpty()) decodedName else "$baseNorm/$decodedName"
                        entries.add(
                            RemoteEntry(
                                id = childUri.ifEmpty { childRel },
                                name = decodedName,
                                uri = childUri,
                                relativePath = childRel,
                                isDirectory = isDir,
                                sizeBytes = -1L,
                                isVideo = isVideo,
                                isSubtitle = isSub,
                            )
                        )
                    } finally {
                        child.release()
                    }
                }
            } finally {
                subItems.release()
            }

            if (entries.isEmpty() && !parsed) {
                val err = VlcEngineHolder.lastError
                    ?: "無法讀取遠端目錄，請確認伺服器是否開機、帳密是否正確，或 Tailscale 是否已連線"
                Result.failure(IllegalStateException(err))
            } else {
                val sorted = entries.sortedWith(compareBy<RemoteEntry>({ !it.isDirectory }, { it.name.lowercase() }))
                Result.success(sorted)
            }
        } finally {
            media.setEventListener(null)
            media.release()
        }
    }
}
