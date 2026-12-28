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
 * 动态构建指向指定服务器地址的 Retrofit 客户端，
 * 并共享底层连接池与 CookieJar 提供给 SSE 长连接使用。
 */
class ApiClient(val cookieJar: PersistentCookieJar) {
    val json: Json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        encodeDefaults = true
        explicitNulls = false
    }

    val okHttpClient: OkHttpClient = OkHttpClient.Builder()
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

    /** 专用于 SSE 长连接的客户端（无读取超时，复用同一个 CookieJar）。 */
    val sseOkHttpClient: OkHttpClient = okHttpClient.newBuilder()
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .retryOnConnectionFailure(true)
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
