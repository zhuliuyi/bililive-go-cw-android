package com.zhuliuyi.bililivego.data.prefs

import android.content.Context
import android.content.SharedPreferences
import com.zhuliuyi.bililivego.data.model.ServerProfile
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/**
 * 持久化保存当前服务器地址、多服务器收藏列表以及上次登录用户名。
 */
class ServerPrefs(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val json = Json { ignoreUnknownKeys = true }

    var serverUrl: String
        get() = prefs.getString(KEY_SERVER_URL, "").orEmpty()
        set(value) {
            prefs.edit().putString(KEY_SERVER_URL, normalizeServerUrl(value)).apply()
        }

    var lastUsername: String
        get() = prefs.getString(KEY_LAST_USERNAME, "admin").orEmpty().ifBlank { "admin" }
        set(value) {
            prefs.edit().putString(KEY_LAST_USERNAME, value.trim()).apply()
        }

    fun getSavedServers(): List<ServerProfile> {
        val raw = prefs.getString(KEY_SAVED_SERVERS, null) ?: return emptyList()
        return runCatching {
            json.decodeFromString(ListSerializer(ServerProfile.serializer()), raw)
        }.getOrDefault(emptyList())
    }

    fun saveServerProfile(name: String, rawUrl: String): List<ServerProfile> {
        val normalized = normalizeServerUrl(rawUrl)
        if (normalized.isEmpty()) return getSavedServers()
        val displayName = name.trim().ifBlank { defaultProfileName(normalized) }
        val current = getSavedServers().filterNot { it.url == normalized }.toMutableList()
        current.add(0, ServerProfile(name = displayName, url = normalized))
        persistServers(current)
        return current
    }

    fun removeServerProfile(url: String): List<ServerProfile> {
        val next = getSavedServers().filterNot { it.url == url }
        persistServers(next)
        return next
    }

    private fun persistServers(list: List<ServerProfile>) {
        val encoded = json.encodeToString(ListSerializer(ServerProfile.serializer()), list)
        prefs.edit().putString(KEY_SAVED_SERVERS, encoded).apply()
    }

    companion object {
        private const val PREFS_NAME = "bililive_server_prefs"
        private const val KEY_SERVER_URL = "server_url"
        private const val KEY_LAST_USERNAME = "last_username"
        private const val KEY_SAVED_SERVERS = "saved_servers"

        /**
         * 规范化服务器地址：
         * - 去除首尾空白和末尾斜杠
         * - 若未填写协议头，默认补全 https://
         */
        fun normalizeServerUrl(raw: String): String {
            var trimmed = raw.trim()
            if (trimmed.isEmpty()) return ""
            if (!trimmed.startsWith("http://", ignoreCase = true) &&
                !trimmed.startsWith("https://", ignoreCase = true)
            ) {
                trimmed = "https://$trimmed"
            }
            return trimmed.trimEnd('/')
        }

        fun defaultProfileName(normalizedUrl: String): String {
            return normalizedUrl
                .removePrefix("https://")
                .removePrefix("http://")
                .substringBefore('/')
        }
    }
}
