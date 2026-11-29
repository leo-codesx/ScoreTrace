package com.fenji.scoretrace.data.model

/**
 * 用户自填的 OpenAI 兼容模型配置。
 *
 * 不再在构建期硬编码模型与 API Key：用户在「我的 → AI 模型设置」里填写后，
 * 由 [com.fenji.scoretrace.data.local.AiConfigStore] 加密保存在本机。
 * 兼容 DeepSeek（`https://api.deepseek.com/v1`）、智谱（`https://open.bigmodel.cn/api/paas/v4`）、
 * 通义（`https://dashscope.aliyuncs.com/compatible-mode/v1`）等 OpenAI 兼容服务。
 */
data class AiModelConfig(
    /** 接口 Base URL，例如 `https://api.deepseek.com/v1`；可带或不带尾部 `/` */
    val baseUrl: String = "",
    /** API Key，仅保存在本机加密存储中，绝不打日志 */
    val apiKey: String = "",
    /** 模型名，例如 `deepseek-chat` / `glm-4v-flash` */
    val modelName: String = "",
    /** 该模型是否支持 OpenAI Vision（image_url）格式的图片输入 */
    val supportsVision: Boolean = false,
) {

    /** Base URL / API Key / 模型名三者均非空才算已配置。 */
    val isConfigured: Boolean
        get() = baseUrl.isNotBlank() && apiKey.isNotBlank() && modelName.isNotBlank()

    /**
     * 规范化后的对话接口地址：去首尾空白与尾部 `/`；
     * 已以 `/chat/completions` 结尾则直接使用，否则补上该路径。
     *
     * 因此 `https://api.deepseek.com/v1`、`https://api.deepseek.com/v1/`、
     * `https://api.deepseek.com/v1/chat/completions` 都会得到同一个结果。
     */
    val chatCompletionsUrl: String
        get() {
            val normalized = baseUrl.trim().trimEnd('/')
            if (normalized.isEmpty()) return ""
            return if (normalized.endsWith(CHAT_COMPLETIONS_PATH)) {
                normalized
            } else {
                normalized + CHAT_COMPLETIONS_PATH
            }
        }

    /** 用于「我的」页与设置页展示的模型摘要；未配置时显示「未配置」。 */
    val summaryLabel: String
        get() = if (isConfigured) modelName.trim() else NOT_CONFIGURED_LABEL

    /** 一个预设：只含 Base URL 与模型名，**绝不包含 API Key**。 */
    data class AiModelPreset(
        val id: String,
        val label: String,
        val baseUrl: String,
        val modelName: String,
    )

    companion object {
        const val CHAT_COMPLETIONS_PATH = "/chat/completions"

        /** 对话请求默认温度。 */
        const val DEFAULT_TEMPERATURE = 0.7

        /** 对话请求默认 max_tokens。 */
        const val DEFAULT_MAX_TOKENS = 2048

        /** 未配置时展示给用户的统一提示文案。 */
        const val NOT_CONFIGURED_TIP = "请先在「我的 → AI 模型设置」配置 AI 模型"

        /** 已配置模型但不支持视觉识图时的统一提示文案。 */
        const val VISION_UNSUPPORTED_TIP =
            "当前配置的 AI 模型不支持图片识别，请前往「AI 模型设置」切换支持 Vision 的模型（如 GLM-4V、Qwen-VL 等）"

        /** 「我的」页模型摘要的未配置占位文案。 */
        const val NOT_CONFIGURED_LABEL = "未配置"

        /** 常用 OpenAI 兼容服务的预设（仅 Base URL + 模型名，不含 Key）。 */
        val PRESETS: List<AiModelPreset> = listOf(
            AiModelPreset(
                id = "deepseek",
                label = "DeepSeek",
                baseUrl = "https://api.deepseek.com/v1",
                modelName = "deepseek-chat",
            ),
            AiModelPreset(
                id = "glm",
                label = "智谱 GLM",
                baseUrl = "https://open.bigmodel.cn/api/paas/v4",
                modelName = "glm-4",
            ),
            AiModelPreset(
                id = "qwen",
                label = "通义千问",
                baseUrl = "https://dashscope.aliyuncs.com/compatible-mode/v1",
                modelName = "qwen-max",
            ),
        )

        /**
         * 按当前 Base URL 给出「支持 Vision 的模型」建议文案。
         * 仅作提示，不自动改写用户填写的模型名。
         */
        fun visionHintFor(baseUrl: String): String {
            val normalized = baseUrl.trim().lowercase()
            return when {
                "bigmodel.cn" in normalized ->
                    "如需识图，把模型名改为 glm-4v-flash / glm-4v-plus，并打开下方开关"
                "dashscope.aliyuncs.com" in normalized ->
                    "如需识图，把模型名改为 qwen-vl-max / qwen-vl-plus，并打开下方开关"
                "deepseek.com" in normalized ->
                    "DeepSeek 对话模型暂不支持图片识别；识图可切换智谱 GLM-4V 或通义 Qwen-VL"
                "generativelanguage.googleapis.com" in normalized ->
                    "Gemini 模型通常原生支持图片识别（如 gemini-2.0-flash）"
                "openai.com" in normalized ->
                    "OpenAI 的 gpt-4o / gpt-4.1 等模型支持图片识别"
                else ->
                    "请确认所选模型支持 OpenAI Vision 格式（image_url），否则拍照识分会失败"
            }
        }
    }
}
