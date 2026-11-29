package com.fenji.scoretrace.data.remote.ai

/** 一条对话消息（OpenAI 兼容 `messages` 数组元素）。 */
data class AiMessage(
    /** "system" / "user" / "assistant" */
    val role: String,
    val content: String,
)
