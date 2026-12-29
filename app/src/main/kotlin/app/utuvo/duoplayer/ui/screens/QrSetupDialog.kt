package app.utuvo.duoplayer.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.utuvo.duoplayer.ui.components.BadgeChip
import app.utuvo.duoplayer.ui.components.TvFocusableButton
import app.utuvo.duoplayer.ui.theme.DuoColors

@Composable
fun QrSetupDialog(
    qrBitmap: Bitmap?,
    primaryUrl: String,
    allUrls: List<String>,
    pin: String,
    statusMessage: String?,
    onDismiss: () -> Unit,
) {
    val closeFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        runCatching { closeFocus.requestFocus() }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.Black.copy(alpha = 0.72f))
                .padding(horizontal = 60.dp, vertical = 40.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(DuoColors.SurfaceCard)
                    .border(2.dp, DuoColors.FocusRing.copy(alpha = 0.65f), RoundedCornerShape(24.dp))
                    .padding(28.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(28.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // High-contrast QR Code panel scannable from 3 meters away
                    Box(
                        modifier = Modifier
                            .size(236.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color.White)
                            .padding(14.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (qrBitmap != null) {
                            Image(
                                bitmap = qrBitmap.asImageBitmap(),
                                contentDescription = "手機掃碼新增 QR Code",
                                modifier = Modifier.size(208.dp),
                            )
                        } else {
                            Text("無法產生 QR 碼", color = Color.Black, fontSize = 14.sp)
                        }
                    }

                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            BadgeChip("手機掃碼新增", DuoColors.Accent, Color.White)
                            Text("關閉視窗即自動停止服務", color = Color(0xFFCBD5E1), fontSize = 12.sp)
                        }
                        Text(
                            text = "用手機掃碼新增伺服器",
                            color = DuoColors.TextPrimary,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Text(
                            text = "手機連上同一個 Wi-Fi（或 Tailscale），打開相機掃描左側 QR 碼，即可輸入 Mac、NAS、WebDAV、IPTV 或推播影片網址。",
                            color = Color(0xFFCBD5E1),
                            fontSize = 13.sp,
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(DuoColors.CanvasDeep)
                                    .border(1.dp, DuoColors.FocusRing.copy(alpha = 0.65f), RoundedCornerShape(12.dp))
                                    .padding(horizontal = 18.dp, vertical = 10.dp),
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("驗證碼", color = Color(0xFFCBD5E1), fontSize = 11.sp)
                                    Text(
                                        text = pin,
                                        color = DuoColors.FocusGlow,
                                        fontSize = 30.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontFamily = FontFamily.Monospace,
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("或手動在手機瀏覽器打開", color = Color(0xFFCBD5E1), fontSize = 11.sp)
                                Text(
                                    text = primaryUrl,
                                    color = DuoColors.TextPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFamily = FontFamily.Monospace,
                                )
                                if (allUrls.size > 1) {
                                    Text(
                                        text = "備用位址：${allUrls.drop(1).joinToString("  ")}",
                                        color = Color(0xFFCBD5E1),
                                        fontSize = 12.sp,
                                        fontFamily = FontFamily.Monospace,
                                    )
                                }
                            }
                        }

                        if (!statusMessage.isNullOrBlank()) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(DuoColors.Success.copy(alpha = 0.22f))
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                            ) {
                                Text(statusMessage, color = DuoColors.Success, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            }
                        } else {
                            Text("等待手機送出資料…", color = DuoColors.FocusGlow, fontSize = 13.sp)
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TvFocusableButton(
                        text = "關閉",
                        isPrimary = true,
                        modifier = Modifier.focusRequester(closeFocus),
                        onClick = onDismiss,
                    )
                }
            }
        }
    }
}
