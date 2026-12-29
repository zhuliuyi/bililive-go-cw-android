package com.zhuliuyi.bililivego.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.zhuliuyi.bililivego.data.LiveRepository
import com.zhuliuyi.bililivego.data.model.LiveInfo

@Composable
fun AddRoomDialog(
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (rawUrls: String, listen: Boolean, notifyOnly: Boolean) -> Unit,
) {
    var urlsText by remember { mutableStateOf("") }
    var listen by remember { mutableStateOf(true) }
    var notifyOnly by remember { mutableStateOf(false) }

    val parsedCount = remember(urlsText) { LiveRepository.parseRoomUrls(urlsText).size }

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        title = { Text("添加直播间") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = urlsText,
                    onValueChange = { urlsText = it },
                    label = { Text("直播间链接（支持多行批量添加）") },
                    placeholder = { Text("https://live.bilibili.com/...\n每行输入一个链接") },
                    minLines = 2,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (parsedCount > 1) {
                    Text(
                        text = "已识别 $parsedCount 个不重复链接",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Checkbox(
                        checked = listen,
                        onCheckedChange = { listen = it },
                    )
                    Text("添加后立即开启监控")
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Checkbox(
                        checked = notifyOnly,
                        onCheckedChange = { notifyOnly = it },
                    )
                    Text("仅开播提醒（不自动录制）")
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(urlsText, listen, notifyOnly) },
                enabled = !isBusy && parsedCount > 0,
            ) {
                Text(
                    when {
                        isBusy -> "添加中..."
                        parsedCount > 1 -> "批量添加 ($parsedCount)"
                        else -> "添加"
                    }
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isBusy) {
                Text("取消")
            }
        },
    )
}

/**
 * 编辑直播间静态配置。
 * 监控开关统一通过列表卡片或详情页的启停按钮触发，避免仅修改配置文件而不启停运行态监听。
 */
@Composable
fun EditRoomDialog(
    room: LiveInfo,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (
        nickName: String,
        pinned: Boolean,
        audioOnly: Boolean,
        notifyOnly: Boolean,
    ) -> Unit,
) {
    var nickName by remember(room.id) { mutableStateOf(room.nickName) }
    var pinned by remember(room.id) { mutableStateOf(room.pinned) }
    var audioOnly by remember(room.id) { mutableStateOf(room.audioOnly) }
    var notifyOnly by remember(room.id) { mutableStateOf(room.notifyOnly) }

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        title = { Text("编辑直播间配置") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = nickName,
                    onValueChange = { nickName = it },
                    label = { Text("自定义备注名") },
                    placeholder = { Text(room.hostName.ifBlank { "留空使用主播名" }) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                SwitchRow("列表置顶", pinned) { pinned = it }
                if (!room.directRecordOnly) {
                    SwitchRow("仅开播提醒", notifyOnly) { notifyOnly = it }
                }
                SwitchRow("仅录制音频", audioOnly) { audioOnly = it }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(nickName, pinned, audioOnly, notifyOnly) },
                enabled = !isBusy,
            ) {
                Text(if (isBusy) "保存中..." else "保存")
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
fun DeleteRoomDialog(
    room: LiveInfo,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        title = { Text("删除直播间") },
        text = {
            Text("确定要删除「${room.displayTitle}」吗？删除后将停止监控与录制（不会删除已有录像文件）。")
        },
        confirmButton = {
            TextButton(onClick = onConfirm, enabled = !isBusy) {
                Text(if (isBusy) "删除中..." else "删除")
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
fun ChangePasswordDialog(
    currentUsername: String,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (currentPassword: String, newUsername: String, newPassword: String) -> Unit,
) {
    var currentPassword by remember { mutableStateOf("") }
    var newUsername by remember(currentUsername) { mutableStateOf(currentUsername) }
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }

    val passwordMismatch = confirmPassword.isNotEmpty() && newPassword != confirmPassword
    val canSubmit = !isBusy &&
        currentPassword.isNotEmpty() &&
        newUsername.isNotBlank() &&
        newPassword.length >= 6 &&
        newPassword == confirmPassword

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        title = { Text("修改登录密码") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = currentPassword,
                    onValueChange = { currentPassword = it },
                    label = { Text("当前密码") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = newUsername,
                    onValueChange = { newUsername = it },
                    label = { Text("用户名") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = newPassword,
                    onValueChange = { newPassword = it },
                    label = { Text("新密码（至少 6 位）") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = confirmPassword,
                    onValueChange = { confirmPassword = it },
                    label = { Text("确认新密码") },
                    visualTransformation = PasswordVisualTransformation(),
                    isError = passwordMismatch,
                    supportingText = if (passwordMismatch) {
                        { Text("两次输入的新密码不一致") }
                    } else null,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(currentPassword, newUsername, newPassword) },
                enabled = canSubmit,
            ) {
                Text(if (isBusy) "提交中..." else "确认修改")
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
private fun SwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
