package app.utuvo.duoplayer

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import app.utuvo.duoplayer.core.BuiltInIptvCatalog
import app.utuvo.duoplayer.core.HostUtils
import app.utuvo.duoplayer.core.IptvSubscription
import app.utuvo.duoplayer.core.PlaybackHistoryItem
import app.utuvo.duoplayer.core.ServerProfile
import app.utuvo.duoplayer.data.AppStorage
import app.utuvo.duoplayer.data.IptvCacheStore
import app.utuvo.duoplayer.data.SecretVault
import app.utuvo.duoplayer.network.LanDiscoveryService
import app.utuvo.duoplayer.network.PhoneSetupServer
import app.utuvo.duoplayer.network.RemoteBrowserService
import app.utuvo.duoplayer.player.PlaybackQueueItem
import app.utuvo.duoplayer.player.PlaybackRequest
import app.utuvo.duoplayer.player.PlayerController
import app.utuvo.duoplayer.ui.screens.AppDestination
import app.utuvo.duoplayer.ui.screens.BUILTIN_IPTV_SOURCE_ID
import app.utuvo.duoplayer.ui.screens.DirectoryBrowserScreen
import app.utuvo.duoplayer.ui.screens.HomeScreen
import app.utuvo.duoplayer.ui.screens.IptvScreen
import app.utuvo.duoplayer.ui.screens.LocalVideosScreen
import app.utuvo.duoplayer.ui.screens.MainShell
import app.utuvo.duoplayer.ui.screens.NetworkScreen
import app.utuvo.duoplayer.ui.screens.PlayerScreen
import app.utuvo.duoplayer.ui.screens.QrSetupDialog
import app.utuvo.duoplayer.ui.screens.SettingsScreen
import app.utuvo.duoplayer.ui.theme.DuoTvTheme
import kotlinx.coroutines.delay
import java.io.File
import java.util.UUID

