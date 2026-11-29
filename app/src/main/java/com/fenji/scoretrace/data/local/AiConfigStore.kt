package com.fenji.scoretrace.data.local

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.fenji.scoretrace.data.model.AiModelConfig
import com.fenji.scoretrace.util.AppLogger
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * AI 模型配置的本地存储。
 *
 * API Key 属于用户隐私，优先写入 [EncryptedSharedPreferences]（AES256-GCM 主密钥 +
 * AES256-SIV key 加密 / AES256-GCM value 加密）。部分设备（KeyStore 异常、系统降级等）
 * 可能创建失败，此时回退到普通 MODE_PRIVATE，仅记录警告，绝不让应用崩溃。
 *
 * 读写都在内存/SharedPreferences 同步完成，不额外起协程做磁盘 IO；对外暴露 [StateFlow]，
 * 保存后立即通知所有订阅方（AI 对话、拍照识分、设置页、我的页摘要）。
 */
@Singleton
class AiConfigStore @Inject constructor(
    @param:ApplicationContext private val context: Context,
) {

    private val prefs: SharedPreferences = createPreferences()

    private val _config = MutableStateFlow(readConfig())
    val config: StateFlow<AiModelConfig> = _config.asStateFlow()

    /** 同步读取当前配置（发送请求前取一次快照，避免订阅开销）。 */
    fun current(): AiModelConfig = _config.value

    /** 保存配置；baseUrl / modelName / apiKey 会先去掉首尾空白。 */
    fun save(config: AiModelConfig) {
        val normalized = config.copy(
            baseUrl = config.baseUrl.trim().trimEnd('/'),
            apiKey = config.apiKey.trim(),
            modelName = config.modelName.trim(),
        )
        prefs.edit()
            .putString(KEY_BASE_URL, normalized.baseUrl)
            .putString(KEY_API_KEY, normalized.apiKey)
            .putString(KEY_MODEL_NAME, normalized.modelName)
            .putBoolean(KEY_SUPPORTS_VISION, normalized.supportsVision)
            .apply()
        _config.value = normalized
        AppLogger.i(
            "AiConfig",
            "saved configured=${normalized.isConfigured} model=${normalized.modelName} " +
                "vision=${normalized.supportsVision} baseUrl=${normalized.baseUrl}",
        )
    }

    /** 清除 AI 模型配置（「清除全部数据」时调用）。 */
    fun clear() {
        prefs.edit().clear().apply()
        _config.value = AiModelConfig()
        AppLogger.i("AiConfig", "cleared")
    }

    private fun readConfig(): AiModelConfig = AiModelConfig(
        baseUrl = prefs.getString(KEY_BASE_URL, null).orEmpty(),
        apiKey = prefs.getString(KEY_API_KEY, null).orEmpty(),
        modelName = prefs.getString(KEY_MODEL_NAME, null).orEmpty(),
        supportsVision = prefs.getBoolean(KEY_SUPPORTS_VISION, false),
    )

    /**
     * 优先创建加密存储；失败时回退普通 SharedPreferences 并记录警告。
     * 回退使用独立文件名，避免与加密格式的文件互相污染。
     */
    private fun createPreferences(): SharedPreferences = runCatching {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            context,
            SECURE_PREFS_NAME,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
    }.getOrElse { error ->
        AppLogger.w(
            "AiConfig",
            "加密存储不可用，回退普通 SharedPreferences：${error.javaClass.simpleName}: ${error.message}",
        )
        context.getSharedPreferences(FALLBACK_PREFS_NAME, Context.MODE_PRIVATE)
    }

    private companion object {
        const val SECURE_PREFS_NAME = "ai_model_config_secure"
        const val FALLBACK_PREFS_NAME = "ai_model_config_fallback"
        const val KEY_BASE_URL = "base_url"
        const val KEY_API_KEY = "api_key"
        const val KEY_MODEL_NAME = "model_name"
        const val KEY_SUPPORTS_VISION = "supports_vision"
    }
}
