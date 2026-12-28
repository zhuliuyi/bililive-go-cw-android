package com.zhuliuyi.bililivego.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zhuliuyi.bililivego.data.model.AvailableStreamInfo
import com.zhuliuyi.bililivego.data.model.FileEntry
import com.zhuliuyi.bililivego.data.model.LiveInfo
import com.zhuliuyi.bililivego.data.network.SseConnectionState
import com.zhuliuyi.bililivego.ui.HomeTab
import com.zhuliuyi.bililivego.ui.MainUiState
import com.zhuliuyi.bililivego.ui.RoomFilter
import com.zhuliuyi.bililivego.ui.components.AddRoomDialog
import com.zhuliuyi.bililivego.ui.components.DeleteRoomDialog
import com.zhuliuyi.bililivego.ui.components.EditRoomDialog
import com.zhuliuyi.bililivego.ui.components.RoomCard
import com.zhuliuyi.bililivego.ui.components.RoomDetailSheet
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LivesScreen(
    state: MainUiState,
    snackbarHostState: SnackbarHostState,
    onSelectTab: (HomeTab) -> Unit,
    onRefresh: () -> Unit,
    onRefreshFiles: () -> Unit,
    onOpenFolder: (String) -> Unit,
    onNavigateUpFolder: () -> Unit,
    onNavigateToFolder: (String) -> Unit,
    onFilesSearchChange: (String) -> Unit,
    onToggleFileSelectionMode: () -> Unit,
    onExitFileSelectionMode: () -> Unit,
    onToggleFileSelection: (String) -> Unit,
    onToggleSelectAllFiles: () -> Unit,
    onRenameFile: (FileEntry, String, onSuccess: () -> Unit) -> Unit,
    onDeleteFile: (FileEntry, onSuccess: () -> Unit) -> Unit,
    onBatchDeleteFiles: (onSuccess: () -> Unit) -> Unit,
    onRefreshSystemStatus: () -> Unit,
    onRetryFFmpeg: () -> Unit,
    onSearchChange: (String) -> Unit,
    onFilterChange: (RoomFilter) -> Unit,
    onAddLives: (rawUrls: String, listen: Boolean, notifyOnly: Boolean, onSuccess: () -> Unit) -> Unit,
    onUpdateRoom: (
        id: String,
        nickName: String,
        pinned: Boolean,
        audioOnly: Boolean,
        notifyOnly: Boolean,
        onSuccess: () -> Unit,
    ) -> Unit,
    onToggleListening: (LiveInfo) -> Unit,
    onToggleRecord: (LiveInfo) -> Unit,
    onForceRefreshRoom: (LiveInfo) -> Unit,
    onSwitchStream: (LiveInfo, AvailableStreamInfo) -> Unit,
    onDeleteRoom: (LiveInfo, onSuccess: () -> Unit) -> Unit,
    onOpenDetail: (LiveInfo) -> Unit,
    onCloseDetail: () -> Unit,
    onRefreshDetail: (String) -> Unit,
    onQuickConnect: (url: String, name: String) -> Unit,
    onSwitchServer: () -> Unit,
    onChangePassword: (currentPassword: String, newUsername: String, newPassword: String, onSuccess: () -> Unit) -> Unit,
    onLogout: () -> Unit,
) {
    var showAddDialog by remember { mutableStateOf(false) }
    var editingRoom by remember { mutableStateOf<LiveInfo?>(null) }
    var deletingRoom by remember { mutableStateOf<LiveInfo?>(null) }
    val coroutineScope = rememberCoroutineScope()

    val recordingCount = state.lives.count { it.recording || it.recordingPreparing }
    val liveCount = state.lives.count { it.status }
    val livesSubtitle = "共 ${state.lives.size} 个 · 录制 $recordingCount · 开播 $liveCount"
    val filesSubtitle = "共 ${state.filesState.entries.size} 项 · /${state.filesState.currentPath}"

    val sseDotColor = when (state.sseState) {
        SseConnectionState.Connected -> Color(0xFF2E7D32)
        SseConnectionState.Connecting, SseConnectionState.Reconnecting -> Color(0xFFEF6C00)
        SseConnectionState.Disconnected -> Color(0xFF9E9E9E)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = when (state.currentTab) {
                                    HomeTab.Lives -> "直播间管理"
                                    HomeTab.Files -> "录制文件"
                                    HomeTab.Server -> "服务器与状态"
                                },
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(sseDotColor)
                            )
                        }
                        Text(
                            text = when (state.currentTab) {
                                HomeTab.Lives -> livesSubtitle
                                HomeTab.Files -> filesSubtitle
                                HomeTab.Server -> state.serverUrl
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            when (state.currentTab) {
                                HomeTab.Lives -> onRefresh()
                                HomeTab.Files -> onRefreshFiles()
                                HomeTab.Server -> onRefreshSystemStatus()
                            }
                        }
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = "刷新")
                    }
                },
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = state.currentTab == HomeTab.Lives,
                    onClick = { onSelectTab(HomeTab.Lives) },
                    icon = { Icon(Icons.Default.LiveTv, contentDescription = null) },
                    label = { Text(HomeTab.Lives.label) },
                )
                NavigationBarItem(
                    selected = state.currentTab == HomeTab.Files,
                    onClick = { onSelectTab(HomeTab.Files) },
                    icon = { Icon(Icons.Default.Folder, contentDescription = null) },
                    label = { Text(HomeTab.Files.label) },
                )
                NavigationBarItem(
                    selected = state.currentTab == HomeTab.Server,
                    onClick = { onSelectTab(HomeTab.Server) },
                    icon = { Icon(Icons.Default.Dns, contentDescription = null) },
                    label = { Text(HomeTab.Server.label) },
                )
            }
        },
        floatingActionButton = {
            if (state.currentTab == HomeTab.Lives) {
                FloatingActionButton(onClick = { showAddDialog = true }) {
                    Icon(Icons.Default.Add, contentDescription = "添加直播间")
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        when (state.currentTab) {
            HomeTab.Server -> {
                ServerStatusTab(
                    state = state,
                    onRefreshStatus = onRefreshSystemStatus,
                    onRetryFFmpeg = onRetryFFmpeg,
                    onQuickConnect = onQuickConnect,
                    onSwitchServer = onSwitchServer,
                    onChangePassword = onChangePassword,
                    onLogout = onLogout,
                    modifier = Modifier.padding(padding),
                )
            }

            HomeTab.Files -> {
                FilesTab(
                    state = state.filesState,
                    onRefresh = onRefreshFiles,
                    onOpenFolder = onOpenFolder,
                    onNavigateUp = onNavigateUpFolder,
                    onNavigateToPath = onNavigateToFolder,
                    onSearchChange = onFilesSearchChange,
                    onToggleSelectionMode = onToggleFileSelectionMode,
                    onExitSelectionMode = onExitFileSelectionMode,
                    onToggleSelection = onToggleFileSelection,
                    onToggleSelectAll = onToggleSelectAllFiles,
                    onRename = onRenameFile,
                    onDelete = onDeleteFile,
                    onBatchDelete = onBatchDeleteFiles,
                    modifier = Modifier.padding(padding),
                )
            }

            HomeTab.Lives -> {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
            ) {
                OutlinedTextField(
                    value = state.searchQuery,
                    onValueChange = onSearchChange,
                    placeholder = { Text("搜索主播、备注、标题或平台") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (state.searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchChange("") }) {
                                Icon(Icons.Default.Clear, contentDescription = "清除搜索")
                            }
                        }
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                )

                LazyRow(
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(RoomFilter.entries) { filter ->
                        FilterChip(
                            selected = state.filter == filter,
                            onClick = { onFilterChange(filter) },
                            label = { Text(filter.label) },
                        )
                    }
                }

                PullToRefreshBox(
                    isRefreshing = state.isRefreshing,
                    onRefresh = onRefresh,
                    modifier = Modifier.weight(1f),
                ) {
                    val rooms = state.filteredLives
                    if (rooms.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = if (state.lives.isEmpty()) "暂无直播间，点击右下角 + 添加" else "没有匹配的直播间",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(
                                start = 12.dp,
                                end = 12.dp,
                                top = 6.dp,
                                bottom = 88.dp,
                            ),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            items(rooms, key = { it.id }) { room ->
                                RoomCard(
                                    room = room,
                                    isOperating = room.id in state.operatingRoomIds,
                                    onClick = { onOpenDetail(room) },
                                    onToggleListening = { onToggleListening(room) },
                                    onToggleRecord = { onToggleRecord(room) },
                                    onRefresh = { onForceRefreshRoom(room) },
                                    onEdit = { editingRoom = room },
                                    onDelete = { deletingRoom = room },
                                )
                            }
                        }
                    }
                }
            }
            }
        }
    }

    val detailRoom = state.selectedDetailRoom
    val detailState = state.detailState
    if (detailRoom != null && detailState != null) {
        RoomDetailSheet(
            room = detailRoom,
            detailState = detailState,
            isOperating = detailRoom.id in state.operatingRoomIds,
            onDismiss = onCloseDetail,
            onRefreshDetail = { onRefreshDetail(detailRoom.id) },
            onToggleListening = { onToggleListening(detailRoom) },
            onToggleRecord = { onToggleRecord(detailRoom) },
            onForceRefresh = { onForceRefreshRoom(detailRoom) },
            onSwitchStream = { stream -> onSwitchStream(detailRoom, stream) },
            onEdit = { editingRoom = detailRoom },
            onDelete = { deletingRoom = detailRoom },
            onCopied = { msg ->
                coroutineScope.launch { snackbarHostState.showSnackbar(msg) }
            },
        )
    }

    if (showAddDialog) {
        AddRoomDialog(
            isBusy = state.isBusy,
            onDismiss = { showAddDialog = false },
            onConfirm = { rawUrls, listen, notifyOnly ->
                onAddLives(rawUrls, listen, notifyOnly) { showAddDialog = false }
            },
        )
    }

    editingRoom?.let { room ->
        EditRoomDialog(
            room = room,
            isBusy = room.id in state.operatingRoomIds,
            onDismiss = { editingRoom = null },
            onConfirm = { nickName, pinned, audioOnly, notifyOnly ->
                onUpdateRoom(room.id, nickName, pinned, audioOnly, notifyOnly) {
                    editingRoom = null
                }
            },
        )
    }

    deletingRoom?.let { room ->
        DeleteRoomDialog(
            room = room,
            isBusy = room.id in state.operatingRoomIds,
            onDismiss = { deletingRoom = null },
            onConfirm = {
                onDeleteRoom(room) { deletingRoom = null }
            },
        )
    }
}
