package com.zhuliuyi.bililivego.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zhuliuyi.bililivego.data.model.FileEntry
import com.zhuliuyi.bililivego.data.model.FilePathUtils
import com.zhuliuyi.bililivego.data.model.RecordingFormatters
import com.zhuliuyi.bililivego.ui.FilesUiState
import com.zhuliuyi.bililivego.ui.components.StatusBadge

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun FilesTab(
    state: FilesUiState,
    onRefresh: () -> Unit,
    onOpenFolder: (String) -> Unit,
    onNavigateUp: () -> Unit,
    onNavigateToPath: (String) -> Unit,
    onSearchChange: (String) -> Unit,
    onToggleSelectionMode: () -> Unit,
    onExitSelectionMode: () -> Unit,
    onToggleSelection: (String) -> Unit,
    onToggleSelectAll: () -> Unit,
    onRename: (FileEntry, String, onSuccess: () -> Unit) -> Unit,
    onDelete: (FileEntry, onSuccess: () -> Unit) -> Unit,
    onBatchDelete: (onSuccess: () -> Unit) -> Unit,
    modifier: Modifier = Modifier,
) {
    var renamingEntry by remember { mutableStateOf<FileEntry?>(null) }
    var deletingEntry by remember { mutableStateOf<FileEntry?>(null) }
    var showBatchDeleteConfirm by remember { mutableStateOf(false) }

    // 子目录或多选模式下优先响应系统返回键（操作进行中忽略）
    BackHandler(enabled = !state.isOperating && (state.selectionMode || state.currentPath.isNotEmpty())) {
        if (state.selectionMode) {
            onExitSelectionMode()
        } else {
            onNavigateUp()
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        if (state.isOperating) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }

        // 路径面包屑栏 + 多选操作条
        if (state.selectionMode) {
            SelectionActionBar(
                selectedCount = state.selectedPaths.size,
                isOperating = state.isOperating,
                onSelectAll = onToggleSelectAll,
                onDeleteSelected = { showBatchDeleteConfirm = true },
                onCancel = onExitSelectionMode,
            )
        } else {
            PathBreadcrumbBar(
                currentPath = state.currentPath,
                isOperating = state.isOperating,
                onNavigateUp = onNavigateUp,
                onNavigateToPath = onNavigateToPath,
                onEnterSelectionMode = onToggleSelectionMode,
                hasItems = state.entries.isNotEmpty(),
            )
        }

        // 搜索框
        OutlinedTextField(
            value = state.searchQuery,
            onValueChange = onSearchChange,
            placeholder = { Text("搜索当前目录下的文件或文件夹") },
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
                .padding(horizontal = 12.dp, vertical = 4.dp),
        )

        if (!state.errorMessage.isNullOrBlank()) {
            Text(
                text = state.errorMessage,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
            )
        }

        PullToRefreshBox(
            isRefreshing = state.isLoading,
            onRefresh = onRefresh,
            modifier = Modifier.weight(1f),
        ) {
            val items = state.filteredEntries
            if (items.isEmpty() && !state.isLoading) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (state.entries.isEmpty()) "当前目录为空" else "没有匹配的文件",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(
                        start = 12.dp,
                        end = 12.dp,
                        top = 6.dp,
                        bottom = 24.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(items, key = { "${if (it.isFolder) "d" else "f"}-${it.name}" }) { entry ->
                        val relPath = FilePathUtils.joinPath(state.currentPath, entry.name)
                        val selected = relPath in state.selectedPaths
                        FileEntryCard(
                            entry = entry,
                            selectionMode = state.selectionMode,
                            selected = selected,
                            isOperating = state.isOperating,
                            onClick = {
                                if (state.isOperating) return@FileEntryCard
                                if (state.selectionMode) {
                                    onToggleSelection(relPath)
                                } else if (entry.isFolder) {
                                    onOpenFolder(entry.name)
                                }
                            },
                            onLongClick = {
                                if (state.isOperating) return@FileEntryCard
                                if (!state.selectionMode) {
                                    onToggleSelectionMode()
                                }
                                onToggleSelection(relPath)
                            },
                            onRename = { renamingEntry = entry },
                            onDelete = { deletingEntry = entry },
                        )
                    }
                }
            }
        }
    }

    renamingEntry?.let { entry ->
        RenameFileDialog(
            entry = entry,
            isBusy = state.isOperating,
            onDismiss = { renamingEntry = null },
            onConfirm = { newBaseName ->
                onRename(entry, newBaseName) { renamingEntry = null }
            },
        )
    }

    deletingEntry?.let { entry ->
        DeleteFileDialog(
            entry = entry,
            isBusy = state.isOperating,
            onDismiss = { deletingEntry = null },
            onConfirm = {
                onDelete(entry) { deletingEntry = null }
            },
        )
    }

    if (showBatchDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { if (!state.isOperating) showBatchDeleteConfirm = false },
            title = { Text("批量删除") },
            text = {
                Text("确定要删除已选中的 ${state.selectedPaths.size} 项吗？此操作不可恢复（若包含文件夹将删除其下全部文件）。")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onBatchDelete { showBatchDeleteConfirm = false }
                    },
                    enabled = !state.isOperating,
                ) {
                    Text(if (state.isOperating) "删除中..." else "删除", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showBatchDeleteConfirm = false },
                    enabled = !state.isOperating,
                ) {
                    Text("取消")
                }
            },
        )
    }
}

