package com.ham.tools.ui.logbook

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ham.tools.data.logbook.CountItem
import com.ham.tools.data.logbook.LogbookStats
import com.ham.tools.ui.components.SectionLabel
import com.ham.tools.ui.theme.AppShapes
import androidx.compose.ui.res.stringResource
import com.ham.tools.R
import com.ham.tools.util.AppStrings

/**
 * 日志统计：按波段 / 模式 / 年份的数量分布 + 呼号前缀 Top 8。
 *
 * 用条形长度表达数量，比自绘饼图更容易读，也不依赖第三方图表库。
 * 前缀只按呼号字面粗分，界面明确写「非官方 DXCC 计数」。
 */
@Composable
fun LogbookStatsView(
    stats: LogbookStats,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(contentPadding)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (stats.total == 0) {
            Text(
                text = stringResource(R.string.logbookstatsview_49287e6b),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            return@Column
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = AppShapes.large,
            color = MaterialTheme.colorScheme.surfaceContainerHigh
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = stringResource(R.string.logbookstatsview_f054a9aa, stats.total),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = stringResource(R.string.logbookstatsview_08116a5a, stats.firstDate, stats.lastDate, stats.byBand.size, stats.byMode.size),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = stringResource(R.string.logbookstatsview_8786a1ff, stats.qslConfirmed, stats.qslPending),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        BarSection(stringResource(R.string.logbookstatsview_aef6472e), stats.byBand)
        BarSection(stringResource(R.string.logbookstatsview_eea4c46f), stats.byMode)
        BarSection(stringResource(R.string.logbookstatsview_70f9a5ee), stats.byYear)
        BarSection(stringResource(R.string.logbookstatsview_da46c7d7), stats.topPrefixes)

        Text(
            text = stringResource(R.string.logbookstatsview_394c0044),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun BarSection(title: String, items: List<CountItem>) {
    if (items.isEmpty()) return
    val max = items.maxOf { it.count }.coerceAtLeast(1)
    SectionLabel(text = title)
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        items.take(12).forEach { item ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = item.key,
                    modifier = Modifier.width(58.dp),
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(12.dp)
                        .clip(AppShapes.small)
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(item.count.toFloat() / max)
                            .fillMaxHeight()
                            .clip(AppShapes.small)
                            .background(MaterialTheme.colorScheme.primary)
                    )
                }
                Text(
                    text = item.count.toString(),
                    modifier = Modifier.width(38.dp),
                    style = MaterialTheme.typography.labelMedium,
                    textAlign = TextAlign.End
                )
            }
        }
    }
}
