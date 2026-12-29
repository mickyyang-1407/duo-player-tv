package app.utuvo.duoplayer.ui.screens

import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import app.utuvo.duoplayer.core.EqPreset
import app.utuvo.duoplayer.core.FastSpeeds
import app.utuvo.duoplayer.core.HostUtils
import app.utuvo.duoplayer.player.PlayerController
import app.utuvo.duoplayer.ui.components.BadgeChip
import app.utuvo.duoplayer.ui.components.TvFocusableButton
import app.utuvo.duoplayer.ui.components.TvFocusableCard
import app.utuvo.duoplayer.ui.theme.DuoColors
import kotlinx.coroutines.delay
import org.videolan.libvlc.util.VLCVideoLayout

private enum class PlayerDrawerTab { SUBTITLES, AUDIO_EQ, SPEED_AB, INFO }

@Composable
fun PlayerScreen(
    controller: PlayerController,
    hasPrev: Boolean,
    hasNext: Boolean,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onExit: (Long, Long) -> Unit,
) {
    val ui by controller.state.collectAsState()
    var hudVisible by remember { mutableStateOf(true) }
    var activeDrawer by remember { mutableStateOf<PlayerDrawerTab?>(null) }
    var seekFeedback by remember { mutableStateOf<String?>(null) }
    var interactionTick by remember { mutableStateOf(0) }
    val rootFocus = remember { FocusRequester() }
    val playPauseFocus = remember { FocusRequester() }

    // Auto-hide HUD after 5 seconds when playing and no drawer is open
    LaunchedEffect(hudVisible, ui.isPlaying, activeDrawer, interactionTick) {
        if (hudVisible && ui.isPlaying && activeDrawer == null) {
            delay(5_000L)
            hudVisible = false
        }
    }

    LaunchedEffect(seekFeedback) {
        if (seekFeedback != null) {
            delay(1_200L)
            seekFeedback = null
        }
    }

    LaunchedEffect(hudVisible, activeDrawer) {
        if (hudVisible && activeDrawer == null) {
            delay(80L)
            runCatching { playPauseFocus.requestFocus() }
        } else if (!hudVisible && activeDrawer == null) {
            runCatching { rootFocus.requestFocus() }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            controller.detachVideoLayout()
        }
    }

    BackHandler {
        when {
            activeDrawer != null -> activeDrawer = null
            hudVisible -> {
                hudVisible = false
                onExit(ui.positionMs, ui.durationMs)
            }
            else -> onExit(ui.positionMs, ui.durationMs)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(rootFocus)
            .focusable()
            .onPreviewKeyEvent { keyEvent ->
                val native = keyEvent.nativeKeyEvent
                if (native.action != KeyEvent.ACTION_DOWN) return@onPreviewKeyEvent false
                interactionTick++
                when (native.keyCode) {
                    KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_SPACE -> {
                        controller.togglePlayPause()
                        hudVisible = true
                        true
                    }
                    KeyEvent.KEYCODE_MEDIA_PLAY -> {
                        if (!ui.isPlaying) controller.togglePlayPause()
                        true
                    }
                    KeyEvent.KEYCODE_MEDIA_PAUSE -> {
                        if (ui.isPlaying) controller.togglePlayPause()
                        true
                    }
                    KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> {
                        val next = controller.cycleFastForward()
                        seekFeedback = if (next == 1f) "恢復 1x 播放" else "快轉 ${FastSpeeds.formatSpeed(next)}"
                        true
                    }
                    KeyEvent.KEYCODE_MEDIA_REWIND -> {
                        val next = controller.cycleFastRewind()
                        seekFeedback = if (next == 1f) "恢復 1x 播放" else "倒轉 ${FastSpeeds.formatSpeed(next)}"
                        true
                    }
                    KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> {
                        if (ui.trickSpeed >= 2f || ui.trickSpeed <= -2f) {
                            controller.resetToNormalSpeed()
                            seekFeedback = "恢復 1x 正常播放"
                            true
                        } else if (!hudVisible) {
                            // NEVER pause on first center press when HUD is hidden — only reveal HUD!
                            hudVisible = true
                            true
                        } else {
                            false
                        }
                    }
                    KeyEvent.KEYCODE_DPAD_LEFT -> {
                        if (!hudVisible && activeDrawer == null) {
                            controller.seekBy(-15_000L)
                            seekFeedback = "-15 秒"
                            true
                        } else {
                            false
                        }
                    }
                    KeyEvent.KEYCODE_DPAD_RIGHT -> {
                        if (!hudVisible && activeDrawer == null) {
                            controller.seekBy(15_000L)
                            seekFeedback = "+15 秒"
                            true
                        } else {
                            false
                        }
                    }
                    KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN -> {
                        if (!hudVisible) {
                            hudVisible = true
                            true
                        } else {
                            false
                        }
                    }
                    else -> false
                }
            }
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = {
                        // Single tap ONLY toggles HUD — never pauses playback!
                        interactionTick++
                        if (activeDrawer != null) activeDrawer = null
                        else hudVisible = !hudVisible
                    },
                )
            },
    ) {
        // Edge-to-edge LibVLC video surface
        AndroidView(
            factory = { ctx ->
                VLCVideoLayout(ctx).also { layout ->
                    layout.keepScreenOn = true
                    controller.attachVideoLayout(layout)
                }
            },
            update = { layout ->
                controller.attachVideoLayout(layout)
            },
            modifier = Modifier.fillMaxSize(),
        )

        // Buffering indicator (live percentage pill so it reads cleanly over dark frames)
        if (ui.isBuffering && ui.errorMessage == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.Black.copy(alpha = 0.72f))
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    CircularProgressIndicator(
                        color = DuoColors.FocusGlow,
                        strokeWidth = 3.dp,
                        modifier = Modifier.size(22.dp),
                    )
                    Text(
                        text = if (ui.bufferingPercent in 1..99) "緩衝中 ${ui.bufferingPercent}%" else "載入串流中…",
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        // Top-center trick-play banner during 2x-32x fast-forward or rewind
        if (ui.trickSpeed >= 2f || ui.trickSpeed <= -2f) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 28.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(DuoColors.Accent.copy(alpha = 0.92f))
                    .padding(horizontal = 22.dp, vertical = 10.dp),
            ) {
                val label = if (ui.trickSpeed > 0f) "快轉 ${FastSpeeds.formatSpeed(ui.trickSpeed)}" else "倒轉 ${FastSpeeds.formatSpeed(ui.trickSpeed)}"
                Text("$label · 按 OK 恢復正常播放", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
            }
        }

        // Error overlay
        ui.errorMessage?.let { err ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.72f)),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth(0.6f)
                        .clip(RoundedCornerShape(18.dp))
                        .background(DuoColors.SurfaceCard)
                        .padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("無法播放", color = DuoColors.Danger, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text(err, color = DuoColors.TextPrimary, fontSize = 14.sp)
                    TvFocusableButton(text = "返回", isPrimary = true, onClick = { onExit(ui.positionMs, ui.durationMs) })
                }
            }
        }

        // Floating seek badge
        AnimatedVisibility(
            visible = seekFeedback != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center),
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.Black.copy(alpha = 0.72f))
                    .padding(horizontal = 24.dp, vertical = 14.dp),
            ) {
                Text(seekFeedback.orEmpty(), color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
            }
        }

        // Translucent Top + Bottom Overscan-Safe HUD
        AnimatedVisibility(
            visible = hudVisible && activeDrawer == null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Top Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.85f), Color.Transparent)),
                        )
                        .padding(horizontal = 40.dp, vertical = 26.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    TvFocusableButton(
                        text = "返回",
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        horizontalPadding = 14.dp,
                        heightPadding = 8.dp,
                        onClick = { onExit(ui.positionMs, ui.durationMs) },
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = ui.title,
                            color = Color.White,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (ui.videoInfoText.isNotBlank()) {
                            Text(ui.videoInfoText, color = DuoColors.FocusGlow, fontSize = 12.sp)
                        }
                    }
                }

                // Bottom Dock
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.90f))),
                        )
                        .padding(horizontal = 40.dp, vertical = 26.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // Progress bar + timestamps (no stop indicator dot at end!)
                    val progress = if (ui.durationMs > 0L) (ui.positionMs.toFloat() / ui.durationMs.toFloat()).coerceIn(0f, 1f) else 0f
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = DuoColors.FocusRing,
                            trackColor = Color.White.copy(alpha = 0.25f),
                            drawStopIndicator = {},
                            gapSize = 0.dp,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(HostUtils.formatDuration(ui.positionMs), color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            if (ui.abStartMs != null) {
                                Text(
                                    "A-B: ${HostUtils.formatDuration(ui.abStartMs!!)} → ${ui.abEndMs?.let(HostUtils::formatDuration) ?: "設定中"}",
                                    color = DuoColors.Warning,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Text(HostUtils.formatDuration(ui.durationMs), color = Color(0xFFCBD5E1), fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        }
                    }

                    // Primary transport + tool pills
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (hasPrev) {
                                TvFocusableButton(text = "上一部", icon = Icons.Rounded.SkipPrevious, horizontalPadding = 10.dp, heightPadding = 9.dp, fontSize = 12.sp, onClick = onPrev)
                            }
                            TvFocusableButton(
                                text = if (ui.trickSpeed <= -2f) "倒轉 ${FastSpeeds.formatSpeed(ui.trickSpeed)}" else "倒轉",
                                icon = Icons.Rounded.FastRewind,
                                isPrimary = ui.trickSpeed <= -2f,
                                horizontalPadding = 11.dp,
                                heightPadding = 9.dp,
                                fontSize = 12.sp,
                                onClick = {
                                    val next = controller.cycleFastRewind()
                                    seekFeedback = if (next == 1f) "恢復 1x" else "倒轉 ${FastSpeeds.formatSpeed(next)}"
                                    interactionTick++
                                },
                            )
                            TvFocusableButton(
                                text = "-15s",
                                icon = Icons.Rounded.Replay10,
                                horizontalPadding = 10.dp,
                                heightPadding = 9.dp,
                                fontSize = 12.sp,
                                onClick = {
                                    controller.seekBy(-15_000L)
                                    interactionTick++
                                },
                            )
                            TvFocusableCard(
                                onClick = {
                                    controller.togglePlayPause()
                                    interactionTick++
                                },
                                modifier = Modifier.focusRequester(playPauseFocus),
                                shape = CircleShape,
                                containerColor = DuoColors.Accent,
                                focusedColor = DuoColors.AccentBright,
                                focusRingColor = Color.White,
                                contentPadding = PaddingValues(13.dp),
                                focusScale = 1.1f,
                            ) {
                                Icon(
                                    imageVector = if (ui.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = if (ui.isPlaying) "暫停" else "播放",
                                    tint = Color.White,
                                    modifier = Modifier.size(28.dp),
                                )
                            }
                            TvFocusableButton(
                                text = "+15s",
                                icon = Icons.Rounded.Forward10,
                                horizontalPadding = 10.dp,
                                heightPadding = 9.dp,
                                fontSize = 12.sp,
                                onClick = {
                                    controller.seekBy(15_000L)
                                    interactionTick++
                                },
                            )
                            TvFocusableButton(
                                text = if (ui.trickSpeed >= 2f) "快轉 ${FastSpeeds.formatSpeed(ui.trickSpeed)}" else "快轉",
                                icon = Icons.Rounded.FastForward,
                                isPrimary = ui.trickSpeed >= 2f,
                                horizontalPadding = 11.dp,
                                heightPadding = 9.dp,
                                fontSize = 12.sp,
                                onClick = {
                                    val next = controller.cycleFastForward()
                                    seekFeedback = if (next == 1f) "恢復 1x" else "快轉 ${FastSpeeds.formatSpeed(next)}"
                                    interactionTick++
                                },
                            )
                            if (hasNext) {
                                TvFocusableButton(text = "下一部", icon = Icons.Rounded.SkipNext, horizontalPadding = 10.dp, heightPadding = 9.dp, fontSize = 12.sp, onClick = onNext)
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            TvFocusableButton(
                                text = ui.aspectMode.labelZh,
                                icon = Icons.Rounded.AspectRatio,
                                horizontalPadding = 10.dp,
                                heightPadding = 9.dp,
                                fontSize = 12.sp,
                                onClick = {
                                    controller.cycleAspectMode()
                                    interactionTick++
                                },
                            )
                            TvFocusableButton(
                                text = "字幕",
                                icon = Icons.Rounded.Subtitles,
                                horizontalPadding = 10.dp,
                                heightPadding = 9.dp,
                                fontSize = 12.sp,
                                onClick = { activeDrawer = PlayerDrawerTab.SUBTITLES },
                            )
                            TvFocusableButton(
                                text = "音軌/EQ",
                                icon = Icons.Rounded.Audiotrack,
                                horizontalPadding = 10.dp,
                                heightPadding = 9.dp,
                                fontSize = 12.sp,
                                onClick = { activeDrawer = PlayerDrawerTab.AUDIO_EQ },
                            )
                            TvFocusableButton(
                                text = FastSpeeds.formatSpeed(ui.trickSpeed),
                                icon = Icons.Rounded.Speed,
                                horizontalPadding = 10.dp,
                                heightPadding = 9.dp,
                                fontSize = 12.sp,
                                onClick = { activeDrawer = PlayerDrawerTab.SPEED_AB },
                            )
                            TvFocusableButton(
                                text = "資訊",
                                icon = Icons.Rounded.Info,
                                horizontalPadding = 10.dp,
                                heightPadding = 9.dp,
                                fontSize = 12.sp,
                                onClick = { activeDrawer = PlayerDrawerTab.INFO },
                            )
                        }
                    }
                }
            }
        }

        // Slide-over Tools Drawer
        AnimatedVisibility(
            visible = activeDrawer != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.CenterEnd),
        ) {
            activeDrawer?.let { tab ->
                Column(
                    modifier = Modifier
                        .width(380.dp)
                        .fillMaxHeight()
                        .background(DuoColors.Surface.copy(alpha = 0.96f))
                        .padding(horizontal = 22.dp, vertical = 26.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = when (tab) {
                                PlayerDrawerTab.SUBTITLES -> "字幕設定"
                                PlayerDrawerTab.AUDIO_EQ -> "音軌與等化器"
                                PlayerDrawerTab.SPEED_AB -> "播放速度與 A-B"
                                PlayerDrawerTab.INFO -> "串流資訊"
                            },
                            color = DuoColors.TextPrimary,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        TvFocusableButton(text = "關閉", horizontalPadding = 12.dp, heightPadding = 7.dp, onClick = { activeDrawer = null })
                    }

                    when (tab) {
                        PlayerDrawerTab.SUBTITLES -> {
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                                item {
                                    Text("字幕延遲：${ui.subtitleDelayMs} ms", color = DuoColors.TextSecondary, fontSize = 13.sp)
                                    Spacer(Modifier.height(6.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        TvFocusableButton(text = "-0.5 秒", onClick = { controller.setSubtitleDelayMs(ui.subtitleDelayMs - 500L) })
                                        TvFocusableButton(text = "歸零", onClick = { controller.setSubtitleDelayMs(0L) })
                                        TvFocusableButton(text = "+0.5 秒", onClick = { controller.setSubtitleDelayMs(ui.subtitleDelayMs + 500L) })
                                    }
                                    Spacer(Modifier.height(10.dp))
                                    Text("選擇字幕軌道", color = DuoColors.TextSecondary, fontSize = 13.sp)
                                }
                                if (ui.subtitleTracks.isEmpty()) {
                                    item { Text("目前影片沒有偵測到內嵌或同資料夾字幕", color = DuoColors.TextMuted, fontSize = 13.sp) }
                                } else {
                                    items(ui.subtitleTracks, key = { it.id }) { t ->
                                        TvFocusableButton(
                                            text = t.name,
                                            isPrimary = t.selected,
                                            modifier = Modifier.fillMaxWidth(),
                                            onClick = { controller.selectSubtitleTrack(t.id) },
                                        )
                                    }
                                }
                            }
                        }

                        PlayerDrawerTab.AUDIO_EQ -> {
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                                item {
                                    Text("音量增強：${ui.audioBoostPercent}%", color = DuoColors.TextSecondary, fontSize = 13.sp)
                                    Spacer(Modifier.height(6.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        for (pct in listOf(100, 125, 150, 200)) {
                                            TvFocusableButton(
                                                text = "$pct%",
                                                isPrimary = ui.audioBoostPercent == pct,
                                                horizontalPadding = 10.dp,
                                                onClick = { controller.applyAudioBoost(pct) },
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(10.dp))
                                    Text("10 段等化器預設", color = DuoColors.TextSecondary, fontSize = 13.sp)
                                }
                                items(EqPreset.presets.indices.toList()) { idx ->
                                    val p = EqPreset.presets[idx]
                                    TvFocusableButton(
                                        text = p.nameZh,
                                        isPrimary = ui.eqPresetIndex == idx,
                                        modifier = Modifier.fillMaxWidth(),
                                        onClick = { controller.applyEqPreset(idx) },
                                    )
                                }
                                item {
                                    Spacer(Modifier.height(8.dp))
                                    Text("音訊軌道", color = DuoColors.TextSecondary, fontSize = 13.sp)
                                }
                                items(ui.audioTracks, key = { it.id }) { t ->
                                    TvFocusableButton(
                                        text = t.name,
                                        isPrimary = t.selected,
                                        modifier = Modifier.fillMaxWidth(),
                                        onClick = { controller.selectAudioTrack(t.id) },
                                    )
                                }
                            }
                        }

                        PlayerDrawerTab.SPEED_AB -> {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("播放倍速（8x 以上自動靜音跳格快轉）", color = DuoColors.TextSecondary, fontSize = 12.sp)
                                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                    for (s in listOf(0.5f, 0.75f, 1.0f, 1.5f)) {
                                        TvFocusableButton(
                                            text = FastSpeeds.formatSpeed(s),
                                            isPrimary = ui.trickSpeed == s,
                                            horizontalPadding = 11.dp,
                                            heightPadding = 8.dp,
                                            fontSize = 13.sp,
                                            onClick = { controller.setSpeed(s) },
                                        )
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    for (s in listOf(2f, 4f, 8f, 16f, 32f)) {
                                        TvFocusableButton(
                                            text = FastSpeeds.formatSpeed(s),
                                            isPrimary = ui.trickSpeed == s,
                                            horizontalPadding = 9.dp,
                                            heightPadding = 8.dp,
                                            fontSize = 13.sp,
                                            onClick = { controller.setSpeed(s) },
                                        )
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                                Text("快速跳躍", color = DuoColors.TextSecondary, fontSize = 12.sp)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    for ((delta, lbl) in listOf(-300_000L to "-5分", -60_000L to "-1分", 60_000L to "+1分", 300_000L to "+5分", 600_000L to "+10分")) {
                                        TvFocusableButton(
                                            text = lbl,
                                            horizontalPadding = 8.dp,
                                            heightPadding = 7.dp,
                                            fontSize = 12.sp,
                                            onClick = { controller.seekBy(delta) },
                                        )
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                                Text("A-B 段落重複", color = DuoColors.TextSecondary, fontSize = 12.sp)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    TvFocusableButton(text = "設 A 點", horizontalPadding = 11.dp, heightPadding = 8.dp, fontSize = 12.sp, onClick = { controller.markAbStart() })
                                    TvFocusableButton(text = "設 B 點", horizontalPadding = 11.dp, heightPadding = 8.dp, fontSize = 12.sp, onClick = { controller.markAbEnd() })
                                    TvFocusableButton(text = "清除", horizontalPadding = 11.dp, heightPadding = 8.dp, fontSize = 12.sp, onClick = { controller.clearAb() })
                                }
                            }
                        }

                        PlayerDrawerTab.INFO -> {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("片名", color = DuoColors.TextSecondary, fontSize = 12.sp)
                                Text(ui.title, color = DuoColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                Spacer(Modifier.height(4.dp))
                                Text("影像規格", color = DuoColors.TextSecondary, fontSize = 12.sp)
                                Text(ui.videoInfoText.ifBlank { "等待解碼資訊…" }, color = DuoColors.FocusGlow, fontSize = 14.sp)
                                Spacer(Modifier.height(4.dp))
                                Text("畫面比例", color = DuoColors.TextSecondary, fontSize = 12.sp)
                                Text(ui.aspectMode.labelZh, color = DuoColors.TextPrimary, fontSize = 14.sp)
                                Spacer(Modifier.height(4.dp))
                                Text("來源（已隱藏密碼）", color = DuoColors.TextSecondary, fontSize = 12.sp)
                                Text(HostUtils.redactSensitiveLog(ui.uri), color = DuoColors.TextMuted, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}
