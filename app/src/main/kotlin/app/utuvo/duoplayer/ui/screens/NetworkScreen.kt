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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import app.utuvo.duoplayer.core.DiscoveredHost
import app.utuvo.duoplayer.core.HostUtils
import app.utuvo.duoplayer.core.ServerProfile
import app.utuvo.duoplayer.core.ServerProtocol
import app.utuvo.duoplayer.ui.components.BadgeChip
import app.utuvo.duoplayer.ui.components.TvFocusableButton
import app.utuvo.duoplayer.ui.components.TvFocusableCard
import app.utuvo.duoplayer.ui.theme.DuoColors
import java.util.UUID

@Composable
fun NetworkScreen(
    isTvWide: Boolean,
    servers: List<ServerProfile>,
    discoveredHosts: List<DiscoveredHost>,
    isScanning: Boolean,
    hasPassword: (String) -> Boolean,
    onRescanLan: () -> Unit,
    onOpenQrSetup: () -> Unit,
    onOpenServer: (ServerProfile) -> Unit,
    onSaveServer: (ServerProfile, String?) -> Unit,
    onDeleteServer: (String) -> Unit,
    onPlayUrl: (String, String) -> Unit,
) {
    var editingServer by remember { mutableStateOf<ServerProfile?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }
    var quickUrl by remember { mutableStateOf("") }
    var showUrlDialog by remember { mutableStateOf(false) }
    var draftUrl by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(18.dp),
        contentPadding = PaddingValues(bottom = 28.dp),
    ) {
        // Hero CTA: Phone QR Setup
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color(0xFF0E2F7A), Color(0xFF1D4ED8), Color(0xFF0B1C40)),
                        ),
                    )
                    .padding(horizontal = 22.dp, vertical = 18.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "用手機掃碼輸入，免遙控器打字",
                            color = Color.White,
                            fontSize = if (isTvWide) 20.sp else 16.sp,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Text(
                            text = "新增 Mac、NAS 或 Tailscale 100.x 位址，密碼加密存於電視鑰匙圈",
                            color = Color(0xFFDBEAFE),
                            fontSize = 12.sp,
                            maxLines = 2,
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                    TvFocusableButton(
                        text = "手機掃碼新增",
                        icon = Icons.Rounded.QrCode2,
                        isPrimary = true,
                        onClick = onOpenQrSetup,
                    )
                }
            }
        }

        // Actions Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                SectionHeader("我的伺服器", "${servers.size} 台")
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TvFocusableButton(
                        text = "手動新增",
                        icon = Icons.Rounded.Add,
                        onClick = {
                            editingServer = null
                            showAddDialog = true
                        },
                    )
                    TvFocusableButton(
                        text = if (isScanning) "搜尋中…" else "重新搜尋區網",
                        icon = Icons.Rounded.Refresh,
                        onClick = onRescanLan,
                    )
                }
            }
        }

        if (servers.isEmpty()) {
            item {
                Text(
                    text = "尚未加入伺服器。按上方「手機掃碼新增」用手機填寫最省事，或直接點下面自動搜尋到的區網裝置。",
                    color = DuoColors.TextSecondary,
                    fontSize = 14.sp,
                )
            }
        } else {
            items(servers, key = { it.id }) { srv ->
                TvFocusableCard(onClick = { onOpenServer(srv) }, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(DuoColors.Accent.copy(alpha = 0.28f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.FolderOpen, contentDescription = null, tint = DuoColors.FocusGlow, modifier = Modifier.size(24.dp))
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(srv.name, color = DuoColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                BadgeChip(srv.protocol.name)
                                if (srv.host.startsWith("100.")) {
                                    BadgeChip("Tailscale", DuoColors.Success.copy(alpha = 0.22f), DuoColors.Success)
                                }
                                if (hasPassword(srv.id)) {
                                    BadgeChip("已存鑰匙圈", DuoColors.Surface, DuoColors.TextSecondary)
                                }
                            }
                            Text(
                                text = buildString {
                                    append("${srv.host}:${srv.port}")
                                    if (srv.path.isNotBlank()) append("/${srv.path}")
                                    if (srv.username.isNotBlank()) append(" · ${srv.username}")
                                },
                                color = DuoColors.TextSecondary,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        TvFocusableButton(
                            text = "編輯",
                            icon = Icons.Rounded.Edit,
                            horizontalPadding = 12.dp,
                            heightPadding = 8.dp,
                            fontSize = 13.sp,
                            onClick = {
                                editingServer = srv
                                showAddDialog = true
                            },
                        )
                        TvFocusableButton(
                            text = "刪除",
                            icon = Icons.Rounded.Delete,
                            horizontalPadding = 12.dp,
                            heightPadding = 8.dp,
                            fontSize = 13.sp,
                            onClick = { onDeleteServer(srv.id) },
                        )
                    }
                }
            }
        }

        // LAN Auto-Discovery
        item {
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader("區網自動搜尋", "mDNS / Bonjour")
                if (isScanning) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), color = DuoColors.FocusRing, strokeWidth = 2.dp)
                }
            }
        }

        if (discoveredHosts.isEmpty()) {
            item {
                Text(
                    text = "目前沒有偵測到區網共享裝置。若是透過 Tailscale 跨網連線，請直接用 QR 碼新增 100.x IP 位址。",
                    color = DuoColors.TextSecondary,
                    fontSize = 13.sp,
                )
            }
        } else {
            items(discoveredHosts, key = { it.id }) { host ->
                TvFocusableCard(
                    onClick = {
                        editingServer = ServerProfile(
                            id = UUID.randomUUID().toString(),
                            name = host.name,
                            protocol = host.protocol,
                            host = host.host,
                            port = host.port,
                        )
                        showAddDialog = true
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Icon(Icons.Rounded.Dns, contentDescription = null, tint = DuoColors.Success, modifier = Modifier.size(24.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(host.name, color = DuoColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            Text("${host.protocol.name} · ${host.host}:${host.port}", color = DuoColors.TextSecondary, fontSize = 12.sp)
                        }
                        BadgeChip(if (isTvWide) "按 OK 加入" else "加入")
                    }
                }
            }
        }

        // Direct URL Play (Enter-to-edit so D-pad scrolling never auto-opens the TV keyboard)
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(DuoColors.Surface)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("網址直連播放", color = DuoColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    TvFocusableCard(
                        onClick = {
                            draftUrl = quickUrl
                            showUrlDialog = true
                        },
                        modifier = Modifier.weight(1f),
                        containerColor = DuoColors.CanvasDeep,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 13.dp),
                        focusScale = 1.015f,
                    ) {
                        Text(
                            text = if (quickUrl.isNotBlank()) quickUrl else "按 OK 輸入影片網址（http / https / rtsp / m3u8 / smb）",
                            color = if (quickUrl.isNotBlank()) DuoColors.TextPrimary else DuoColors.TextMuted,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    TvFocusableButton(
                        text = "播放",
                        icon = Icons.Rounded.PlayArrow,
                        isPrimary = true,
                        onClick = {
                            val u = quickUrl.trim()
                            if (u.isNotEmpty()) {
                                onPlayUrl(u, HostUtils.extractTitleFromUri(u))
                            } else {
                                draftUrl = quickUrl
                                showUrlDialog = true
                            }
                        },
                    )
                }
            }
        }
    }

    if (showUrlDialog) {
        val urlFocus = remember { FocusRequester() }
        val keyboard = LocalSoftwareKeyboardController.current
        LaunchedEffect(Unit) {
            delay(120L)
            runCatching { urlFocus.requestFocus() }
            keyboard?.show()
        }
        AlertDialog(
            onDismissRequest = {
                keyboard?.hide()
                showUrlDialog = false
            },
            containerColor = DuoColors.SurfaceCard,
            title = { Text("網址直連播放", color = DuoColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = draftUrl,
                    onValueChange = { draftUrl = it },
                    placeholder = { Text("http / https / rtsp / m3u8 / smb", color = DuoColors.TextMuted) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(
                        onGo = {
                            val u = draftUrl.trim()
                            quickUrl = u
                            keyboard?.hide()
                            showUrlDialog = false
                            if (u.isNotEmpty()) onPlayUrl(u, HostUtils.extractTitleFromUri(u))
                        },
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(urlFocus),
                    colors = darkFieldColors(),
                )
            },
            confirmButton = {
                TvFocusableButton(
                    text = "立即播放",
                    isPrimary = true,
                    onClick = {
                        val u = draftUrl.trim()
                        quickUrl = u
                        keyboard?.hide()
                        showUrlDialog = false
                        if (u.isNotEmpty()) onPlayUrl(u, HostUtils.extractTitleFromUri(u))
                    },
                )
            },
            dismissButton = {
                TvFocusableButton(
                    text = "取消",
                    onClick = {
                        keyboard?.hide()
                        showUrlDialog = false
                    },
                )
            },
        )
    }

    if (showAddDialog) {
        ServerEditDialog(
            initial = editingServer,
            onDismiss = { showAddDialog = false },
            onSave = { profile, pwd ->
                onSaveServer(profile, pwd)
                showAddDialog = false
            },
        )
    }
}

@Composable
private fun ServerEditDialog(
    initial: ServerProfile?,
    onDismiss: () -> Unit,
    onSave: (ServerProfile, String?) -> Unit,
) {
    var name by remember(initial) { mutableStateOf(initial?.name.orEmpty()) }
    var protocol by remember(initial) { mutableStateOf(initial?.protocol ?: ServerProtocol.SMB) }
    var host by remember(initial) { mutableStateOf(initial?.host.orEmpty()) }
    var port by remember(initial) { mutableStateOf((initial?.port ?: protocol.defaultPort).toString()) }
    var path by remember(initial) { mutableStateOf(initial?.path.orEmpty()) }
    var username by remember(initial) { mutableStateOf(initial?.username.orEmpty()) }
    var password by remember(initial) { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DuoColors.SurfaceCard,
        title = {
            Text(
                if (initial == null || initial.username.isBlank() && initial.lastUsedEpochMs == 0L) "新增伺服器" else "編輯伺服器",
                color = DuoColors.TextPrimary,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (p in listOf(ServerProtocol.SMB, ServerProtocol.SFTP, ServerProtocol.WEBDAV, ServerProtocol.FTP)) {
                        TvFocusableButton(
                            text = p.name,
                            isPrimary = protocol == p,
                            horizontalPadding = 10.dp,
                            heightPadding = 6.dp,
                            fontSize = 12.sp,
                            onClick = {
                                protocol = p
                                port = p.defaultPort.toString()
                            },
                        )
                    }
                }
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("名稱") }, singleLine = true, colors = darkFieldColors(), modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = host, onValueChange = { host = it }, label = { Text("IP 或主機名稱") }, singleLine = true, colors = darkFieldColors(), modifier = Modifier.weight(1f))
                    OutlinedTextField(value = port, onValueChange = { port = it }, label = { Text("連接埠") }, singleLine = true, colors = darkFieldColors(), modifier = Modifier.width(96.dp))
                }
                OutlinedTextField(value = path, onValueChange = { path = it }, label = { Text("路徑（選填）") }, singleLine = true, colors = darkFieldColors(), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = username, onValueChange = { username = it }, label = { Text("帳號") }, singleLine = true, colors = darkFieldColors(), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("密碼（留空代表保留原密碼）") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    colors = darkFieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TvFocusableButton(
                text = "儲存",
                isPrimary = true,
                onClick = {
                    val cleanHost = HostUtils.normalizeHost(host)
                    if (cleanHost.isNotEmpty()) {
                        val profile = ServerProfile(
                            id = initial?.id ?: UUID.randomUUID().toString(),
                            name = name.trim().ifEmpty { cleanHost },
                            protocol = protocol,
                            host = cleanHost,
                            port = port.toIntOrNull()?.takeIf { it in 1..65535 } ?: protocol.defaultPort,
                            path = HostUtils.normalizeRelativePath(path),
                            username = username.trim(),
                            lastUsedEpochMs = System.currentTimeMillis(),
                        )
                        onSave(profile, password.ifEmpty { null })
                    }
                },
            )
        },
        dismissButton = {
            TvFocusableButton(text = "取消", onClick = onDismiss)
        },
    )
}

@Composable
private fun darkFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = DuoColors.TextPrimary,
    unfocusedTextColor = DuoColors.TextPrimary,
    focusedBorderColor = DuoColors.FocusRing,
    unfocusedBorderColor = DuoColors.BorderSubtle,
    focusedLabelColor = DuoColors.FocusGlow,
    unfocusedLabelColor = DuoColors.TextSecondary,
    cursorColor = DuoColors.FocusGlow,
    focusedContainerColor = DuoColors.CanvasDeep,
    unfocusedContainerColor = DuoColors.CanvasDeep,
)
