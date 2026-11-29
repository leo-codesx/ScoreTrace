package com.fenji.scoretrace.data.repository

import com.fenji.scoretrace.data.local.AiConfigStore
import com.fenji.scoretrace.data.model.AiModelConfig
import com.fenji.scoretrace.data.model.ScoreSheetType
import com.fenji.scoretrace.data.remote.ai.AiChatCompletionResponse
import com.fenji.scoretrace.data.remote.ai.AiChatStreamChunk
import com.fenji.scoretrace.data.remote.ai.AiMessage
import com.fenji.scoretrace.util.AppLogger
import com.google.gson.Gson
import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.google.gson.JsonPrimitive
import com.google.gson.Strictness
import com.google.gson.annotations.SerializedName
import com.google.gson.stream.JsonReader
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException
import java.io.StringReader
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.inject.Inject
import javax.inject.Named
import javax.inject.Singleton
import javax.net.ssl.SSLException

/** 识别出的单科分数 */
data class ScoreSheetSubject(val name: String, val score: Double)

/** 成绩单结构化识别结果 */
data class ScoreSheetData(
    val examName: String,
    val examDate: String,
    val scores: List<ScoreSheetSubject>,
    val classRank: Int?,
    val gradeRank: Int?,
)

/** AI 调用错误：携带服务端返回的 [code] 与可读 [message]，便于 UI 展示具体原因。 */
class AiException(val code: String?, override val message: String) : Exception(message)

/** 尚未配置 AI 模型（baseUrl / apiKey / modelName 有缺失）时抛出。 */
class AiNotConfiguredException : Exception("尚未配置 AI 模型")

/**
 * 通用 OpenAI 兼容 AI 仓库。
 *
 * 不再区分 DeepSeek / GLM：所有请求都发往用户在「AI 模型设置」里填写的
 * [AiModelConfig.chatCompletionsUrl]，用 OkHttp + Gson（JsonObject 手工构建请求体）直连，
 * 不依赖 Retrofit 与构建期硬编码的 Base URL / Key。
 *
 * - [chat]：非流式一次性对话，返回 `choices[0].message.content`
 * - [chatStream]：SSE 流式对话，逐段 emit 增量文本，`[DONE]` 时 emit 空串；
 *   若服务端忽略 `stream` 直接返回整包 JSON，则解析后 emit 全文 + 空串
 * - [testConnection]：用传入配置测试连通性（消息内容 "ping"，maxTokens 16）
 * - [detectSheetType] / [recognizeScoreSheet]：拍照识分，沿用原 GLM 视觉实现的业务语义
 */
