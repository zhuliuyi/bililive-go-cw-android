package com.zhuliuyi.bililivego.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.zhuliuyi.bililivego.data.LiveRepository
import com.zhuliuyi.bililivego.data.UnauthorizedException
import com.zhuliuyi.bililivego.data.model.LiveInfo
import com.zhuliuyi.bililivego.data.model.ServerInfo
import com.zhuliuyi.bililivego.data.model.UpdateRoomRequest
import com.zhuliuyi.bililivego.data.prefs.ServerPrefs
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
    Lives,
}

enum class RoomFilter(val label: String) {
    All("全部"),
    Recording("录制中"),
    Live("开播中"),
    Listening("监控中"),
    Stopped("已停止"),
}

data class MainUiState(
    val screen: AppScreen = AppScreen.Loading,
    val serverUrl: String = "",
    val username: String = "admin",
    val authEnabled: Boolean = false,
    val isBusy: Boolean = false,
    val isRefreshing: Boolean = false,
    val operatingRoomIds: Set<String> = emptySet(),
    val errorMessage: String? = null,
    val serverInfo: ServerInfo? = null,
    val lives: List<LiveInfo> = emptyList(),
    val searchQuery: String = "",
    val filter: RoomFilter = RoomFilter.All,
) {
    val filteredLives: List<LiveInfo>
        get() {
            val q = searchQuery.trim().lowercase()
            return lives.filter { room ->
                val matchFilter = when (filter) {
                    RoomFilter.All -> true
                    RoomFilter.Recording -> room.recording || room.recordingPreparing
                    RoomFilter.Live -> room.status
                    RoomFilter.Listening -> room.listening
                    RoomFilter.Stopped -> !room.listening
                }
                val matchQuery = q.isEmpty() ||
                    room.displayTitle.lowercase().contains(q) ||
                    room.hostName.lowercase().contains(q) ||
                    room.roomName.lowercase().contains(q) ||
                    room.platformCnName.lowercase().contains(q) ||
                    room.liveUrl.lowercase().contains(q)
                matchFilter && matchQuery
            }
        }
}

class MainViewModel(private val repo: LiveRepository) : ViewModel() {
    private val _uiState = MutableStateFlow(
        MainUiState(
            serverUrl = repo.prefs.serverUrl,
            username = repo.prefs.lastUsername,
        )
    )
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private val _toast = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val toast: SharedFlow<String> = _toast.asSharedFlow()

    init {
        bootstrap()
    }

