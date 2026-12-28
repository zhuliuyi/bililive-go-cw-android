package com.zhuliuyi.bililivego.data

import com.zhuliuyi.bililivego.data.model.AddLiveRequestItem
import com.zhuliuyi.bililivego.data.model.AuthStatus
import com.zhuliuyi.bililivego.data.model.BatchDeleteFilesRequest
import com.zhuliuyi.bililivego.data.model.BatchDeleteItemResult
import com.zhuliuyi.bililivego.data.model.ChangePasswordRequest
import com.zhuliuyi.bililivego.data.model.CommonResp
import com.zhuliuyi.bililivego.data.model.FFmpegStatus
import com.zhuliuyi.bililivego.data.model.FileListResponse
import com.zhuliuyi.bililivego.data.model.FilePathUtils
import com.zhuliuyi.bililivego.data.model.LiveDetailResponse
import com.zhuliuyi.bililivego.data.model.LiveHistoryResponse
import com.zhuliuyi.bililivego.data.model.LiveInfo
import com.zhuliuyi.bililivego.data.model.LiveLogsResponse
import com.zhuliuyi.bililivego.data.model.LoginRequest
import com.zhuliuyi.bililivego.data.model.OpenListStatus
import com.zhuliuyi.bililivego.data.model.RenameFileRequest
import com.zhuliuyi.bililivego.data.model.ServerInfo
import com.zhuliuyi.bililivego.data.model.SwitchStreamRequest
import com.zhuliuyi.bililivego.data.model.UpdateRoomRequest
import com.zhuliuyi.bililivego.data.network.ApiClient
import com.zhuliuyi.bililivego.data.prefs.ServerPrefs
import retrofit2.Response
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/**
 * 服务端返回 401 未认证时抛出，供上层统一跳回登录页。
 */
class UnauthorizedException(message: String = "登录已过期，请重新登录") : Exception(message)

/**
 * 业务异常，携带可直接展示给用户的中文错误信息。
 */
class ApiException(message: String) : Exception(message)

data class BatchAddResult(
    val requestedCount: Int,
    val added: List<LiveInfo>,
)

