package com.fenji.scoretrace.ui.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fenji.scoretrace.ui.theme.CardShape
import com.fenji.scoretrace.ui.theme.Dimensions
import com.fenji.scoretrace.ui.theme.ScoreTraceColors

/** 快捷功能项 */
data class QuickAction(
    val label: String,
    val icon: Painter,
    val color: Color,
    val onClick: () -> Unit,
)

/**
 * 快捷功能区：并排展示若干卡片式功能入口，具体项由调用方传入。
 * 每项与首页主卡同一套圆角 / 描边 / 阴影语汇。
 */
@Composable
fun QuickActions(
    actions: List<QuickAction>,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Dimensions.SpacingSmallMedium),
    ) {
        actions.forEach { action ->
            QuickActionItem(action = action, modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun QuickActionItem(
    action: QuickAction,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = CardShape,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(Dimensions.Hairline, ScoreTraceColors.CardBorderLight.copy(alpha = 0.7f)),
        shadowElevation = Dimensions.ElevationCard,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = action.onClick)
                .padding(
                    horizontal = Dimensions.SpacingSmall,
                    vertical = Dimensions.SpacingSmallMedium,
                ),
        ) {
            Box(
                modifier = Modifier
                    .size(Dimensions.IconBox)
                    .clip(RoundedCornerShape(Dimensions.CornerSmall))
                    .background(action.color.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = action.icon,
                    contentDescription = action.label,
                    tint = action.color,
                    modifier = Modifier.size(22.dp),
                )
            }
            Spacer(modifier = Modifier.height(Dimensions.SpacingSmall))
            Text(
                text = action.label,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight.Medium,
                color = ScoreTraceColors.TextPrimaryLight,
                maxLines = 1,
            )
        }
    }
}
