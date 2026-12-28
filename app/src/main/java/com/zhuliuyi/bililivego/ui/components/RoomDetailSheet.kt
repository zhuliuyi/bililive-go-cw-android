package com.zhuliuyi.bililivego.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zhuliuyi.bililivego.data.model.AvailableStreamInfo
import com.zhuliuyi.bililivego.data.model.HistoryEvent
import com.zhuliuyi.bililivego.data.model.LiveInfo
import com.zhuliuyi.bililivego.ui.RoomDetailState
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RoomDetailSheet(
    room: LiveInfo,
    detailState: RoomDetailState,
    isOperating: Boolean,
    onDismiss: () -> Unit,
    onRefreshDetail: () -> Unit,
    onToggleListening: () -> Unit,
    onToggleRecord: () -> Unit,
    onForceRefresh: () -> Unit,
    onSwitchStream: (AvailableStreamInfo) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onCopied: (String) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedTab by remember { mutableIntStateOf(0) }
    val clipboard = LocalClipboardManager.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
        ) {
            // 顶部标题行
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = room.displayTitle,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (room.roomName.isNotBlank()) {
                        Text(
                            text = room.roomName,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                IconButton(onClick = onRefreshDetail) {
                    Icon(Icons.Default.Refresh, contentDescription = "刷新详情")
                }
            }

            Spacer(Modifier.height(8.dp))

            TabRow(selectedTabIndex = selectedTab) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("概览与操作") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("日志") })
                Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("历史") })
            }

            Spacer(Modifier.height(12.dp))

            when (selectedTab) {
                0 -> OverviewTab(
                    room = room,
                    isOperating = isOperating,
                    onCopyUrl = {
                        clipboard.setText(AnnotatedString(room.liveUrl))
                        onCopied("已复制直播间链接")
                    },
                    onToggleListening = onToggleListening,
                    onToggleRecord = onToggleRecord,
                    onForceRefresh = onForceRefresh,
                    onSwitchStream = onSwitchStream,
                    onEdit = onEdit,
                    onDelete = onDelete,
                )

                1 -> LogsTab(
                    logs = detailState.logs,
                    isLoading = detailState.isLoadingLogs,
                    error = detailState.logsError,
                    onCopyLogs = {
                        clipboard.setText(AnnotatedString(detailState.logs.joinToString("\n")))
                        onCopied("已复制日志")
                    },
                )

                2 -> HistoryTab(
                    events = detailState.history,
                    isLoading = detailState.isLoadingHistory,
                    error = detailState.historyError,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OverviewTab(
    room: LiveInfo,
    isOperating: Boolean,
    onCopyUrl: () -> Unit,
    onToggleListening: () -> Unit,
    onToggleRecord: () -> Unit,
    onForceRefresh: () -> Unit,
    onSwitchStream: (AvailableStreamInfo) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        InfoRow("平台", room.platformCnName.ifBlank { "未知" })
        if (room.hostName.isNotBlank()) InfoRow("主播", room.hostName)
        if (room.lastStartTime.isNotBlank()) InfoRow("上次开播", room.lastStartTime)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = room.liveUrl,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onCopyUrl) {
                Icon(Icons.Default.ContentCopy, contentDescription = "复制链接", modifier = Modifier.size(18.dp))
            }
        }

        val errText = room.recordingError.ifBlank { room.lastError }
        if (errText.isNotBlank()) {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = errText,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(10.dp),
                )
            }
        }

        // 主操作按钮行
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = onToggleListening,
                enabled = !isOperating,
                modifier = Modifier.weight(1f),
            ) {
                Text(if (room.listening) "停止监控" else "开启监控")
            }
            if (room.status || room.recording || room.recordingPreparing) {
                val isRec = room.recording || room.recordingPreparing
                OutlinedButton(
                    onClick = onToggleRecord,
                    enabled = !isOperating,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = if (isRec) Icons.Default.Stop else Icons.Default.FiberManualRecord,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(if (isRec) "停止录制" else "开始录制")
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = onForceRefresh,
                enabled = !isOperating,
                modifier = Modifier.weight(1f),
            ) {
                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("强制刷新")
            }
            OutlinedButton(
                onClick = onEdit,
                enabled = !isOperating,
                modifier = Modifier.weight(1f),
            ) {
                Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("编辑配置")
            }
        }

        // 可用清晰度 / 流切换
        if (room.availableStreams.isNotEmpty()) {
            HorizontalDivider()
            Text(
                text = "切换清晰度 / 流",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                room.availableStreams.forEach { stream ->
                    AssistChip(
                        onClick = { onSwitchStream(stream) },
                        enabled = !isOperating,
                        label = { Text(stream.displayLabel) },
                    )
                }
            }
        }

        HorizontalDivider()
        OutlinedButton(
            onClick = onDelete,
            enabled = !isOperating,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(
                Icons.Default.Delete,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text("删除此直播间", color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
private fun LogsTab(
    logs: List<String>,
    isLoading: Boolean,
    error: String?,
    onCopyLogs: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        if (logs.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "最近 ${logs.size} 行日志",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                IconButton(onClick = onCopyLogs) {
                    Icon(Icons.Default.ContentCopy, contentDescription = "复制日志", modifier = Modifier.size(18.dp))
                }
            }
        }
        when {
            isLoading -> LoadingPlaceholder()
            !error.isNullOrBlank() -> ErrorPlaceholder(error)
            logs.isEmpty() -> EmptyPlaceholder("暂无房间日志")
            else -> {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 160.dp, max = 360.dp),
                ) {
                    LazyColumn(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        items(logs.asReversed()) { line ->
                            Text(
                                text = line,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                lineHeight = 15.sp,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryTab(
    events: List<HistoryEvent>,
    isLoading: Boolean,
    error: String?,
) {
    when {
        isLoading -> LoadingPlaceholder()
        !error.isNullOrBlank() -> ErrorPlaceholder(error)
        events.isEmpty() -> EmptyPlaceholder("暂无开播或改名历史")
        else -> {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 160.dp, max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(events, key = { "${it.type}-${it.id}-${it.timestamp}" }) { event ->
                    HistoryEventItem(event)
                }
            }
        }
    }
}

@Composable
private fun HistoryEventItem(event: HistoryEvent) {
    val obj = event.data as? JsonObject
    val title = when (event.type) {
        "session" -> {
            val roomName = obj?.get("room_name")?.jsonPrimitive?.contentOrNull.orEmpty()
            val endReason = obj?.get("end_reason")?.jsonPrimitive?.contentOrNull.orEmpty()
            buildString {
                append("开播会话")
                if (roomName.isNotBlank()) append(" · $roomName")
                if (endReason.isNotBlank()) append(" ($endReason)")
            }
        }
        "name_change" -> {
            val field = obj?.get("name_type")?.jsonPrimitive?.contentOrNull.orEmpty()
            val oldVal = obj?.get("old_value")?.jsonPrimitive?.contentOrNull.orEmpty()
            val newVal = obj?.get("new_value")?.jsonPrimitive?.contentOrNull.orEmpty()
            val fieldLabel = when (field) {
                "host_name" -> "主播改名"
                "room_name" -> "标题变更"
                else -> "信息变更"
            }
            if (oldVal.isNotBlank() || newVal.isNotBlank()) {
                "$fieldLabel：$oldVal → $newVal"
            } else {
                fieldLabel
            }
        }
        else -> event.type.ifBlank { "历史事件" }
    }

    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
            )
            if (event.timestamp.isNotBlank()) {
                Text(
                    text = event.timestamp.replace("T", " ").substringBefore(".").substringBefore("+"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun LoadingPlaceholder() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(160.dp),
        contentAlignment = Alignment.Center,
    ) {
        CircularProgressIndicator()
    }
}

@Composable
private fun ErrorPlaceholder(message: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(140.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = message, color = MaterialTheme.colorScheme.error)
    }
}

@Composable
private fun EmptyPlaceholder(message: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(140.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = message, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
