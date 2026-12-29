package app.utuvo.duoplayer.player

import android.content.Context
import android.net.Uri
import app.utuvo.duoplayer.core.AspectMode
import app.utuvo.duoplayer.core.EqPreset
import app.utuvo.duoplayer.core.FastSpeeds
import app.utuvo.duoplayer.core.HostUtils
import app.utuvo.duoplayer.core.PlayerSettings
import app.utuvo.duoplayer.core.ServerProfile
import app.utuvo.duoplayer.core.ServerProtocol
import app.utuvo.duoplayer.core.TrackOption
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.videolan.libvlc.Media
import org.videolan.libvlc.MediaPlayer
import org.videolan.libvlc.interfaces.IMedia
import org.videolan.libvlc.util.VLCVideoLayout

data class PlaybackUiState(
    val title: String = "",
    val uri: String = "",
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = true,
    val bufferingPercent: Int = 0,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val aspectMode: AspectMode = AspectMode.FIT,
    val speed: Float = 1.0f,
    val trickSpeed: Float = 1.0f,
    val audioBoostPercent: Int = 100,
    val eqPresetIndex: Int = 0,
    val subtitleDelayMs: Long = 0L,
    val audioDelayMs: Long = 0L,
    val abStartMs: Long? = null,
    val abEndMs: Long? = null,
    val audioTracks: List<TrackOption> = emptyList(),
    val subtitleTracks: List<TrackOption> = emptyList(),
    val videoInfoText: String = "",
    val errorMessage: String? = null,
    val ended: Boolean = false,
)

data class PlaybackRequest(
    val uri: String,
    val title: String,
    val serverProfile: ServerProfile? = null,
    val password: String? = null,
    val startPositionMs: Long = 0L,
    val siblingSubtitles: List<String> = emptyList(),
    val queue: List<PlaybackQueueItem> = emptyList(),
    val queueIndex: Int = 0,
)

data class PlaybackQueueItem(
    val uri: String,
    val title: String,
    val siblingSubtitles: List<String> = emptyList(),
)

