package com.zhuliuyi.bililivego.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.zhuliuyi.bililivego.data.LiveRepository
import com.zhuliuyi.bililivego.data.UnauthorizedException
import com.zhuliuyi.bililivego.data.model.AvailableStreamInfo
import com.zhuliuyi.bililivego.data.model.FFmpegStatus
import com.zhuliuyi.bililivego.data.model.HistoryEvent
import com.zhuliuyi.bililivego.data.model.LiveDetailResponse
import com.zhuliuyi.bililivego.data.model.LiveInfo
import com.zhuliuyi.bililivego.data.model.OpenListStatus
import com.zhuliuyi.bililivego.data.model.ServerInfo
import com.zhuliuyi.bililivego.data.model.ServerProfile
import com.zhuliuyi.bililivego.data.model.SseRecorderStatusEnvelope
import com.zhuliuyi.bililivego.data.model.UpdateRoomRequest
import com.zhuliuyi.bililivego.data.network.SseConnectionState
import com.zhuliuyi.bililivego.data.network.SseManager
import com.zhuliuyi.bililivego.data.prefs.ServerPrefs
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AppScreen {
    Loading,
    Connect,
    Login,
    Home,
}

enum class HomeTab(val label: String) {
    Lives("直播间"),
    Server("服务器"),
}

data class RoomDetailState(
    val roomId: String,
    val detail: LiveDetailResponse? = null,
    val isLoadingDetail: Boolean = false,
    val detailError: String? = null,
    val logs: List<String> = emptyList(),
    val isLoadingLogs: Boolean = false,
    val logsError: String? = null,
    val history: List<HistoryEvent> = emptyList(),
    val isLoadingHistory: Boolean = false,
    val historyError: String? = null,
)

data class MainUiState(
    val screen: AppScreen = AppScreen.Loading,
    val currentTab: HomeTab = HomeTab.Lives,
    val serverUrl: String = "",
    val savedServers: List<ServerProfile> = emptyList(),
    val username: String = "admin",
    val authEnabled: Boolean = false,
    val isBusy: Boolean = false,
    val isRefreshing: Boolean = false,
    val operatingRoomIds: Set<String> = emptySet(),
    val errorMessage: String? = null,
    val serverInfo: ServerInfo? = null,
    val ffmpegStatus: FFmpegStatus? = null,
    val openListStatus: OpenListStatus? = null,
    val sseState: SseConnectionState = SseConnectionState.Disconnected,
    val lives: List<LiveInfo> = emptyList(),
    val searchQuery: String = "",
    val filter: RoomFilter = RoomFilter.All,
    val detailState: RoomDetailState? = null,
) {
    val filteredLives: List<LiveInfo>
        get() = RoomListOrganizer.filterAndSort(lives, filter, searchQuery)

    val selectedDetailRoom: LiveInfo?
        get() = detailState?.let { ds -> lives.firstOrNull { it.id == ds.roomId } }
}

class MainViewModel(private val repo: LiveRepository) : ViewModel() {
    private val sseManager = SseManager(repo.apiClient, viewModelScope)

    private val _uiState = MutableStateFlow(
        MainUiState(
            serverUrl = repo.prefs.serverUrl,
            savedServers = repo.prefs.getSavedServers(),
            username = repo.prefs.lastUsername,
        )
    )
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private val _toast = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toast: SharedFlow<String> = _toast.asSharedFlow()

    /** 会话代数：切换服务器、登出或 401 时递增，丢弃所有过期协程结果。 */
    private var sessionEpoch: Long = 0L

    private var sseDebounceJob: Job? = null
    private var livesJob: Job? = null
    private var systemStatusJob: Job? = null
    private var detailInfoJob: Job? = null
    private var detailLogsJob: Job? = null
    private var detailHistoryJob: Job? = null

    private var isInForeground: Boolean = true
    private var hasEnteredBackground: Boolean = false

    init {
        observeSse()
        bootstrap()
    }

