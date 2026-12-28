package com.zhuliuyi.bililivego.data

import com.zhuliuyi.bililivego.data.model.AddLiveRequestItem
import com.zhuliuyi.bililivego.data.model.AuthStatus
import com.zhuliuyi.bililivego.data.model.CommonResp
import com.zhuliuyi.bililivego.data.model.LiveInfo
import com.zhuliuyi.bililivego.data.model.LoginRequest
import com.zhuliuyi.bililivego.data.model.ServerInfo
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

class LiveRepository(
    val prefs: ServerPrefs,
    private val apiClient: ApiClient,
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
        parseEmpty(resp, "登录失败")
        prefs.lastUsername = username
    }

    suspend fun logout(): Result<Unit> = execute {
        runCatching { api().logout() }
        apiClient.cookieJar.clear()
    }

    fun clearLocalSession() {
        apiClient.cookieJar.clear()
    }

    suspend fun getServerInfo(): Result<ServerInfo> = execute {
        parseBody(api().getInfo(), "获取服务器信息失败")
    }

    suspend fun getLives(): Result<List<LiveInfo>> = execute {
        parseBody(api().getAllLives(), "获取直播间列表失败")
    }

    suspend fun addLive(url: String, listen: Boolean, notifyOnly: Boolean): Result<List<LiveInfo>> =
        execute {
            val trimmed = url.trim()
            if (trimmed.isEmpty()) throw ApiException("直播间链接不能为空")
            val resp = api().addLives(
                listOf(AddLiveRequestItem(url = trimmed, listen = listen, notifyOnly = notifyOnly))
            )
            val created = parseBody(resp, "添加直播间失败")
            if (created.isEmpty()) {
                throw ApiException("添加失败，请检查直播间链接是否有效或已存在")
            }
            created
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
}
