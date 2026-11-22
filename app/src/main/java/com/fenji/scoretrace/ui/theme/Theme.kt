package com.fenji.scoretrace.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.Colors as MiuixColors
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeColorSpec
import top.yukonga.miuix.kmp.theme.ThemeController
import top.yukonga.miuix.kmp.theme.ThemePaletteStyle

private val LightColors = lightColorScheme(
    primary = PrimaryLight,
    onPrimary = OnPrimaryLight,
    primaryContainer = PrimaryContainerLight,
    onPrimaryContainer = OnPrimaryContainerLight,
    secondary = SecondaryLight,
    onSecondary = OnSecondaryLight,
    secondaryContainer = SecondaryContainerLight,
    onSecondaryContainer = OnSecondaryContainerLight,
    tertiary = TertiaryLight,
    onTertiary = OnTertiaryLight,
    background = BackgroundLight,
    onBackground = OnBackgroundLight,
    surface = SurfaceLight,
    onSurface = OnSurfaceLight,
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = OnSurfaceVariantLight,
    outline = OutlineLight,
    outlineVariant = OutlineVariantLight,
    surfaceContainer = SurfaceContainerLight,
    surfaceContainerHigh = SurfaceContainerHighLight,
    surfaceContainerLowest = SurfaceContainerLowestLight,
    surfaceContainerLow = SurfaceContainerLowLight,
    surfaceContainerHighest = SurfaceContainerHighestLight,
    surfaceDim = SurfaceDimLight,
    surfaceBright = SurfaceBrightLight,
    error = ErrorLight,
    onError = OnErrorLight,
)

private val DarkColors = darkColorScheme(
    primary = PrimaryDark,
    onPrimary = OnPrimaryDark,
    primaryContainer = PrimaryContainerDark,
    onPrimaryContainer = OnPrimaryContainerDark,
    secondary = SecondaryDark,
    onSecondary = OnSecondaryDark,
    secondaryContainer = SecondaryContainerDark,
    onSecondaryContainer = OnSecondaryContainerDark,
    tertiary = TertiaryDark,
    onTertiary = OnTertiaryDark,
    background = BackgroundDark,
    onBackground = OnBackgroundDark,
    surface = SurfaceDark,
    onSurface = OnSurfaceDark,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = OnSurfaceVariantDark,
    outline = OutlineDark,
    outlineVariant = OutlineVariantDark,
    surfaceContainer = SurfaceContainerDark,
    surfaceContainerHigh = SurfaceContainerHighDark,
    surfaceContainerLowest = SurfaceContainerLowestDark,
    surfaceContainerLow = SurfaceContainerLowDark,
    surfaceContainerHighest = SurfaceContainerHighestDark,
    surfaceDim = SurfaceDimDark,
    surfaceBright = SurfaceBrightDark,
    error = ErrorDark,
    onError = OnErrorDark,
)

/** AMOLED 纯黑表面梯度：从纯黑逐级抬亮，保证卡片之间仍有层级。 */
private val AmoledSurfaceContainer = Color(0xFF0B0B0D)
private val AmoledSurfaceContainerLow = Color(0xFF060607)
private val AmoledSurfaceContainerHigh = Color(0xFF141417)
private val AmoledSurfaceContainerHighest = Color(0xFF1B1B1F)

/**
 * 应用是否处于深色主题。
 *
 * 由 [ScoreTraceTheme] 注入，取值为「应用内明暗模式」的最终结果，
 * 供无法直接读 colorScheme 的组件（如液态玻璃底栏）判断明暗。
 */
val LocalAppDarkTheme = compositionLocalOf { false }

/** KernelSU 风格模糊开关：顶栏/底栏背板模糊 */
val LocalEnableBlur = compositionLocalOf { true }

/** 悬浮底栏液态玻璃（液滴折射/高光）开关 */
val LocalEnableLiquidGlass = compositionLocalOf { true }

/** 预测性返回手势开关 */
val LocalEnablePredictiveBack = compositionLocalOf { true }

/**
 * 应用主题入口。
 *
 * Material 风格走 Material 3（可选择 Material You 动态取色），
 * Miuix 风格走 [MiuixTheme]，并把 Miuix 色板桥接成 Material 3 的 [ColorScheme]，
 * 让既有页面（全部基于 Material 3 组件）无需改写即可吃上 Miuix 配色。
 */
