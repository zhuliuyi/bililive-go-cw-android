package com.zhuliuyi.bililivego.data.network

import com.zhuliuyi.bililivego.data.model.AddLiveRequestItem
import com.zhuliuyi.bililivego.data.model.AuthStatus
import com.zhuliuyi.bililivego.data.model.BatchDeleteFilesRequest
import com.zhuliuyi.bililivego.data.model.BatchDeleteFilesResponse
import com.zhuliuyi.bililivego.data.model.ChangePasswordRequest
import com.zhuliuyi.bililivego.data.model.CommonResp
import com.zhuliuyi.bililivego.data.model.FFmpegStatus
import com.zhuliuyi.bililivego.data.model.FileListResponse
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
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * Bililive-go-cw REST API 接口定义。
 */
interface BililiveApi {
    @GET("api/auth/status")
    suspend fun getAuthStatus(): Response<AuthStatus>

    @POST("api/auth/login")
    suspend fun login(@Body request: LoginRequest): Response<Unit>

    @POST("api/auth/logout")
    suspend fun logout(): Response<Unit>

    @POST("api/auth/change-password")
    suspend fun changePassword(@Body request: ChangePasswordRequest): Response<Unit>

    @GET("api/info")
    suspend fun getInfo(): Response<ServerInfo>

    @GET("api/ffmpeg/status")
    suspend fun getFFmpegStatus(): Response<FFmpegStatus>

    @POST("api/ffmpeg/retry")
    suspend fun retryFFmpeg(): Response<Unit>

    @GET("api/openlist/status")
    suspend fun getOpenListStatus(): Response<OpenListStatus>

    @GET("api/lives")
    suspend fun getAllLives(): Response<List<LiveInfo>>

    @GET("api/lives/{id}")
    suspend fun getLive(@Path("id") id: String): Response<LiveDetailResponse>

    @POST("api/lives")
    suspend fun addLives(@Body items: List<AddLiveRequestItem>): Response<List<LiveInfo>>

    @DELETE("api/lives/{id}")
    suspend fun removeLive(@Path("id") id: String): Response<Unit>

    @PATCH("api/config/rooms/id/{id}")
    suspend fun updateRoomConfig(
        @Path("id") id: String,
        @Body updates: UpdateRoomRequest,
    ): Response<Unit>

    @GET("api/lives/{id}/{action}")
    suspend fun performLiveAction(
        @Path("id") id: String,
        @Path("action") action: String,
    ): Response<Unit>

    @POST("api/lives/{id}/startRecord")
    suspend fun startRecordDirect(@Path("id") id: String): Response<Unit>

    @POST("api/lives/{id}/stopRecord")
    suspend fun stopRecordDirect(@Path("id") id: String): Response<Unit>

    @POST("api/lives/{id}/switchStream")
    suspend fun switchStream(
        @Path("id") id: String,
        @Body request: SwitchStreamRequest,
    ): Response<Unit>

    @GET("api/lives/{id}/logs")
    suspend fun getLiveLogs(
        @Path("id") id: String,
        @Query("lines") lines: Int = 150,
    ): Response<LiveLogsResponse>

    @GET("api/lives/{id}/history")
    suspend fun getLiveHistory(
        @Path("id") id: String,
        @Query("page") page: Int = 1,
        @Query("page_size") pageSize: Int = 20,
    ): Response<LiveHistoryResponse>

    @GET("api/file/{path}")
    suspend fun getFileList(
        @Path(value = "path", encoded = true) encodedPath: String,
    ): Response<FileListResponse>

    @PUT("api/file/{path}")
    suspend fun renameFile(
        @Path(value = "path", encoded = true) encodedPath: String,
        @Body request: RenameFileRequest,
    ): Response<CommonResp>

    @DELETE("api/file/{path}")
    suspend fun deleteFile(
        @Path(value = "path", encoded = true) encodedPath: String,
    ): Response<CommonResp>

    @POST("api/batch/file/delete")
    suspend fun batchDeleteFiles(
        @Body request: BatchDeleteFilesRequest,
    ): Response<BatchDeleteFilesResponse>
}
