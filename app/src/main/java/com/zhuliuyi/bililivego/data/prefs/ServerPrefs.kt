package com.zhuliuyi.bililivego.data.prefs

import android.content.Context
import android.content.SharedPreferences

/**
 * 持久化保存服务器地址与上次登录用户名。
 */
class ServerPrefs(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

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

    companion object {
        private const val PREFS_NAME = "bililive_server_prefs"
        private const val KEY_SERVER_URL = "server_url"
        private const val KEY_LAST_USERNAME = "last_username"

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
    }
}
