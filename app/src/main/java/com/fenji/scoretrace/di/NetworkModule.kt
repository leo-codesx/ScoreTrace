package com.fenji.scoretrace.di

import com.fenji.scoretrace.BuildConfig
import com.fenji.scoretrace.data.remote.ApiService
import com.fenji.scoretrace.data.remote.music.MusicApiService
import com.google.gson.Gson
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit
import javax.inject.Named
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    // 占位地址，接入真实后端时替换
    private const val BASE_URL = "https://api.example.com/v1/"

    @Provides
    @Singleton
    fun provideOkHttpClient(): OkHttpClient {
        val logging = HttpLoggingInterceptor().apply {
            level = if (BuildConfig.DEBUG) {
                HttpLoggingInterceptor.Level.BODY
            } else {
                HttpLoggingInterceptor.Level.NONE
            }
        }
        return OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            // 整次调用（含重定向/重试）的总时限，避免个别接口长时间挂起
            .callTimeout(12, TimeUnit.SECONDS)
            .addInterceptor(logging)
            .build()
    }

    @Provides
    @Singleton
    fun provideRetrofit(client: OkHttpClient, gson: Gson): Retrofit = Retrofit.Builder()
        .baseUrl(BASE_URL)
        .client(client)
        .addConverterFactory(GsonConverterFactory.create(gson))
        .build()

    @Provides
    @Singleton
    fun provideApiService(retrofit: Retrofit): ApiService = retrofit.create(ApiService::class.java)

    // ── 通用 AI 网络栈（OpenAI 兼容）──────────────────────────────
    // API Key 由用户自填并随每次请求在 Authorization 头中携带，故这里不固定鉴权头；
    // 流式对话与视觉识别可能持续较久，读超时放宽到 300s，且不设置整体 callTimeout。

    @Provides
    @Singleton
    @Named("ai")
    fun provideAiOkHttpClient(): OkHttpClient {
        val logging = HttpLoggingInterceptor().apply {
            // BASIC 不打印请求/响应体，避免把对话内容与 Authorization 头写进日志
            level = if (BuildConfig.DEBUG) {
                HttpLoggingInterceptor.Level.BASIC
            } else {
                HttpLoggingInterceptor.Level.NONE
            }
        }
        return OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(300, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .addInterceptor(logging)
            .build()
    }

    // ── 在线音乐网络栈（Meting-API）──────────────────────────────
    // 地址来自 BuildConfig（local.properties 可覆盖）；无需鉴权，使用 BASIC 日志避免把歌单 JSON 全量打印。

    @Provides
    @Singleton
    @Named("music")
    fun provideMusicOkHttpClient(): OkHttpClient {
        val logging = HttpLoggingInterceptor().apply {
            level = if (BuildConfig.DEBUG) {
                HttpLoggingInterceptor.Level.BASIC
            } else {
                HttpLoggingInterceptor.Level.NONE
            }
        }
        return OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .addInterceptor(logging)
            .build()
    }

    @Provides
    @Singleton
    @Named("music")
    fun provideMusicRetrofit(
        @Named("music") client: OkHttpClient,
        gson: Gson,
    ): Retrofit {
        val configured = BuildConfig.MUSIC_API_BASE
        val base = when {
            configured.startsWith("http", ignoreCase = true) -> configured
            else -> "https://met.liiiu.cn/meting/"
        }.let { if (it.endsWith("/")) it else "$it/" }
        return Retrofit.Builder()
            .baseUrl(base)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
    }

    @Provides
    @Singleton
    fun provideMusicApiService(
        @Named("music") retrofit: Retrofit,
    ): MusicApiService = retrofit.create(MusicApiService::class.java)
}
