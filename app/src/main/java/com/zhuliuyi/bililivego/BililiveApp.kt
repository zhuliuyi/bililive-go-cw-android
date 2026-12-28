package com.zhuliuyi.bililivego

import android.app.Application
import com.zhuliuyi.bililivego.data.LiveRepository
import com.zhuliuyi.bililivego.data.network.ApiClient
import com.zhuliuyi.bililivego.data.network.PersistentCookieJar
import com.zhuliuyi.bililivego.data.prefs.ServerPrefs

class BililiveApp : Application() {
    lateinit var repository: LiveRepository
        private set

    override fun onCreate() {
        super.onCreate()
        val prefs = ServerPrefs(this)
        val cookieJar = PersistentCookieJar(this)
        val apiClient = ApiClient(cookieJar)
        repository = LiveRepository(prefs, apiClient)
    }
}
