package com.zhuliuyi.bililivego.data.network

import android.content.Context
import android.content.SharedPreferences
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import org.json.JSONArray
import org.json.JSONObject

/**
 * 基于 SharedPreferences 的持久化 CookieJar，
 * 用于在 App 重启后保持 Bililive-go-cw 服务端下发的 bililive_session Cookie。
 */
class PersistentCookieJar(context: Context) : CookieJar {
    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val lock = Any()
    private val cookies: MutableMap<String, MutableList<Cookie>> = mutableMapOf()

    init {
        loadFromPrefs()
    }

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        synchronized(lock) {
            val host = url.host
            val list = this.cookies.getOrPut(host) { mutableListOf() }
            val now = System.currentTimeMillis()
            for (incoming in cookies) {
                list.removeAll { it.name == incoming.name && it.path == incoming.path }
                if (incoming.expiresAt > now) {
                    list.add(incoming)
                }
            }
            if (list.isEmpty()) {
                this.cookies.remove(host)
            }
            saveToPrefs()
        }
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        synchronized(lock) {
            val now = System.currentTimeMillis()
            val list = cookies[url.host] ?: return emptyList()
            val removed = list.removeAll { it.expiresAt <= now }
            if (removed) {
                if (list.isEmpty()) cookies.remove(url.host)
                saveToPrefs()
            }
            return list.filter { it.matches(url) }
        }
    }

    fun clear() {
        synchronized(lock) {
            cookies.clear()
            prefs.edit().remove(KEY_COOKIES).apply()
        }
    }

    private fun saveToPrefs() {
        val root = JSONObject()
        for ((host, list) in cookies) {
            val arr = JSONArray()
            for (c in list) {
                val obj = JSONObject()
                    .put("name", c.name)
                    .put("value", c.value)
                    .put("expiresAt", c.expiresAt)
                    .put("domain", c.domain)
                    .put("path", c.path)
                    .put("secure", c.secure)
                    .put("httpOnly", c.httpOnly)
                arr.put(obj)
            }
            root.put(host, arr)
        }
        prefs.edit().putString(KEY_COOKIES, root.toString()).apply()
    }

    private fun loadFromPrefs() {
        val raw = prefs.getString(KEY_COOKIES, null) ?: return
        val now = System.currentTimeMillis()
        runCatching {
            val root = JSONObject(raw)
            val keys = root.keys()
            while (keys.hasNext()) {
                val host = keys.next()
                val arr = root.getJSONArray(host)
                val list = mutableListOf<Cookie>()
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val expiresAt = obj.getLong("expiresAt")
                    if (expiresAt <= now) continue
                    val builder = Cookie.Builder()
                        .name(obj.getString("name"))
                        .value(obj.getString("value"))
                        .expiresAt(expiresAt)
                        .domain(obj.getString("domain"))
                        .path(obj.optString("path", "/"))
                    if (obj.optBoolean("secure", false)) builder.secure()
                    if (obj.optBoolean("httpOnly", false)) builder.httpOnly()
                    list.add(builder.build())
                }
                if (list.isNotEmpty()) {
                    cookies[host] = list
                }
            }
        }
    }

    companion object {
        private const val PREFS_NAME = "bililive_cookies"
        private const val KEY_COOKIES = "cookie_store"
    }
}
