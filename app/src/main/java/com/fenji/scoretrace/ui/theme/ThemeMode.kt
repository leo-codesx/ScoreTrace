package com.fenji.scoretrace.ui.theme

import androidx.compose.runtime.staticCompositionLocalOf

/**
 * 应用整体设计语言。
 *
 * - [MIUIX]：Miuix 色板 + 米 UI 的圆角与控件形态（开关、分组卡片按 Miuix 渲染）。
 * - [MATERIAL]：Material 3 风格，可选 Material You 动态取色。
 * - [SYSTEM]：跟随系统默认，实际按 [MATERIAL] 渲染（系统默认即 Material You）。
 */
enum class ThemeStyle(val value: String) {
    MIUIX("miuix"),
    MATERIAL("material"),
    SYSTEM("system"),
    ;

    companion object {
        fun fromValue(value: String?): ThemeStyle =
            entries.find { it.value == value } ?: SYSTEM
    }
}

/**
 * 明暗模式。
 *
 * [AMOLED] 是深色的变体：深色配色 + 纯黑页面底与表面，用于 OLED 屏省电。
 */
enum class ColorMode(val value: String) {
    LIGHT("light"),
    DARK("dark"),
    SYSTEM("system"),
    AMOLED("amoled"),
    ;

    val isDark: Boolean get() = this == DARK || this == AMOLED
    val isAmoled: Boolean get() = this == AMOLED

    companion object {
        fun fromValue(value: String?): ColorMode =
            entries.find { it.value == value } ?: SYSTEM

        /** 旧版 themeMode 取值（light / dark / system）迁移到新枚举。 */
        fun fromLegacyThemeMode(value: String?): ColorMode =
            entries.find { it.value == value } ?: SYSTEM
    }
}

/** 当前生效的主题风格（[ThemeStyle.SYSTEM] 已解析为具体风格）。 */
val LocalThemeStyle = staticCompositionLocalOf { ThemeStyle.MATERIAL }

/** 当前明暗模式（含 AMOLED）。 */
val LocalColorMode = staticCompositionLocalOf { ColorMode.SYSTEM }

/** 是否启用 Material You 动态取色。 */
val LocalDynamicColor = staticCompositionLocalOf { true }

/** 主题风格在设置页的展示名。 */
fun themeStyleLabel(value: String): String = when (ThemeStyle.fromValue(value)) {
    ThemeStyle.MIUIX -> "米 UI"
    ThemeStyle.MATERIAL -> "Material"
    ThemeStyle.SYSTEM -> "跟随系统"
}

/** 明暗模式在设置页的展示名。 */
fun colorModeLabel(value: String): String = when (ColorMode.fromValue(value)) {
    ColorMode.LIGHT -> "浅色"
    ColorMode.DARK -> "深色"
    ColorMode.SYSTEM -> "跟随系统"
    ColorMode.AMOLED -> "纯黑"
}
