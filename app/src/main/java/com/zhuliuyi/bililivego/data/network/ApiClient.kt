package com.zhuliuyi.bililivego.data.network

import com.zhuliuyi.bililivego.BuildConfig
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit

/**
 * 动态构建指向指定服务器地址的 Retrofit 客户端。
 * 针对内网穿透场景适当放宽超时时间。
 */
class ApiClient(val cookieJar: PersistentCookieJar) {
    val json: Json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        encodeDefaults = true
        explicitNulls = false
    }

    private val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .cookieJar(cookieJar)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .apply {
            if (BuildConfig.DEBUG) {
                addInterceptor(
                    HttpLoggingInterceptor().apply {
                        level = HttpLoggingInterceptor.Level.BASIC
                    }
                )
            }
        }
        .build()

    @Volatile
    private var cachedBaseUrl: String? = null

    @Volatile
    private var cachedApi: BililiveApi? = null

    fun apiFor(serverUrl: String): BililiveApi {
        val baseUrl = serverUrl.trimEnd('/') + "/"
        val current = cachedApi
        if (current != null && cachedBaseUrl == baseUrl) {
            return current
        }
        synchronized(this) {
            val recheck = cachedApi
            if (recheck != null && cachedBaseUrl == baseUrl) {
                return recheck
            }
            val created = Retrofit.Builder()
                .baseUrl(baseUrl)
                .client(okHttpClient)
                .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
                .build()
                .create(BililiveApi::class.java)
            cachedBaseUrl = baseUrl
            cachedApi = created
            return created
        }
    }
}
