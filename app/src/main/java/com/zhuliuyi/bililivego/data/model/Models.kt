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
    @SerialName("direct_record_only") val directRecordOnly: Boolean = false,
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
 * 单个直播间详细信息，对应 GET /api/lives/{id}。
 */
@Serializable
data class LiveDetailResponse(
    @SerialName("live_id") val liveId: String = "",
    @SerialName("host_name") val hostName: String = "",
    @SerialName("room_name") val roomName: String = "",
    val status: Boolean = false,
    val listening: Boolean = false,
    val recording: Boolean = false,
    @SerialName("recording_preparing") val recordingPreparing: Boolean = false,
    @SerialName("direct_record_only") val directRecordOnly: Boolean = false,
    @SerialName("raw_url") val rawUrl: String = "",
    val platform: String = "",
    @SerialName("live_start_time") val liveStartTime: String = "",
    @SerialName("last_record_time") val lastRecordTime: String = "",
    @SerialName("recorder_status") val recorderStatus: RecorderStatus? = null,
    @SerialName("available_streams") val availableStreams: List<AvailableStreamInfo> = emptyList(),
)

/**
 * 录制器实时状态，对应 recorder.GetStatus() 返回的 map。
 */
@Serializable
data class RecorderStatus(
    @SerialName("recording_error") val recordingError: String = "",
    @SerialName("stream_quality") val streamQuality: String = "",
    @SerialName("stream_quality_name") val streamQualityName: String = "",
    @SerialName("stream_description") val streamDescription: String = "",
    @SerialName("stream_resolution") val streamResolution: String = "",
    @SerialName("stream_format") val streamFormat: String = "",
    @SerialName("stream_bitrate") val streamBitrate: String = "",
    @SerialName("stream_fps") val streamFps: String = "",
    @SerialName("stream_codec") val streamCodec: String = "",
    @SerialName("probe_status") val probeStatus: String = "",
    @SerialName("actual_resolution") val actualResolution: String = "",
    @SerialName("actual_video_codec") val actualVideoCodec: String = "",
    @SerialName("actual_audio_codec") val actualAudioCodec: String = "",
    @SerialName("actual_video_bitrate") val actualVideoBitrate: String = "",
    @SerialName("actual_frame_rate") val actualFrameRate: String = "",
    @SerialName("resolution_match") val resolutionMatch: Boolean? = null,
    @SerialName("probe_message") val probeMessage: String = "",
    val bitrate: String = "",
    val speed: String = "",
    @SerialName("file_size") val fileSize: String = "",
    @SerialName("file_path") val filePath: String = "",
    @SerialName("stream_url") val streamUrl: String = "",
    @SerialName("stream_headers") val streamHeaders: Map<String, String> = emptyMap(),
)

/**
 * SSE recorder_status 事件外层载荷，对应 src/servers/sse.go 中的 SSEMessage。
 */
@Serializable
data class SseRecorderStatusEnvelope(
    @SerialName("room_id") val roomId: String = "",
    val data: RecorderStatus? = null,
)

/**
 * 录制速度与文件大小格式化工具（与 Bililive-go WebUI 保持一致）。
 */
object RecordingFormatters {
    private val bitrateRegex = Regex("""([\d.]+)\s*(k?bits/s)""", RegexOption.IGNORE_CASE)

    fun formatDownloadSpeed(bitrateStr: String, fallbackSpeed: String = ""): String {
        val cleanFallback = fallbackSpeed.trim().takeUnless { it.equals("N/A", ignoreCase = true) }.orEmpty()
        if (bitrateStr.isBlank()) return cleanFallback
        val match = bitrateRegex.find(bitrateStr) ?: return cleanFallback
        var bitsPerSec = match.groupValues[1].toDoubleOrNull() ?: return cleanFallback
        val unit = match.groupValues[2].lowercase()
        if (unit.startsWith("k")) {
            bitsPerSec *= 1000.0
        }
        val bytesPerSec = bitsPerSec / 8.0
        val mbPerSec = bytesPerSec / (1024.0 * 1024.0)
        val kbPerSec = bytesPerSec / 1024.0
        return if (mbPerSec >= 1.0) {
            String.format(java.util.Locale.US, "%.2f MB/s", mbPerSec)
        } else {
            String.format(java.util.Locale.US, "%.2f KB/s", kbPerSec)
        }
    }

