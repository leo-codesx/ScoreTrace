package com.fenji.scoretrace.data.remote.ai

import com.google.gson.annotations.SerializedName

/**
 * OpenAI 兼容的非流式 / 整包响应。
 * 请求体由 repository 用 JsonObject 手工构建，这里只负责解析响应。
 */
data class AiChatCompletionResponse(
    val choices: List<AiChoice> = emptyList(),
    /** 部分服务在 HTTP 200 时也返回错误体 */
    val error: AiErrorDetail? = null,
)

data class AiChoice(
    val message: AiAssistantMessage? = null,
    @SerializedName("finish_reason")
    val finishReason: String? = null,
)

data class AiAssistantMessage(
    val role: String? = null,
    val content: String? = null,
)

/** SSE 流式增量块（`data: {...}`）。 */
data class AiChatStreamChunk(
    val choices: List<AiStreamChoice> = emptyList(),
    val error: AiErrorDetail? = null,
)

data class AiStreamChoice(
    val delta: AiStreamDelta? = null,
    @SerializedName("finish_reason")
    val finishReason: String? = null,
)

data class AiStreamDelta(
    val role: String? = null,
    /** 增量文本；思考态 / 首个 chunk 可能为 null */
    val content: String? = null,
)

/** 错误体：`{"error":{"code":"1305","message":"..."}}` */
data class AiErrorDetail(
    val code: String? = null,
    val message: String? = null,
)