    private fun bootstrap() {
        val savedUrl = repo.prefs.serverUrl
        if (savedUrl.isBlank()) {
            _uiState.update { it.copy(screen = AppScreen.Connect) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(screen = AppScreen.Loading, errorMessage = null) }
            repo.checkAuthStatus(savedUrl)
                .onSuccess { auth ->
                    _uiState.update {
                        it.copy(
                            serverUrl = savedUrl,
                            authEnabled = auth.enabled,
                            username = auth.username.ifBlank { repo.prefs.lastUsername },
                        )
                    }
                    if (!auth.enabled || auth.authenticated) {
                        _uiState.update { it.copy(screen = AppScreen.Lives) }
                        loadLives(showRefreshIndicator = false)
                        loadServerInfo()
                    } else {
                        _uiState.update { it.copy(screen = AppScreen.Login) }
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            screen = AppScreen.Connect,
                            errorMessage = err.message ?: "无法连接到服务器",
                        )
                    }
                }
        }
    }

    fun connectServer(rawUrl: String) {
        val normalized = ServerPrefs.normalizeServerUrl(rawUrl)
        if (normalized.isBlank()) {
            _uiState.update { it.copy(errorMessage = "请输入服务器地址") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null) }
            repo.checkAuthStatus(normalized)
                .onSuccess { auth ->
                    val oldUrl = repo.prefs.serverUrl
                    if (oldUrl != normalized) {
                        repo.clearLocalSession()
                    }
                    repo.prefs.serverUrl = normalized
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            serverUrl = normalized,
                            authEnabled = auth.enabled,
                            username = auth.username.ifBlank { repo.prefs.lastUsername },
                        )
                    }
                    if (!auth.enabled || auth.authenticated) {
                        _uiState.update { it.copy(screen = AppScreen.Lives) }
                        loadLives(showRefreshIndicator = false)
                        loadServerInfo()
                    } else {
                        _uiState.update { it.copy(screen = AppScreen.Login) }
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            errorMessage = err.message ?: "连接失败，请检查地址与网络",
                        )
                    }
                }
        }
    }

    fun login(username: String, password: String) {
        if (username.isBlank() || password.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "请输入用户名和密码") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null) }
            repo.login(username, password)
                .onSuccess {
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            username = username.trim(),
                            screen = AppScreen.Lives,
                            errorMessage = null,
                        )
                    }
                    loadLives(showRefreshIndicator = false)
                    loadServerInfo()
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            errorMessage = err.message ?: "登录失败",
                        )
                    }
                }
        }
    }

    fun switchServer() {
        _uiState.update {
            it.copy(
                screen = AppScreen.Connect,
                errorMessage = null,
                lives = emptyList(),
                serverInfo = null,
            )
        }
    }

    fun logout() {
        viewModelScope.launch {
            repo.logout()
            _uiState.update {
                it.copy(
                    screen = if (it.authEnabled) AppScreen.Login else AppScreen.Connect,
                    lives = emptyList(),
                    serverInfo = null,
                    errorMessage = null,
                )
            }
            _toast.tryEmit("已退出登录")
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

    private fun loadServerInfo() {
        viewModelScope.launch {
            repo.getServerInfo().onSuccess { info ->
                _uiState.update { it.copy(serverInfo = info) }
            }
        }
    }

    private fun loadLives(showRefreshIndicator: Boolean) {
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshing = showRefreshIndicator || it.lives.isEmpty()) }
            repo.getLives()
                .onSuccess { list ->
                    _uiState.update { it.copy(isRefreshing = false, lives = list) }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isRefreshing = false) }
                    handleFailure(err)
                }
        }
    }

    fun addLive(url: String, listen: Boolean, notifyOnly: Boolean, onSuccess: () -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            repo.addLive(url, listen, notifyOnly)
                .onSuccess {
                    _uiState.update { it.copy(isBusy = false) }
                    _toast.tryEmit("已添加直播间")
                    onSuccess()
                    loadLives(showRefreshIndicator = false)
                }
                .onFailure { err ->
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
        isListening: Boolean,
        onSuccess: () -> Unit,
    ) {
        viewModelScope.launch {
            setOperating(id, true)
            val req = UpdateRoomRequest(
                nickName = nickName.trim(),
                pinned = pinned,
                audioOnly = audioOnly,
                notifyOnly = notifyOnly,
                isListening = isListening,
            )
            repo.updateRoom(id, req)
                .onSuccess {
                    setOperating(id, false)
                    _toast.tryEmit("已保存修改")
                    onSuccess()
                    loadLives(showRefreshIndicator = false)
                }
                .onFailure { err ->
                    setOperating(id, false)
                    handleFailure(err)
                }
        }
    }

    fun toggleListening(room: LiveInfo) {
        viewModelScope.launch {
            setOperating(room.id, true)
            val result = if (room.listening) {
                repo.stopListening(room.id)
            } else {
                repo.startListening(room.id)
            }
            result
                .onSuccess {
                    _toast.tryEmit(if (room.listening) "已停止监控" else "已开启监控")
                    loadLives(showRefreshIndicator = false)
                }
                .onFailure { handleFailure(it) }
            setOperating(room.id, false)
        }
    }

    fun toggleDirectRecord(room: LiveInfo) {
        viewModelScope.launch {
            setOperating(room.id, true)
            val result = if (room.recording || room.recordingPreparing) {
                repo.stopRecord(room.id)
            } else {
                repo.startRecord(room.id)
            }
            result
                .onSuccess {
                    _toast.tryEmit(
                        if (room.recording || room.recordingPreparing) "已发送停止录制" else "已发送开始录制"
                    )
                    loadLives(showRefreshIndicator = false)
                }
                .onFailure { handleFailure(it) }
            setOperating(room.id, false)
        }
    }

    fun forceRefreshRoom(room: LiveInfo) {
        viewModelScope.launch {
            setOperating(room.id, true)
            repo.forceRefresh(room.id)
                .onSuccess {
                    _toast.tryEmit("已刷新：${room.displayTitle}")
                    loadLives(showRefreshIndicator = false)
                }
                .onFailure { handleFailure(it) }
            setOperating(room.id, false)
        }
    }

    fun deleteRoom(room: LiveInfo, onSuccess: () -> Unit) {
        viewModelScope.launch {
            setOperating(room.id, true)
            repo.removeLive(room.id)
                .onSuccess {
                    _toast.tryEmit("已删除：${room.displayTitle}")
                    onSuccess()
                    loadLives(showRefreshIndicator = false)
                }
                .onFailure { handleFailure(it) }
            setOperating(room.id, false)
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
            repo.clearLocalSession()
            _uiState.update {
                it.copy(
                    screen = AppScreen.Login,
                    authEnabled = true,
                    errorMessage = err.message ?: "登录已过期，请重新登录",
                )
            }
            return
        }
        _toast.tryEmit(err.message ?: "操作失败")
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
