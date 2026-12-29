package com.zhuliuyi.bililivego

import com.zhuliuyi.bililivego.data.LiveRepository
import com.zhuliuyi.bililivego.data.model.FilePathUtils
import com.zhuliuyi.bililivego.data.model.LiveInfo
import com.zhuliuyi.bililivego.data.model.RecordingFormatters
import com.zhuliuyi.bililivego.data.prefs.ServerPrefs
import com.zhuliuyi.bililivego.ui.RoomFilter
import com.zhuliuyi.bililivego.ui.RoomListOrganizer
import org.junit.Assert.assertEquals
import org.junit.Test

class CoreLogicTest {
    @Test
    fun normalizeServerUrl_handlesSchemesAndSlashes() {
        assertEquals("", ServerPrefs.normalizeServerUrl("   "))
        assertEquals("https://nas.example.com", ServerPrefs.normalizeServerUrl("nas.example.com/"))
        assertEquals("http://192.168.1.2:8080", ServerPrefs.normalizeServerUrl("http://192.168.1.2:8080///"))
        assertEquals("https://live.test.com/sub", ServerPrefs.normalizeServerUrl(" https://live.test.com/sub/ "))
    }

    @Test
    fun parseRoomUrls_trimsAndDeduplicates() {
        val raw = """
            https://live.bilibili.com/100
            
              https://live.bilibili.com/200  
            https://live.bilibili.com/100
        """.trimIndent()
        assertEquals(
            listOf("https://live.bilibili.com/100", "https://live.bilibili.com/200"),
            LiveRepository.parseRoomUrls(raw),
        )
    }

    @Test
    fun filterAndSort_prioritizesPinnedAndRecording() {
        val stopped = LiveInfo(id = "1", hostName = "A", listening = false)
        val listening = LiveInfo(id = "2", hostName = "B", listening = true)
        val recording = LiveInfo(id = "3", hostName = "C", listening = true, status = true, recording = true)
        val pinnedStopped = LiveInfo(id = "4", hostName = "D", listening = false, pinned = true)

        val sorted = RoomListOrganizer.filterAndSort(
            lives = listOf(stopped, listening, recording, pinnedStopped),
            filter = RoomFilter.All,
            searchQuery = "",
        )
        assertEquals(listOf("4", "3", "2", "1"), sorted.map { it.id })

        val onlyRecording = RoomListOrganizer.filterAndSort(
            lives = listOf(stopped, listening, recording, pinnedStopped),
            filter = RoomFilter.Recording,
            searchQuery = "",
        )
        assertEquals(listOf("3"), onlyRecording.map { it.id })
    }

    @Test
    fun recordingFormatters_formatsSpeedSizeAndFileName() {
        assertEquals("749.98 KB/s", RecordingFormatters.formatDownloadSpeed("6143.8kbits/s"))
        assertEquals("1.19 MB/s", RecordingFormatters.formatDownloadSpeed("10000kbits/s"))
        assertEquals("", RecordingFormatters.formatDownloadSpeed("N/A", "N/A"))
        assertEquals("58.25 MB", RecordingFormatters.formatFileSize("61079552"))
        assertEquals(
            "[2026-12-28 21-53-32][demo].flv",
            RecordingFormatters.extractFileName("/srv/bililive/out/[2026-12-28 21-53-32][demo].flv"),
        )
    }

    @Test
    fun filePathUtils_handlesJoinParentEncodeAndExt() {
        assertEquals("B站/主播", FilePathUtils.joinPath("B站", "主播"))
        assertEquals("主播", FilePathUtils.joinPath("", "主播"))
        assertEquals("B站", FilePathUtils.parentPath("B站/主播"))
        assertEquals("", FilePathUtils.parentPath("B站"))
        assertEquals("dir/a%20b%20%5B1%5D.flv", FilePathUtils.encodePathSegments("dir/a b [1].flv"))
        assertEquals("video" to ".flv", FilePathUtils.splitNameAndExtension("video.flv", isFolder = false))
        assertEquals("dir.v1" to "", FilePathUtils.splitNameAndExtension("dir.v1", isFolder = true))
    }

    @Test
    fun filterAndSort_directRecordOnlyRecordingExcludedFromStopped() {
        val m3u8Recording = LiveInfo(
            id = "m1",
            hostName = "M3U8-Rec",
            listening = false,
            recording = true,
            directRecordOnly = true,
        )
        val m3u8Preparing = LiveInfo(
            id = "m2",
            hostName = "M3U8-Prep",
            listening = false,
            recordingPreparing = true,
            directRecordOnly = true,
        )
        val m3u8Idle = LiveInfo(
            id = "m3",
            hostName = "M3U8-Idle",
            listening = false,
            recording = false,
            directRecordOnly = true,
        )
        val all = listOf(m3u8Recording, m3u8Preparing, m3u8Idle)

        assertEquals(
            listOf("m3"),
            RoomListOrganizer.filterAndSort(all, RoomFilter.Stopped, "").map { it.id },
        )
        assertEquals(
            listOf("m2", "m1"),
            RoomListOrganizer.filterAndSort(all, RoomFilter.Recording, "").map { it.id },
        )
    }
}
