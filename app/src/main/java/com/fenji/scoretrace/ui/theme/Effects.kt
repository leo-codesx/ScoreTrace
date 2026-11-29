package com.fenji.scoretrace.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 弥散阴影设计系统。
 *
 * 卡片「浮」起来的观感改为依靠柔和的蓝色弥散阴影，而不是 1dp 描边：
 * 阴影取品牌蓝低透明度、大模糊半径，浅色主题约 10% alpha，深色主题再压一档，
 * 避免深色面上出现发亮的蓝色光晕。
 *
 * 用法：卡片容器按「先阴影、后裁切/背景」的顺序使用。
 * ```
 * Box(
 *     Modifier
 *         .softCardShadow()
 *         .clip(CardShape)
 *         .background(MaterialTheme.colorScheme.surface),
 * )
 * ```
 * 或直接给 [androidx.compose.material3.Surface] 的 modifier 加上，并去掉 border 参数。
 */

/** 浅色主题默认阴影色：品牌蓝 10%。 */
private val DefaultSoftShadowColor = Color(0x1A3B82F6)

/** 深色主题默认阴影色：同色相、alpha 约减半，避免黑底泛蓝光。 */
private val DefaultSoftShadowColorDark = Color(0x0D60A5FA)

/**
 * 卡片弥散阴影。
 *
 * @param elevation 阴影扩散高度；卡片建议 8–12dp，小卡片 4–6dp。
 * @param shape 与卡片本身一致的圆角形状，否则阴影会露出直角。
 * @param color 自定义阴影色；默认按明暗主题自动取品牌蓝的低透明度一档。
 */
@Composable
fun Modifier.softCardShadow(
    elevation: Dp = 10.dp,
    shape: Shape = CardShape,
    color: Color = DefaultSoftShadowColor,
): Modifier {
    val resolvedColor = if (color == DefaultSoftShadowColor) {
        if (LocalAppDarkTheme.current) DefaultSoftShadowColorDark else DefaultSoftShadowColor
    } else {
        color
    }
    return this.shadow(
        elevation = elevation,
        shape = shape,
        clip = false,
        ambientColor = resolvedColor,
        spotColor = resolvedColor,
    )
}
