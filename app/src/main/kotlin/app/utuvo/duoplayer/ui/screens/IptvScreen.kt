package app.utuvo.duoplayer.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.utuvo.duoplayer.core.BuiltInIptvCatalog
import app.utuvo.duoplayer.core.IptvChannel
import app.utuvo.duoplayer.core.IptvSubscription
import app.utuvo.duoplayer.core.M3uParser
import app.utuvo.duoplayer.data.IptvCacheStore
import app.utuvo.duoplayer.ui.components.BadgeChip
import app.utuvo.duoplayer.ui.components.TvFocusableButton
import app.utuvo.duoplayer.ui.components.TvFocusableCard
import app.utuvo.duoplayer.ui.theme.DuoColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

const val BUILTIN_IPTV_SOURCE_ID = "__builtin_de__"

@Composable
fun IptvScreen(
    subscriptions: List<IptvSubscription>,
    cacheStore: IptvCacheStore,
    selectedSourceId: String,
    onSelectSource: (String) -> Unit,
    selectedGroup: String,
    onSelectGroup: (String) -> Unit,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    initialScrollIndex: Int,
    initialScrollOffset: Int,
    onScrollChanged: (Int, Int) -> Unit,
    onDeleteSub: (String) -> Unit,
    onOpenQrSetup: () -> Unit,
    onPlayChannel: (IptvChannel) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val initialChannels = remember(selectedSourceId) {
        if (selectedSourceId == BUILTIN_IPTV_SOURCE_ID) {
            BuiltInIptvCatalog.germanNewsChannels
        } else {
            cacheStore.getParsed(selectedSourceId).orEmpty()
        }
    }
    var activeChannels by remember(selectedSourceId) { mutableStateOf(initialChannels) }
    var showSearchDialog by remember { mutableStateOf(false) }
    var draftQuery by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var cacheVersion by remember { mutableStateOf(0) }

    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = initialScrollIndex,
        initialFirstVisibleItemScrollOffset = initialScrollOffset,
    )

    LaunchedEffect(listState) {
        snapshotFlow { listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset }
            .distinctUntilChanged()
            .collect { (idx, off) ->
                onScrollChanged(idx, off)
            }
    }

    val selectedSub = remember(selectedSourceId, subscriptions) {
        subscriptions.firstOrNull { it.id == selectedSourceId }
    }

    suspend fun loadSubscription(sub: IptvSubscription, forceRefresh: Boolean) {
        if (!forceRefresh) {
            cacheStore.getParsed(sub.id)?.let { mem ->
                activeChannels = mem
                errorMsg = null
                loading = false
                return
            }
        }
        loading = true
        errorMsg = null
        val loaded = withContext(Dispatchers.IO) {
            val cached = if (!forceRefresh) cacheStore.loadCached(sub.id) else null
            val rawResult = if (cached != null) {
                Result.success(cached)
            } else {
                cacheStore.downloadAndCache(sub.id, sub.url)
            }
            rawResult.map { raw ->
                M3uParser.parse(raw).also { parsed -> cacheStore.putParsed(sub.id, parsed) }
            }
        }
        loading = false
        loaded.onSuccess { list ->
            activeChannels = list
            cacheVersion++
        }.onFailure { err ->
            activeChannels = emptyList()
            errorMsg = "無法載入「${sub.name}」：${err.message ?: "請檢查網路連線"}"
        }
    }

    // Load the active source without resetting selectedGroup / searchQuery / scroll position!
    LaunchedEffect(selectedSourceId) {
        if (selectedSourceId == BUILTIN_IPTV_SOURCE_ID) {
            activeChannels = BuiltInIptvCatalog.germanNewsChannels
            errorMsg = null
            loading = false
        } else {
            selectedSub?.let { loadSubscription(it, forceRefresh = false) }
        }
    }

    fun switchToSource(newId: String) {
        if (newId == selectedSourceId) return
        onSelectSource(newId)
        onSelectGroup("全部")
        onSearchQueryChange("")
        onScrollChanged(0, 0)
        scope.launch { runCatching { listState.scrollToItem(0, 0) } }
    }

    fun switchToGroup(newGroup: String) {
        if (newGroup == selectedGroup) return
        onSelectGroup(newGroup)
        onScrollChanged(0, 0)
        scope.launch { runCatching { listState.scrollToItem(0, 0) } }
    }

    val groupCounts = remember(activeChannels) {
        activeChannels.groupingBy { it.group }.eachCount()
    }
    val orderedGroups = remember(groupCounts) {
        BuiltInIptvCatalog.prioritizeGroups(groupCounts.keys)
    }
    val filteredChannels = remember(activeChannels, selectedGroup, searchQuery) {
        val q = searchQuery.trim().lowercase()
        activeChannels.filter { ch ->
            val groupMatch = selectedGroup == "全部" || ch.group == selectedGroup
            val searchMatch = q.isEmpty() ||
                ch.name.lowercase().contains(q) ||
                ch.group.lowercase().contains(q)
            groupMatch && searchMatch
        }
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val subLabel = if (loading) "載入中…" else "共 ${filteredChannels.size} 台"
            SectionHeader("全球 IPTV 與德國新聞", subLabel)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (selectedSub != null) {
                    TvFocusableButton(
                        text = "線上更新",
                        icon = Icons.Rounded.Refresh,
                        horizontalPadding = 12.dp,
                        heightPadding = 8.dp,
                        fontSize = 13.sp,
                        onClick = { scope.launch { loadSubscription(selectedSub, forceRefresh = true) } },
                    )
                    if (!selectedSub.id.startsWith("builtin_")) {
                        TvFocusableButton(
                            text = "刪除",
                            icon = Icons.Rounded.Delete,
                            horizontalPadding = 10.dp,
                            heightPadding = 8.dp,
                            fontSize = 13.sp,
                            onClick = {
                                onDeleteSub(selectedSub.id)
                                switchToSource(BUILTIN_IPTV_SOURCE_ID)
                            },
                        )
                    }
                }
                TvFocusableButton(
                    text = "手機掃碼新增",
                    icon = Icons.Rounded.QrCode2,
                    isPrimary = true,
                    horizontalPadding = 12.dp,
                    heightPadding = 8.dp,
                    fontSize = 13.sp,
                    onClick = onOpenQrSetup,
                )
            }
        }

        // Source selector strip (built-in German news + all GitHub global lists)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item(key = BUILTIN_IPTV_SOURCE_ID) {
                TvFocusableButton(
                    text = "德國新聞精選 (${BuiltInIptvCatalog.germanNewsChannels.size})",
                    isPrimary = selectedSourceId == BUILTIN_IPTV_SOURCE_ID,
                    horizontalPadding = 12.dp,
                    heightPadding = 8.dp,
                    fontSize = 12.sp,
                    onClick = { switchToSource(BUILTIN_IPTV_SOURCE_ID) },
                )
            }
            items(subscriptions, key = { "${it.id}_$cacheVersion" }) { sub ->
                val cached = cacheStore.hasCached(sub.id)
                val label = if (cached) "● ${sub.name}" else sub.name
                TvFocusableButton(
                    text = label,
                    isPrimary = selectedSourceId == sub.id,
                    horizontalPadding = 12.dp,
                    heightPadding = 8.dp,
                    fontSize = 12.sp,
                    onClick = { switchToSource(sub.id) },
                )
            }
        }

        // TV-friendly search trigger: moving D-pad focus highlights the ring WITHOUT popping the keyboard.
        // The soft keyboard opens only after pressing OK / Enter.
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TvFocusableCard(
                onClick = {
                    draftQuery = searchQuery
                    showSearchDialog = true
                },
                modifier = Modifier.weight(1f),
                containerColor = DuoColors.CanvasDeep,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 13.dp),
                focusScale = 1.015f,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = "搜尋",
                        tint = if (searchQuery.isNotEmpty()) DuoColors.FocusGlow else DuoColors.TextSecondary,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = if (searchQuery.isNotEmpty()) {
                            searchQuery
                        } else {
                            "按 OK 搜尋頻道或國家（例如 Germany、BBC、NHK、台灣）"
                        },
                        color = if (searchQuery.isNotEmpty()) DuoColors.TextPrimary else DuoColors.TextMuted,
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            if (searchQuery.isNotEmpty()) {
                TvFocusableButton(
                    text = "清除",
                    icon = Icons.Rounded.Clear,
                    horizontalPadding = 12.dp,
                    heightPadding = 11.dp,
                    fontSize = 13.sp,
                    onClick = {
                        onSearchQueryChange("")
                        onScrollChanged(0, 0)
                        scope.launch { runCatching { listState.scrollToItem(0, 0) } }
                    },
                )
            }
        }

        // Prioritized country/group filter strip
        if (!loading && orderedGroups.size > 1) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(orderedGroups, key = { it }) { g ->
                    val count = if (g == "全部") activeChannels.size else (groupCounts[g] ?: 0)
                    TvFocusableButton(
                        text = "$g ($count)",
                        isPrimary = g == selectedGroup,
                        horizontalPadding = 10.dp,
                        heightPadding = 6.dp,
                        fontSize = 11.sp,
                        onClick = { switchToGroup(g) },
                    )
                }
            }
        }

        if (loading) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), color = DuoColors.FocusRing, strokeWidth = 2.dp)
                Text("正在讀取 ${selectedSub?.name.orEmpty()}…", color = DuoColors.TextSecondary, fontSize = 14.sp)
            }
        }

        errorMsg?.let { err ->
            Text(err, color = DuoColors.Danger, fontSize = 13.sp)
        }

        // Channel list (preserves exact scroll position when returning from PlayerScreen)
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 24.dp),
        ) {
            if (!loading && filteredChannels.isEmpty() && errorMsg == null) {
                item {
                    Text(
                        "找不到符合「$searchQuery」的頻道，按「清除」或切換其他國家分類。",
                        color = DuoColors.TextSecondary,
                        fontSize = 13.sp,
                    )
                }
            }
            items(filteredChannels, key = { it.id }) { ch ->
                TvFocusableCard(
                    onClick = {
                        onScrollChanged(listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset)
                        onPlayChannel(ch)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LiveTv,
                            contentDescription = null,
                            tint = if (ch.group == "德國新聞" || ch.group == "Germany") DuoColors.Success else DuoColors.FocusGlow,
                            modifier = Modifier.size(21.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                ch.name,
                                color = DuoColors.TextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(ch.group, color = DuoColors.TextSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        BadgeChip(
                            "LIVE",
                            if (ch.group == "德國新聞" || ch.group == "Germany") DuoColors.Success.copy(alpha = 0.22f) else DuoColors.Accent.copy(alpha = 0.35f),
                            if (ch.group == "德國新聞" || ch.group == "Germany") DuoColors.Success else DuoColors.FocusGlow,
                        )
                    }
                }
            }
        }
    }

    if (showSearchDialog) {
        val inputFocus = remember { FocusRequester() }
        val keyboard = LocalSoftwareKeyboardController.current
        LaunchedEffect(Unit) {
            delay(120L)
            runCatching { inputFocus.requestFocus() }
            keyboard?.show()
        }
        AlertDialog(
            onDismissRequest = {
                keyboard?.hide()
                showSearchDialog = false
            },
            containerColor = DuoColors.SurfaceCard,
            title = {
                Text("搜尋頻道", color = DuoColors.TextPrimary, fontWeight = FontWeight.Bold)
            },
            text = {
                OutlinedTextField(
                    value = draftQuery,
                    onValueChange = { draftQuery = it },
                    placeholder = { Text("例如 Germany、BBC、NHK、台灣", color = DuoColors.TextMuted) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(
                        onSearch = {
                            onSearchQueryChange(draftQuery.trim())
                            onScrollChanged(0, 0)
                            keyboard?.hide()
                            showSearchDialog = false
                            scope.launch { runCatching { listState.scrollToItem(0, 0) } }
                        },
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(inputFocus),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = DuoColors.TextPrimary,
                        unfocusedTextColor = DuoColors.TextPrimary,
                        focusedBorderColor = DuoColors.FocusRing,
                        unfocusedBorderColor = DuoColors.BorderSubtle,
                        cursorColor = DuoColors.FocusGlow,
                        focusedContainerColor = DuoColors.CanvasDeep,
                        unfocusedContainerColor = DuoColors.CanvasDeep,
                    ),
                )
            },
            confirmButton = {
                TvFocusableButton(
                    text = "搜尋",
                    isPrimary = true,
                    onClick = {
                        onSearchQueryChange(draftQuery.trim())
                        onScrollChanged(0, 0)
                        keyboard?.hide()
                        showSearchDialog = false
                        scope.launch { runCatching { listState.scrollToItem(0, 0) } }
                    },
                )
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (draftQuery.isNotEmpty() || searchQuery.isNotEmpty()) {
                        TvFocusableButton(
                            text = "清除",
                            onClick = {
                                draftQuery = ""
                                onSearchQueryChange("")
                                onScrollChanged(0, 0)
                                keyboard?.hide()
                                showSearchDialog = false
                                scope.launch { runCatching { listState.scrollToItem(0, 0) } }
                            },
                        )
                    }
                    TvFocusableButton(
                        text = "取消",
                        onClick = {
                            keyboard?.hide()
                            showSearchDialog = false
                        },
                    )
                }
            },
        )
    }
}
