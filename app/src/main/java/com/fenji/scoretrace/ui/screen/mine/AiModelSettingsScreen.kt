package com.fenji.scoretrace.ui.screen.mine

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fenji.scoretrace.data.model.AiModelConfig
import com.fenji.scoretrace.ui.component.mine.SettingSwitch
import com.fenji.scoretrace.ui.theme.ScoreTraceColors

/**
 * 「AI 模型设置」页：用户自填 OpenAI 兼容接口的 Base URL / API Key / 模型名，
 * 并声明该模型是否支持视觉识图。
 *
 * - 预设 chips 只填 Base URL 与模型名，绝不含 API Key
 * - API Key 默认密码态显示，可手动切换明文；不打印到日志
 * - 「测试连接」用当前输入发起一次非流式请求；「保存」写入本地加密存储
 */
@Composable
fun AiModelSettingsScreen(
    onBack: () -> Unit = {},
    viewModel: AiModelSettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var apiKeyVisible by rememberSaveable { mutableStateOf(false) }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            AiModelSettingsTopBar(onBack = onBack)

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                IntroCard()

                PresetSection(
                    state = state,
                    onPresetSelected = viewModel::applyPreset,
                    onCustomSelected = viewModel::useCustomPreset,
                )

                FieldsCard(
                    state = state,
                    apiKeyVisible = apiKeyVisible,
                    onToggleApiKeyVisible = { apiKeyVisible = !apiKeyVisible },
                    onBaseUrlChange = viewModel::onBaseUrlChange,
                    onApiKeyChange = viewModel::onApiKeyChange,
                    onModelNameChange = viewModel::onModelNameChange,
                    onSupportsVisionChange = viewModel::onSupportsVisionChange,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    OutlinedButton(
                        onClick = viewModel::testConnection,
                        enabled = !state.isTesting,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(24.dp),
                    ) {
                        if (state.isTesting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = ScoreTraceColors.BrandPrimary,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        Text(
                            text = if (state.isTesting) "测试中…" else "测试连接",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                    Button(
                        onClick = viewModel::save,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(24.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ScoreTraceColors.BrandPrimary,
                        ),
                    ) {
                        Text(text = "保存", fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    }
                }

                state.testResult?.let { result ->
                    StatusHint(
                        text = result,
                        success = result.startsWith("连接成功"),
                    )
                }
                state.savedTip?.let { tip ->
                    StatusHint(text = tip, success = true)
                }

                Text(
                    text = "API Key 仅保存在本机加密存储中，不会上传到 ScoreTrace 服务器；" +
                        "请勿在截图或日志中泄露。",
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun AiModelSettingsTopBar(onBack: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surface)
                .clickable(onClick = onBack),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "返回",
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(20.dp),
            )
        }
        Text(
            text = "AI 模型设置",
            modifier = Modifier.weight(1f),
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.width(36.dp))
    }
}

/** 页面说明：告诉用户配置项会用在哪里、Key 存在哪里。 */
@Composable
private fun IntroCard() {
    SettingsCard {
        Text(
            text = "接入你的 AI 模型",
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = "填写任意 OpenAI 兼容接口即可启用 AI 对话与拍照识分。" +
                "模型由你自己提供，API Key 仅加密保存在本机，不会上传到 ScoreTrace 服务器。",
            fontSize = 13.sp,
            lineHeight = 19.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** 预设快捷 chips：只填 Base URL 与模型名，不含 API Key。 */
@Composable
private fun PresetSection(
    state: AiModelSettingsUiState,
    onPresetSelected: (AiModelConfig.AiModelPreset) -> Unit,
    onCustomSelected: () -> Unit,
) {
    val normalizedBaseUrl = state.baseUrl.trim().trimEnd('/')
    val normalizedModel = state.modelName.trim()
    val matchedPreset = AiModelConfig.PRESETS.firstOrNull {
        it.baseUrl == normalizedBaseUrl && it.modelName == normalizedModel
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "快捷预设",
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AiModelConfig.PRESETS.forEach { preset ->
                PresetChip(
                    label = preset.label,
                    selected = matchedPreset?.id == preset.id,
                    onClick = { onPresetSelected(preset) },
                )
            }
            PresetChip(
                label = "自定义",
                selected = matchedPreset == null,
                onClick = { if (matchedPreset != null) onCustomSelected() },
            )
        }
        if (matchedPreset != null) {
            Text(
                text = "已应用「${matchedPreset.label}」预设，请填写该服务的 API Key。",
                fontSize = 12.sp,
                color = ScoreTraceColors.BrandPrimary,
            )
        }
    }
}

@Composable
private fun PresetChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val backgroundColor = if (selected) {
        ScoreTraceColors.BrandPrimary.copy(alpha = 0.14f)
    } else {
        MaterialTheme.colorScheme.surface
    }
    val textColor = if (selected) {
        ScoreTraceColors.BrandPrimary
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    Text(
        text = label,
        modifier = Modifier
            .clip(RoundedCornerShape(18.dp))
            .background(backgroundColor)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        fontSize = 13.sp,
        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        color = textColor,
    )
}

/** 配置表单：Base URL / API Key / 模型名 / 视觉开关。 */
@Composable
private fun FieldsCard(
    state: AiModelSettingsUiState,
    apiKeyVisible: Boolean,
    onToggleApiKeyVisible: () -> Unit,
    onBaseUrlChange: (String) -> Unit,
    onApiKeyChange: (String) -> Unit,
    onModelNameChange: (String) -> Unit,
    onSupportsVisionChange: (Boolean) -> Unit,
) {
    SettingsCard {
        OutlinedTextField(
            value = state.baseUrl,
            onValueChange = onBaseUrlChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Base URL") },
            placeholder = { Text("https://api.deepseek.com/v1") },
            singleLine = true,
            shape = RoundedCornerShape(24.dp),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
        )
        OutlinedTextField(
            value = state.apiKey,
            onValueChange = onApiKeyChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("API Key") },
            placeholder = { Text("sk-...") },
            singleLine = true,
            shape = RoundedCornerShape(24.dp),
            visualTransformation = if (apiKeyVisible) {
                VisualTransformation.None
            } else {
                PasswordVisualTransformation()
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            trailingIcon = {
                TextButton(
                    onClick = onToggleApiKeyVisible,
                    contentPadding = PaddingValues(horizontal = 8.dp),
                ) {
                    Text(
                        text = if (apiKeyVisible) "隐藏" else "显示",
                        fontSize = 12.sp,
                        color = ScoreTraceColors.BrandPrimary,
                    )
                }
            },
        )
        OutlinedTextField(
            value = state.modelName,
            onValueChange = onModelNameChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Model Name") },
            placeholder = { Text("deepseek-chat / glm-4v-flash / qwen-vl-max") },
            singleLine = true,
            shape = RoundedCornerShape(24.dp),
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "该模型支持视觉识图",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = AiModelConfig.visionHintFor(state.baseUrl),
                    modifier = Modifier.padding(top = 2.dp, end = 8.dp),
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            SettingSwitch(
                checked = state.supportsVision,
                onCheckedChange = onSupportsVisionChange,
            )
        }
    }
}

/** 圆角 24dp、无边框、surface 色的卡片容器。 */
@Composable
private fun SettingsCard(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        content()
    }
}

/** 页面内状态文案：测试连接结果 / 保存结果。 */
@Composable
private fun StatusHint(text: String, success: Boolean) {
    val color = if (success) ScoreTraceColors.SuccessGreen else ScoreTraceColors.ErrorRed
    Text(
        text = text,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(color.copy(alpha = 0.10f))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        fontSize = 12.sp,
        lineHeight = 17.sp,
        color = color,
    )
}
