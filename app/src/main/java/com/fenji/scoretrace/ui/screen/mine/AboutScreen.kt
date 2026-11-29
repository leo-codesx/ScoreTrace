package com.fenji.scoretrace.ui.screen.mine

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fenji.scoretrace.BuildConfig
import com.fenji.scoretrace.R
import com.fenji.scoretrace.ui.theme.ContainerShape
import com.fenji.scoretrace.ui.theme.Dimens
import com.fenji.scoretrace.ui.theme.Dimensions
import com.fenji.scoretrace.ui.theme.ScoreTraceColors
import com.fenji.scoretrace.ui.theme.softCardShadow
import com.fenji.scoretrace.util.AppUpdateInfo

/** 关于 ScoreTrace：Logo + 版本 + 简介 + 检查更新 / 开源许可 / 隐私政策 / 用户协议。 */
@Composable
fun AboutScreen(
    onBack: () -> Unit,
    onOpenPrivacy: () -> Unit = {},
    onOpenAgreement: () -> Unit = {},
) {
    var showLicenses by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = scheme.background,
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            MineSubPageTopBar(title = "关于 ScoreTrace", onBack = onBack)

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = Dimens.PageHorizontal),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(modifier = Modifier.height(Dimensions.SpacingMedium))

                Box(
                    modifier = Modifier
                        .size(88.dp)
                        .softCardShadow(elevation = 8.dp, shape = RoundedCornerShape(24.dp))
                        .clip(RoundedCornerShape(24.dp))
                        .background(scheme.surface),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        painter = painterResource(R.drawable.ic_launcher_foreground),
                        contentDescription = "ScoreTrace",
                        modifier = Modifier.size(72.dp),
                    )
                }
                Spacer(modifier = Modifier.height(Dimensions.SpacingSmallMedium))
                Text("ScoreTrace", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = scheme.onSurface)
                Spacer(modifier = Modifier.height(Dimensions.SpacingXSmall))
                Text(
                    text = "版本 v${BuildConfig.VERSION_NAME}",
                    fontSize = 13.sp,
                    color = scheme.onSurfaceVariant.copy(alpha = 0.7f),
                )
                Spacer(modifier = Modifier.height(Dimensions.SpacingSmall))
                Text(
                    text = "为 2027 届高考生而做的备考追踪工具",
                    fontSize = 14.sp,
                    color = scheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )

                Spacer(modifier = Modifier.height(Dimensions.SpacingLarge))

                AboutGroup {
                    AboutRow("前往蓝奏云", "密码 ${AppUpdateInfo.DOWNLOAD_PASSWORD}") {
                        runCatching {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse(AppUpdateInfo.DOWNLOAD_WEB_URL)),
                            )
                        }
                    }
                    AboutDivider()
                    AboutRow("开源许可", "查看使用的第三方开源库") { showLicenses = true }
                    AboutDivider()
                    AboutRow("隐私政策", "") { onOpenPrivacy() }
                    AboutDivider()
                    AboutRow("用户协议", "") { onOpenAgreement() }
                }

                Spacer(modifier = Modifier.height(Dimensions.SpacingLarge))

                Text(
                    text = "© 2026 ScoreTrace · Made with ❤ for 2027 届",
                    fontSize = 12.sp,
                    color = scheme.onSurfaceVariant.copy(alpha = 0.7f),
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(Dimensions.SpacingXLarge))
            }
        }
    }

    if (showLicenses) {
        OpenSourceLicensesSheet(onDismiss = { showLicenses = false })
    }
}

@Composable
internal fun MineSubPageTopBar(title: String, onBack: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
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
        Spacer(modifier = Modifier.width(Dimensions.SpacingSmallMedium))
        Text(
            text = title,
            modifier = Modifier.weight(1f),
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun AboutGroup(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .softCardShadow(shape = ContainerShape)
            .clip(ContainerShape)
            .background(MaterialTheme.colorScheme.surface),
    ) {
        content()
    }
}

@Composable
private fun AboutRow(title: String, value: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = Dimensions.MinTouchTarget)
            .clickable(onClick = onClick)
            .padding(horizontal = Dimensions.SpacingMedium, vertical = Dimensions.SpacingSmallMedium),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        if (value.isNotEmpty()) {
            Spacer(modifier = Modifier.width(Dimensions.SpacingSmallMedium))
            Text(
                text = value,
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                textAlign = TextAlign.End,
            )
        }
    }
}

@Composable
private fun AboutDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = Dimensions.SpacingMedium)
            .height(0.5.dp)
            .background(MaterialTheme.colorScheme.outlineVariant),
    )
}

private data class OpenSourceLibrary(val name: String, val license: String)

private val OPEN_SOURCE_LIBRARIES = listOf(
    OpenSourceLibrary("Jetpack Compose", "Apache-2.0"),
    OpenSourceLibrary("AndroidX (Core / Lifecycle / Activity / Navigation)", "Apache-2.0"),
    OpenSourceLibrary("Material 3", "Apache-2.0"),
    OpenSourceLibrary("Hilt (Dagger)", "Apache-2.0"),
    OpenSourceLibrary("Room", "Apache-2.0"),
    OpenSourceLibrary("DataStore", "Apache-2.0"),
    OpenSourceLibrary("Retrofit", "Apache-2.0"),
    OpenSourceLibrary("OkHttp", "Apache-2.0"),
    OpenSourceLibrary("Gson", "Apache-2.0"),
    OpenSourceLibrary("Kotlin Coroutines", "Apache-2.0"),
    OpenSourceLibrary("Coil", "Apache-2.0"),
    OpenSourceLibrary("AndroidX Media3", "Apache-2.0"),
    OpenSourceLibrary("Authing Guard SDK", "Apache-2.0"),
    OpenSourceLibrary("Sonner (Compose Toast)", "Apache-2.0"),
    OpenSourceLibrary("Haze (dev.chrisbanes.haze)", "Apache-2.0"),
    OpenSourceLibrary("Miuix (top.yukonga.miuix.kmp)", "Apache-2.0"),
)

/** 开源许可弹层：LazyColumn 展示第三方库与许可证。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OpenSourceLicensesSheet(onDismiss: () -> Unit) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Dimensions.SpacingMedium)
                .padding(bottom = Dimensions.SpacingLarge),
        ) {
            Text(
                text = "开源许可",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(Dimensions.SpacingXSmall))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .clip(RoundedCornerShape(1.dp))
                    .background(
                        Brush.horizontalGradient(listOf(ScoreTraceColors.BrandPrimary, ScoreTraceColors.AccentCyan)),
                    ),
            )
            Spacer(modifier = Modifier.height(Dimensions.SpacingSmallMedium))
            LazyColumn(modifier = Modifier.fillMaxWidth()) {
                items(OPEN_SOURCE_LIBRARIES, contentType = { "library" }) { lib ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = Dimensions.SpacingSmallMedium),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = lib.name,
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(modifier = Modifier.width(Dimensions.SpacingSmallMedium))
                        Text(
                            text = lib.license,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