class PlayerController(
    private val context: Context,
    initialSettings: PlayerSettings,
) {
    private var settings: PlayerSettings = initialSettings
    private var mediaPlayer: MediaPlayer? = null
    private var attachedLayout: VLCVideoLayout? = null
    private var pendingSeekMs: Long = 0L
    private var currentRequest: PlaybackRequest? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var trickPlayJob: Job? = null

    private val _state = MutableStateFlow(
        PlaybackUiState(
            aspectMode = initialSettings.defaultAspectMode,
            audioBoostPercent = initialSettings.audioBoostPercent,
            eqPresetIndex = initialSettings.eqPresetIndex,
        )
    )
    val state: StateFlow<PlaybackUiState> = _state.asStateFlow()

    fun attachVideoLayout(layout: VLCVideoLayout) {
        if (attachedLayout === layout && mediaPlayer != null) return
        attachedLayout?.let { runCatching { mediaPlayer?.detachViews() } }
        attachedLayout = layout
        val mp = ensurePlayer()
        mp.attachViews(layout, null, true, false)
        applyAspectMode(_state.value.aspectMode)
    }

    fun detachVideoLayout() {
        runCatching { mediaPlayer?.detachViews() }
        attachedLayout = null
    }

    private fun ensurePlayer(): MediaPlayer {
        mediaPlayer?.let { return it }
        val libVlc = VlcEngineHolder.get(
            context = context,
            cachingMs = settings.networkCachingMs,
            hwDecode = settings.hardwareDecoding,
        )
        return MediaPlayer(libVlc).also { mp ->
            mp.setEventListener { event ->
                when (event.type) {
                    MediaPlayer.Event.Opening -> {
                        _state.value = _state.value.copy(isBuffering = true, bufferingPercent = 0, errorMessage = null, ended = false)
                    }
                    MediaPlayer.Event.Buffering -> {
                        val pct = event.buffering.toInt().coerceIn(0, 100)
                        _state.value = _state.value.copy(isBuffering = event.buffering < 98f, bufferingPercent = pct)
                    }
                    MediaPlayer.Event.Playing -> {
                        _state.value = _state.value.copy(isPlaying = true, isBuffering = false, bufferingPercent = 100, errorMessage = null, ended = false)
                        if (pendingSeekMs > 2_000L) {
                            val target = pendingSeekMs
                            pendingSeekMs = 0L
                            mp.time = target
                        }
                        refreshTracks()
                        if (_state.value.trickSpeed in 0.5f..3.4f) {
                            applyAudioBoost(_state.value.audioBoostPercent)
                        }
                        applyEqPreset(_state.value.eqPresetIndex)
                    }
                    MediaPlayer.Event.Paused -> {
                        _state.value = _state.value.copy(isPlaying = false, isBuffering = false)
                    }
                    MediaPlayer.Event.TimeChanged -> {
                        val pos = event.timeChanged.coerceAtLeast(0L)
                        val dur = mp.length.coerceAtLeast(0L)
                        val a = _state.value.abStartMs
                        val b = _state.value.abEndMs
                        if (a != null && b != null && b > a && pos >= b) {
                            mp.time = a
                        }
                        _state.value = _state.value.copy(positionMs = pos, durationMs = dur, isBuffering = false)
                    }
                    MediaPlayer.Event.LengthChanged -> {
                        _state.value = _state.value.copy(durationMs = event.lengthChanged.coerceAtLeast(0L))
                    }
                    MediaPlayer.Event.EncounteredError -> {
                        val err = VlcEngineHolder.lastError
                            ?: "無法播放此串流，請檢查網路、帳號密碼或影片格式"
                        _state.value = _state.value.copy(isPlaying = false, isBuffering = false, errorMessage = err)
                    }
                    MediaPlayer.Event.EndReached -> {
                        _state.value = _state.value.copy(isPlaying = false, isBuffering = false, ended = true)
                    }
                    MediaPlayer.Event.ESAdded, MediaPlayer.Event.ESDeleted, MediaPlayer.Event.ESSelected -> {
                        refreshTracks()
                    }
                }
            }
            mediaPlayer = mp
        }
    }

    fun play(request: PlaybackRequest, newSettings: PlayerSettings = settings) {
        cancelTrickPlay()
        settings = newSettings
        currentRequest = request
        pendingSeekMs = request.startPositionMs
        val effectiveCacheMs = effectiveCachingFor(request.uri, settings.networkCachingMs)
        val mp = ensurePlayer()
        val libVlc = VlcEngineHolder.get(context, effectiveCacheMs, settings.hardwareDecoding)

        val profile = request.serverProfile
        if (profile != null) {
            val (domain, pureUser) = HostUtils.splitDomainUser(profile.username)
            VlcEngineHolder.prepareCredentials(
                username = if (domain != null) "$domain;$pureUser" else pureUser,
                password = request.password,
            )
        } else {
            VlcEngineHolder.clearCredentials()
        }

        val media = Media(libVlc, Uri.parse(request.uri))
        // Force hardware MediaCodec on 32-bit Google TV when enabled for smoother 1080p/4K decoding.
        media.setHWDecoderEnabled(settings.hardwareDecoding, settings.hardwareDecoding)
        media.addOption(":network-caching=${effectiveCacheMs.coerceIn(250, 8000)}")
        media.addOption(":file-caching=300")
        media.addOption(":live-caching=${effectiveCacheMs.coerceIn(300, 8000)}")
        media.addOption(":avcodec-fast")
        media.addOption(":avcodec-skiploopfilter=1")
        media.addOption(":drop-late-frames")
        media.addOption(":skip-frames")
        media.addOption(":clock-jitter=0")
        if (profile != null) {
            val (domain, pureUser) = HostUtils.splitDomainUser(profile.username)
            when (profile.protocol) {
                ServerProtocol.SMB -> {
                    if (!domain.isNullOrBlank()) media.addOption(":smb-domain=$domain")
                    if (pureUser.isNotBlank()) media.addOption(":smb-user=$pureUser")
                    if (!request.password.isNullOrEmpty()) media.addOption(":smb-pwd=${request.password}")
                }
                ServerProtocol.SFTP -> {
                    if (pureUser.isNotBlank()) media.addOption(":sftp-user=$pureUser")
                    if (!request.password.isNullOrEmpty()) media.addOption(":sftp-pwd=${request.password}")
                }
                ServerProtocol.FTP -> {
                    if (pureUser.isNotBlank()) media.addOption(":ftp-user=$pureUser")
                    if (!request.password.isNullOrEmpty()) media.addOption(":ftp-pwd=${request.password}")
                }
                else -> {}
            }
        }

        // Attach matching subtitle files when supplied.
        request.siblingSubtitles.firstOrNull()?.let { subUri ->
            media.addSlave(IMedia.Slave(IMedia.Slave.Type.Subtitle, 4, subUri))
        }

        _state.value = _state.value.copy(
            title = request.title,
            uri = request.uri,
            isBuffering = true,
            bufferingPercent = 0,
            positionMs = request.startPositionMs,
            durationMs = 0L,
            speed = 1.0f,
            trickSpeed = 1.0f,
            abStartMs = null,
            abEndMs = null,
            errorMessage = null,
            ended = false,
            aspectMode = settings.defaultAspectMode,
        )

        mp.rate = 1.0f
        mp.media = media
        media.release()
        applyAspectMode(_state.value.aspectMode)
        mp.play()
    }

    private fun effectiveCachingFor(uri: String, configuredMs: Int): Int {
        val lower = uri.lowercase()
        val isPrivateLan = lower.contains("://192.168.") || lower.contains("://10.") || lower.contains("://172.")
        return if (isPrivateLan && configuredMs == 1500) 500 else configuredMs.coerceIn(250, 8000)
    }

    fun togglePlayPause() {
        val mp = mediaPlayer ?: return
        if (_state.value.trickSpeed >= 8f || _state.value.trickSpeed <= -2f) {
            resetToNormalSpeed()
            return
        }
        if (mp.isPlaying) mp.pause() else mp.play()
    }

    fun pause() {
        cancelTrickPlay()
        runCatching {
            if (mediaPlayer?.isPlaying == true) mediaPlayer?.pause()
        }
    }

    fun seekBy(deltaMs: Long) {
        val mp = mediaPlayer ?: return
        val dur = mp.length.coerceAtLeast(0L)
        val current = mp.time.coerceAtLeast(0L)
        val target = if (dur > 0L) (current + deltaMs).coerceIn(0L, dur) else (current + deltaMs).coerceAtLeast(0L)
        mp.time = target
        _state.value = _state.value.copy(positionMs = target)
    }

    fun seekTo(positionMs: Long) {
        val mp = mediaPlayer ?: return
        val dur = mp.length.coerceAtLeast(0L)
        val target = if (dur > 0L) positionMs.coerceIn(0L, dur) else positionMs.coerceAtLeast(0L)
        mp.time = target
        _state.value = _state.value.copy(positionMs = target)
    }

    fun cycleAspectMode(): AspectMode {
        val next = _state.value.aspectMode.next()
        applyAspectMode(next)
        return next
    }

    fun applyAspectMode(mode: AspectMode) {
        val mp = mediaPlayer
        if (mp != null) {
            val scale = when (mode) {
                AspectMode.FIT -> MediaPlayer.ScaleType.SURFACE_BEST_FIT
                AspectMode.FILL_CROP -> MediaPlayer.ScaleType.SURFACE_FIT_SCREEN
                AspectMode.STRETCH -> MediaPlayer.ScaleType.SURFACE_FILL
            }
            runCatching { mp.videoScale = scale }
        }
        _state.value = _state.value.copy(aspectMode = mode)
    }

    fun setSpeed(speed: Float) {
        cancelTrickPlay()
        val mp = mediaPlayer
        if (speed in 0.5f..4.0f) {
            runCatching {
                mp?.rate = speed
                if (speed >= 3.5f) {
                    mp?.volume = 0
                } else {
                    mp?.volume = _state.value.audioBoostPercent.coerceIn(0, 200)
                }
            }
            _state.value = _state.value.copy(speed = speed, trickSpeed = speed)
            return
        }

        // Keyframe trick-play for 8x/16x/32x forward and -2x..-32x rewind.
        val targetSpeed = when {
            speed > 4f -> speed.coerceIn(8f, 32f)
            speed < -1f -> speed.coerceIn(-32f, -2f)
            else -> 1f
        }
        runCatching {
            mp?.rate = 1.0f
            mp?.volume = 0
        }
        _state.value = _state.value.copy(speed = targetSpeed, trickSpeed = targetSpeed)
        trickPlayJob = scope.launch {
            val stepIntervalMs = 450L
            while (isActive) {
                val player = mediaPlayer ?: break
                val dur = player.length.coerceAtLeast(0L)
                val cur = player.time.coerceAtLeast(0L)
                val delta = (targetSpeed * stepIntervalMs).toLong()
                val next = if (dur > 0L) (cur + delta).coerceIn(0L, dur) else (cur + delta).coerceAtLeast(0L)
                runCatching { player.time = next }
                _state.value = _state.value.copy(positionMs = next)
                if ((dur > 0L && targetSpeed > 0f && next >= dur - 500L) || (targetSpeed < 0f && next <= 500L)) {
                    resetToNormalSpeed()
                    break
                }
                delay(stepIntervalMs)
            }
        }
    }

    fun cycleFastForward(): Float {
        val next = FastSpeeds.nextForwardSpeed(_state.value.trickSpeed)
        setSpeed(next)
        return next
    }

    fun cycleFastRewind(): Float {
        val next = FastSpeeds.nextRewindSpeed(_state.value.trickSpeed)
        setSpeed(next)
        return next
    }

    fun resetToNormalSpeed() {
        cancelTrickPlay()
        runCatching {
            mediaPlayer?.rate = 1.0f
            mediaPlayer?.volume = _state.value.audioBoostPercent.coerceIn(0, 200)
        }
        _state.value = _state.value.copy(speed = 1.0f, trickSpeed = 1.0f)
    }

    private fun cancelTrickPlay() {
        trickPlayJob?.cancel()
        trickPlayJob = null
    }

    fun selectAudioTrack(trackId: Int) {
        runCatching { mediaPlayer?.audioTrack = trackId }
        refreshTracks()
    }

    fun selectSubtitleTrack(trackId: Int) {
        runCatching { mediaPlayer?.spuTrack = trackId }
        refreshTracks()
    }

    fun setSubtitleDelayMs(delayMs: Long) {
        val clamped = delayMs.coerceIn(-10_000L, 10_000L)
        runCatching { mediaPlayer?.spuDelay = clamped * 1000L } // LibVLC uses microseconds
        _state.value = _state.value.copy(subtitleDelayMs = clamped)
    }

    fun setAudioDelayMs(delayMs: Long) {
        val clamped = delayMs.coerceIn(-5_000L, 5_000L)
        runCatching { mediaPlayer?.audioDelay = clamped * 1000L }
        _state.value = _state.value.copy(audioDelayMs = clamped)
    }

    fun applyAudioBoost(percent: Int) {
        val clamped = percent.coerceIn(0, 200)
        runCatching { mediaPlayer?.volume = clamped }
        _state.value = _state.value.copy(audioBoostPercent = clamped)
    }

    fun applyEqPreset(index: Int) {
        val preset = EqPreset.presets.getOrNull(index) ?: EqPreset.presets.first()
        runCatching {
            val mp = mediaPlayer ?: return@runCatching
            if (index == 0) {
                mp.setEqualizer(null)
            } else {
                val eq = MediaPlayer.Equalizer.create()
                eq.preAmp = 0f
                preset.bands.forEachIndexed { band, amp ->
                    eq.setAmp(band, amp)
                }
                mp.setEqualizer(eq)
            }
        }
        _state.value = _state.value.copy(eqPresetIndex = index)
    }

    fun markAbStart() {
        _state.value = _state.value.copy(abStartMs = _state.value.positionMs, abEndMs = null)
    }

    fun markAbEnd() {
        val start = _state.value.abStartMs ?: return
        val now = _state.value.positionMs
        if (now > start + 500L) {
            _state.value = _state.value.copy(abEndMs = now)
        }
    }

    fun clearAb() {
        _state.value = _state.value.copy(abStartMs = null, abEndMs = null)
    }

    fun refreshTracks() {
        val mp = mediaPlayer ?: return
        val curAudio = runCatching { mp.audioTrack }.getOrDefault(-1)
        val audioTracks = runCatching {
            mp.audioTracks?.map { TrackOption(it.id, it.name.ifBlank { "音軌 ${it.id}" }, it.id == curAudio) }
                ?: emptyList()
        }.getOrDefault(emptyList())

        val curSpu = runCatching { mp.spuTrack }.getOrDefault(-1)
        val subTracks = runCatching {
            mp.spuTracks?.map { TrackOption(it.id, it.name.ifBlank { "字幕 ${it.id}" }, it.id == curSpu) }
                ?: emptyList()
        }.getOrDefault(emptyList())

        val info = runCatching {
            val vt = mp.currentVideoTrack
            if (vt != null) {
                val res = if (vt.width > 0 && vt.height > 0) "${vt.width}×${vt.height}" else "未知解析度"
                val fps = if (vt.frameRateNum > 0 && vt.frameRateDen > 0) {
                    String.format("%.2f fps", vt.frameRateNum.toFloat() / vt.frameRateDen.toFloat())
                } else ""
                val codec = vt.codec.orEmpty().uppercase()
                listOf(codec, res, fps).filter { it.isNotBlank() }.joinToString(" · ")
            } else {
                ""
            }
        }.getOrDefault("")

        _state.value = _state.value.copy(
            audioTracks = audioTracks,
            subtitleTracks = subTracks,
            videoInfoText = info,
        )
    }

    fun release() {
        cancelTrickPlay()
        scope.cancel()
        runCatching { mediaPlayer?.stop() }
        runCatching { mediaPlayer?.detachViews() }
        runCatching { mediaPlayer?.release() }
        mediaPlayer = null
        attachedLayout = null
        VlcEngineHolder.clearCredentials()
    }
}
