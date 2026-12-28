package com.zhuliuyi.bililivego.data.network

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.Request
import okhttp3.Response
import okhttp3.sse.EventSource
import okhttp3.sse.EventSourceListener
import okhttp3.sse.EventSources
import kotlin.math.min

enum class SseConnectionState {
    Disconnected,
    Connecting,
    Connected,
    Reconnecting,
}

data class SseEvent(
    val type: String,
    val data: String,
)

/**
 * 订阅 Bililive-go-cw /api/sse 实时事件流，
 * 针对内网穿透场景内置指数退避重连，并在检测到 401 时停止重试并通知上层。
 */
class SseManager(
    private val apiClient: ApiClient,
    private val scope: CoroutineScope,
) {
    private val _state = MutableStateFlow(SseConnectionState.Disconnected)
    val state: StateFlow<SseConnectionState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<SseEvent>(
        extraBufferCapacity = 32,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    val events: SharedFlow<SseEvent> = _events.asSharedFlow()

    private val _unauthorized = MutableSharedFlow<Unit>(
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    val unauthorized: SharedFlow<Unit> = _unauthorized.asSharedFlow()

    private val lock = Any()
    private var currentUrl: String? = null
    private var activeSource: EventSource? = null
    private var reconnectJob: Job? = null
    private var retryCount: Int = 0
    private var started: Boolean = false

    fun start(serverUrl: String) {
        val normalized = serverUrl.trimEnd('/')
        if (normalized.isEmpty()) return
        synchronized(lock) {
            if (started && currentUrl == normalized && activeSource != null) return
            stopLocked()
            started = true
            currentUrl = normalized
            retryCount = 0
            connectLocked(normalized)
        }
    }

    fun stop() {
        synchronized(lock) {
            stopLocked()
        }
    }

    private fun stopLocked() {
        started = false
        reconnectJob?.cancel()
        reconnectJob = null
        activeSource?.cancel()
        activeSource = null
        _state.value = SseConnectionState.Disconnected
    }

    private fun connectLocked(baseUrl: String) {
        _state.value = if (retryCount == 0) SseConnectionState.Connecting else SseConnectionState.Reconnecting
        val request = Request.Builder()
            .url("$baseUrl/api/sse")
            .header("Accept", "text/event-stream")
            .build()

        val factory = EventSources.createFactory(apiClient.sseOkHttpClient)
        activeSource = factory.newEventSource(
            request,
            object : EventSourceListener() {
                override fun onOpen(eventSource: EventSource, response: Response) {
                    synchronized(lock) {
                        if (!started || activeSource !== eventSource) return
                        retryCount = 0
                        _state.value = SseConnectionState.Connected
                    }
                }

                override fun onEvent(
                    eventSource: EventSource,
                    id: String?,
                    type: String?,
                    data: String,
                ) {
                    val eventType = type.orEmpty()
                    if (eventType !in SUBSCRIBED_EVENTS) return
                    val isCurrent = synchronized(lock) { started && activeSource === eventSource }
                    if (!isCurrent) return
                    _events.tryEmit(SseEvent(type = eventType, data = data))
                }

                override fun onClosed(eventSource: EventSource) {
                    scheduleReconnect(eventSource, statusCode = null)
                }

                override fun onFailure(
                    eventSource: EventSource,
                    t: Throwable?,
                    response: Response?,
                ) {
                    scheduleReconnect(eventSource, statusCode = response?.code)
                }
            },
        )
    }

    private fun scheduleReconnect(source: EventSource, statusCode: Int?) {
        synchronized(lock) {
            if (!started || activeSource !== source) return
            activeSource = null
            if (statusCode == 401) {
                stopLocked()
                _unauthorized.tryEmit(Unit)
                return
            }
            retryCount++
            val delayMs = min(30_000L, 1_500L * (1L shl min(retryCount - 1, 4)))
            _state.value = SseConnectionState.Reconnecting
            val targetUrl = currentUrl ?: return
            reconnectJob?.cancel()
            reconnectJob = scope.launch {
                delay(delayMs)
                if (!isActive) return@launch
                synchronized(lock) {
                    if (started && currentUrl == targetUrl && activeSource == null) {
                        connectLocked(targetUrl)
                    }
                }
            }
        }
    }

    companion object {
        private val SUBSCRIBED_EVENTS = setOf(
            "live_update",
            "list_change",
            "recorder_status",
            "ffmpeg_status",
        )
    }
}
