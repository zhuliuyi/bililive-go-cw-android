package com.zhuliuyi.bililivego.ui

import com.zhuliuyi.bililivego.data.model.LiveInfo

enum class RoomFilter(val label: String) {
    All("全部"),
    Recording("录制中"),
    Live("开播中"),
    Listening("监控中"),
    Stopped("已停止"),
}

/**
 * 直播间列表的筛选与排序纯函数，便于测试复用。
 * 排序规则：置顶优先 -> 录制中 -> 开播中 -> 监控中 -> 已停止 -> 展示名升序。
 */
object RoomListOrganizer {
    fun filterAndSort(
        lives: List<LiveInfo>,
        filter: RoomFilter,
        searchQuery: String,
    ): List<LiveInfo> {
        val q = searchQuery.trim().lowercase()
        return lives
            .asSequence()
            .filter { room ->
                val matchFilter = when (filter) {
                    RoomFilter.All -> true
                    RoomFilter.Recording -> room.recording || room.recordingPreparing
                    RoomFilter.Live -> room.status
                    RoomFilter.Listening -> room.listening
                    RoomFilter.Stopped -> !room.listening && !room.recording && !room.recordingPreparing
                }
                val matchQuery = q.isEmpty() ||
                    room.displayTitle.lowercase().contains(q) ||
                    room.hostName.lowercase().contains(q) ||
                    room.roomName.lowercase().contains(q) ||
                    room.platformCnName.lowercase().contains(q) ||
                    room.liveUrl.lowercase().contains(q)
                matchFilter && matchQuery
            }
            .sortedWith(
                compareByDescending<LiveInfo> { it.pinned }
                    .thenBy { it.sortPriority }
                    .thenBy { it.displayTitle.lowercase() }
            )
            .toList()
    }
}
