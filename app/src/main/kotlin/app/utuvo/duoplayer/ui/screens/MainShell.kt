package app.utuvo.duoplayer.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.utuvo.duoplayer.R
import app.utuvo.duoplayer.ui.components.TvRowItem
import app.utuvo.duoplayer.ui.theme.DuoColors

enum class AppDestination(val label: String, val icon: ImageVector) {
    HOME("首頁", Icons.Rounded.Home),
    NETWORK("網路", Icons.Rounded.Storage),
    LOCAL("本機", Icons.Rounded.Folder),
    IPTV("頻道", Icons.Rounded.LiveTv),
    SETTINGS("設定", Icons.Rounded.Settings),
}

@Composable
fun MainShell(
    selectedTab: AppDestination,
    onSelectTab: (AppDestination) -> Unit,
    onOpenQrSetup: () -> Unit,
    content: @Composable (isTvWide: Boolean) -> Unit,
) {
    val bgBrush = Brush.verticalGradient(
        listOf(DuoColors.CanvasDeep, DuoColors.Canvas, Color(0xFF07142E)),
    )
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(bgBrush),
    ) {
        val isTvWide = maxWidth >= 840.dp && maxHeight >= 480.dp
        if (isTvWide) {
            // 10-foot Google TV layout with left navigation rail and overscan-safe margins
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 28.dp, vertical = 20.dp),
            ) {
                Column(
                    modifier = Modifier
                        .width(216.dp)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(20.dp))
                        .background(DuoColors.RailBg.copy(alpha = 0.92f))
                        .padding(horizontal = 14.dp, vertical = 20.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                    ) {
                        Image(
                            painter = painterResource(id = R.mipmap.ic_launcher),
                            contentDescription = "DuoPlayer",
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp)),
                        )
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                        text = "DuoPlayer",
                        color = DuoColors.TextPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                            Text(
                                text = "Google TV",
                                color = DuoColors.FocusGlow,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }

                    Spacer(Modifier.height(22.dp))

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (tab in AppDestination.entries) {
                            val active = tab == selectedTab
                            TvRowItem(
                                onClick = { onSelectTab(tab) },
                                isActive = active,
                                modifier = Modifier.fillMaxWidth(),
                            ) { focused ->
                                Icon(
                                    imageVector = tab.icon,
                                    contentDescription = tab.label,
                                    tint = if (active || focused) DuoColors.TextPrimary else DuoColors.TextSecondary,
                                    modifier = Modifier.size(22.dp),
                                )
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    text = tab.label,
                                    color = if (active || focused) DuoColors.TextPrimary else DuoColors.TextSecondary,
                                    fontSize = 15.sp,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                )
                            }
                        }
                    }

                    Spacer(Modifier.weight(1f))

                    TvRowItem(
                        onClick = onOpenQrSetup,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(DuoColors.Accent.copy(alpha = 0.18f)),
                    ) { focused ->
                        Icon(
                            imageVector = Icons.Rounded.QrCode2,
                            contentDescription = null,
                            tint = if (focused) Color.White else DuoColors.FocusGlow,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "手機掃碼新增",
                                color = DuoColors.TextPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "免遙控器打字",
                                color = DuoColors.FocusGlow.copy(alpha = 0.85f),
                                fontSize = 10.sp,
                            )
                        }
                    }
                }

                Spacer(Modifier.width(24.dp))

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(end = 12.dp, top = 4.dp, bottom = 4.dp),
                ) {
                    content(true)
                }
            }
        } else {
            // Adaptive phone / tablet / foldable layout
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing),
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    content(false)
                }
                NavigationBar(
                    containerColor = DuoColors.RailBg,
                    contentColor = DuoColors.TextPrimary,
                ) {
                    for (tab in AppDestination.entries) {
                        NavigationBarItem(
                            selected = tab == selectedTab,
                            onClick = { onSelectTab(tab) },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label, fontSize = 11.sp) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = DuoColors.TextPrimary,
                                selectedTextColor = DuoColors.FocusGlow,
                                indicatorColor = DuoColors.Accent,
                                unselectedIconColor = DuoColors.TextSecondary,
                                unselectedTextColor = DuoColors.TextSecondary,
                            ),
                        )
                    }
                }
            }
        }
    }
}
