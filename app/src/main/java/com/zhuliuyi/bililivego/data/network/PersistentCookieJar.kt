package com.zhuliuyi.bililivego.data.network

import android.content.Context
import android.content.SharedPreferences
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.json.JSONArray
import org.json.JSONObject

/**
 * 基于 SharedPreferences 的持久化 CookieJar，
 * 用于在 App 重启后保持 Bililive-go-cw 服务端下发的 bililive_session Cookie。
 * 保留 hostOnly、domain、path、secure、httpOnly 元数据以准确匹配请求。
 */
class PersistentCookieJar(context: Context) : CookieJar {
    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val lock = Any()
    private val cookies: MutableList<Cookie> = mutableListOf()

    init {
        loadFromPrefs()
    }

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        synchronized(lock) {
            val now = System.currentTimeMillis()
            for (incoming in cookies) {
                this.cookies.removeAll {
                    it.name == incoming.name &&
                        it.domain == incoming.domain &&
                        it.path == incoming.path &&
                        it.hostOnly == incoming.hostOnly
                }
                if (incoming.expiresAt > now) {
                    this.cookies.add(incoming)
                }
            }
            saveToPrefs()
        }
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        synchronized(lock) {
            val now = System.currentTimeMillis()
            val removed = cookies.removeAll { it.expiresAt <= now }
            if (removed) {
                saveToPrefs()
            }
            return cookies.filter { it.matches(url) }
        }
    }

    fun clearForUrl(serverUrl: String) {
        val parsed = serverUrl.trimEnd('/').toHttpUrlOrNull() ?: return
        synchronized(lock) {
            val removed = cookies.removeAll { it.matches(parsed) }
            if (removed) {
                saveToPrefs()
            }
        }
    }

    fun clear() {
        synchronized(lock) {
            cookies.clear()
            prefs.edit().remove(KEY_COOKIES_V2).remove(KEY_COOKIES_LEGACY).apply()
        }
    }

    private fun saveToPrefs() {
        val arr = JSONArray()
        for (c in cookies) {
            val obj = JSONObject()
                .put("name", c.name)
                .put("value", c.value)
                .put("expiresAt", c.expiresAt)
                .put("domain", c.domain)
                .put("path", c.path)
                .put("secure", c.secure)
                .put("httpOnly", c.httpOnly)
                .put("hostOnly", c.hostOnly)
            arr.put(obj)
        }
        prefs.edit().putString(KEY_COOKIES_V2, arr.toString()).apply()
    }

    private fun loadFromPrefs() {
        val raw = prefs.getString(KEY_COOKIES_V2, null) ?: return
        val now = System.currentTimeMillis()
        runCatching {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val expiresAt = obj.getLong("expiresAt")
                if (expiresAt <= now) continue
                val domain = obj.getString("domain")
                val builder = Cookie.Builder()
                    .name(obj.getString("name"))
                    .value(obj.getString("value"))
                    .expiresAt(expiresAt)
                    .path(obj.optString("path", "/"))
                if (obj.optBoolean("hostOnly", true)) {
                    builder.hostOnlyDomain(domain)
                } else {
                    builder.domain(domain)
                }
                if (obj.optBoolean("secure", false)) builder.secure()
                if (obj.optBoolean("httpOnly", false)) builder.httpOnly()
                cookies.add(builder.build())
            }
        }
    }

    companion object {
        private const val PREFS_NAME = "bililive_cookies"
        private const val KEY_COOKIES_LEGACY = "cookie_store"
        private const val KEY_COOKIES_V2 = "cookie_store_v2"
    }
}