    private fun observeSse() {
        viewModelScope.launch {
            sseManager.state.collect { connState ->
                _uiState.update { it.copy(sseState = connState) }
            }
        }
        viewModelScope.launch {
            sseManager.unauthorized.collect {
                handleUnauthorized("登录已过期，请重新登录")
            }
        }
        viewModelScope.launch {
            sseManager.events.collect { event ->
                when (event.type) {
                    "live_update", "list_change" -> scheduleDebouncedRefresh()
                    "recorder_status" -> handleRecorderStatusSse(event.data)
                    "ffmpeg_status" -> loadSystemStatus()
                }
            }
        }
    }

    /** 仅当房间详情抽屉正打开且命中当前正在录制的房间时，直接增量更新实时录制状态。 */
    private fun handleRecorderStatusSse(rawData: String) {
        val currentDetail = _uiState.value.detailState ?: return
        val envelope = runCatching {
            repo.apiClient.json.decodeFromString(SseRecorderStatusEnvelope.serializer(), rawData)
        }.getOrNull() ?: return
        if (envelope.roomId != currentDetail.roomId || envelope.data == null) return
        _uiState.update { state ->
            val ds = state.detailState ?: return@update state
            if (ds.roomId != envelope.roomId) return@update state
            val room = state.selectedDetailRoom
            if (room != null && !room.recording && !room.recordingPreparing) {
                return@update state
            }
            val base = ds.detail ?: LiveDetailResponse(
                liveId = ds.roomId,
                hostName = room?.hostName.orEmpty(),
                roomName = room?.roomName.orEmpty(),
                status = room?.status ?: true,
                listening = room?.listening ?: false,
                recording = room?.recording ?: true,
                recordingPreparing = room?.recordingPreparing ?: false,
                rawUrl = room?.liveUrl.orEmpty(),
                platform = room?.platformCnName.orEmpty(),
                liveStartTime = room?.lastStartTime.orEmpty(),
            )
            state.copy(
                detailState = ds.copy(
                    detail = base.copy(recorderStatus = envelope.data),
                )
            )
        }
    }

    private fun scheduleDebouncedRefresh() {
        val epoch = sessionEpoch
        sseDebounceJob?.cancel()
        sseDebounceJob = viewModelScope.launch {
            delay(450)
            if (epoch == sessionEpoch && _uiState.value.screen == AppScreen.Home) {
                loadLives(showRefreshIndicator = false)
                _uiState.value.detailState?.roomId?.let { openId ->
                    loadDetailInfoOnly(openId)
                }
            }
        }
    }

    private fun cancelInFlightJobs() {
        sseDebounceJob?.cancel()
        sseDebounceJob = null
        livesJob?.cancel()
        livesJob = null
        systemStatusJob?.cancel()
        systemStatusJob = null
        detailInfoJob?.cancel()
        detailInfoJob = null
        detailLogsJob?.cancel()
        detailLogsJob = null
        detailHistoryJob?.cancel()
        detailHistoryJob = null
    }

    fun onAppForeground() {
        isInForeground = true
        if (!hasEnteredBackground) return
        hasEnteredBackground = false
        val state = _uiState.value
        if (state.screen == AppScreen.Home && state.serverUrl.isNotBlank()) {
            sseManager.start(state.serverUrl)
            loadLives(showRefreshIndicator = false)
        }
    }

    fun onAppBackground() {
        isInForeground = false
        hasEnteredBackground = true
        sseDebounceJob?.cancel()
        sseDebounceJob = null
        sseManager.stop()
    }

    override fun onCleared() {
        cancelInFlightJobs()
        sseManager.stop()
        super.onCleared()
    }

    private fun bootstrap() {
        val savedUrl = repo.prefs.serverUrl
        if (savedUrl.isBlank()) {
            _uiState.update { it.copy(screen = AppScreen.Connect) }
            return
        }
        val epoch = ++sessionEpoch
        viewModelScope.launch {
            _uiState.update { it.copy(screen = AppScreen.Loading, errorMessage = null) }
            repo.checkAuthStatus(savedUrl)
                .onSuccess { auth ->
                    if (epoch != sessionEpoch) return@onSuccess
                    _uiState.update {
                        it.copy(
                            serverUrl = savedUrl,
                            authEnabled = auth.enabled,
                            username = auth.username.ifBlank { repo.prefs.lastUsername },
                        )
                    }
                    if (!auth.enabled || auth.authenticated) {
                        enterHome(savedUrl)
                    } else {
                        _uiState.update { it.copy(screen = AppScreen.Login) }
                    }
                }
                .onFailure { err ->
                    if (epoch != sessionEpoch) return@onFailure
                    _uiState.update {
                        it.copy(
                            screen = AppScreen.Connect,
                            errorMessage = err.message ?: "无法连接到服务器",
                        )
                    }
                }
        }
    }

