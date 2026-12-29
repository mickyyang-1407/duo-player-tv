package app.utuvo.duoplayer.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.utuvo.duoplayer.BuildConfig
import app.utuvo.duoplayer.core.AspectMode
import app.utuvo.duoplayer.core.PlayerSettings
import app.utuvo.duoplayer.ui.components.BadgeChip
import app.utuvo.duoplayer.ui.components.TvFocusableButton
import app.utuvo.duoplayer.ui.components.TvFocusableCard
import app.utuvo.duoplayer.ui.theme.DuoColors

@Composable
fun SettingsScreen(
    settings: PlayerSettings,
    onUpdateSettings: (PlayerSettings) -> Unit,
    onClearHistory: () -> Unit,
) {
    var showPrivacy by remember { mutableStateOf(false) }
    var historyClearedToast by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 28.dp),
    ) {
        item {
            SectionHeader("設定", "播放引擎、畫質比例與隱私資訊")
        }

        // Default Aspect Mode
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(DuoColors.Surface)
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("預設畫面比例", color = DuoColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text("可在播放中按畫面按鈕隨時切換", color = DuoColors.TextSecondary, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    for (mode in AspectMode.entries) {
                        val active = settings.defaultAspectMode == mode
                        TvFocusableButton(
                            text = mode.labelZh,
                            isPrimary = active,
                            heightPadding = 9.dp,
                            onClick = { onUpdateSettings(settings.copy(defaultAspectMode = mode)) },
                        )
                    }
                }
            }
        }

        // Network Caching
        item {
            val cacheOptions = listOf(
                300 to "300ms 極速",
                500 to "500ms 區網",
                1200 to "1.2s 一般",
                3000 to "3.0s 外網",
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(DuoColors.Surface)
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("網路串流緩衝", color = DuoColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text("家裡區網建議 300ms 或 500ms 起播最快；透過 Tailscale 看外網高碼率影片可切 3.0s", color = DuoColors.TextSecondary, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    for ((ms, label) in cacheOptions) {
                        TvFocusableButton(
                            text = label,
                            isPrimary = settings.networkCachingMs == ms,
                            heightPadding = 9.dp,
                            onClick = { onUpdateSettings(settings.copy(networkCachingMs = ms)) },
                        )
                    }
                }
            }
        }

        // Hardware decode & auto play next — compact 2-column row so both sit fully inside 1080p viewport
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TvFocusableCard(
                    onClick = { onUpdateSettings(settings.copy(hardwareDecoding = !settings.hardwareDecoding)) },
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("硬體解碼", color = DuoColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            Text("4K HEVC 更流暢省電", color = DuoColors.TextSecondary, fontSize = 12.sp)
                        }
                        Switch(
                            checked = settings.hardwareDecoding,
                            onCheckedChange = null,
                            colors = SwitchDefaults.colors(checkedTrackColor = DuoColors.Accent),
                        )
                    }
                }

                TvFocusableCard(
                    onClick = { onUpdateSettings(settings.copy(autoPlayNext = !settings.autoPlayNext)) },
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("自動連播下一部", color = DuoColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            Text("同資料夾播完接下一集", color = DuoColors.TextSecondary, fontSize = 12.sp)
                        }
                        Switch(
                            checked = settings.autoPlayNext,
                            onCheckedChange = null,
                            colors = SwitchDefaults.colors(checkedTrackColor = DuoColors.Accent),
                        )
                    }
                }
            }
        }

        // Privacy & Clear History
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TvFocusableButton(
                    text = if (historyClearedToast) "已清除觀看紀錄" else "清除觀看紀錄",
                    onClick = {
                        onClearHistory()
                        historyClearedToast = true
                    },
                )
                TvFocusableButton(
                    text = "隱私權政策與開源授權",
                    onClick = { showPrivacy = true },
                )
            }
        }

        // Version Footer
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BadgeChip("DuoPlayer v${BuildConfig.VERSION_NAME}")
                Text("核心引擎：LibVLC 3.7.8 (LGPL-2.1+)", color = DuoColors.TextSecondary, fontSize = 12.sp)
            }
        }
    }

    if (showPrivacy) {
        AlertDialog(
            onDismissRequest = { showPrivacy = false },
            containerColor = DuoColors.SurfaceCard,
            title = { Text("隱私權政策與開源授權", color = DuoColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("• 本 App 不追蹤使用者、不收集個人資料、不含廣告，也不連向任何開發者伺服器。", color = DuoColors.TextPrimary, fontSize = 13.sp)
                    Text("• 伺服器帳號與密碼僅加密儲存在這台電視的 Android 系統鑰匙圈，不會寫入紀錄檔或外部備份。", color = DuoColors.TextPrimary, fontSize = 13.sp)
                    Text("• 手機掃碼設定只在您開啟該視窗時於區域網路短暫啟動，並受 4 位數驗證碼保護，關閉即停止。", color = DuoColors.TextPrimary, fontSize = 13.sp)
                    Spacer(Modifier.height(4.dp))
                    Text("• 播放核心使用 LibVLC（LGPL-2.1+），二維碼使用 ZXing（Apache-2.0）。", color = DuoColors.TextSecondary, fontSize = 12.sp)
                }
            },
            confirmButton = {
                TvFocusableButton(text = "了解", isPrimary = true, onClick = { showPrivacy = false })
            },
        )
    }
}
