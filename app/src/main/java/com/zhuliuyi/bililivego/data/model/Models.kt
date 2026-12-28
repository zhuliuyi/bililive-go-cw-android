package com.zhuliuyi.bililivego.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

/**
 * 服务端通用错误/状态响应结构，对应 src/servers/models.go 中的 commonResp。
 */
@Serializable
data class CommonResp(
    @SerialName("err_no") val errNo: Int = 0,
    @SerialName("err_msg") val errMsg: String = "",
)

/**
 * 认证状态响应，对应 GET /api/auth/status。
 */
@Serializable
data class AuthStatus(
    val enabled: Boolean = false,
    val authenticated: Boolean = false,
    val username: String = "",
)

/**
 * 登录请求体，对应 POST /api/auth/login。
 */
@Serializable
data class LoginRequest(
    val username: String,
    val password: String,
)

/**
 * 修改密码请求体，对应 POST /api/auth/change-password。
 */
@Serializable
data class ChangePasswordRequest(
    @SerialName("current_password") val currentPassword: String,
    @SerialName("new_username") val newUsername: String,
    @SerialName("new_password") val newPassword: String,
)

/**
 * 服务器基础信息，对应 GET /api/info。
 */
@Serializable
data class ServerInfo(
    @SerialName("app_name") val appName: String = "",
    @SerialName("app_version") val appVersion: String = "",
    @SerialName("go_version") val goVersion: String = "",
    val platform: String = "",
)

/**
 * 本地保存的服务器条目（支持外网穿透与局域网地址共存切换）。
 */
@Serializable
data class ServerProfile(
    val name: String,
    val url: String,
)

/**
 * 可用流信息，对应 src/live/info.go 中的 AvailableStreamInfo。
 */
@Serializable
data class AvailableStreamInfo(
    val format: String = "",
    val quality: String = "",
    @SerialName("quality_name") val qualityName: String = "",
    val description: String = "",
    val width: Int = 0,
    val height: Int = 0,
    val bitrate: Int = 0,
    val codec: String = "",
    @SerialName("attributes_for_stream_select")
    val attributesForStreamSelect: Map<String, String> = emptyMap(),
) {
    val displayLabel: String
        get() {
            val title = qualityName.ifBlank { description }.ifBlank { quality }.ifBlank { "默认流" }
            val extra = listOfNotNull(
                format.takeIf { it.isNotBlank() }?.uppercase(),
                codec.takeIf { it.isNotBlank() }?.uppercase(),
                bitrate.takeIf { it > 0 }?.let { "${it}kbps" },
            ).joinToString(" · ")
            return if (extra.isEmpty()) title else "$title ($extra)"
        }
}

/**
 * 切换清晰度/流请求体，对应 POST /api/lives/{id}/switchStream。
 */
@Serializable
data class SwitchStreamRequest(
    val quality: String,
    val attributes: Map<String, String> = emptyMap(),
)

/**
 * 直播间信息，对应 src/live/info.go 中 Info.MarshalJSON()。
 */
@Serializable
data class LiveInfo(
    val id: String = "",
    @SerialName("live_url") val liveUrl: String = "",
    @SerialName("platform_cn_name") val platformCnName: String = "",
    @SerialName("host_name") val hostName: String = "",
    @SerialName("room_name") val roomName: String = "",
    val status: Boolean = false,
    val listening: Boolean = false,
    val recording: Boolean = false,
    @SerialName("recording_preparing") val recordingPreparing: Boolean = false,
    val initializing: Boolean = false,
    @SerialName("last_start_time") val lastStartTime: String = "",
    @SerialName("audio_only") val audioOnly: Boolean = false,
    @SerialName("notify_only") val notifyOnly: Boolean = false,
    val pinned: Boolean = false,
    @SerialName("nick_name") val nickName: String = "",
    @SerialName("last_error") val lastError: String = "",
    @SerialName("recording_error") val recordingError: String = "",
    @SerialName("available_streams") val availableStreams: List<AvailableStreamInfo> = emptyList(),
) {
    /** 展示名称：优先使用自定义备注名，其次主播名，最后回退到 URL。 */
    val displayTitle: String
        get() = nickName.ifBlank { hostName }.ifBlank { liveUrl }

    /** 排序权重：置顶优先，其次录制中 > 开播中 > 监控中 > 已停止。 */
    val sortPriority: Int
        get() = when {
            recording || recordingPreparing -> 0
            status -> 1
            listening -> 2
            else -> 3
        }
}

/**
 * 添加直播间请求元素，对应 POST /api/lives 的数组元素。
 */
@Serializable
data class AddLiveRequestItem(
    val url: String,
    val listen: Boolean = true,
    @SerialName("notify_only") val notifyOnly: Boolean = false,
)

/**
 * 修改直播间静态配置请求体，对应 PATCH /api/config/rooms/id/{id}。
 * 注意：监控开关的启停统一通过 GET /api/lives/{id}/start|stop 执行，避免配置与运行态脱节。
 */
@Serializable
data class UpdateRoomRequest(
    @SerialName("nick_name") val nickName: String? = null,
    val pinned: Boolean? = null,
    @SerialName("audio_only") val audioOnly: Boolean? = null,
    @SerialName("notify_only") val notifyOnly: Boolean? = null,
)

/**
 * 房间日志响应，对应 GET /api/lives/{id}/logs。
 */
@Serializable
data class LiveLogsResponse(
    val lines: List<String> = emptyList(),
    val total: Int = 0,
    @SerialName("max_lines") val maxLines: Int = 100,
)

/**
 * 房间历史事件响应，对应 GET /api/lives/{id}/history。
 */
@Serializable
data class LiveHistoryResponse(
    @SerialName("live_id") val liveId: String = "",
    val events: List<HistoryEvent> = emptyList(),
    val total: Int = 0,
    val page: Int = 1,
    @SerialName("page_size") val pageSize: Int = 20,
    @SerialName("total_pages") val totalPages: Int = 0,
)

@Serializable
data class HistoryEvent(
    val id: Long = 0,
    val type: String = "",
    val timestamp: String = "",
    val data: JsonElement? = null,
)

/**
 * FFmpeg 就绪状态，对应 GET /api/ffmpeg/status。
 */
@Serializable
data class FFmpegStatus(
    val state: String = "",
    val message: String = "",
    val source: String = "",
)

/**
 * OpenList 云上传状态，对应 GET /api/openlist/status。
 */
@Serializable
data class OpenListStatus(
    @SerialName("openlist_running") val running: Boolean = false,
    @SerialName("cloud_upload_enabled") val cloudUploadEnabled: Boolean = false,
    val errors: List<String> = emptyList(),
)
