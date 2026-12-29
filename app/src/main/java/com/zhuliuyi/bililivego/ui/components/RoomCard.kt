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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zhuliuyi.bililivego.data.model.LiveInfo

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RoomCard(
    room: LiveInfo,
    isOperating: Boolean,
    onClick: () -> Unit,
    onToggleListening: () -> Unit,
    onToggleRecord: () -> Unit,
    onRefresh: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
            ) {
                if (isOperating) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }

            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                // 第一行：置顶图标 + 名称 + 监控开关（固定占位，避免加载时高度抖动）
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (room.pinned) {
                        Icon(
                            imageVector = Icons.Default.PushPin,
                            contentDescription = "已置顶",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .size(16.dp)
                                .padding(end = 4.dp),
                        )
                    }
                    Text(
                        text = room.displayTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (!room.directRecordOnly) {
                        Spacer(Modifier.width(8.dp))
                        Switch(
                            checked = room.listening,
                            enabled = !isOperating,
                            onCheckedChange = { onToggleListening() },
                        )
                    }
                }

                // 房间标题（若有）
                if (room.roomName.isNotBlank()) {
                    Text(
                        text = room.roomName,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }

                // 主播名（若设置了自定义备注则补充展示原主播名）
                if (room.nickName.isNotBlank() && room.hostName.isNotBlank() && room.nickName != room.hostName) {
                    Text(
                        text = "主播：${room.hostName}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Spacer(Modifier.height(8.dp))

                // 状态标签
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (room.platformCnName.isNotBlank()) {
                        StatusBadge(
                            text = room.platformCnName,
                            bgColor = MaterialTheme.colorScheme.surfaceVariant,
                            textColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    when {
                        room.recording -> StatusBadge(
                            text = "录制中",
                            bgColor = Color(0xFFFFEBEE),
                            textColor = Color(0xFFD32F2F),
                        )
                        room.recordingPreparing -> StatusBadge(
                            text = "准备录制",
                            bgColor = Color(0xFFFFF3E0),
                            textColor = Color(0xFFEF6C00),
                        )
                        room.directRecordOnly -> StatusBadge(
                            text = "单次直录",
                            bgColor = Color(0xFFE8EAF6),
                            textColor = Color(0xFF3949AB),
                        )
                        room.status -> StatusBadge(
                            text = "开播中",
                            bgColor = Color(0xFFE8F5E9),
                            textColor = Color(0xFF2E7D32),
                        )
                        room.listening -> StatusBadge(
                            text = "监控中",
                            bgColor = Color(0xFFE3F2FD),
                            textColor = Color(0xFF1565C0),
                        )
                        else -> StatusBadge(
                            text = "已停止",
                            bgColor = MaterialTheme.colorScheme.surfaceVariant,
                            textColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (!room.directRecordOnly && room.notifyOnly) {
                        StatusBadge(
                            text = "仅提醒",
                            bgColor = Color(0xFFF3E5F5),
                            textColor = Color(0xFF7B1FA2),
                        )
                    }
                    if (room.audioOnly) {
                        StatusBadge(
                            text = "仅音频",
                            bgColor = Color(0xFFE0F7FA),
                            textColor = Color(0xFF00838F),
                        )
                    }
                }

                // 错误提示（若有）
                val errText = room.recordingError.ifBlank { room.lastError }
                if (errText.isNotBlank()) {
                    Text(
                        text = errText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }

                // 底部操作栏
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    if (room.directRecordOnly || room.status || room.recording || room.recordingPreparing) {
                        TextButton(
                            onClick = onToggleRecord,
                            enabled = !isOperating,
                        ) {
                            val isRec = room.recording || room.recordingPreparing
                            Icon(
                                imageVector = if (isRec) Icons.Default.Stop else Icons.Default.FiberManualRecord,
                                contentDescription = null,
                                tint = if (isRec) MaterialTheme.colorScheme.onSurfaceVariant else Color(0xFFD32F2F),
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(if (isRec) "停止录制" else "开始录制")
                        }
                    } else {
                        Text(
                            text = if (room.lastStartTime.isNotBlank()) "上次开播：${room.lastStartTime}" else room.liveUrl,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.outline,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onClick) {
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = "查看详情",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        if (!room.directRecordOnly) {
                            IconButton(onClick = onRefresh, enabled = !isOperating) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = "刷新状态",
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                        IconButton(onClick = onEdit, enabled = !isOperating) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "编辑",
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
    }
}

@Composable
fun StatusBadge(
    text: String,
    bgColor: Color,
    textColor: Color,
) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = bgColor,
    ) {
        Text(
            text = text,
            color = textColor,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
        )
    }
}
