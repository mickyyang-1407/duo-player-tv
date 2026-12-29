package app.utuvo.duoplayer.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.utuvo.duoplayer.core.BuiltInIptvCatalog
import app.utuvo.duoplayer.core.HostUtils
import app.utuvo.duoplayer.core.IptvChannel
import app.utuvo.duoplayer.core.PlaybackHistoryItem
import app.utuvo.duoplayer.core.ServerProfile
import app.utuvo.duoplayer.ui.components.BadgeChip
import app.utuvo.duoplayer.ui.components.TvFocusableButton
import app.utuvo.duoplayer.ui.components.TvFocusableCard
import app.utuvo.duoplayer.ui.theme.DuoColors

@Composable
fun HomeScreen(
    isTvWide: Boolean,
    servers: List<ServerProfile>,
    history: List<PlaybackHistoryItem>,
    onPlayDemo: () -> Unit,
    onResumeHistory: (PlaybackHistoryItem) -> Unit,
    onOpenServer: (ServerProfile) -> Unit,
    onOpenQrSetup: () -> Unit,
    onOpenNetwork: () -> Unit,
    onPlayIptvChannel: (IptvChannel) -> Unit = {},
    onOpenIptv: () -> Unit = {},
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(bottom = 32.dp),
    ) {
        // Cinema Hero Banner
        item {
            val featured = history.firstOrNull()
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(
                                Color(0xFF0A2463),
                                Color(0xFF133B8F),
                                Color(0xFF0B1C40),
                            ),
                        ),
                    )
                    .padding(horizontal = if (isTvWide) 28.dp else 18.dp, vertical = if (isTvWide) 22.dp else 18.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        BadgeChip(
                            if (isTvWide) "Google TV 劇院版" else "DuoPlayer 行動版",
                            Color(0xFF1D4ED8),
                            Color.White,
                        )
                        BadgeChip(
                            "SMB3 · SFTP · Tailscale",
                            Color(0xFF1E3A8A),
                            Color(0xFFE0F2FE),
                        )
                    }
                    Text(
                        text = featured?.title ?: if (isTvWide) "家裡的電影，沙發直接播" else "隨時隨地，直連家裡影音",
                        color = DuoColors.TextPrimary,
                        fontSize = if (isTvWide) 26.sp else 20.sp,
                        lineHeight = if (isTvWide) 36.sp else 28.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = if (featured != null) {
                            "上次看到 ${HostUtils.formatDuration(featured.positionMs)} / ${HostUtils.formatDuration(featured.durationMs)}"
                        } else if (isTvWide) {
                            "點「手機掃碼新增」用手機輸入 Mac、NAS 與 Tailscale 位址，免用遙控器打字"
                        } else {
                            "支援 Mac、NAS、WebDAV、SFTP 與 Tailscale 串流播放"
                        },
                        color = Color(0xFFDBEAFE),
                        fontSize = if (isTvWide) 14.sp else 13.sp,
                        maxLines = 2,
                    )
                    Spacer(Modifier.height(2.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        TvFocusableButton(
                            text = if (featured != null) "繼續播放" else "播放示範影片",
                            icon = Icons.Rounded.PlayArrow,
                            isPrimary = true,
                            onClick = {
                                if (featured != null) onResumeHistory(featured) else onPlayDemo()
                            },
                        )
                        TvFocusableButton(
                            text = "手機掃碼新增",
                            icon = Icons.Rounded.QrCode2,
                            onClick = onOpenQrSetup,
                        )
                        if (isTvWide && featured != null) {
                            TvFocusableButton(
                                text = "示範片",
                                icon = Icons.Rounded.VideoLibrary,
                                onClick = onPlayDemo,
                            )
                        }
                    }
                }
            }
        }

        // My Servers Shelf
        item {
            SectionHeader(title = "我的伺服器", subtitle = if (servers.isEmpty()) "尚未新增" else "${servers.size} 台已儲存")
            Spacer(Modifier.height(8.dp))
            if (servers.isEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    TvFocusableCard(
                        onClick = onOpenQrSetup,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(14.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.QrCode2, contentDescription = null, tint = DuoColors.FocusGlow, modifier = Modifier.size(26.dp))
                            Text("手機掃碼新增", color = DuoColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            Text("加入 Mac、NAS 與 Tailscale 位址", color = DuoColors.TextSecondary, fontSize = 12.sp)
                        }
                    }
                    TvFocusableCard(
                        onClick = onOpenNetwork,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(14.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.Dns, contentDescription = null, tint = DuoColors.Success, modifier = Modifier.size(26.dp))
                            Text("自動搜尋區網", color = DuoColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            Text("探索 SMB、SFTP、WebDAV 共享", color = DuoColors.TextSecondary, fontSize = 12.sp)
                        }
                    }
                }
            } else {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    items(servers, key = { it.id }) { srv ->
                        TvFocusableCard(
                            onClick = { onOpenServer(srv) },
                            modifier = Modifier.width(248.dp),
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    BadgeChip(srv.protocol.name)
                                    Text(
                                        text = if (srv.host.startsWith("100.")) "Tailscale" else "區網",
                                        color = if (srv.host.startsWith("100.")) DuoColors.Success else DuoColors.TextSecondary,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                                Text(
                                    text = srv.name,
                                    color = DuoColors.TextPrimary,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${srv.host}:${srv.port}",
                                    color = DuoColors.TextSecondary,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Continue Watching Shelf
        if (history.isNotEmpty()) {
            item {
                SectionHeader(title = "繼續觀看", subtitle = "${history.size} 部紀錄")
                Spacer(Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    items(history.take(12), key = { it.uri }) { item ->
                        TvFocusableCard(
                            onClick = { onResumeHistory(item) },
                            modifier = Modifier.width(260.dp),
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = DuoColors.FocusGlow, modifier = Modifier.size(22.dp))
                                    Text(
                                        text = HostUtils.formatDuration(item.positionMs),
                                        color = DuoColors.FocusGlow,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                                Text(
                                    text = item.title,
                                    color = DuoColors.TextPrimary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                LinearProgressIndicator(
                                    progress = { item.progressFraction },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(4.dp)
                                        .clip(RoundedCornerShape(4.dp)),
                                    color = DuoColors.FocusRing,
                                    trackColor = DuoColors.BorderSubtle,
                                )
                            }
                        }
                    }
                }
            }
        }

        // German News Live Shelf
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                SectionHeader(title = "德國新聞直播", subtitle = "一鍵直連，免設定")
                TvFocusableButton(
                    text = "全部頻道",
                    horizontalPadding = 12.dp,
                    heightPadding = 6.dp,
                    fontSize = 12.sp,
                    onClick = onOpenIptv,
                )
            }
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(BuiltInIptvCatalog.germanNewsChannels.take(6), key = { it.id }) { ch ->
                    TvFocusableCard(
                        onClick = { onPlayIptvChannel(ch) },
                        modifier = Modifier.width(236.dp),
                        contentPadding = PaddingValues(14.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                BadgeChip(
                                    "LIVE",
                                    DuoColors.Success.copy(alpha = 0.22f),
                                    DuoColors.Success,
                                )
                                Text(ch.group, color = DuoColors.TextSecondary, fontSize = 11.sp)
                            }
                            Text(
                                ch.name,
                                color = DuoColors.TextPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }

        // Quick Start
        item {
            SectionHeader(title = "快速測試", subtitle = "內建示範影片與繁中字幕")
            Spacer(Modifier.height(10.dp))
            TvFocusableCard(
                onClick = onPlayDemo,
                modifier = Modifier.width(if (isTvWide) 320.dp else 260.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(DuoColors.Accent.copy(alpha = 0.28f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(30.dp))
                    }
                    Column {
                        Text("DuoPlayer 示範影片", color = DuoColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Text("含繁中字幕 · 可測滿版與遙控器", color = DuoColors.TextSecondary, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun SectionHeader(title: String, subtitle: String? = null) {
    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = title,
            color = DuoColors.TextPrimary,
            fontSize = 20.sp,
            fontWeight = FontWeight.ExtraBold,
        )
        if (!subtitle.isNullOrBlank()) {
            Text(
                text = subtitle,
                color = DuoColors.TextSecondary,
                fontSize = 13.sp,
                modifier = Modifier.padding(bottom = 2.dp),
            )
        }
    }
}