class LiveRepository(
    val prefs: ServerPrefs,
    val apiClient: ApiClient,
) {
    private fun api(url: String = prefs.serverUrl) = apiClient.apiFor(url)

    suspend fun checkAuthStatus(serverUrl: String = prefs.serverUrl): Result<AuthStatus> =
        execute {
            val normalized = ServerPrefs.normalizeServerUrl(serverUrl)
            if (normalized.isEmpty()) throw ApiException("请先填写服务器地址")
            val resp = api(normalized).getAuthStatus()
            parseBody(resp, "检查服务器认证状态失败")
        }

    suspend fun login(username: String, password: String): Result<Unit> = execute {
        val resp = api().login(LoginRequest(username = username.trim(), password = password))
        if (!resp.isSuccessful) {
            throw ApiException(extractErrorMessage(resp, "登录失败"))
        }
        prefs.lastUsername = username
    }

    suspend fun logout(): Result<Unit> = execute {
        val targetUrl = prefs.serverUrl
        runCatching { api(targetUrl).logout() }
        apiClient.cookieJar.clearForUrl(targetUrl)
    }

    suspend fun changePassword(
        currentPassword: String,
        newUsername: String,
        newPassword: String,
    ): Result<Unit> = execute {
        val resp = api().changePassword(
            ChangePasswordRequest(
                currentPassword = currentPassword,
                newUsername = newUsername.trim(),
                newPassword = newPassword,
            )
        )
        parseEmpty(resp, "修改密码失败")
        if (newUsername.isNotBlank()) {
            prefs.lastUsername = newUsername.trim()
        }
    }

    fun clearLocalSession(serverUrl: String = prefs.serverUrl) {
        apiClient.cookieJar.clearForUrl(serverUrl)
    }

    suspend fun getServerInfo(): Result<ServerInfo> = execute {
        parseBody(api().getInfo(), "获取服务器信息失败")
    }

    suspend fun getFFmpegStatus(): Result<FFmpegStatus> = execute {
        parseBody(api().getFFmpegStatus(), "获取 FFmpeg 状态失败")
    }

    suspend fun retryFFmpeg(): Result<Unit> = execute {
        parseEmpty(api().retryFFmpeg(), "触发 FFmpeg 重试失败")
    }

    suspend fun getOpenListStatus(): Result<OpenListStatus> = execute {
        parseBody(api().getOpenListStatus(), "获取 OpenList 状态失败")
    }

    suspend fun getLives(): Result<List<LiveInfo>> = execute {
        parseBody(api().getAllLives(), "获取直播间列表失败")
    }

    suspend fun getLiveDetail(id: String): Result<LiveDetailResponse> = execute {
        parseBody(api().getLive(id), "获取直播间详情失败")
    }

    suspend fun addLives(
        rawUrls: String,
        listen: Boolean,
        notifyOnly: Boolean,
    ): Result<BatchAddResult> = execute {
        val urls = parseRoomUrls(rawUrls)
        if (urls.isEmpty()) throw ApiException("请输入至少一个有效的直播间链接")
        val items = urls.map {
            AddLiveRequestItem(url = it, listen = listen, notifyOnly = notifyOnly)
        }
        val created = parseBody(api().addLives(items), "添加直播间失败")
        if (created.isEmpty()) {
            throw ApiException("添加失败，请检查链接是否有效或直播间已存在")
        }
        BatchAddResult(requestedCount = urls.size, added = created)
    }

    suspend fun removeLive(id: String): Result<Unit> = execute {
        parseEmpty(api().removeLive(id), "删除直播间失败")
    }

    suspend fun updateRoom(id: String, updates: UpdateRoomRequest): Result<Unit> = execute {
        parseEmpty(api().updateRoomConfig(id, updates), "修改直播间配置失败")
    }

    suspend fun startListening(id: String): Result<Unit> = execute {
        parseEmpty(api().performLiveAction(id, "start"), "开启监控失败")
    }

    suspend fun stopListening(id: String): Result<Unit> = execute {
        parseEmpty(api().performLiveAction(id, "stop"), "停止监控失败")
    }

    suspend fun forceRefresh(id: String): Result<Unit> = execute {
        parseEmpty(api().performLiveAction(id, "forceRefresh"), "刷新直播间状态失败")
    }

    suspend fun startRecord(id: String): Result<Unit> = execute {
        parseEmpty(api().startRecordDirect(id), "开始录制失败")
    }

    suspend fun stopRecord(id: String): Result<Unit> = execute {
        parseEmpty(api().stopRecordDirect(id), "停止录制失败")
    }

    suspend fun switchStream(
        id: String,
        quality: String,
        attributes: Map<String, String>,
    ): Result<Unit> = execute {
        parseEmpty(
            api().switchStream(id, SwitchStreamRequest(quality = quality, attributes = attributes)),
            "切换清晰度失败",
        )
    }

    suspend fun getLiveLogs(id: String, lines: Int = 150): Result<LiveLogsResponse> = execute {
        parseBody(api().getLiveLogs(id, lines), "获取房间日志失败")
    }

    suspend fun getLiveHistory(
        id: String,
        page: Int = 1,
        pageSize: Int = 20,
    ): Result<LiveHistoryResponse> = execute {
        parseBody(api().getLiveHistory(id, page, pageSize), "获取历史记录失败")
    }

    suspend fun getFiles(relPath: String = ""): Result<FileListResponse> = execute {
        val encoded = FilePathUtils.encodePathSegments(relPath)
        val body = parseBody(api().getFileList(encoded), "获取录制文件列表失败")
        if (body.errNo != 0 || body.errMsg.isNotBlank()) {
            throw ApiException(body.errMsg.ifBlank { "获取录制文件列表失败 (code=${body.errNo})" })
        }
        body
    }

    suspend fun renameFile(relPath: String, newName: String): Result<Unit> = execute {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) throw ApiException("新名称不能为空")
        if (trimmed.contains('/') || trimmed.contains('\\') || trimmed == "." || trimmed == "..") {
            throw ApiException("名称不能包含斜杠或非法路径字符")
        }
        val encoded = FilePathUtils.encodePathSegments(relPath)
        val body = parseBody(api().renameFile(encoded, RenameFileRequest(trimmed)), "重命名失败")
        if (body.errNo != 0 || body.errMsg.isNotBlank()) {
            throw ApiException(body.errMsg.ifBlank { "重命名失败 (code=${body.errNo})" })
        }
    }

    suspend fun deleteFile(relPath: String): Result<Unit> = execute {
        val encoded = FilePathUtils.encodePathSegments(relPath)
        val body = parseBody(api().deleteFile(encoded), "删除失败")
        if (body.errNo != 0 || body.errMsg.isNotBlank()) {
            throw ApiException(body.errMsg.ifBlank { "删除失败 (code=${body.errNo})" })
        }
    }

    suspend fun batchDeleteFiles(relPaths: List<String>): Result<List<BatchDeleteItemResult>> = execute {
        if (relPaths.isEmpty()) throw ApiException("请先选择要删除的文件")
        val body = parseBody(
            api().batchDeleteFiles(BatchDeleteFilesRequest(relPaths)),
            "批量删除失败",
        )
        if (body.errNo != 0 || body.errMsg.isNotBlank()) {
            throw ApiException(body.errMsg.ifBlank { "批量删除失败 (code=${body.errNo})" })
        }
        body.data
    }

    private suspend fun <T> execute(block: suspend () -> T): Result<T> {
        return try {
            Result.success(block())
        } catch (e: UnauthorizedException) {
            Result.failure(e)
        } catch (e: ApiException) {
            Result.failure(e)
        } catch (_: SocketTimeoutException) {
            Result.failure(ApiException("连接超时，请检查内网穿透是否正常"))
        } catch (_: UnknownHostException) {
            Result.failure(ApiException("无法解析服务器地址，请检查域名或网络"))
        } catch (e: IllegalArgumentException) {
            Result.failure(ApiException("服务器地址格式不正确：${e.message.orEmpty()}"))
        } catch (e: IOException) {
            Result.failure(ApiException("网络错误：${e.message ?: "无法连接到服务器"}"))
        } catch (e: Exception) {
            Result.failure(ApiException(e.message ?: "未知错误"))
        }
    }

    private fun <T> parseBody(resp: Response<T>, fallback: String): T {
        if (resp.code() == 401) {
            throw UnauthorizedException()
        }
        if (!resp.isSuccessful) {
            throw ApiException(extractErrorMessage(resp, fallback))
        }
        return resp.body() ?: throw ApiException("$fallback：返回内容为空")
    }

    private fun parseEmpty(resp: Response<Unit>, fallback: String) {
        if (resp.code() == 401) {
            throw UnauthorizedException()
        }
        if (!resp.isSuccessful) {
            throw ApiException(extractErrorMessage(resp, fallback))
        }
    }

    private fun extractErrorMessage(resp: Response<*>, fallback: String): String {
        val raw = runCatching { resp.errorBody()?.string() }.getOrNull().orEmpty()
        if (raw.isNotBlank()) {
            val parsed = runCatching {
                apiClient.json.decodeFromString(CommonResp.serializer(), raw)
            }.getOrNull()
            if (parsed != null && parsed.errMsg.isNotBlank()) {
                return parsed.errMsg
            }
        }
        return "$fallback (HTTP ${resp.code()})"
    }

    companion object {
        /** 解析单行或多行输入的直播间链接，去重并过滤空行。 */
        fun parseRoomUrls(raw: String): List<String> {
            return raw.lines()
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
        }
    }
}
