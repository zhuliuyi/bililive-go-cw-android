package com.zhuliuyi.bililivego.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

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
 * 服务器基础信息，对应 GET /api/info。
 */
@Serializable
data class ServerInfo(
    @SerialName("app_name") val appName: String = "",
    @SerialName("app_version") val appVersion: String = "",
    @SerialName("go_version") val goVersion: String = "",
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
) {
    /** 展示名称：优先使用自定义备注名，其次主播名，最后回退到 URL。 */
    val displayTitle: String
        get() = nickName.ifBlank { hostName }.ifBlank { liveUrl }

    /** 是否处于「已开播且非异常」的直播状态。 */
    val isLiveNow: Boolean get() = status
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
 * 修改直播间配置请求体，对应 PATCH /api/config/rooms/id/{id}。
 */
@Serializable
data class UpdateRoomRequest(
    @SerialName("nick_name") val nickName: String? = null,
    val pinned: Boolean? = null,
    @SerialName("audio_only") val audioOnly: Boolean? = null,
    @SerialName("notify_only") val notifyOnly: Boolean? = null,
    @SerialName("is_listening") val isListening: Boolean? = null,
)