class MainActivity : ComponentActivity() {
    private lateinit var storage: AppStorage
    private lateinit var iptvCacheStore: IptvCacheStore
    private lateinit var vault: SecretVault
    private lateinit var lanDiscovery: LanDiscoveryService
    private lateinit var browserService: RemoteBrowserService
    private lateinit var playerController: PlayerController
    private var phoneSetupServer: PhoneSetupServer? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)

        storage = AppStorage(this)
        iptvCacheStore = IptvCacheStore(this)
        vault = SecretVault(this)
        lanDiscovery = LanDiscoveryService(this)
        browserService = RemoteBrowserService(this)
        val loadedState = storage.load()
        val existingSubIds = loadedState.iptvSubscriptions.map { it.id }.toSet()
        val missingBuiltIns = BuiltInIptvCatalog.defaultSubscriptions.filterNot { it.id in existingSubIds }
        val initialState = if (missingBuiltIns.isNotEmpty()) {
            // Preserve custom subscriptions and keep all built-in global playlists available.
            val customSubs = loadedState.iptvSubscriptions.filterNot { it.id.startsWith("builtin_") }
            loadedState.copy(iptvSubscriptions = BuiltInIptvCatalog.defaultSubscriptions + customSubs).also { storage.save(it) }
        } else {
            loadedState
        }
        playerController = PlayerController(this, initialState.settings)

        // Ensure bundled demo video + subtitle exist in cache for LibVLC URI playback
        val demoVideo = ensureRawCopied(R.raw.duo_demo, "duo_demo.mp4")
        val demoSub = ensureRawCopied(R.raw.duo_demo_sub, "duo_demo.srt")

        setContent {
            DuoTvTheme {
                var appState by remember { mutableStateOf(initialState) }
                var selectedTabName by rememberSaveable { mutableStateOf(AppDestination.HOME.name) }
                val selectedTab = runCatching { AppDestination.valueOf(selectedTabName) }.getOrDefault(AppDestination.HOME)

                var activeServer by remember { mutableStateOf<ServerProfile?>(null) }
                var browsingPath by rememberSaveable { mutableStateOf("") }
                var iptvSourceId by rememberSaveable { mutableStateOf(BUILTIN_IPTV_SOURCE_ID) }
                var iptvGroup by rememberSaveable { mutableStateOf("全部") }
                var iptvSearchQuery by rememberSaveable { mutableStateOf("") }
                var iptvScrollIndex by rememberSaveable { mutableStateOf(0) }
                var iptvScrollOffset by rememberSaveable { mutableStateOf(0) }
                var showQrSetup by remember { mutableStateOf(false) }
                var qrStatus by remember { mutableStateOf<String?>(null) }
                var qrInfo by remember { mutableStateOf<PhoneSetupServer?>(null) }

                var isPlayingScreen by remember { mutableStateOf(false) }
                var currentQueue by remember { mutableStateOf<List<PlaybackQueueItem>>(emptyList()) }
                var currentQueueIndex by remember { mutableStateOf(0) }
                var activePlaybackServer by remember { mutableStateOf<ServerProfile?>(null) }

                val discoveredHosts by lanDiscovery.hosts.collectAsState()
                val isScanning by lanDiscovery.isScanning.collectAsState()
                val playerState by playerController.state.collectAsState()

                val videoPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    Manifest.permission.READ_MEDIA_VIDEO
                } else {
                    Manifest.permission.READ_EXTERNAL_STORAGE
                }
                var hasStoragePerm by remember {
                    mutableStateOf(
                        ContextCompat.checkSelfPermission(this@MainActivity, videoPermission) == PackageManager.PERMISSION_GRANTED,
                    )
                }
                val permLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestPermission(),
                ) { granted ->
                    hasStoragePerm = granted
                }

                // Start/stop mDNS discovery when on Network tab
                LaunchedEffect(selectedTab, isPlayingScreen, activeServer) {
                    if (selectedTab == AppDestination.NETWORK && !isPlayingScreen && activeServer == null) {
                        lanDiscovery.startScan()
                    } else {
                        lanDiscovery.stopScan()
                    }
                }

                // Toggle immersive bars during playback
                LaunchedEffect(isPlayingScreen) {
                    val controller = WindowInsetsControllerCompat(window, window.decorView)
                    if (isPlayingScreen) {
                        controller.hide(WindowInsetsCompat.Type.systemBars())
                        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                    } else {
                        controller.show(WindowInsetsCompat.Type.systemBars())
                    }
                }

                fun openPlayback(request: PlaybackRequest) {
                    currentQueue = request.queue
                    currentQueueIndex = request.queueIndex
                    activePlaybackServer = request.serverProfile
                    isPlayingScreen = true
                    playerController.play(request, appState.settings)
                }

                fun playDemo() {
                    val uri = Uri.fromFile(demoVideo).toString()
                    val subs = if (demoSub.exists()) listOf(Uri.fromFile(demoSub).toString()) else emptyList()
                    openPlayback(
                        PlaybackRequest(
                            uri = uri,
                            title = "DuoPlayer 示範影片",
                            siblingSubtitles = subs,
                        ),
                    )
                }

                fun openQrDialog() {
                    qrStatus = null
                    val srv = PhoneSetupServer(
                        onServerAdded = { profile, pwd ->
                            runOnUiThread {
                                if (pwd.isNotEmpty()) vault.savePassword(profile.id, pwd)
                                appState = storage.upsertServer(appState, profile)
                                qrStatus = "已新增伺服器「${profile.name}」"
                            }
                        },
                        onPlayUrl = { url, title ->
                            runOnUiThread {
                                appState = storage.addRecentUrl(appState, url)
                                qrStatus = "正在播放：$title"
                                showQrSetup = false
                                phoneSetupServer?.stop()
                                qrInfo = null
                                openPlayback(PlaybackRequest(uri = url, title = title))
                            }
                        },
                        onIptvAdded = { name, url ->
                            runOnUiThread {
                                val sub = IptvSubscription(
                                    id = UUID.randomUUID().toString(),
                                    name = name,
                                    url = url,
                                    updatedAtMs = System.currentTimeMillis(),
                                )
                                appState = storage.upsertIptv(appState, sub)
                                qrStatus = "已新增 IPTV 訂閱「$name」"
                            }
                        },
                    )
                    if (srv.start()) {
                        phoneSetupServer = srv
                        qrInfo = srv
                        showQrSetup = true
                    }
                }

                fun closeQrDialog() {
                    showQrSetup = false
                    phoneSetupServer?.stop()
                    phoneSetupServer = null
                    qrInfo = null
                }

                // Auto-play next episode when current ends
                LaunchedEffect(playerState.ended) {
                    if (playerState.ended && isPlayingScreen && appState.settings.autoPlayNext) {
                        val nextIdx = currentQueueIndex + 1
                        if (nextIdx in currentQueue.indices) {
                            val nextItem = currentQueue[nextIdx]
                            val srv = activePlaybackServer
                            openPlayback(
                                PlaybackRequest(
                                    uri = nextItem.uri,
                                    title = nextItem.title,
                                    serverProfile = srv,
                                    password = srv?.let { vault.getPassword(it.id) },
                                    siblingSubtitles = nextItem.siblingSubtitles,
                                    queue = currentQueue,
                                    queueIndex = nextIdx,
                                ),
                            )
                        }
                    }
                }

                // Periodic watch-history save while playing
                LaunchedEffect(isPlayingScreen, playerState.uri) {
                    while (isPlayingScreen && playerState.uri.isNotBlank()) {
                        delay(5_000L)
                        if (playerState.positionMs > 1_000L) {
                            appState = storage.recordHistory(
                                appState,
                                PlaybackHistoryItem(
                                    uri = playerState.uri,
                                    title = playerState.title,
                                    positionMs = playerState.positionMs,
                                    durationMs = playerState.durationMs,
                                    serverId = activePlaybackServer?.id,
                                    updatedAtMs = System.currentTimeMillis(),
                                ),
                            )
                        }
                    }
                }

                if (isPlayingScreen) {
                    PlayerScreen(
                        controller = playerController,
                        hasPrev = currentQueueIndex > 0,
                        hasNext = currentQueueIndex + 1 < currentQueue.size,
                        onPrev = {
                            val prevIdx = currentQueueIndex - 1
                            if (prevIdx in currentQueue.indices) {
                                val item = currentQueue[prevIdx]
                                val srv = activePlaybackServer
                                openPlayback(
                                    PlaybackRequest(
                                        uri = item.uri,
                                        title = item.title,
                                        serverProfile = srv,
                                        password = srv?.let { vault.getPassword(it.id) },
                                        siblingSubtitles = item.siblingSubtitles,
                                        queue = currentQueue,
                                        queueIndex = prevIdx,
                                    ),
                                )
                            }
                        },
                        onNext = {
                            val nextIdx = currentQueueIndex + 1
                            if (nextIdx in currentQueue.indices) {
                                val item = currentQueue[nextIdx]
                                val srv = activePlaybackServer
                                openPlayback(
                                    PlaybackRequest(
                                        uri = item.uri,
                                        title = item.title,
                                        serverProfile = srv,
                                        password = srv?.let { vault.getPassword(it.id) },
                                        siblingSubtitles = item.siblingSubtitles,
                                        queue = currentQueue,
                                        queueIndex = nextIdx,
                                    ),
                                )
                            }
                        },
                        onExit = { posMs, durMs ->
                            if (playerState.uri.isNotBlank() && posMs > 500L) {
                                appState = storage.recordHistory(
                                    appState,
                                    PlaybackHistoryItem(
                                        uri = playerState.uri,
                                        title = playerState.title,
                                        positionMs = posMs,
                                        durationMs = durMs,
                                        serverId = activePlaybackServer?.id,
                                        updatedAtMs = System.currentTimeMillis(),
                                    ),
                                )
                            }
                            playerController.pause()
                            isPlayingScreen = false
                        },
                    )
                } else {
                    MainShell(
                        selectedTab = selectedTab,
                        onSelectTab = {
                            activeServer = null
                            selectedTabName = it.name
                        },
                        onOpenQrSetup = { openQrDialog() },
                    ) { isTvWide ->
                        when (selectedTab) {
                            AppDestination.HOME -> HomeScreen(
                                isTvWide = isTvWide,
                                servers = appState.servers,
                                history = appState.history,
                                onPlayDemo = { playDemo() },
                                onResumeHistory = { item ->
                                    val srv = item.serverId?.let { sid -> appState.servers.firstOrNull { it.id == sid } }
                                    openPlayback(
                                        PlaybackRequest(
                                            uri = item.uri,
                                            title = item.title,
                                            serverProfile = srv,
                                            password = srv?.let { vault.getPassword(it.id) },
                                            startPositionMs = item.positionMs,
                                        ),
                                    )
                                },
                                onOpenServer = { srv ->
                                    selectedTabName = AppDestination.NETWORK.name
                                    activeServer = srv
                                    browsingPath = HostUtils.normalizeRelativePath(srv.path)
                                },
                                onOpenQrSetup = { openQrDialog() },
                                onOpenNetwork = { selectedTabName = AppDestination.NETWORK.name },
                                onPlayIptvChannel = { ch ->
                                    openPlayback(PlaybackRequest(uri = ch.url, title = ch.name))
                                },
                                onOpenIptv = { selectedTabName = AppDestination.IPTV.name },
                            )

                            AppDestination.NETWORK -> {
                                val browsing = activeServer
                                if (browsing != null) {
                                    DirectoryBrowserScreen(
                                        server = browsing,
                                        password = vault.getPassword(browsing.id),
                                        browserService = browserService,
                                        currentPath = browsingPath,
                                        onPathChange = { browsingPath = it },
                                        onBackToServers = { activeServer = null },
                                        onPlayEntry = { entry, subs, queue, idx ->
                                            val historyPos = appState.history.firstOrNull { it.uri == entry.uri }?.positionMs ?: 0L
                                            openPlayback(
                                                PlaybackRequest(
                                                    uri = entry.uri,
                                                    title = entry.name,
                                                    serverProfile = browsing,
                                                    password = vault.getPassword(browsing.id),
                                                    startPositionMs = historyPos,
                                                    siblingSubtitles = subs,
                                                    queue = queue,
                                                    queueIndex = idx,
                                                ),
                                            )
                                        },
                                    )
                                } else {
                                    NetworkScreen(
                                        isTvWide = isTvWide,
                                        servers = appState.servers,
                                        discoveredHosts = discoveredHosts,
                                        isScanning = isScanning,
                                        hasPassword = { vault.hasPassword(it) },
                                        onRescanLan = { lanDiscovery.startScan() },
                                        onOpenQrSetup = { openQrDialog() },
                                        onOpenServer = { srv ->
                                            activeServer = srv
                                            browsingPath = HostUtils.normalizeRelativePath(srv.path)
                                        },
                                        onSaveServer = { profile, pwd ->
                                            if (pwd != null) vault.savePassword(profile.id, pwd)
                                            appState = storage.upsertServer(appState, profile)
                                        },
                                        onDeleteServer = { id ->
                                            vault.removePassword(id)
                                            appState = storage.deleteServer(appState, id)
                                        },
                                        onPlayUrl = { url, title ->
                                            appState = storage.addRecentUrl(appState, url)
                                            openPlayback(PlaybackRequest(uri = url, title = title.ifBlank { HostUtils.extractTitleFromUri(url) }))
                                        },
                                    )
                                }
                            }

                            AppDestination.LOCAL -> LocalVideosScreen(
                                hasStoragePermission = hasStoragePerm,
                                onRequestPermission = { permLauncher.launch(videoPermission) },
                                onPlayDemo = { playDemo() },
                                onPlayLocal = { v ->
                                    val historyPos = appState.history.firstOrNull { it.uri == v.uri }?.positionMs ?: 0L
                                    openPlayback(
                                        PlaybackRequest(
                                            uri = v.uri,
                                            title = v.title,
                                            startPositionMs = historyPos,
                                        ),
                                    )
                                },
                            )

                            AppDestination.IPTV -> IptvScreen(
                                subscriptions = appState.iptvSubscriptions,
                                cacheStore = iptvCacheStore,
                                selectedSourceId = iptvSourceId,
                                onSelectSource = { iptvSourceId = it },
                                selectedGroup = iptvGroup,
                                onSelectGroup = { iptvGroup = it },
                                searchQuery = iptvSearchQuery,
                                onSearchQueryChange = { iptvSearchQuery = it },
                                initialScrollIndex = iptvScrollIndex,
                                initialScrollOffset = iptvScrollOffset,
                                onScrollChanged = { idx, off ->
                                    iptvScrollIndex = idx
                                    iptvScrollOffset = off
                                },
                                onDeleteSub = { id -> appState = storage.deleteIptv(appState, id) },
                                onOpenQrSetup = { openQrDialog() },
                                onPlayChannel = { ch ->
                                    openPlayback(PlaybackRequest(uri = ch.url, title = ch.name))
                                },
                            )

                            AppDestination.SETTINGS -> SettingsScreen(
                                settings = appState.settings,
                                onUpdateSettings = { s ->
                                    appState = storage.updateSettings(appState, s)
                                    playerController.applyAspectMode(s.defaultAspectMode)
                                },
                                onClearHistory = { appState = storage.clearHistory(appState) },
                            )
                        }
                    }

                    if (showQrSetup) {
                        val info = qrInfo
                        QrSetupDialog(
                            qrBitmap = info?.qrBitmap,
                            primaryUrl = info?.primaryUrl.orEmpty(),
                            allUrls = info?.allUrls.orEmpty(),
                            pin = info?.pin.orEmpty(),
                            statusMessage = qrStatus,
                            onDismiss = { closeQrDialog() },
                        )
                    }
                }
            }
        }
    }

    private fun ensureRawCopied(rawResId: Int, fileName: String): File {
        val outFile = File(cacheDir, fileName)
        if (!outFile.exists() || outFile.length() == 0L) {
            runCatching {
                resources.openRawResource(rawResId).use { input ->
                    outFile.outputStream().use { output -> input.copyTo(output) }
                }
            }
        }
        return outFile
    }

    override fun onPause() {
        super.onPause()
        playerController.pause()
        lanDiscovery.stopScan()
    }

    override fun onDestroy() {
        super.onDestroy()
        phoneSetupServer?.stop()
        lanDiscovery.stopScan()
        playerController.release()
    }
}