@Composable
fun ScoreTraceTheme(
    themeStyle: ThemeStyle = ThemeStyle.SYSTEM,
    colorMode: ColorMode = ColorMode.SYSTEM,
    dynamicColor: Boolean = true,
    enableBlur: Boolean = true,
    enableLiquidGlass: Boolean = true,
    enablePredictiveBack: Boolean = true,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val darkTheme = when (colorMode) {
        ColorMode.LIGHT -> false
        ColorMode.DARK, ColorMode.AMOLED -> true
        ColorMode.SYSTEM -> systemDark
    }
    val amoled = colorMode.isAmoled
    val style = if (themeStyle == ThemeStyle.SYSTEM) ThemeStyle.MATERIAL else themeStyle

    CompositionLocalProvider(
        LocalAppDarkTheme provides darkTheme,
        LocalThemeStyle provides style,
        LocalColorMode provides colorMode,
        LocalDynamicColor provides dynamicColor,
        LocalEnableBlur provides enableBlur,
        LocalEnableLiquidGlass provides enableLiquidGlass,
        LocalEnablePredictiveBack provides enablePredictiveBack,
    ) {
        when (style) {
            ThemeStyle.MIUIX -> MiuixAppTheme(
                darkTheme = darkTheme,
                dynamicColor = dynamicColor,
                amoled = amoled,
                content = content,
            )

            ThemeStyle.MATERIAL, ThemeStyle.SYSTEM -> {
                val colorScheme = materialColorScheme(
                    darkTheme = darkTheme,
                    dynamicColor = dynamicColor,
                    amoled = amoled,
                )
                MaterialTheme(
                    colorScheme = colorScheme,
                    typography = AppTypography,
                    shapes = AppShapes,
                    content = content,
                )
            }
        }
    }
}

/** Material 风格配色：动态取色优先，AMOLED 时把背景/表面压到纯黑。 */
@Composable
private fun materialColorScheme(darkTheme: Boolean, dynamicColor: Boolean, amoled: Boolean): ColorScheme {
    val context = LocalContext.current
    val base = if (dynamicColor) {
        if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        if (darkTheme) DarkColors else LightColors
    }
    return if (amoled) base.toAmoled() else base
}

/**
 * Miuix 风格：先在 [MiuixTheme] 内取到 Miuix 色板，再桥接成 Material 3 配色。
 * 动态取色由 Miuix 的 Monet 模式完成（Android 12+ 原生壁纸取色）。
 */
@Composable
private fun MiuixAppTheme(
    darkTheme: Boolean,
    dynamicColor: Boolean,
    amoled: Boolean,
    content: @Composable () -> Unit,
) {
    val mode = when {
        dynamicColor && darkTheme -> ColorSchemeMode.MonetDark
        dynamicColor -> ColorSchemeMode.MonetLight
        darkTheme -> ColorSchemeMode.Dark
        else -> ColorSchemeMode.Light
    }
    val controller = remember(mode, darkTheme) {
        ThemeController(
            colorSchemeMode = mode,
            colorSpec = ThemeColorSpec.Spec2021,
            paletteStyle = ThemePaletteStyle.TonalSpot,
            isDark = darkTheme,
        )
    }
    MiuixTheme(controller = controller) {
        val miuixColors = MiuixTheme.colorScheme
        val colorScheme = remember(miuixColors, amoled) {
            val bridged = miuixColors.toMaterialColorScheme()
            if (amoled) bridged.toAmoled() else bridged
        }
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content,
        )
    }
}

/** AMOLED 变体：页面底与主表面纯黑，容器色逐级抬亮。 */
private fun ColorScheme.toAmoled(): ColorScheme = copy(
    background = Color.Black,
    surface = Color.Black,
    surfaceDim = Color.Black,
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = AmoledSurfaceContainerLow,
    surfaceContainer = AmoledSurfaceContainer,
    surfaceContainerHigh = AmoledSurfaceContainerHigh,
    surfaceContainerHighest = AmoledSurfaceContainerHighest,
)

/**
 * Miuix 色板 → Material 3 配色。
 *
 * Miuix 没有 Material 的 tertiary / inverse / surfaceTint 系列，按语义就近映射：
 * tertiary 取 secondary，inverse 取 surface 与 onSurface 互换，surfaceTint 取 primary。
 */
private fun MiuixColors.toMaterialColorScheme(): ColorScheme = lightColorScheme(
    primary = primary,
    onPrimary = onPrimary,
    primaryContainer = primaryContainer,
    onPrimaryContainer = onPrimaryContainer,
    inversePrimary = primaryVariant,
    secondary = secondary,
    onSecondary = onSecondary,
    secondaryContainer = secondaryContainer,
    onSecondaryContainer = onSecondaryContainer,
    tertiary = secondary,
    onTertiary = onSecondary,
    tertiaryContainer = tertiaryContainer,
    onTertiaryContainer = onTertiaryContainer,
    background = background,
    onBackground = onBackground,
    surface = surface,
    onSurface = onSurface,
    surfaceVariant = surfaceVariant,
    onSurfaceVariant = onBackgroundVariant,
    surfaceTint = primary,
    inverseSurface = onSurface,
    inverseOnSurface = surface,
    error = error,
    onError = onError,
    errorContainer = errorContainer,
    onErrorContainer = onErrorContainer,
    outline = outline,
    outlineVariant = dividerLine,
    scrim = windowDimming,
    surfaceBright = surfaceContainerHighest,
    surfaceDim = surfaceContainerHigh,
    surfaceContainerLowest = background,
    surfaceContainerLow = surface,
    surfaceContainer = surfaceContainer,
    surfaceContainerHigh = surfaceContainerHigh,
    surfaceContainerHighest = surfaceContainerHighest,
)