@Singleton
class GenericAiRepository @Inject constructor(
    @param:Named("ai") private val okHttpClient: OkHttpClient,
    private val gson: Gson,
    private val aiConfigStore: AiConfigStore,
) {

    /** 当前是否已完成 AI 模型配置。 */
    fun isConfigured(): Boolean = aiConfigStore.current().isConfigured

    /**
     * 非流式对话，返回模型回复文本。
     * 未配置时返回失败的 [AiNotConfiguredException]；HTTP / 网络错误返回可读的 [AiException]。
     */
    suspend fun chat(
        messages: List<AiMessage>,
        systemPrompt: String? = null,
        temperature: Double = AiModelConfig.DEFAULT_TEMPERATURE,
        maxTokens: Int = AiModelConfig.DEFAULT_MAX_TOKENS,
    ): Result<String> = withContext(Dispatchers.IO) {
        val config = aiConfigStore.current()
        if (!config.isConfigured) {
            return@withContext Result.failure(AiNotConfiguredException())
        }
        runCatching {
            val body = buildChatBody(
                config = config,
                messages = messages,
                systemPrompt = systemPrompt,
                temperature = temperature,
                maxTokens = maxTokens,
                stream = false,
            )
            execute(config, body).use { response ->
                val rawBody = runCatching { response.body?.string() }.getOrNull()
                if (!response.isSuccessful) {
                    throw errorFromResponse(response.code, response.message, rawBody)
                }
                parseContent(rawBody, config.modelName)
            }
        }.fold(
            onSuccess = { Result.success(it) },
            onFailure = { Result.failure(it.toReadableError()) },
        )
    }

    /**
     * 流式对话（SSE）。每个 emit 是一段增量文本；emit 空字符串表示结束。
     * 未配置时流内抛出 [AiNotConfiguredException]（由上层 toast + 跳转设置）。
     */
    fun chatStream(
        messages: List<AiMessage>,
        systemPrompt: String? = null,
        temperature: Double = AiModelConfig.DEFAULT_TEMPERATURE,
        maxTokens: Int = AiModelConfig.DEFAULT_MAX_TOKENS,
    ): Flow<String> = flow {
        val config = aiConfigStore.current()
        if (!config.isConfigured) throw AiNotConfiguredException()
        AppLogger.i(
            "AiChat",
            "stream start model=${config.modelName} messages=${messages.size}",
        )
        val body = buildChatBody(
            config = config,
            messages = messages,
            systemPrompt = systemPrompt,
            temperature = temperature,
            maxTokens = maxTokens,
            stream = true,
        )
        try {
            execute(config, body).use { response ->
                if (!response.isSuccessful) {
                    val rawBody = runCatching { response.body?.string() }.getOrNull()
                    throw errorFromResponse(response.code, response.message, rawBody)
                }
                val responseBody = response.body ?: throw AiException(null, "AI 响应体为空")
                val reader = responseBody.charStream().buffered()
                var line: String? = reader.readLine()
                // 跳过响应头之后可能出现的空行
                while (line != null && line.trim().isEmpty()) {
                    line = reader.readLine()
                }
                if (line == null) throw AiException(null, "AI 响应体为空")
                val firstLine: String = line

                // 部分服务端会忽略 stream=true 直接返回整包 JSON：整体解析后一次性吐出
                if (!firstLine.trim().startsWith(SSE_DATA_PREFIX)) {
                    val whole = buildString {
                        append(firstLine)
                        append('\n')
                        reader.forEachLine { append(it).append('\n') }
                    }
                    val content = parseContent(whole, config.modelName)
                    AppLogger.i("AiChat", "stream fallback to whole json len=${content.length}")
                    emit(content)
                    emit("")
                    return@use
                }

                while (line != null) {
                    val current = line.trim()
                    if (current.startsWith(SSE_DATA_PREFIX)) {
                        val data = current.removePrefix(SSE_DATA_PREFIX).trim()
                        if (data == SSE_DONE) {
                            AppLogger.i("AiChat", "stream done")
                            emit("")
                            break
                        }
                        val delta = runCatching {
                            gson.fromJson(data, AiChatStreamChunk::class.java)
                        }.getOrNull()?.choices?.firstOrNull()?.delta?.content
                        if (!delta.isNullOrEmpty()) emit(delta)
                    }
                    line = reader.readLine()
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: AiException) {
            throw e
        } catch (e: Exception) {
            AppLogger.w("AiChat", "stream failed: ${e.javaClass.simpleName} ${e.message}")
            throw AiException(null, readableNetworkMessage(e))
        }
    }.flowOn(Dispatchers.IO)

    /**
     * 用传入的配置测试连通性（非流式，消息 "ping"，maxTokens 16）。
     * 成功时返回模型回复文本；失败时返回可读原因（HTTP 状态 / 服务端错误信息 / 网络问题）。
     */
    suspend fun testConnection(config: AiModelConfig): Result<String> = withContext(Dispatchers.IO) {
        val normalized = config.copy(
            baseUrl = config.baseUrl.trim().trimEnd('/'),
            apiKey = config.apiKey.trim(),
            modelName = config.modelName.trim(),
        )
        if (!normalized.isConfigured) {
            return@withContext Result.failure(AiNotConfiguredException())
        }
        AppLogger.i("AiConfig", "test connection model=${normalized.modelName} url=${normalized.chatCompletionsUrl}")
        runCatching {
            val body = buildChatBody(
                config = normalized,
                messages = listOf(AiMessage(role = "user", content = "ping")),
                systemPrompt = null,
                temperature = 0.0,
                maxTokens = 16,
                stream = false,
            )
            execute(normalized, body).use { response ->
                val rawBody = runCatching { response.body?.string() }.getOrNull()
                if (!response.isSuccessful) {
                    throw errorFromResponse(response.code, response.message, rawBody)
                }
                parseTestConnectionContent(rawBody)
            }
        }.fold(
            onSuccess = { Result.success(it) },
            onFailure = { Result.failure(it.toReadableError()) },
        )
    }

    /**
     * 测试连接专用的响应解析：HTTP 200 即视为连通，即使模型没输出可见文本（如推理模型
     * 把内容放在 reasoning 字段）也返回成功占位，避免误报「配置失败」。
     */
    private fun parseTestConnectionContent(raw: String?): String {
        val text = raw?.takeIf { it.isNotBlank() }
            ?: return "（服务已响应，但未返回内容）"
        val dto = runCatching { gson.fromJson(text, AiChatCompletionResponse::class.java) }.getOrNull()
            ?: return "（服务已响应，但响应格式无法解析）"
        dto.error?.let { error ->
            throw AiException(
                error.code,
                error.message?.takeIf { it.isNotBlank() } ?: "AI 返回错误",
            )
        }
        return dto.choices.firstOrNull()?.message?.content?.takeIf { it.isNotBlank() }
            ?: "（服务已响应，但模型未返回文本）"
    }

    /**
     * 自动判断图片类型：personal / class_ranking / other。
     * 作为「AI 自动判断」主流程的第一步；失败或不确定（other）时由 UI 降级为手动选择。
     */
    suspend fun detectSheetType(imageDataUrl: String): Result<ScoreSheetType> =
        callVisionModel(imageDataUrl, TYPE_PROMPT, MAX_TOKENS_TYPE).mapCatching { content ->
            val dto = parseJson(cleanJsonContent(content), TypeRaw::class.java)
            when (dto?.type?.trim()?.lowercase()) {
                "personal" -> ScoreSheetType.PERSONAL
                "class_ranking" -> ScoreSheetType.CLASS_RANKING
                else -> ScoreSheetType.OTHER
            }
        }

    /**
     * 拍照识分统一入口：类型由**用户主动选择**（避免模型误判与内容审核）。
     * [type] = PERSONAL → 直接提取；= CLASS_RANKING 且 [name] 为空 → 返回 [VisionResult.ClassRanking]
     *（触发姓名弹窗），有 [name] → 按姓名提取该行。
     * [imageDataUrl] 为 `data:image/jpeg;base64,...`；[onStage] 在各阶段开始时回调。
     */
    suspend fun recognizeScoreSheet(
        imageDataUrl: String,
        type: ScoreSheetType,
        name: String? = null,
        onStage: (VisionStage) -> Unit = {},
    ): Result<VisionResult> = when (type) {
        ScoreSheetType.PERSONAL -> {
            AppLogger.i("AiVision", "start type=PERSONAL")
            onStage(VisionStage.EXTRACTING)
            extractPersonalScore(imageDataUrl).fold(
                onSuccess = {
                    AppLogger.i("AiVision", "success type=PERSONAL subjects=${it.scores.size}")
                    Result.success(VisionResult.Personal(it))
                },
                onFailure = {
                    AppLogger.e("AiVision", "fail type=PERSONAL code=${codeOf(it)}", it)
                    Result.success(VisionResult.Error(codeOf(it), messageOf(it)))
                },
            )
        }

        ScoreSheetType.CLASS_RANKING -> {
            if (name.isNullOrBlank()) {
                Result.success(VisionResult.ClassRanking("检测到班级排名表，请输入你的姓名"))
            } else {
                AppLogger.i("AiVision", "start type=CLASS_RANKING name=$name")
                onStage(VisionStage.SEARCHING)
                extractClassRankingRow(imageDataUrl, name).fold(
                    onSuccess = {
                        AppLogger.i("AiVision", "success type=CLASS_RANKING subjects=${it.scores.size}")
                        Result.success(VisionResult.Personal(it))
                    },
                    onFailure = {
                        AppLogger.e("AiVision", "fail type=CLASS_RANKING code=${codeOf(it)}", it)
                        Result.success(VisionResult.Error(codeOf(it), messageOf(it)))
                    },
                )
            }
        }

        // UI 目前只提供 PERSONAL / CLASS_RANKING；保留分支以防未来扩展
        ScoreSheetType.OTHER -> Result.success(VisionResult.Error("UNSUPPORTED", "不支持的图片类型"))
    }

    /** 步骤二（个人成绩单）：结构化提取。 */
    private suspend fun extractPersonalScore(imageDataUrl: String): Result<ScoreSheetData> =
        callVisionModel(imageDataUrl, SCORE_PROMPT, MAX_TOKENS_SCORE).mapCatching { parseScoreData(it) }

    /** 步骤二（班级排名表）：按姓名定位该行并提取。 */
    private suspend fun extractClassRankingRow(imageDataUrl: String, name: String): Result<ScoreSheetData> =
        callVisionModel(imageDataUrl, rankingPrompt(name), MAX_TOKENS_ROW).mapCatching { content ->
            if (content.contains(CODE_NOT_FOUND, ignoreCase = true)) {
                throw AiException(CODE_NOT_FOUND, "未找到该姓名")
            }
            parseScoreData(content)
        }

    /** 发一次视觉请求并返回模型的 text 内容；仅对 1305 限流做指数退避重试。 */
    private suspend fun callVisionModel(
        imageDataUrl: String,
        prompt: String,
        maxTokens: Int,
    ): Result<String> {
        val config = aiConfigStore.current()
        if (!config.isConfigured) {
            return Result.failure(AiNotConfiguredException())
        }
        if (!config.supportsVision) {
            return Result.failure(
                AiException(CODE_VISION_UNSUPPORTED, "当前配置的 AI 模型不支持图片识别"),
            )
        }
        // 图片 base64 长度（不含前缀）：排查图片压缩问题用
        AppLogger.i(
            "AiVision",
            "request model=${config.modelName} maxTokens=$maxTokens imageDataUrlLen=${imageDataUrl.length}",
        )
        var lastError: Throwable? = null
        repeat(MAX_ATTEMPTS) { attempt ->
            val attemptResult: Result<String> = try {
                val body = buildVisionBody(config, prompt, imageDataUrl, maxTokens)
                execute(config, body).use { response ->
                    val rawBody = runCatching { response.body?.string() }.getOrNull()
                    if (!response.isSuccessful) {
                        throw errorFromResponse(response.code, response.message, rawBody)
                    }
                    val content = parseContent(rawBody, config.modelName)
                    // 记录原始返回（截断），便于「开发者选项 → 导出日志」排查模型输出格式
                    AppLogger.d("AiVision", "raw len=${content.length} head=${content.take(300)}")
                    Result.success(content)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
            if (attemptResult.isSuccess) return attemptResult
            val error = attemptResult.exceptionOrNull()
            lastError = error
            val retryable = (error as? AiException)?.code == CODE_RATE_LIMIT
            if (!retryable || attempt == MAX_ATTEMPTS - 1) {
                return Result.failure(error?.toReadableError() ?: AiException(null, "识别失败"))
            }
            delay(RETRY_BASE_DELAY_MS * (1L shl attempt))
        }
        return Result.failure(lastError?.toReadableError() ?: AiException(null, "识别失败"))
    }

    private fun parseScoreData(raw: String): ScoreSheetData {
        val json = cleanJsonContent(raw)
        val dto = parseJson(json, ScoreSheetRaw::class.java)
            ?: throw AiException(null, "识别结果格式异常")
        val scores = dto.scores.orEmpty()
            .filterKeys { it.isNotBlank() }
            .map { (name, score) -> ScoreSheetSubject(name, score) }
        if (scores.isEmpty() && dto.examName.isNullOrBlank()) {
            throw AiException(null, "未能识别出成绩信息")
        }
        return ScoreSheetData(
            examName = dto.examName.orEmpty(),
            examDate = dto.examDate.orEmpty(),
            scores = scores,
            classRank = dto.classRank,
            gradeRank = dto.gradeRank,
        )
    }

    // ── 请求构建 ────────────────────────────────────────────────

    /** 严格 OpenAI 请求体：model / messages / stream / temperature / max_tokens。 */
    private fun buildChatBody(
        config: AiModelConfig,
        messages: List<AiMessage>,
        systemPrompt: String?,
        temperature: Double,
        maxTokens: Int,
        stream: Boolean,
    ): String {
        val root = JsonObject().apply {
            addProperty("model", config.modelName)
            add("messages", buildMessagesArray(messages, systemPrompt))
            addProperty("stream", stream)
            addProperty("temperature", temperature)
            addProperty("max_tokens", maxTokens)
        }
        return gson.toJson(root)
    }

    /** messages 数组：system prompt（若有）放首位，其余按原顺序。 */
    private fun buildMessagesArray(messages: List<AiMessage>, systemPrompt: String?): JsonArray {
        val array = JsonArray()
        if (!systemPrompt.isNullOrBlank()) {
            array.add(
                JsonObject().apply {
                    addProperty("role", "system")
                    addProperty("content", systemPrompt)
                },
            )
        }
        messages.forEach { message ->
            array.add(
                JsonObject().apply {
                    addProperty("role", message.role)
                    addProperty("content", message.content)
                },
            )
        }
        return array
    }

    /** 视觉请求体：user 消息的 content 为 [{text}, {image_url:{url}}] 数组。 */
    private fun buildVisionBody(
        config: AiModelConfig,
        prompt: String,
        imageDataUrl: String,
        maxTokens: Int,
    ): String {
        val contentArray = JsonArray().apply {
            add(
                JsonObject().apply {
                    addProperty("type", "text")
                    addProperty("text", prompt)
                },
            )
            add(
                JsonObject().apply {
                    addProperty("type", "image_url")
                    add("image_url", JsonObject().apply { addProperty("url", imageDataUrl) })
                },
            )
        }
        val userMessage = JsonObject().apply {
            addProperty("role", "user")
            add("content", contentArray)
        }
        val root = JsonObject().apply {
            addProperty("model", config.modelName)
            add("messages", JsonArray().apply { add(userMessage) })
            addProperty("stream", false)
            addProperty("temperature", 0.2)
            addProperty("max_tokens", maxTokens)
        }
        return gson.toJson(root)
    }

    /** 用当前配置发一次 POST；Authorization 头在请求上手动设置，不打日志、不经拦截器。 */
    private fun execute(config: AiModelConfig, jsonBody: String): Response {
        val request = Request.Builder()
            .url(config.chatCompletionsUrl)
            .header("Authorization", "Bearer ${config.apiKey}")
            .header("Content-Type", "application/json")
            .post(jsonBody.toRequestBody(JSON_MEDIA_TYPE))
            .build()
        return okHttpClient.newCall(request).execute()
    }

    // ── 响应解析 ────────────────────────────────────────────────

    /** 解析非流式响应为 `choices[0].message.content`；HTTP 200 里的 error 体也当失败。 */
    private fun parseContent(raw: String?, modelName: String? = null): String {
        val text = raw?.takeIf { it.isNotBlank() }
            ?: throw AiException(null, "AI 返回内容为空")
        val dto = runCatching { gson.fromJson(text, AiChatCompletionResponse::class.java) }.getOrNull()
            ?: throw AiException(null, "AI 返回格式异常")
        dto.error?.let { error ->
            throw AiException(
                error.code,
                error.message?.takeIf { it.isNotBlank() } ?: "AI 返回错误",
            )
        }
        val content = dto.choices.firstOrNull()?.message?.content
        if (content.isNullOrBlank()) {
            val detail = modelName?.takeIf { it.isNotBlank() }?.let { "（模型 $it）" }.orEmpty()
            throw AiException(null, "AI 未返回内容$detail")
        }
        return content
    }

    /** 解析 4xx/5xx 错误体，兼容 `{"error":{"code","message"}}` 与 `{"error":"..."}`。 */
    private fun errorFromResponse(
        httpCode: Int,
        httpMessage: String,
        rawBody: String?,
    ): AiException {
        val fallback = "HTTP $httpCode ${httpMessage.orEmpty()}".trim()
        if (rawBody.isNullOrBlank()) {
            AppLogger.w("AiHttp", "http $httpCode empty body")
            return AiException(null, fallback)
        }
        AppLogger.w("AiHttp", "http $httpCode body=${rawBody.take(600)}")
        val errorElement = runCatching { JsonParser.parseString(rawBody) }
            .getOrNull()
            ?.takeIf { it.isJsonObject }
            ?.asJsonObject
            ?.get("error")
        return when {
            errorElement == null || errorElement.isJsonNull -> AiException(null, fallback)
            errorElement.isJsonObject -> {
                val obj = errorElement.asJsonObject
                val code = obj.get("code")?.asReadableString()?.takeIf { it.isNotBlank() }
                val message = obj.get("message")?.asReadableString()?.takeIf { it.isNotBlank() }
                AiException(code, message ?: fallback)
            }
            errorElement.isJsonPrimitive ->
                AiException(null, errorElement.asReadableString().takeIf { it.isNotBlank() } ?: fallback)
            else -> AiException(null, fallback)
        }
    }

    private fun JsonElement.asReadableString(): String = runCatching {
        if (isJsonPrimitive) (this as JsonPrimitive).asString else toString()
    }.getOrDefault("")

    /** 把网络异常翻译成用户可读文案；已在 [AiException] 中的保持原样。 */
    private fun Throwable.toReadableError(): Throwable =
        if (this is AiException || this is AiNotConfiguredException) this
        else AiException(null, readableNetworkMessage(this))

    private fun readableNetworkMessage(error: Throwable): String = when (error) {
        is AiException -> error.message
        is AiNotConfiguredException -> error.message ?: NOT_CONFIGURED_MESSAGE
        is SocketTimeoutException -> "请求超时，请检查网络与 Base URL"
        is UnknownHostException -> "无法解析服务器地址，请检查 Base URL 是否正确"
        is SSLException -> "HTTPS 证书校验失败，请检查 Base URL"
        is IOException -> error.message?.takeIf { it.isNotBlank() }
            ?.let { "网络错误：$it" }
            ?: "网络错误，请稍后重试"
        else -> error.message?.takeIf { it.isNotBlank() } ?: "请求失败，请重试"
    }

    /** 先按标准 JSON 解析；失败再用宽容模式兜底（容忍未加引号的键名等）。 */
    private fun <T> parseJson(json: String, clazz: Class<T>): T? {
        runCatching { gson.fromJson(json, clazz) }.getOrNull()?.let { return it }
        val reader = JsonReader(StringReader(json))
        reader.strictness = Strictness.LENIENT
        return try {
            gson.fromJson(reader, clazz)
        } catch (e: Exception) {
            null
        } finally {
            reader.close()
        }
    }

    /**
     * 清洗模型输出，尽量还原出合法 JSON：
     * 1) 剥离 markdown 代码块围栏；2) 去除 BOM 与零宽字符；3) 截取首个 `{` 到末个 `}`。
     */
    private fun cleanJsonContent(raw: String): String {
        var s = raw.trim()

        val codeBlock = CODE_BLOCK_REGEX.find(s)
        if (codeBlock != null) {
            s = codeBlock.groupValues[1].trim()
        }

        s = s.replace("\uFEFF", "").replace("\u200B", "").trim()

        val start = s.indexOf('{')
        val end = s.lastIndexOf('}')
        if (start >= 0 && end > start) {
            s = s.substring(start, end + 1)
        }
        return s
    }

    private fun codeOf(error: Throwable): String = (error as? AiException)?.code ?: "ERROR"

    private fun messageOf(error: Throwable): String =
        error.message?.takeIf { it.isNotBlank() } ?: "识别失败"

    private fun rankingPrompt(name: String): String = """
        这是一张班级排名表。请找到姓名为「$name」的学生所在行，提取其成绩信息。
        如果表格中不存在该姓名，仅返回：{"error":"NOT_FOUND"}
        如果找到，返回与下列结构相同的 JSON：
        {
          "exam_name": "考试名称",
          "exam_date": "yyyy-MM-dd",
          "scores": {"语文": 120, "数学": 130, "英语": 125, "物理": 80, "化学": 85, "生物": 82},
          "class_rank": 12,
          "grade_rank": 100
        }
        要求：分值为纯数字不带单位；识别不到的字段用 null 或省略；日期统一 yyyy-MM-dd。
        输出要求：仅返回 JSON 对象，禁止 markdown 代码块、注释、前后说明文字。第一个字符必须是 {，最后一个字符必须是 }。
    """.trimIndent()

    private data class TypeRaw(
        @SerializedName("type") val type: String? = null,
    )

    private data class ScoreSheetRaw(
        @SerializedName("exam_name") val examName: String? = null,
        @SerializedName("exam_date") val examDate: String? = null,
        @SerializedName("scores") val scores: Map<String, Double>? = null,
        @SerializedName("class_rank") val classRank: Int? = null,
        @SerializedName("grade_rank") val gradeRank: Int? = null,
    )

    private companion object {
        val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

        const val SSE_DATA_PREFIX = "data:"
        const val SSE_DONE = "[DONE]"

        const val MAX_ATTEMPTS = 3
        const val RETRY_BASE_DELAY_MS = 800L
        const val CODE_RATE_LIMIT = "1305"
        const val CODE_NOT_FOUND = "NOT_FOUND"
        const val CODE_VISION_UNSUPPORTED = "VISION_UNSUPPORTED"

        const val NOT_CONFIGURED_MESSAGE = "尚未配置 AI 模型"

        // 视觉输出的 max_tokens：兼顾 glm-4v-flash 的 [1,1024] 上限
        const val MAX_TOKENS_TYPE = 64
        const val MAX_TOKENS_SCORE = 1024
        const val MAX_TOKENS_ROW = 512

        val CODE_BLOCK_REGEX = Regex("```(?:json)?\\s*([\\s\\S]*?)\\s*```", RegexOption.IGNORE_CASE)

        val TYPE_PROMPT = """
            判断这张图片的类型，只返回如下 JSON 之一：
            {"type":"personal"} 表示个人成绩单（单人多科成绩）；
            {"type":"class_ranking"} 表示班级排名表（含多行学生数据）；
            {"type":"other"} 表示与成绩无关的图片。
            输出要求：仅输出 JSON 对象，禁止任何说明文字。第一个字符必须是 {，最后一个字符必须是 }。
        """.trimIndent()

        val SCORE_PROMPT = """
            你是成绩单识别助手。请识别这张成绩单图片，**只返回一个 JSON 对象**：
            {
              "exam_name": "考试名称",
              "exam_date": "yyyy-MM-dd",
              "scores": {"语文": 120, "数学": 130, "英语": 125, "物理": 80, "化学": 85, "生物": 82},
              "class_rank": 12,
              "grade_rank": 100
            }
            要求：
            1. scores 的键必须是图片中确实出现的科目名（可选：语文/数学/英语/物理/化学/生物/政治/历史/地理）。
            2. 识别不到的字段用 null 或直接省略。
            3. 分值为纯数字，不带单位；日期统一为 yyyy-MM-dd。
            输出要求：仅返回 JSON 对象，禁止添加 markdown 代码块、注释、前后说明文字。第一个字符必须是 {，最后一个字符必须是 }。
        """.trimIndent()
    }
}
