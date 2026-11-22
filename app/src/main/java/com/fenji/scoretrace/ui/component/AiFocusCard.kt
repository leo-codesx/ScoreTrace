package com.fenji.scoretrace.ui.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fenji.scoretrace.R
import com.fenji.scoretrace.ui.theme.CardShape
import com.fenji.scoretrace.ui.theme.Dimensions
import com.fenji.scoretrace.ui.theme.ScoreTraceColors

/**
 * 今日 AI 重点卡：左侧品牌色机器人图标底；右侧标题行（含「换一换」）+ 正文 + 来源说明。
 *
 * 正文为纯文本（Markdown 标记已在 [com.fenji.scoretrace.ui.screen.home.HomeViewModel] 层剥离）。
 */
@Composable
fun AiFocusCard(
    title: String,
    content: String,
    modifier: Modifier = Modifier,
    onRefresh: (() -> Unit)? = null,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = CardShape,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(Dimensions.Hairline, ScoreTraceColors.CardBorderLight.copy(alpha = 0.7f)),
        shadowElevation = Dimensions.ElevationCard,
    ) {
        Row(
            modifier = Modifier.padding(Dimensions.SpacingMedium),
            verticalAlignment = Alignment.Top,
        ) {
            // 机器人图标
            Box(
                modifier = Modifier
                    .size(Dimensions.IconBox)
                    .clip(RoundedCornerShape(Dimensions.CornerSmall))
                    .background(ScoreTraceColors.BrandPrimary.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_ai_logo),
                    contentDescription = null,
                    tint = ScoreTraceColors.BrandPrimary,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(modifier = Modifier.width(Dimensions.SpacingSmallMedium))

            // 右侧：标题行 + 正文 + 来源说明
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = title,
                        fontSize = 16.sp,
                        lineHeight = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = ScoreTraceColors.TextPrimaryLight,
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    if (onRefresh != null) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(Dimensions.CornerSmall))
                                .clickable(onClick = onRefresh)
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_repeat),
                                contentDescription = null,
                                tint = ScoreTraceColors.TextSecondaryLight,
                                modifier = Modifier.size(13.dp),
                            )
                            Spacer(modifier = Modifier.width(Dimensions.SpacingXSmall))
                            Text(
                                text = "换一换",
                                fontSize = 12.sp,
                                color = ScoreTraceColors.TextSecondaryLight,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(Dimensions.SpacingSmall))

                Text(
                    text = content,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    color = ScoreTraceColors.TextPrimaryLight,
                )

                Spacer(modifier = Modifier.height(Dimensions.SpacingSmall))

                Text(
                    text = "AI 分析基于你的最近成绩",
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                    color = ScoreTraceColors.TextTertiaryLight,
                )
            }
        }
    }
}
