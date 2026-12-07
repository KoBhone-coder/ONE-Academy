package com.example.data.remote

import com.example.data.local.SessionManager
import com.example.data.model.MoodleApiException
import com.example.data.model.MoodleErrorDto
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Response
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

class MoodleErrorInterceptor(private val moshi: Moshi) : Interceptor {
    private val errorAdapter = moshi.adapter(MoodleErrorDto::class.java)

    override fun intercept(chain: Interceptor.Chain): Response {
        val response = chain.proceed(chain.request())
        if (response.isSuccessful) {
            val contentType = response.header("Content-Type").orEmpty()
            if (contentType.contains("json", ignoreCase = true) || contentType.isEmpty()) {
                val peekBody = response.peekBody(1024L * 256L).string().trim()
                if (peekBody.startsWith("{") && peekBody.contains("\"exception\"")) {
                    val errorDto = runCatching { errorAdapter.fromJson(peekBody) }.getOrNull()
                    if (errorDto?.exception != null) {
                        response.close()
                        throw MoodleApiException(
                            errorCode = errorDto.errorCode,
                            message = errorDto.message ?: errorDto.error ?: "Moodle server error"
                        )
                    }
                }
            }
        }
        return response
    }
}

object MoodleClientFactory {
    val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    val okHttpClient: OkHttpClient by lazy {
        val logging = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BASIC
        }
        OkHttpClient.Builder()
            .connectTimeout(25, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .addInterceptor(MoodleErrorInterceptor(moshi))
            .addInterceptor(logging)
            .build()
    }

    private val serviceCache = ConcurrentHashMap<String, MoodleApiService>()

    fun getService(baseUrl: String): MoodleApiService {
        val normalized = SessionManager.normalizeBaseUrl(baseUrl)
        return serviceCache.getOrPut(normalized) {
            Retrofit.Builder()
                .baseUrl(normalized)
                .client(okHttpClient)
                .addConverterFactory(MoshiConverterFactory.create(moshi))
                .build()
                .create(MoodleApiService::class.java)
        }
    }
}
