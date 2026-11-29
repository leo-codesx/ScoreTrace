package com.fenji.scoretrace.ui.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.dokar.sonner.ToastType
import com.dokar.sonner.ToastWidthPolicy
import com.dokar.sonner.Toaster
import com.dokar.sonner.rememberToasterState
import com.fenji.scoretrace.ui.theme.Dimensions
import com.fenji.scoretrace.ui.theme.LocalAppDarkTheme
import com.fenji.scoretrace.ui.theme.ScoreTraceColors
import com.fenji.scoretrace.util.AppToast
import kotlin.math.roundToInt

/**
 * 全局 Toast 宿主：由 Compose Sonner 渲染，底部弹出、最多堆叠 3 条、支持下滑关闭。
 * 深色模式跟随应用主题；位置避让底部导航栏与软键盘。
 *
 * 容器与描边取自 [MaterialTheme.colorScheme]（卡片 16dp 圆角 + outlineVariant 描边），
 * 文字与图标保留成功 / 警告 / 错误 / 信息四类语义色。
 *
 * @param bottomPadding 距屏幕底部的额外间距（底栏可见时传底栏高度，全屏页传更小值）。
 */
@Composable
fun AppToastHost(
    bottomPadding: Dp = 80.dp,
    modifier: Modifier = Modifier,
) {
    val toaster = rememberToasterState()
    DisposableEffect(toaster) {
        AppToast.attach(toaster)
        onDispose { AppToast.detach(toaster) }
    }

    val dark = LocalAppDarkTheme.current
    val scheme = MaterialTheme.colorScheme
    val density = LocalDensity.current
    val insetBottom = WindowInsets.ime.union(WindowInsets.navigationBars)
        .asPaddingValues()
        .calculateBottomPadding()
    val verticalOffset = with(density) {
        -(bottomPadding + insetBottom + Dimensions.SpacingSmall).roundToPx()
    }

    Box(modifier = modifier.fillMaxSize()) {
        Toaster(
            state = toaster,
            maxVisibleToasts = 3,
            expanded = false,
            swipeable = true,
            richColors = true,
            darkTheme = dark,
            showCloseButton = false,
            contentColor = { toast -> toastAccent(toast.type, scheme, dark) },
            border = { BorderStroke(Dimensions.Hairline, scheme.outlineVariant.copy(alpha = 0.7f)) },
            background = { SolidColor(scheme.surfaceContainerHigh) },
            shape = { RoundedCornerShape(Dimensions.CornerCard) },
            elevation = 10.dp,
            containerPadding = PaddingValues(horizontal = Dimensions.SpacingLarge),
            widthPolicy = { ToastWidthPolicy(max = 340.dp) },
            alignment = Alignment.BottomCenter,
            offset = IntOffset(0, verticalOffset),
        )
    }
}

/**
 * 四类语义色：浅色主题取深一档、深色主题取亮一档，保证在卡片面上 ≥4.5:1 对比度。
 * 普通类型退回到正文色。
 */
private fun toastAccent(type: ToastType, scheme: ColorScheme, dark: Boolean): Color = when (type) {
    ToastType.Success -> if (dark) ScoreTraceColors.SuccessDark else ScoreTraceColors.SuccessLight
    ToastType.Warning -> if (dark) ScoreTraceColors.WarningDark else ScoreTraceColors.AccentAmberDeep
    ToastType.Error -> if (dark) ScoreTraceColors.ErrorSoft else ScoreTraceColors.ErrorDeep
    ToastType.Info -> if (dark) ScoreTraceColors.BrandPrimaryLight else ScoreTraceColors.BrandPrimaryDark
    ToastType.Normal -> scheme.onSurface
}
