package com.zhuliuyi.bililivego.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.zhuliuyi.bililivego.BuildConfig
import com.zhuliuyi.bililivego.data.network.SseConnectionState
import com.zhuliuyi.bililivego.ui.MainUiState
import com.zhuliuyi.bililivego.ui.components.ChangePasswordDialog

@Composable
fun ServerStatusTab(
    state: MainUiState,
    onRefreshStatus: () -> Unit,
    onRetryFFmpeg: () -> Unit,
    onQuickConnect: (url: String, name: String) -> Unit,
    onSwitchServer: () -> Unit,
    onChangePassword: (currentPassword: String, newUsername: String, newPassword: String, onSuccess: () -> Unit) -> Unit,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showChangePassword by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 当前服务信息卡片
        SectionCard(
            title = "当前服务器",
            trailing = {
                IconButton(onClick = onRefreshStatus) {
                    Icon(Icons.Default.Refresh, contentDescription = "刷新状态")
                }
            },
        ) {
            StatusRow("地址", state.serverUrl)
            StatusRow(
                "实时同步 (SSE)",
                when (state.sseState) {
                    SseConnectionState.Connected -> "已连接"
                    SseConnectionState.Connecting -> "连接中..."
                    SseConnectionState.Reconnecting -> "重连中..."
                    SseConnectionState.Disconnected -> "未连接"
                },
                valueColor = when (state.sseState) {
                    SseConnectionState.Connected -> Color(0xFF2E7D32)
                    SseConnectionState.Reconnecting, SseConnectionState.Connecting -> Color(0xFFEF6C00)
                    SseConnectionState.Disconnected -> MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
            state.serverInfo?.let { info ->
                if (info.appVersion.isNotBlank()) StatusRow("服务端版本", info.appVersion)
                if (info.goVersion.isNotBlank()) StatusRow("运行环境", info.goVersion)
            }
            StatusRow("账号认证", if (state.authEnabled) "已启用 (${state.username})" else "未启用")
        }

        // FFmpeg 与云上传状态概览
        SectionCard(title = "录制组件状态") {
            val ff = state.ffmpegStatus
            val ffText = when (ff?.state) {
                "ready" -> if (ff.source.isNotBlank()) "就绪 (${ff.source})" else "就绪"
                "checking" -> ff.message.ifBlank { "检测中..." }
                "downloading" -> ff.message.ifBlank { "下载中..." }
                "error" -> "异常：${ff.message.ifBlank { "未知错误" }}"
                "not_found" -> ff.message.ifBlank { "未找到 FFmpeg" }
                else -> "未知"
            }
            StatusRow(
                label = "FFmpeg",
                value = ffText,
                valueColor = when (ff?.state) {
                    "ready" -> Color(0xFF2E7D32)
                    "error", "not_found" -> MaterialTheme.colorScheme.error
                    else -> MaterialTheme.colorScheme.onSurface
                },
            )
            if (ff?.state == "error" || ff?.state == "not_found") {
                TextButton(onClick = onRetryFFmpeg) {
                    Text("重新检测 / 下载 FFmpeg")
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

            val ol = state.openListStatus
            val olText = when {
                ol == null -> "未知"
                !ol.cloudUploadEnabled -> "未开启自动上传"
                ol.running -> "运行中"
                else -> "未运行"
            }
            StatusRow(
                label = "OpenList 云上传",
                value = olText,
                valueColor = if (ol?.cloudUploadEnabled == true && ol.running) {
                    Color(0xFF2E7D32)
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
            )
            if (!ol?.errors.isNullOrEmpty()) {
                Text(
                    text = ol!!.errors.joinToString("\n"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }

        // 常用服务器快捷切换
        if (state.savedServers.size > 1) {
            SectionCard(title = "快速切换服务器") {
                state.savedServers.forEach { profile ->
                    val isCurrent = profile.url == state.serverUrl
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !isCurrent && !state.isBusy) {
                                onQuickConnect(profile.url, profile.name)
                            }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = if (isCurrent) Icons.Default.CheckCircle else Icons.Default.Dns,
                            contentDescription = null,
                            tint = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(end = 10.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = profile.name,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = profile.url,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }

        // 操作区域
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = onSwitchServer,
                enabled = !state.isBusy,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Default.SwapHoriz, contentDescription = null, modifier = Modifier.padding(end = 6.dp))
                Text("管理 / 添加服务器地址")
            }

            if (state.authEnabled) {
                OutlinedButton(
                    onClick = { showChangePassword = true },
                    enabled = !state.isBusy,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Default.Key, contentDescription = null, modifier = Modifier.padding(end = 6.dp))
                    Text("修改登录密码")
                }

                OutlinedButton(
                    onClick = onLogout,
                    enabled = !state.isBusy,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.Logout,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(end = 6.dp),
                    )
                    Text("退出登录", color = MaterialTheme.colorScheme.error)
                }
            }
        }

        Spacer(Modifier.height(4.dp))
        Text(
            text = "客户端版本 v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.outline,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        )
    }

    if (showChangePassword) {
        ChangePasswordDialog(
            currentUsername = state.username,
            isBusy = state.isBusy,
            onDismiss = { showChangePassword = false },
            onConfirm = { cur, newUser, newPass ->
                onChangePassword(cur, newUser, newPass) { showChangePassword = false }
            },
        )
    }
}

@Composable
private fun SectionCard(
    title: String,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                trailing?.invoke()
            }
            content()
        }
    }
}

@Composable
private fun StatusRow(
    label: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 16.dp),
        )
    }
}
