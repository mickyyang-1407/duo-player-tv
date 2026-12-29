package app.utuvo.duoplayer.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.utuvo.duoplayer.core.HostUtils
import app.utuvo.duoplayer.core.RemoteEntry
import app.utuvo.duoplayer.core.ServerProfile
import app.utuvo.duoplayer.network.RemoteBrowserService
import app.utuvo.duoplayer.player.PlaybackQueueItem
import app.utuvo.duoplayer.ui.components.BadgeChip
import app.utuvo.duoplayer.ui.components.TvFocusableButton
import app.utuvo.duoplayer.ui.components.TvFocusableCard
import app.utuvo.duoplayer.ui.theme.DuoColors

@Composable
fun DirectoryBrowserScreen(
    server: ServerProfile,
    password: String?,
    browserService: RemoteBrowserService,
    currentPath: String,
    onPathChange: (String) -> Unit,
    onBackToServers: () -> Unit,
    onPlayEntry: (entry: RemoteEntry, siblingSubs: List<String>, queue: List<PlaybackQueueItem>, index: Int) -> Unit,
) {
    var entries by remember(server.id) { mutableStateOf<List<RemoteEntry>>(emptyList()) }
    var loading by remember(server.id) { mutableStateOf(true) }
    var errorMsg by remember(server.id) { mutableStateOf<String?>(null) }
    var reloadTick by remember(server.id) { mutableStateOf(0) }

    BackHandler {
        if (currentPath.isEmpty()) {
            onBackToServers()
        } else {
            onPathChange(HostUtils.parentRelativePath(currentPath))
        }
    }

    LaunchedEffect(server.id, currentPath, reloadTick) {
        loading = true
        errorMsg = null
        val result = browserService.browse(server, password, currentPath)
        loading = false
        result.onSuccess { list ->
            entries = list
        }.onFailure { err ->
            entries = emptyList()
            errorMsg = err.message ?: "無法讀取遠端目錄"
        }
    }

    val videoEntries = remember(entries) { entries.filter { it.isVideo } }
    val subtitleEntries = remember(entries) { entries.filter { it.isSubtitle } }

    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Header + Breadcrumb
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            TvFocusableButton(
                text = if (currentPath.isEmpty()) "返回伺服器" else "上一層",
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                onClick = {
                    if (currentPath.isEmpty()) {
                        onBackToServers()
                    } else {
                        onPathChange(HostUtils.parentRelativePath(currentPath))
                    }
                },
            )
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(server.name, color = DuoColors.TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    BadgeChip(server.protocol.name)
                }
                Text(
                    text = "${server.host} / $currentPath".trimEnd(' '),
                    color = DuoColors.TextSecondary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            TvFocusableButton(
                text = "重新整理",
                icon = Icons.Rounded.Refresh,
                onClick = { reloadTick++ },
            )
        }

        if (loading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    CircularProgressIndicator(color = DuoColors.FocusRing)
                    Text("正在連線 ${server.host} 讀取目錄…", color = DuoColors.TextSecondary, fontSize = 14.sp)
                }
            }
        } else if (errorMsg != null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(DuoColors.Surface)
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("連線失敗", color = DuoColors.Danger, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text(errorMsg.orEmpty(), color = DuoColors.TextPrimary, fontSize = 14.sp)
                Text(
                    "檢查建議：確認主機已開機、帳號密碼正確；如果在外面或家用網段不同，請確認已開啟 Tailscale 並使用 100.x IP。",
                    color = DuoColors.TextSecondary,
                    fontSize = 12.sp,
                )
                TvFocusableButton(text = "再試一次", isPrimary = true, onClick = { reloadTick++ })
            }
        } else if (entries.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(DuoColors.Surface)
                    .padding(24.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("這個資料夾沒有可播放的影片或子資料夾", color = DuoColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Text("若是連 Mac 檔案共享，可以在編輯伺服器時把共享資料夾名稱填進「路徑」（例如 Movies）。", color = DuoColors.TextSecondary, fontSize = 13.sp)
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 28.dp),
            ) {
                items(entries, key = { it.id }) { entry ->
                    TvFocusableCard(
                        onClick = {
                            if (entry.isDirectory) {
                                onPathChange(entry.relativePath)
                            } else if (entry.isVideo) {
                                val baseName = HostUtils.basenameWithoutExtension(entry.name).lowercase()
                                val matchingSubs = subtitleEntries
                                    .filter { HostUtils.basenameWithoutExtension(it.name).lowercase().startsWith(baseName) }
                                    .map { it.uri }
                                val queue = videoEntries.map { v ->
                                    val vBase = HostUtils.basenameWithoutExtension(v.name).lowercase()
                                    val vSubs = subtitleEntries
                                        .filter { HostUtils.basenameWithoutExtension(it.name).lowercase().startsWith(vBase) }
                                        .map { it.uri }
                                    PlaybackQueueItem(uri = v.uri, title = v.name, siblingSubtitles = vSubs)
                                }
                                val idx = videoEntries.indexOfFirst { it.id == entry.id }.coerceAtLeast(0)
                                onPlayEntry(entry, matchingSubs, queue, idx)
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = when {
                                    entry.isDirectory -> Icons.Rounded.Folder
                                    entry.isVideo -> Icons.Rounded.Movie
                                    else -> Icons.Rounded.Subtitles
                                },
                                contentDescription = null,
                                tint = when {
                                    entry.isDirectory -> DuoColors.Warning
                                    entry.isVideo -> DuoColors.FocusGlow
                                    else -> DuoColors.Success
                                },
                                modifier = Modifier.size(26.dp),
                            )
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = entry.name,
                                    color = DuoColors.TextPrimary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                val meta = buildString {
                                    if (entry.isDirectory) append("資料夾")
                                    else if (entry.isSubtitle) append("字幕檔")
                                    else append("影片")
                                    if (entry.sizeBytes >= 0L) append(" · ${HostUtils.formatBytes(entry.sizeBytes)}")
                                }
                                Text(meta, color = DuoColors.TextSecondary, fontSize = 12.sp)
                            }
                            if (!entry.isDirectory) {
                                val ext = HostUtils.fileExtension(entry.name).uppercase()
                                if (ext.isNotEmpty()) BadgeChip(ext)
                            }
                        }
                    }
                }
            }
        }
    }
}
