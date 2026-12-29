package app.utuvo.duoplayer.ui.screens

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.utuvo.duoplayer.core.HostUtils
import app.utuvo.duoplayer.ui.components.BadgeChip
import app.utuvo.duoplayer.ui.components.TvFocusableButton
import app.utuvo.duoplayer.ui.components.TvFocusableCard
import app.utuvo.duoplayer.ui.theme.DuoColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class LocalVideoItem(
    val uri: String,
    val title: String,
    val durationMs: Long,
    val sizeBytes: Long,
)

@Composable
fun LocalVideosScreen(
    hasStoragePermission: Boolean,
    onRequestPermission: () -> Unit,
    onPlayDemo: () -> Unit,
    onPlayLocal: (LocalVideoItem) -> Unit,
) {
    val context = LocalContext.current
    var items by remember { mutableStateOf<List<LocalVideoItem>>(emptyList()) }
    var refreshTick by remember { mutableStateOf(0) }

    LaunchedEffect(hasStoragePermission, refreshTick) {
        if (hasStoragePermission) {
            items = withContext(Dispatchers.IO) { queryLocalVideos(context) }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 28.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SectionHeader("本機與 USB 影片", "${items.size} 部本機影片")
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (!hasStoragePermission) {
                        TvFocusableButton(text = "授權讀取影片", isPrimary = true, onClick = onRequestPermission)
                    } else {
                        TvFocusableButton(text = "重新掃描", icon = Icons.Rounded.Refresh, onClick = { refreshTick++ })
                    }
                }
            }
        }

        // Bundled Demo
        item {
            TvFocusableCard(onClick = onPlayDemo, modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = DuoColors.FocusGlow, modifier = Modifier.size(28.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("DuoPlayer 示範影片（內建）", color = DuoColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Text("附繁體中文字幕，可直接測試遙控器與滿版模式", color = DuoColors.TextSecondary, fontSize = 12.sp)
                    }
                    BadgeChip("DEMO")
                }
            }
        }

        if (hasStoragePermission && items.isEmpty()) {
            item {
                Text(
                    text = "目前這台電視或裝置裡沒有掃描到其他影片。插入 USB 隨身碟後按「重新掃描」，或改到「網路」分頁連家裡電腦與 NAS。",
                    color = DuoColors.TextSecondary,
                    fontSize = 14.sp,
                )
            }
        }

        items(items, key = { it.uri }) { video ->
            TvFocusableCard(onClick = { onPlayLocal(video) }, modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Icon(Icons.Rounded.Movie, contentDescription = null, tint = DuoColors.FocusRing, modifier = Modifier.size(26.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(video.title, color = DuoColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            listOf(
                                HostUtils.formatDuration(video.durationMs),
                                HostUtils.formatBytes(video.sizeBytes),
                            ).filter { it.isNotBlank() }.joinToString(" · "),
                            color = DuoColors.TextSecondary,
                            fontSize = 12.sp,
                        )
                    }
                    BadgeChip(HostUtils.fileExtension(video.title).uppercase().ifEmpty { "VIDEO" })
                }
            }
        }
    }
}

private fun queryLocalVideos(context: Context): List<LocalVideoItem> {
    val result = mutableListOf<LocalVideoItem>()
    val projection = arrayOf(
        MediaStore.Video.Media._ID,
        MediaStore.Video.Media.DISPLAY_NAME,
        MediaStore.Video.Media.DURATION,
        MediaStore.Video.Media.SIZE,
    )
    runCatching {
        context.contentResolver.query(
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
            projection,
            null,
            null,
            "${MediaStore.Video.Media.DATE_ADDED} DESC",
        )?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
            val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
            val durCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
            val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
            while (cursor.moveToNext()) {
                val id = cursor.getLong(idCol)
                val uri: Uri = ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id)
                result.add(
                    LocalVideoItem(
                        uri = uri.toString(),
                        title = cursor.getString(nameCol) ?: "影片 $id",
                        durationMs = cursor.getLong(durCol),
                        sizeBytes = cursor.getLong(sizeCol),
                    )
                )
            }
        }
    }
    return result
}