    fun formatFileSize(sizeStr: String): String {
        val bytes = sizeStr.trim().toLongOrNull() ?: return "未知"
        if (bytes < 0) return "未知"
        val units = arrayOf("B", "KB", "MB", "GB", "TB")
        var size = bytes.toDouble()
        var idx = 0
        while (size >= 1024.0 && idx < units.lastIndex) {
            size /= 1024.0
            idx++
        }
        return String.format(java.util.Locale.US, "%.2f %s", size, units[idx])
    }

    fun extractFileName(filePath: String): String {
        if (filePath.isBlank()) return ""
        return filePath.substringAfterLast('/').substringAfterLast('\\').ifBlank { filePath }
    }
}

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

/**
 * 录制文件/目录条目，对应 GET /api/file/{path} 返回的 files 元素。
 */
@Serializable
data class FileEntry(
    @SerialName("is_folder") val isFolder: Boolean = false,
    val name: String = "",
    @SerialName("last_modified") val lastModified: Long = 0L,
    val size: Long = 0L,
    @SerialName("subtitle_file") val subtitleFile: String = "",
    val uploaded: Boolean = false,
)

/**
 * 目录文件列表响应，对应 GET /api/file/{path}。
 * 服务端出错时可能返回 HTTP 200 + err_no / err_msg。
 */
@Serializable
data class FileListResponse(
    val files: List<FileEntry> = emptyList(),
    val path: String = "",
    @SerialName("err_no") val errNo: Int = 0,
    @SerialName("err_msg") val errMsg: String = "",
)

/**
 * 重命名请求体，对应 PUT /api/file/{path}。
 * 注意：对文件重命名时服务端会自动拼接原扩展名，new_name 仅传不含扩展名的基名。
 */
@Serializable
data class RenameFileRequest(
    @SerialName("new_name") val newName: String,
)

@Serializable
data class BatchDeleteFilesRequest(
    val paths: List<String>,
)

@Serializable
data class BatchDeleteItemResult(
    val path: String = "",
    val success: Boolean = false,
    val message: String = "",
)

@Serializable
data class BatchDeleteFilesResponse(
    @SerialName("err_no") val errNo: Int = 0,
    @SerialName("err_msg") val errMsg: String = "",
    val data: List<BatchDeleteItemResult> = emptyList(),
)

/**
 * 文件路径拼接、URL 段编码与文件名拆分工具。
 */
object FilePathUtils {
    /** 拼接当前相对目录与子项名称，统一使用正斜杠且不带首尾斜杠。 */
    fun joinPath(parentDir: String, name: String): String {
        val cleanParent = parentDir.trim().trim('/')
        val cleanName = name.trim().trim('/')
        return when {
            cleanParent.isEmpty() -> cleanName
            cleanName.isEmpty() -> cleanParent
            else -> "$cleanParent/$cleanName"
        }
    }

    /** 获取上级目录路径（根目录返回空串）。 */
    fun parentPath(relPath: String): String {
        val clean = relPath.trim().trim('/')
        if (clean.isEmpty() || !clean.contains('/')) return ""
        return clean.substringBeforeLast('/')
    }

    /** 按路径段逐段进行 RFC 3986 路径编码（保留 `/` 分隔符，空格编码为 `%20`）。 */
    fun encodePathSegments(relPath: String): String {
        val clean = relPath.trim().trim('/')
        if (clean.isEmpty()) return ""
        return clean.split('/')
            .filter { it.isNotEmpty() }
            .joinToString("/") { segment ->
                java.net.URLEncoder.encode(segment, "UTF-8")
                    .replace("+", "%20")
                    .replace("%21", "!")
                    .replace("%27", "'")
                    .replace("%28", "(")
                    .replace("%29", ")")
                    .replace("%7E", "~")
            }
    }

    /** 拆分文件名为 (基名, 扩展名含点号)，例如 `demo.flv` -> `("demo", ".flv")`；目录返回 `(name, "")`。 */
    fun splitNameAndExtension(name: String, isFolder: Boolean): Pair<String, String> {
        if (isFolder) return name to ""
        val dot = name.lastIndexOf('.')
        if (dot <= 0 || dot == name.lastIndex) return name to ""
        return name.substring(0, dot) to name.substring(dot)
    }

    fun formatTimestamp(epochSeconds: Long): String {
        if (epochSeconds <= 0L) return ""
        val fmt = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.getDefault())
        return fmt.format(java.util.Date(epochSeconds * 1000L))
    }
}
