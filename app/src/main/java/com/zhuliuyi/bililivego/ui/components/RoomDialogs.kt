package com.zhuliuyi.bililivego.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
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
import androidx.compose.ui.unit.dp
import com.zhuliuyi.bililivego.data.model.LiveInfo

@Composable
fun AddRoomDialog(
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (url: String, listen: Boolean, notifyOnly: Boolean) -> Unit,
) {
    var url by remember { mutableStateOf("") }
    var listen by remember { mutableStateOf(true) }
    var notifyOnly by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        title = { Text("添加直播间") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("直播间链接") },
                    placeholder = { Text("https://live.bilibili.com/...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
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
                onClick = { onConfirm(url, listen, notifyOnly) },
                enabled = !isBusy && url.isNotBlank(),
            ) {
                Text(if (isBusy) "添加中..." else "添加")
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
fun EditRoomDialog(
    room: LiveInfo,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (
        nickName: String,
        pinned: Boolean,
        audioOnly: Boolean,
        notifyOnly: Boolean,
        isListening: Boolean,
    ) -> Unit,
) {
    var nickName by remember(room.id) { mutableStateOf(room.nickName) }
    var pinned by remember(room.id) { mutableStateOf(room.pinned) }
    var audioOnly by remember(room.id) { mutableStateOf(room.audioOnly) }
    var notifyOnly by remember(room.id) { mutableStateOf(room.notifyOnly) }
    var isListening by remember(room.id) { mutableStateOf(room.listening) }

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        title = { Text("编辑直播间") },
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
                SwitchRow("开启监控", isListening) { isListening = it }
                SwitchRow("列表置顶", pinned) { pinned = it }
                SwitchRow("仅开播提醒", notifyOnly) { notifyOnly = it }
                SwitchRow("仅录制音频", audioOnly) { audioOnly = it }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(nickName, pinned, audioOnly, notifyOnly, isListening) },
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
            Text("确定要删除「${room.displayTitle}」吗？")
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
