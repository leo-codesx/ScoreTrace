package com.fenji.scoretrace.ui.screen.mine

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fenji.scoretrace.data.local.AiConfigStore
import com.fenji.scoretrace.data.model.AiModelConfig
import com.fenji.scoretrace.data.repository.GenericAiRepository
import com.fenji.scoretrace.util.AppLogger
import com.fenji.scoretrace.util.AppToast
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** 「AI 模型设置」页状态。 */
data class AiModelSettingsUiState(
    val baseUrl: String = "",
    val apiKey: String = "",
    val modelName: String = "",
    val supportsVision: Boolean = false,
    /** 测试连接进行中 */
    val isTesting: Boolean = false,
    /** 测试连接的结果文案（页面内展示） */
    val testResult: String? = null,
    /** 保存后的页面内提示文案 */
    val savedTip: String? = null,
)

/**
 * 「AI 模型设置」页 ViewModel。
 *
 * 从 [AiConfigStore] 读取当前配置做初始值；保存时规范化 Base URL 后写回加密存储。
 * 测试连接使用**当前输入框内容**构造临时配置，不必先保存。
 */
@HiltViewModel
class AiModelSettingsViewModel @Inject constructor(
    private val configStore: AiConfigStore,
    private val aiRepository: GenericAiRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(initialState())
    val state: StateFlow<AiModelSettingsUiState> = _state.asStateFlow()

    private fun initialState(): AiModelSettingsUiState {
        val config = configStore.current()
        return AiModelSettingsUiState(
            baseUrl = config.baseUrl,
            apiKey = config.apiKey,
            modelName = config.modelName,
            supportsVision = config.supportsVision,
        )
    }

    fun onBaseUrlChange(value: String) = updateInput { it.copy(baseUrl = value) }

    fun onApiKeyChange(value: String) = updateInput { it.copy(apiKey = value) }

    fun onModelNameChange(value: String) = updateInput { it.copy(modelName = value) }

    fun onSupportsVisionChange(checked: Boolean) = updateInput { it.copy(supportsVision = checked) }

    /** 点击「自定义」：清空预设填入的 Base URL / 模型名（已填的 API Key 保留）。 */
    fun useCustomPreset() {
        _state.update {
            it.copy(
                baseUrl = "",
                modelName = "",
                supportsVision = false,
                testResult = null,
                savedTip = null,
            )
        }
    }

    /** 点击预设 chips：只填 Base URL 与模型名，不动已填的 API Key。 */
    fun applyPreset(preset: AiModelConfig.AiModelPreset) {
        _state.update {
            it.copy(
                baseUrl = preset.baseUrl,
                modelName = preset.modelName,
                // 预设均为对话模型，默认不勾选视觉；需要识图时由用户切换支持 Vision 的模型
                supportsVision = false,
                testResult = null,
                savedTip = null,
            )
        }
    }

    /** 测试连接：用当前输入构造临时配置，未通过校验时给页面内提示。 */
    fun testConnection() {
        val config = currentInputConfig()
        val validationError = validate(config)
        if (validationError != null) {
            _state.update { it.copy(testResult = validationError, isTesting = false) }
            AppToast.warning(validationError)
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(isTesting = true, testResult = null, savedTip = null) }
            AppLogger.i(
                "AiConfig",
                "testConnection model=${config.modelName} url=${config.chatCompletionsUrl}",
            )
            val result = aiRepository.testConnection(config)
            val message = result.fold(
                onSuccess = { reply ->
                    val preview = reply.trim().replace(WHITESPACE_REGEX, " ").take(60)
                    if (preview.isBlank()) "连接成功，模型已响应" else "连接成功：$preview"
                },
                onFailure = { error ->
                    val detail = error.message?.takeIf { it.isNotBlank() } ?: "未知错误"
                    "连接失败：$detail"
                },
            )
            _state.update { it.copy(isTesting = false, testResult = message) }
            if (result.isSuccess) {
                AppToast.success("连接成功")
            } else {
                AppToast.error(message)
            }
        }
    }

    /** 保存配置：校验 → 规范化 Base URL → 写入加密存储，并刷新页面内提示。 */
    fun save() {
        val config = currentInputConfig()
        val validationError = validate(config)
        if (validationError != null) {
            _state.update { it.copy(savedTip = validationError) }
            AppToast.warning(validationError)
            return
        }
        configStore.save(config)
        _state.update {
            it.copy(
                baseUrl = config.baseUrl,
                apiKey = config.apiKey,
                modelName = config.modelName,
                savedTip = "已保存，AI 对话与拍照识分即刻生效",
            )
        }
        AppToast.success("AI 模型配置已保存")
    }

    /** 当前输入 → 配置；Base URL 去空白与尾部 `/`，模型名 / Key 去首尾空白。 */
    private fun currentInputConfig(): AiModelConfig {
        val current = _state.value
        return AiModelConfig(
            baseUrl = current.baseUrl.trim().trimEnd('/'),
            apiKey = current.apiKey.trim(),
            modelName = current.modelName.trim(),
            supportsVision = current.supportsVision,
        )
    }

    /** 输入校验：URL 需 http/https，模型名与 API Key 非空。 */
    private fun validate(config: AiModelConfig): String? = when {
        config.baseUrl.isBlank() ->
            "请填写 Base URL，例如 https://api.deepseek.com/v1"
        !config.baseUrl.startsWith("http://", ignoreCase = true) &&
            !config.baseUrl.startsWith("https://", ignoreCase = true) ->
            "Base URL 必须以 http:// 或 https:// 开头"
        config.modelName.isBlank() ->
            "请填写模型名称，例如 deepseek-chat"
        config.apiKey.isBlank() ->
            "请填写 API Key"
        else -> null
    }

    /** 输入变更时清掉旧的测试 / 保存结果，避免展示过期状态。 */
    private fun updateInput(transform: (AiModelSettingsUiState) -> AiModelSettingsUiState) {
        _state.update { transform(it).copy(testResult = null, savedTip = null) }
    }

    private companion object {
        val WHITESPACE_REGEX = Regex("\\s+")
    }
}
