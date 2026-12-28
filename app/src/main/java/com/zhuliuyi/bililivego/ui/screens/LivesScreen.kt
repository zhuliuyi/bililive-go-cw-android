package com.zhuliuyi.bililivego.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zhuliuyi.bililivego.data.model.LiveInfo
import com.zhuliuyi.bililivego.ui.MainUiState
import com.zhuliuyi.bililivego.ui.RoomFilter
import com.zhuliuyi.bililivego.ui.components.AddRoomDialog
import com.zhuliuyi.bililivego.ui.components.DeleteRoomDialog
import com.zhuliuyi.bililivego.ui.components.EditRoomDialog
import com.zhuliuyi.bililivego.ui.components.RoomCard

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LivesScreen(
    state: MainUiState,
    snackbarHostState: SnackbarHostState,
    onRefresh: () -> Unit,
    onSearchChange: (String) -> Unit,
    onFilterChange: (RoomFilter) -> Unit,
    onAddLive: (url: String, listen: Boolean, notifyOnly: Boolean, onSuccess: () -> Unit) -> Unit,
    onUpdateRoom: (
        id: String,
        nickName: String,
        pinned: Boolean,
        audioOnly: Boolean,
        notifyOnly: Boolean,
        isListening: Boolean,
        onSuccess: () -> Unit,
    ) -> Unit,
    onToggleListening: (LiveInfo) -> Unit,
    onToggleRecord: (LiveInfo) -> Unit,
    onForceRefreshRoom: (LiveInfo) -> Unit,
    onDeleteRoom: (LiveInfo, onSuccess: () -> Unit) -> Unit,
    onSwitchServer: () -> Unit,
    onLogout: () -> Unit,
) {
    var showMenu by remember { mutableStateOf(false) }
    var showAddDialog by remember { mutableStateOf(false) }
    var editingRoom by remember { mutableStateOf<LiveInfo?>(null) }
    var deletingRoom by remember { mutableStateOf<LiveInfo?>(null) }

    val recordingCount = state.lives.count { it.recording || it.recordingPreparing }
    val liveCount = state.lives.count { it.status }
    val subtitle = buildString {
        append("共 ${state.lives.size} 个 · 录制 $recordingCount · 开播 $liveCount")
        val ver = state.serverInfo?.appVersion.orEmpty()
        if (ver.isNotBlank()) append(" · $ver")
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "直播间管理",
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onRefresh) {
                        Icon(Icons.Default.Refresh, contentDescription = "刷新列表")
                    }
                    Box {
                        IconButton(onClick = { showMenu = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = "更多选项")
                        }
                        DropdownMenu(
                            expanded = showMenu,
                            onDismissRequest = { showMenu = false },
                        ) {
                            DropdownMenuItem(
                                text = { Text("更换服务器") },
                                onClick = {
                                    showMenu = false
                                    onSwitchServer()
                                },
                            )
                            if (state.authEnabled) {
                                DropdownMenuItem(
                                    text = { Text("退出登录") },
                                    onClick = {
                                        showMenu = false
                                        onLogout()
                                    },
                                )
                            }
                        }
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { showAddDialog = true }) {
                Icon(Icons.Default.Add, contentDescription = "添加直播间")
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            // 搜索框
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

            // 筛选栏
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

            // 列表区域（支持下拉刷新）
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

    if (showAddDialog) {
        AddRoomDialog(
            isBusy = state.isBusy,
            onDismiss = { showAddDialog = false },
            onConfirm = { url, listen, notifyOnly ->
                onAddLive(url, listen, notifyOnly) { showAddDialog = false }
            },
        )
    }

    editingRoom?.let { room ->
        EditRoomDialog(
            room = room,
            isBusy = room.id in state.operatingRoomIds,
            onDismiss = { editingRoom = null },
            onConfirm = { nickName, pinned, audioOnly, notifyOnly, isListening ->
                onUpdateRoom(room.id, nickName, pinned, audioOnly, notifyOnly, isListening) {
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