@Composable
private fun PathBreadcrumbBar(
    currentPath: String,
    isOperating: Boolean,
    hasItems: Boolean,
    onNavigateUp: () -> Unit,
    onNavigateToPath: (String) -> Unit,
    onEnterSelectionMode: () -> Unit,
) {
    val segments = remember(currentPath) {
        currentPath.split('/').filter { it.isNotEmpty() }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (currentPath.isNotEmpty()) {
            IconButton(onClick = onNavigateUp, enabled = !isOperating) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回上级")
            }
        }
        Row(
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(
                onClick = { if (currentPath.isNotEmpty()) onNavigateToPath("") },
                enabled = !isOperating,
            ) {
                Text(
                    text = "录制根目录",
                    fontWeight = if (segments.isEmpty()) FontWeight.SemiBold else FontWeight.Normal,
                )
            }
            segments.forEachIndexed { idx, seg ->
                Text("/", color = MaterialTheme.colorScheme.outline)
                val target = segments.take(idx + 1).joinToString("/")
                val isLast = idx == segments.lastIndex
                TextButton(
                    onClick = { if (!isLast) onNavigateToPath(target) },
                    enabled = !isOperating,
                ) {
                    Text(
                        text = seg,
                        fontWeight = if (isLast) FontWeight.SemiBold else FontWeight.Normal,
                    )
                }
            }
        }
        if (hasItems) {
            IconButton(onClick = onEnterSelectionMode, enabled = !isOperating) {
                Icon(Icons.Default.CheckBox, contentDescription = "多选删除")
            }
        }
    }
}