    fun connectServer(rawUrl: String, profileName: String = "") {
        if (_uiState.value.isBusy) return
        val normalized = ServerPrefs.normalizeServerUrl(rawUrl)
        if (normalized.isBlank()) {
            _uiState.update { it.copy(errorMessage = "请输入服务器地址") }
            return
        }
        val requestEpoch = sessionEpoch

        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null) }
            repo.checkAuthStatus(normalized)
                .onSuccess { auth ->
                    if (requestEpoch != sessionEpoch) return@onSuccess
                    val isSwitching = repo.prefs.serverUrl != normalized
                    if (isSwitching) {
                        sessionEpoch++
                        sseManager.stop()
                        cancelInFlightJobs()
                    }
                    repo.prefs.serverUrl = normalized
                    val updatedServers = repo.prefs.saveServerProfile(profileName, normalized)
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            isRefreshing = false,
                            operatingRoomIds = if (isSwitching) emptySet() else it.operatingRoomIds,
                            serverUrl = normalized,
                            savedServers = updatedServers,
                            authEnabled = auth.enabled,
                            username = auth.username.ifBlank { repo.prefs.lastUsername },
                            lives = if (isSwitching) emptyList() else it.lives,
                            serverInfo = if (isSwitching) null else it.serverInfo,
                            ffmpegStatus = if (isSwitching) null else it.ffmpegStatus,
                            openListStatus = if (isSwitching) null else it.openListStatus,
                            detailState = if (isSwitching) null else it.detailState,
                        )
                    }
                    if (!auth.enabled || auth.authenticated) {
                        enterHome(normalized)
                    } else {
                        _uiState.update {
                            it.copy(
                                screen = AppScreen.Login,
                                lives = emptyList(),
                                serverInfo = null,
                                ffmpegStatus = null,
                                openListStatus = null,
                                detailState = null,
                            )
                        }
                    }
                }
                .onFailure { err ->
                    if (requestEpoch != sessionEpoch) return@onFailure
                    val message = err.message ?: "连接失败，请检查地址与网络"
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            errorMessage = message,
                        )
                    }
                    if (_uiState.value.screen == AppScreen.Home) {
                        _toast.tryEmit(message)
                    }
                }
        }
    }

    fun removeSavedServer(url: String) {
        val updated = repo.prefs.removeServerProfile(url)
        _uiState.update { it.copy(savedServers = updated) }
    }

    fun login(username: String, password: String) {
        if (_uiState.value.isBusy) return
        if (username.isBlank() || password.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "请输入用户名和密码") }
            return
        }
        val epoch = sessionEpoch
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null) }
            repo.login(username, password)
                .onSuccess {
                    if (epoch != sessionEpoch) return@onSuccess
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            username = username.trim(),
                            errorMessage = null,
                        )
                    }
                    enterHome(_uiState.value.serverUrl)
                }
                .onFailure { err ->
                    if (epoch != sessionEpoch) return@onFailure
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            errorMessage = err.message ?: "登录失败",
                        )
                    }
                }
        }
    }

    private fun enterHome(serverUrl: String) {
        _uiState.update {
            it.copy(
                screen = AppScreen.Home,
                currentTab = HomeTab.Lives,
                errorMessage = null,
            )
        }
        if (isInForeground && serverUrl.isNotBlank()) {
            sseManager.start(serverUrl)
        }
        loadLives(showRefreshIndicator = false)
        loadSystemStatus()
    }

    fun selectTab(tab: HomeTab) {
        _uiState.update { it.copy(currentTab = tab) }
        if (tab == HomeTab.Server) {
            loadSystemStatus()
        }
    }

    fun switchServer() {
        sessionEpoch++
        sseManager.stop()
        cancelInFlightJobs()
        _uiState.update {
            it.copy(
                screen = AppScreen.Connect,
                isBusy = false,
                isRefreshing = false,
                operatingRoomIds = emptySet(),
                errorMessage = null,
                lives = emptyList(),
                serverInfo = null,
                ffmpegStatus = null,
                openListStatus = null,
                detailState = null,
            )
        }
    }

    fun logout(showToast: Boolean = true) {
        if (_uiState.value.isBusy) return
        sessionEpoch++
        sseManager.stop()
        cancelInFlightJobs()
        _uiState.update { it.copy(isBusy = true) }
        viewModelScope.launch {
            repo.logout()
            _uiState.update {
                it.copy(
                    screen = if (it.authEnabled) AppScreen.Login else AppScreen.Connect,
                    isBusy = false,
                    isRefreshing = false,
                    operatingRoomIds = emptySet(),
                    lives = emptyList(),
                    serverInfo = null,
                    ffmpegStatus = null,
                    openListStatus = null,
                    detailState = null,
                    errorMessage = null,
                )
            }
            if (showToast) {
                _toast.tryEmit("已退出登录")
            }
        }
    }

    fun changePassword(
        currentPassword: String,
        newUsername: String,
        newPassword: String,
        onSuccess: () -> Unit,
    ) {
        if (_uiState.value.isBusy) return
        val epoch = sessionEpoch
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            repo.changePassword(currentPassword, newUsername, newPassword)
                .onSuccess {
                    if (epoch != sessionEpoch) return@onSuccess
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            username = newUsername.trim().ifBlank { it.username },
                        )
                    }
                    onSuccess()
                    _toast.tryEmit("密码已更新，请重新登录")
                    logout(showToast = false)
                }
                .onFailure { err ->
                    if (epoch != sessionEpoch) return@onFailure
                    _uiState.update { it.copy(isBusy = false) }
                    handleFailure(err)
                }
        }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun setSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun setFilter(filter: RoomFilter) {
        _uiState.update { it.copy(filter = filter) }
    }

    fun refreshLives() {
        loadLives(showRefreshIndicator = true)
    }

    fun loadSystemStatus() {
        val epoch = sessionEpoch
        systemStatusJob?.cancel()
        systemStatusJob = viewModelScope.launch {
            repo.getServerInfo()
                .onSuccess { info ->
                    if (epoch == sessionEpoch) {
                        _uiState.update { it.copy(serverInfo = info) }
                    }
                }
                .onFailure { err ->
                    if (epoch == sessionEpoch && err is UnauthorizedException) {
                        handleUnauthorized(err.message ?: "登录已过期，请重新登录")
                        return@launch
                    }
                }
            repo.getFFmpegStatus()
                .onSuccess { status ->
                    if (epoch == sessionEpoch) {
                        _uiState.update { it.copy(ffmpegStatus = status) }
                    }
                }
                .onFailure { err ->
                    if (epoch == sessionEpoch && err is UnauthorizedException) {
                        handleUnauthorized(err.message ?: "登录已过期，请重新登录")
                        return@launch
                    }
                }
            repo.getOpenListStatus()
                .onSuccess { status ->
                    if (epoch == sessionEpoch) {
                        _uiState.update { it.copy(openListStatus = status) }
                    }
                }
                .onFailure { err ->
                    if (epoch == sessionEpoch && err is UnauthorizedException) {
                        handleUnauthorized(err.message ?: "登录已过期，请重新登录")
                        return@launch
                    }
                }
        }
    }

    fun retryFFmpeg() {
        val epoch = sessionEpoch
        viewModelScope.launch {
            repo.retryFFmpeg()
                .onSuccess {
                    if (epoch != sessionEpoch) return@onSuccess
                    _toast.tryEmit("已触发 FFmpeg 重新检测")
                    delay(800)
                    if (epoch == sessionEpoch) loadSystemStatus()
                }
                .onFailure { if (epoch == sessionEpoch) handleFailure(it) }
        }
    }

    private fun loadLives(showRefreshIndicator: Boolean) {
        val epoch = sessionEpoch
        livesJob?.cancel()
        livesJob = viewModelScope.launch {
            _uiState.update { it.copy(isRefreshing = showRefreshIndicator || it.lives.isEmpty()) }
            repo.getLives()
                .onSuccess { list ->
                    if (epoch != sessionEpoch) return@onSuccess
                    _uiState.update { it.copy(isRefreshing = false, lives = list) }
                }
                .onFailure { err ->
                    if (epoch != sessionEpoch) return@onFailure
                    _uiState.update { it.copy(isRefreshing = false) }
                    handleFailure(err)
                }
        }
    }

    fun addLives(rawUrls: String, listen: Boolean, notifyOnly: Boolean, onSuccess: () -> Unit) {
        if (_uiState.value.isBusy) return
        val epoch = sessionEpoch
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            repo.addLives(rawUrls, listen, notifyOnly)
                .onSuccess { res ->
                    if (epoch != sessionEpoch) return@onSuccess
                    _uiState.update { it.copy(isBusy = false) }
                    val msg = if (res.requestedCount == 1) {
                        "已添加直播间"
                    } else {
                        "成功添加 ${res.added.size}/${res.requestedCount} 个直播间"
                    }
                    _toast.tryEmit(msg)
                    onSuccess()
                    loadLives(showRefreshIndicator = false)
                }
                .onFailure { err ->
                    if (epoch != sessionEpoch) return@onFailure
                    _uiState.update { it.copy(isBusy = false) }
                    handleFailure(err)
                }
        }
    }

    fun updateRoom(
        id: String,
        nickName: String,
        pinned: Boolean,
        audioOnly: Boolean,
        notifyOnly: Boolean,
        onSuccess: () -> Unit,
    ) {
        if (id in _uiState.value.operatingRoomIds) return
        val epoch = sessionEpoch
        viewModelScope.launch {
            setOperating(id, true)
            val req = UpdateRoomRequest(
                nickName = nickName.trim(),
                pinned = pinned,
                audioOnly = audioOnly,
                notifyOnly = notifyOnly,
            )
            repo.updateRoom(id, req)
                .onSuccess {
                    if (epoch != sessionEpoch) return@onSuccess
                    setOperating(id, false)
                    _toast.tryEmit("已保存配置")
                    onSuccess()
                    loadLives(showRefreshIndicator = false)
                    refreshDetailIfOpen(id)
                }
                .onFailure { err ->
                    if (epoch != sessionEpoch) return@onFailure
                    setOperating(id, false)
                    handleFailure(err)
                }
        }
    }

    fun toggleListening(room: LiveInfo) {
        if (room.id in _uiState.value.operatingRoomIds) return
        val epoch = sessionEpoch
        viewModelScope.launch {
            setOperating(room.id, true)
            val result = if (room.listening) {
                repo.stopListening(room.id)
            } else {
                repo.startListening(room.id)
            }
            if (epoch != sessionEpoch) return@launch
            result
                .onSuccess {
                    _toast.tryEmit(if (room.listening) "已停止监控" else "已开启监控")
                    loadLives(showRefreshIndicator = false)
                    refreshDetailIfOpen(room.id)
                }
                .onFailure { handleFailure(it) }
            setOperating(room.id, false)
        }
    }

    fun toggleDirectRecord(room: LiveInfo) {
        if (room.id in _uiState.value.operatingRoomIds) return
        val epoch = sessionEpoch
        viewModelScope.launch {
            setOperating(room.id, true)
            val isRec = room.recording || room.recordingPreparing
            val result = if (isRec) {
                repo.stopRecord(room.id)
            } else {
                repo.startRecord(room.id)
            }
            if (epoch != sessionEpoch) return@launch
            result
                .onSuccess {
                    _toast.tryEmit(if (isRec) "已发送停止录制" else "已发送开始录制")
                    loadLives(showRefreshIndicator = false)
                    refreshDetailIfOpen(room.id)
                }
                .onFailure { handleFailure(it) }
            setOperating(room.id, false)
        }
    }

    fun forceRefreshRoom(room: LiveInfo) {
        if (room.id in _uiState.value.operatingRoomIds) return
        val epoch = sessionEpoch
        viewModelScope.launch {
            setOperating(room.id, true)
            repo.forceRefresh(room.id)
                .onSuccess {
                    if (epoch != sessionEpoch) return@onSuccess
                    _toast.tryEmit("已刷新：${room.displayTitle}")
                    loadLives(showRefreshIndicator = false)
                    refreshDetailIfOpen(room.id)
                }
                .onFailure { if (epoch == sessionEpoch) handleFailure(it) }
            if (epoch == sessionEpoch) setOperating(room.id, false)
        }
    }

    fun switchStream(room: LiveInfo, stream: AvailableStreamInfo) {
        if (room.id in _uiState.value.operatingRoomIds) return
        val epoch = sessionEpoch
        viewModelScope.launch {
            setOperating(room.id, true)
            repo.switchStream(room.id, stream.quality, stream.attributesForStreamSelect)
                .onSuccess {
                    if (epoch != sessionEpoch) return@onSuccess
                    _toast.tryEmit("已切换清晰度：${stream.displayLabel}")
                    loadLives(showRefreshIndicator = false)
                    refreshDetailIfOpen(room.id)
                }
                .onFailure { if (epoch == sessionEpoch) handleFailure(it) }
            if (epoch == sessionEpoch) setOperating(room.id, false)
        }
    }

    private fun refreshDetailIfOpen(roomId: String) {
        if (_uiState.value.detailState?.roomId == roomId) {
            loadDetailInfoOnly(roomId)
        }
    }

    fun deleteRoom(room: LiveInfo, onSuccess: () -> Unit) {
        if (room.id in _uiState.value.operatingRoomIds) return
        val epoch = sessionEpoch
        viewModelScope.launch {
            setOperating(room.id, true)
            repo.removeLive(room.id)
                .onSuccess {
                    if (epoch != sessionEpoch) return@onSuccess
                    _toast.tryEmit("已删除：${room.displayTitle}")
                    _uiState.update { state ->
                        if (state.detailState?.roomId == room.id) state.copy(detailState = null) else state
                    }
                    onSuccess()
                    loadLives(showRefreshIndicator = false)
                }
                .onFailure { if (epoch == sessionEpoch) handleFailure(it) }
            if (epoch == sessionEpoch) setOperating(room.id, false)
        }
    }

    fun openRoomDetail(room: LiveInfo) {
        _uiState.update {
            it.copy(
                detailState = RoomDetailState(
                    roomId = room.id,
                    isLoadingDetail = true,
                    isLoadingLogs = true,
                    isLoadingHistory = true,
                )
            )
        }
        refreshRoomDetail(room.id)
    }

    fun closeRoomDetail() {
        detailInfoJob?.cancel()
        detailInfoJob = null
        detailLogsJob?.cancel()
        detailLogsJob = null
        detailHistoryJob?.cancel()
        detailHistoryJob = null
        _uiState.update { it.copy(detailState = null) }
    }

    private fun loadDetailInfoOnly(roomId: String) {
        val epoch = sessionEpoch
        detailInfoJob?.cancel()
        detailInfoJob = viewModelScope.launch {
            repo.getLiveDetail(roomId)
                .onSuccess { detail ->
                    if (epoch != sessionEpoch) return@onSuccess
                    _uiState.update { state ->
                        val ds = state.detailState ?: return@update state
                        if (ds.roomId != roomId) return@update state
                        state.copy(
                            detailState = ds.copy(
                                detail = detail,
                                isLoadingDetail = false,
                                detailError = null,
                            )
                        )
                    }
                }
                .onFailure { err ->
                    if (epoch != sessionEpoch) return@onFailure
                    if (err is UnauthorizedException) {
                        handleUnauthorized(err.message ?: "登录已过期")
                        return@onFailure
                    }
                    _uiState.update { state ->
                        val ds = state.detailState ?: return@update state
                        if (ds.roomId != roomId) return@update state
                        state.copy(
                            detailState = ds.copy(
                                isLoadingDetail = false,
                                detailError = err.message ?: "加载录制详情失败",
                            )
                        )
                    }
                }
        }
    }

    fun refreshRoomDetail(roomId: String) {
        val epoch = sessionEpoch
        _uiState.update { state ->
            val ds = state.detailState ?: return@update state
            if (ds.roomId != roomId) return@update state
            state.copy(detailState = ds.copy(isLoadingDetail = ds.detail == null, detailError = null))
        }
        loadDetailInfoOnly(roomId)

        detailLogsJob?.cancel()
        detailLogsJob = viewModelScope.launch {
            _uiState.update { state ->
                val ds = state.detailState ?: return@update state
                if (ds.roomId != roomId) return@update state
                state.copy(detailState = ds.copy(isLoadingLogs = true, logsError = null))
            }
            repo.getLiveLogs(roomId)
                .onSuccess { resp ->
                    if (epoch != sessionEpoch) return@onSuccess
                    _uiState.update { state ->
                        val ds = state.detailState ?: return@update state
                        if (ds.roomId != roomId) return@update state
                        state.copy(
                            detailState = ds.copy(
                                logs = resp.lines,
                                isLoadingLogs = false,
                                logsError = null,
                            )
                        )
                    }
                }
                .onFailure { err ->
                    if (epoch != sessionEpoch) return@onFailure
                    if (err is UnauthorizedException) {
                        handleUnauthorized(err.message ?: "登录已过期")
                        return@onFailure
                    }
                    _uiState.update { state ->
                        val ds = state.detailState ?: return@update state
                        if (ds.roomId != roomId) return@update state
                        state.copy(
                            detailState = ds.copy(
                                isLoadingLogs = false,
                                logsError = err.message ?: "加载日志失败",
                            )
                        )
                    }
                }
        }

        detailHistoryJob?.cancel()
        detailHistoryJob = viewModelScope.launch {
            _uiState.update { state ->
                val ds = state.detailState ?: return@update state
                if (ds.roomId != roomId) return@update state
                state.copy(detailState = ds.copy(isLoadingHistory = true, historyError = null))
            }
            repo.getLiveHistory(roomId)
                .onSuccess { resp ->
                    if (epoch != sessionEpoch) return@onSuccess
                    _uiState.update { state ->
                        val ds = state.detailState ?: return@update state
                        if (ds.roomId != roomId) return@update state
                        state.copy(
                            detailState = ds.copy(
                                history = resp.events,
                                isLoadingHistory = false,
                                historyError = null,
                            )
                        )
                    }
                }
                .onFailure { err ->
                    if (epoch != sessionEpoch) return@onFailure
                    if (err is UnauthorizedException) {
                        handleUnauthorized(err.message ?: "登录已过期")
                        return@onFailure
                    }
                    _uiState.update { state ->
                        val ds = state.detailState ?: return@update state
                        if (ds.roomId != roomId) return@update state
                        state.copy(
                            detailState = ds.copy(
                                isLoadingHistory = false,
                                historyError = err.message ?: "加载历史记录失败",
                            )
                        )
                    }
                }
        }
    }

    private fun setOperating(id: String, active: Boolean) {
        _uiState.update { state ->
            val next = if (active) state.operatingRoomIds + id else state.operatingRoomIds - id
            state.copy(operatingRoomIds = next)
        }
    }

    private fun handleFailure(err: Throwable) {
        if (err is UnauthorizedException) {
            handleUnauthorized(err.message ?: "登录已过期，请重新登录")
            return
        }
        _toast.tryEmit(err.message ?: "操作失败")
    }

    private fun handleUnauthorized(message: String) {
        sessionEpoch++
        sseManager.stop()
        cancelInFlightJobs()
        repo.clearLocalSession(_uiState.value.serverUrl)
        _uiState.update {
            it.copy(
                screen = AppScreen.Login,
                authEnabled = true,
                isBusy = false,
                isRefreshing = false,
                operatingRoomIds = emptySet(),
                lives = emptyList(),
                serverInfo = null,
                ffmpegStatus = null,
                openListStatus = null,
                detailState = null,
                errorMessage = message,
            )
        }
    }

    companion object {
        fun factory(repo: LiveRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return MainViewModel(repo) as T
                }
            }
    }
}
