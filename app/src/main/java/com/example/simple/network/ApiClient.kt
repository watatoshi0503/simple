package com.example.simple.network

import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

/**
 * NetworkConfig.baseUrl が変更された場合に備え、baseUrlが変わったときだけ
 * Retrofitインスタンスを作り直す。
 */
object ApiClient {
    @Volatile
    private var cachedRetrofit: Retrofit? = null

    @Volatile
    private var cachedBaseUrl: String? = null

    private val okHttpClient: OkHttpClient by lazy {
        val logging = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BASIC
        }
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .addInterceptor(logging)
            .build()
    }

    val permissionApiService: PermissionApiService
        get() = retrofit().create(PermissionApiService::class.java)

    val weightApiService: WeightApiService
        get() = retrofit().create(WeightApiService::class.java)

    val drawingApiService: DrawingApiService
        get() = retrofit().create(DrawingApiService::class.java)

    private fun retrofit(): Retrofit {
        val rawBaseUrl = NetworkConfig.baseUrl
        val normalizedBaseUrl = if (rawBaseUrl.endsWith("/")) rawBaseUrl else "$rawBaseUrl/"

        cachedRetrofit?.let { existing ->
            if (cachedBaseUrl == normalizedBaseUrl) {
                return existing
            }
        }

        return Retrofit.Builder()
            .baseUrl(normalizedBaseUrl)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .also {
                cachedRetrofit = it
                cachedBaseUrl = normalizedBaseUrl
            }
    }
}