@Composable
private fun SelectionActionBar(
    selectedCount: Int,
    isOperating: Boolean,
    onSelectAll: () -> Unit,
    onDeleteSelected: () -> Unit,
    onCancel: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onCancel, enabled = !isOperating) {
                Icon(Icons.Default.Close, contentDescription = "退出多选")
            }
            Text(
                text = "已选 $selectedCount 项",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onSelectAll, enabled = !isOperating) {
                Icon(Icons.Default.SelectAll, contentDescription = "全选")
            }
            TextButton(
                onClick = onDeleteSelected,
                enabled = !isOperating && selectedCount > 0,
            ) {
                Icon(
                    Icons.Default.Delete,
                    contentDescription = null,
                    tint = if (selectedCount > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outline,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "删除",
                    color = if (selectedCount > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outline,
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FileEntryCard(
    entry: FileEntry,
    selectionMode: Boolean,
    selected: Boolean,
    isOperating: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    val isVideo = remember(entry.name, entry.isFolder) {
        !entry.isFolder && entry.name.substringAfterLast('.', "").lowercase() in VIDEO_EXTENSIONS
    }

    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (selectionMode) {
                Checkbox(
                    checked = selected,
                    onCheckedChange = { onClick() },
                )
            } else {
                Icon(
                    imageVector = when {
                        entry.isFolder -> Icons.Default.Folder
                        isVideo -> Icons.Default.Movie
                        else -> Icons.AutoMirrored.Filled.InsertDriveFile
                    },
                    contentDescription = null,
                    tint = when {
                        entry.isFolder -> Color(0xFFFFA000)
                        isVideo -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier
                        .padding(end = 12.dp)
                        .size(26.dp),
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.name,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val meta = buildList {
                    if (!entry.isFolder) {
                        add(RecordingFormatters.formatFileSize(entry.size.toString()))
                    }
                    val ts = FilePathUtils.formatTimestamp(entry.lastModified)
                    if (ts.isNotBlank()) add(ts)
                }.joinToString(" · ")
                if (meta.isNotBlank()) {
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (entry.subtitleFile.isNotBlank() || entry.uploaded) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(top = 4.dp),
                    ) {
                        if (entry.subtitleFile.isNotBlank()) {
                            StatusBadge("弹幕字幕", Color(0xFFE3F2FD), Color(0xFF1565C0))
                        }
                        if (entry.uploaded) {
                            StatusBadge("已上传", Color(0xFFE8F5E9), Color(0xFF2E7D32))
                        }
                    }
                }
            }

            if (!selectionMode) {
                IconButton(onClick = onRename, enabled = !isOperating) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "重命名",
                        modifier = Modifier.size(20.dp),
                    )
                }
                IconButton(onClick = onDelete, enabled = !isOperating) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "删除",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun RenameFileDialog(
    entry: FileEntry,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (newName: String) -> Unit,
) {
    val (initialBase, ext) = remember(entry.name, entry.isFolder) {
        FilePathUtils.splitNameAndExtension(entry.name, entry.isFolder)
    }
    var newName by remember(entry.name) { mutableStateOf(initialBase) }

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        title = { Text(if (entry.isFolder) "重命名文件夹" else "重命名文件") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text(if (entry.isFolder) "新文件夹名称" else "新文件名（不含扩展名）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (!entry.isFolder && ext.isNotBlank()) {
                    Text(
                        text = "将自动保留原扩展名 $ext" +
                            if (entry.subtitleFile.isNotBlank()) "，并同步重命名关联的 .ass 字幕文件" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(newName) },
                enabled = !isBusy && newName.trim().isNotEmpty() && newName.trim() != initialBase,
            ) {
                Text(if (isBusy) "保存中..." else "确认")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isBusy) {
                Text("取消")
            }
        },
    )
}

@Composable
private fun DeleteFileDialog(
    entry: FileEntry,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        title = { Text(if (entry.isFolder) "删除文件夹" else "删除文件") },
        text = {
            val desc = if (entry.isFolder) {
                "确定要删除文件夹「${entry.name}」吗？该目录下的所有文件都将被永久删除。"
            } else {
                "确定要删除文件「${entry.name}」吗？" +
                    if (entry.subtitleFile.isNotBlank()) "（将同时删除关联的弹幕字幕文件）" else ""
            }
            Text(desc)
        },
        confirmButton = {
            TextButton(onClick = onConfirm, enabled = !isBusy) {
                Text(if (isBusy) "删除中..." else "删除", color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isBusy) {
                Text("取消")
            }
        },
    )
}

private val VIDEO_EXTENSIONS = setOf("flv", "mp4", "mkv", "ts", "mov", "webm", "m4v", "m4a", "mp3", "aac")
