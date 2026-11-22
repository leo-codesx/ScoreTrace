package com.fenji.scoretrace.ui.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fenji.scoretrace.R
import com.fenji.scoretrace.ui.screen.home.CountdownUiState
import com.fenji.scoretrace.ui.theme.CardShape
import com.fenji.scoretrace.ui.theme.Dimensions
import com.fenji.scoretrace.ui.theme.ScoreTraceColors

/**
 * 倒计时卡（M3 Surface 卡片）。
 * 左：日历图标 + 「距离XXXX年高考还有」+ 大数字天数
 * 右：时/分/秒 三个 tonal 方块
 * 底部：年度进度条 + 「已过XX%」
 *
 * 卡片外壳不读取任何数值，各数值由独立子组件各自订阅自己的那一位，
 * 因此秒级 tick 只重组秒数单元，不会带动整卡。
 */
@Composable
fun CountdownCard(
    countdown: State<CountdownUiState>,
    yearPassedPercent: Int,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = CardShape,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(Dimensions.Hairline, ScoreTraceColors.CardBorderLight.copy(alpha = 0.7f)),
        shadowElevation = Dimensions.ElevationCard,
    ) {
        Column(modifier = Modifier.padding(Dimensions.SpacingMedium)) {
            CountdownHeader(countdown)

            Spacer(modifier = Modifier.height(Dimensions.SpacingSmallMedium))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DaysValue(countdown)

                Spacer(modifier = Modifier.weight(1f))

                Row(horizontalArrangement = Arrangement.spacedBy(Dimensions.SpacingSmall)) {
                    TimeUnitBox(countdown, selector = { it.hours }, label = "时")
                    TimeUnitBox(countdown, selector = { it.minutes }, label = "分")
                    TimeUnitBox(countdown, selector = { it.seconds }, label = "秒", highlight = true)
                }
            }

            Spacer(modifier = Modifier.height(Dimensions.SpacingSmallMedium))

            YearProgress(yearPassedPercent)
        }
    }
}

/** 顶部：日历图标 + 「距离XXXX年高考还有」 */
@Composable
private fun CountdownHeader(countdown: State<CountdownUiState>) {
    val targetYear by remember {
        derivedStateOf { countdown.value.targetDateText.take(4).toIntOrNull() ?: 2027 }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            painter = painterResource(R.drawable.ic_calendar_month),
            contentDescription = null,
            tint = ScoreTraceColors.BrandPrimary,
            modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(Dimensions.SpacingSmall))
        Text(
            text = "距离${targetYear}年高考还有",
            fontSize = 15.sp,
            color = ScoreTraceColors.TextSecondaryLight,
        )
    }
}

/** 大天数 + 「天」 */
@Composable
private fun DaysValue(countdown: State<CountdownUiState>) {
    val days by remember { derivedStateOf { countdown.value.days } }
    Row(verticalAlignment = Alignment.Bottom) {
        Text(
            text = days.toString(),
            fontSize = 56.sp,
            fontWeight = FontWeight.Bold,
            color = ScoreTraceColors.TextPrimaryLight,
            lineHeight = 56.sp,
        )
        Spacer(modifier = Modifier.width(Dimensions.SpacingXSmall))
        Text(
            text = "天",
            fontSize = 17.sp,
            color = ScoreTraceColors.TextSecondaryLight,
            modifier = Modifier.padding(bottom = 6.dp),
        )
    }
}

/** 底部年度进度 */
@Composable
private fun YearProgress(yearPassedPercent: Int) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "年度进度",
                fontSize = 12.sp,
                color = ScoreTraceColors.TextSecondaryLight,
            )
            Spacer(modifier = Modifier.weight(1f))
            Text(
                text = "已过 $yearPassedPercent%",
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = ScoreTraceColors.TextPrimaryLight,
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth((yearPassedPercent / 100f).coerceIn(0f, 1f))
                    .height(7.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(ScoreTraceColors.BrandPrimary),
            )
        }
    }
}

/**
 * 时/分/秒有状态包装：只订阅自己那一位，补零后交给无状态叶子 [CountdownUnit]。
 * 只有自己那一位变化时才重组，不波及天/时/分。
 */
@Composable
private fun TimeUnitBox(
    countdown: State<CountdownUiState>,
    selector: (CountdownUiState) -> Long,
    label: String,
    highlight: Boolean = false,
) {
    val value by remember(selector) {
        derivedStateOf { selector(countdown.value).toString().padStart(2, '0') }
    }
    CountdownUnit(label = label, value = value, highlight = highlight)
}

/**
 * 时/分/秒单元叶子（无状态）：入参只有不可变基本值，全部稳定，Compose 可跳过。
 * 秒位每秒变化时只重组这一个盒子。
 */
@Composable
private fun CountdownUnit(
    label: String,
    value: String,
    highlight: Boolean = false,
) {
    // 秒位用 primary 容器色强调，时分用高一级的表面色，避免在卡片上再叠一层渐变
    val containerColor = if (highlight) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerHighest
    }
    val contentColor = if (highlight) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    Surface(
        shape = RoundedCornerShape(Dimensions.CornerSmall),
        color = containerColor,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = value,
                fontSize = 19.sp,
                fontWeight = FontWeight.ExtraBold,
                color = contentColor,
            )
            Text(
                text = label,
                fontSize = 11.sp,
                color = contentColor.copy(alpha = 0.72f),
            )
        }
    }
}
