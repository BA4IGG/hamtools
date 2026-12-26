package com.ham.tools.ui.exam

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ham.tools.data.exam.ExamLevel
import com.ham.tools.data.exam.ExamMode
import com.ham.tools.data.exam.ExamRecord
import com.ham.tools.data.exam.examHistoryStats
import com.ham.tools.ui.theme.AppShapes
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.compose.ui.res.stringResource
import com.ham.tools.util.AppStrings
import com.ham.tools.R

private fun dayTime(at: Long): String =
    SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(Date(at))

private fun shortDay(at: Long): String =
    SimpleDateFormat("MM/dd", Locale.getDefault()).format(Date(at))

private fun modeLabel(mode: String): String = runCatching {
    ExamMode.valueOf(mode).label
}.getOrDefault(AppStrings.get(R.string.examhistory_2f21e927))

/**
 * 模拟考试历史：分数趋势折线图、最近成绩柱状图、关键指标与逐次详情。
 * 全部数据来自本机 exam_progress.json（登录时可与账号同步），不需要联网。
 */
@Composable
fun ExamHistoryView(
    state: ExamUiState,
    onHome: () -> Unit,
    modifier: Modifier = Modifier
) {
    var levelFilter by remember { mutableStateOf<ExamLevel?>(null) }
    var onlyExam by remember { mutableStateOf(true) }
    var selected by remember { mutableStateOf<ExamRecord?>(null) }

    val stats = remember(state.progressData.history, levelFilter, onlyExam) {
        examHistoryStats(state.progressData.history, levelFilter, onlyExam, limit = 20)
    }
    val records = remember(state.progressData.history, levelFilter, onlyExam) {
        state.progressData.history.filter { record ->
            (!onlyExam || record.mode == ExamMode.EXAM.name) &&
                (levelFilter == null || record.level == levelFilter!!.name)
        }.sortedWith(compareByDescending<ExamRecord> { it.at }.thenByDescending { it.id })
    }
    val passRatio = if (levelFilter != null) {
        levelFilter!!.passScore.toFloat() / levelFilter!!.totalCount
    } else {
        0.75f
    }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = stringResource(R.string.examhistory_39c59b10),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        item {
            ExamSectionCard(title = stringResource(R.string.examhistory_e53edcfe)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf<ExamLevel?>(null, ExamLevel.A, ExamLevel.B, ExamLevel.C).forEach { level ->
                        val chosen = levelFilter == level
                        Surface(
                            modifier = Modifier.weight(1f),
                            shape = AppShapes.small,
                            color = if (chosen) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            onClick = { levelFilter = level }
                        ) {
                            Text(
                                text = level?.name ?: stringResource(R.string.examhistory_41f1e30e),
                                style = MaterialTheme.typography.labelLarge,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 10.dp),
                                color = if (chosen) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                        }
                    }
                }
                TextButton(onClick = { onlyExam = !onlyExam }) {
                    Text(text = if (onlyExam) stringResource(R.string.examhistory_e8f7fafa) else stringResource(R.string.examhistory_dc947b09))
                }
            }
        }

        item {
            ExamSectionCard(title = stringResource(R.string.examhistory_c6d89023), subtitle = stringResource(R.string.examhistory_7774fda0, stats.count)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ExamStatChip(stringResource(R.string.examhistory_7b6ada0a), "${(stats.passRate * 100).toInt()}%", Modifier.weight(1f))
                    ExamStatChip(stringResource(R.string.examhistory_d748f233), "%.1f".format(stats.averageScore), Modifier.weight(1f))
                    ExamStatChip(stringResource(R.string.examhistory_277cc4a6), "${stats.bestScore}", Modifier.weight(1f))
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ExamStatChip(stringResource(R.string.examhistory_03a443b0), "${stats.latestScore}", Modifier.weight(1f))
                    ExamStatChip(stringResource(R.string.examhistory_5fd99ddd), "${(stats.averageRatio * 100).toInt()}%", Modifier.weight(1f))
                    ExamStatChip(
                        stringResource(R.string.examhistory_849eea5f),
                        if (stats.averageElapsedMillis > 0L) stringResource(R.string.examhistory_53ea124b).format(stats.averageMinutes) else "—",
                        Modifier.weight(1f)
                    )
                }
                ExamInfoLine(stringResource(R.string.examhistory_5f8fa112), "${(stats.singleAccuracy * 100).toInt()}%（${stats.singleCorrect}/${stats.singleTotal}）")
                ExamInfoLine(stringResource(R.string.examhistory_f0c2d6bb), "${(stats.multiAccuracy * 100).toInt()}%（${stats.multiCorrect}/${stats.multiTotal}）")
            }
        }

        item {
            ExamSectionCard(
                title = stringResource(R.string.examhistory_3c9dbc0a),
                subtitle = stringResource(R.string.examhistory_5086c5d9, stats.trend.size)
            ) {
                if (stats.trend.isEmpty()) {
                    Text(
                        text = stringResource(R.string.examhistory_cf3cea10),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    ExamTrendChart(records = stats.trend, passRatio = passRatio)
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = shortDay(stats.trend.first().at),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = stringResource(R.string.examhistory_c1577b42, (passRatio * 100).toInt()),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = shortDay(stats.trend.last().at),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        item {
            ExamSectionCard(title = stringResource(R.string.examhistory_13150076), subtitle = stringResource(R.string.examhistory_ca789102)) {
                if (records.isEmpty()) {
                    Text(
                        text = stringResource(R.string.examhistory_0556238e),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    ExamBarChart(records = records.take(10).reversed())
                }
            }
        }

        item {
            Text(
                text = stringResource(R.string.examhistory_82fd74ed, records.size),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
        }

        if (records.isEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.examhistory_0dd04568),
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp)
                )
            }
        } else {
            // 旧版记录推导出的 id 理论上可能碰撞，键里带上序号保证 LazyColumn 稳定
            itemsIndexed(records, key = { index, record -> "${record.id}#$index" }) { _, record ->
                ExamHistoryRow(record = record, onClick = { selected = record })
            }
        }

        item {
            FilledTonalButton(
                onClick = onHome,
                modifier = Modifier.fillMaxWidth(),
                shape = AppShapes.small
            ) { Text(text = stringResource(R.string.examhistory_42e2aaad)) }
        }
    }

    selected?.let { record ->
        AlertDialog(
            onDismissRequest = { selected = null },
            title = { Text(text = stringResource(R.string.examhistory_66d1791c, record.level, modeLabel(record.mode))) },
            text = {
                Column {
                    Text(
                        text = stringResource(R.string.examhistory_9e37ee7f, record.score, record.total, if (record.passed) stringResource(R.string.examhistory_88bf9121) else stringResource(R.string.examhistory_843b6a2a)),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(text = stringResource(R.string.examhistory_e4788f65, dayTime(record.at)))
                    Text(text = stringResource(R.string.examhistory_c19838f7, formatElapsed(record.elapsedMillis)))
                    Text(text = stringResource(R.string.examhistory_a47fa12b, record.singleCorrect, record.singleTotal))
                    Text(text = stringResource(R.string.examhistory_fed83d19, record.multiCorrect, record.multiTotal))
                    Text(text = stringResource(R.string.examhistory_4eec1d50, record.wrongIds.size))
                    if (record.timedOut) Text(text = stringResource(R.string.examhistory_205b03a0))
                    if (record.wrongIds.isNotEmpty()) {
                        Text(
                            text = stringResource(R.string.examhistory_81e1873c, record.wrongIds.take(20).joinToString("、")) +
                                if (record.wrongIds.size > 20) stringResource(R.string.examhistory_888e7555) else "",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                    }
                    Text(
                        text = stringResource(R.string.examhistory_300a916b),
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { selected = null }) { Text(text = stringResource(R.string.examhistory_afb01535)) }
            }
        )
    }
}

private fun formatElapsed(millis: Long): String {
    if (millis <= 0L) return "—"
    val seconds = millis / 1_000L
    return AppStrings.get(R.string.examhistory_c29bcf2d).format(seconds / 60, seconds % 60)
}

@Composable
private fun ExamTrendChart(records: List<ExamRecord>, passRatio: Float) {
    val primary = MaterialTheme.colorScheme.primary
    val passColor = MaterialTheme.colorScheme.tertiary
    val failColor = MaterialTheme.colorScheme.error
    val grid = MaterialTheme.colorScheme.outlineVariant
    val surface = MaterialTheme.colorScheme.surfaceContainerLow

    Row(modifier = Modifier.fillMaxWidth().height(180.dp)) {
        Column(
            modifier = Modifier.fillMaxHeight().padding(end = 6.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = "100%", style = MaterialTheme.typography.labelSmall, fontSize = 9.sp)
            Text(text = "50%", style = MaterialTheme.typography.labelSmall, fontSize = 9.sp)
            Text(text = "0%", style = MaterialTheme.typography.labelSmall, fontSize = 9.sp)
        }
        Canvas(modifier = Modifier.weight(1f).fillMaxHeight()) {
            val padTop = 10.dp.toPx()
            val padBottom = 10.dp.toPx()
            val chartHeight = size.height - padTop - padBottom
            val chartWidth = size.width

            for (line in 0..4) {
                val y = padTop + chartHeight * line / 4f
                drawLine(
                    color = grid,
                    start = Offset(0f, y),
                    end = Offset(chartWidth, y),
                    strokeWidth = 1.dp.toPx()
                )
            }
            val passY = padTop + chartHeight * (1f - passRatio.coerceIn(0f, 1f))
            drawLine(
                color = passColor,
                start = Offset(0f, passY),
                end = Offset(chartWidth, passY),
                strokeWidth = 1.5.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(
                    floatArrayOf(8.dp.toPx(), 6.dp.toPx())
                )
            )
            val points = records.mapIndexed { index, record ->
                val x = if (records.size == 1) {
                    chartWidth / 2f
                } else {
                    chartWidth * index / (records.size - 1)
                }
                val y = padTop + chartHeight * (1f - record.ratio.coerceIn(0f, 1f))
                Offset(x, y)
            }
            for (index in 1 until points.size) {
                drawLine(
                    color = primary,
                    start = points[index - 1],
                    end = points[index],
                    strokeWidth = 2.5.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
            points.forEachIndexed { index, point ->
                drawCircle(
                    color = if (records[index].passed) passColor else failColor,
                    radius = 4.5.dp.toPx(),
                    center = point
                )
                drawCircle(color = surface, radius = 1.6.dp.toPx(), center = point)
            }
        }
    }
}

@Composable
private fun ExamBarChart(records: List<ExamRecord>) {
    val bars = records.take(10)
    Row(
        modifier = Modifier.fillMaxWidth().height(172.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        bars.forEach { record ->
            val color = if (record.passed) {
                MaterialTheme.colorScheme.tertiary
            } else {
                MaterialTheme.colorScheme.error
            }
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Bottom
            ) {
                Text(
                    text = "${record.score}",
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 10.sp
                )
                Box(
                    modifier = Modifier
                        .padding(top = 3.dp)
                        .width(22.dp)
                        .height((108.dp * record.ratio.coerceIn(0.02f, 1f)).coerceAtLeast(4.dp))
                        .background(color, RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                )
                Text(
                    text = shortDay(record.at),
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 9.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun ExamHistoryRow(record: ExamRecord, onClick: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = AppShapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = AppShapes.small,
                color = if (record.passed) {
                    MaterialTheme.colorScheme.tertiaryContainer
                } else {
                    MaterialTheme.colorScheme.errorContainer
                }
            ) {
                Text(
                    text = "${record.score}/${record.total}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                )
            }
            Column(modifier = Modifier.weight(1f).padding(start = 12.dp)) {
                Text(
                    text = stringResource(R.string.examhistory_66d1791c, record.level, modeLabel(record.mode)) +
                        if (record.timedOut) stringResource(R.string.examhistory_c8efd347) else "",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = stringResource(R.string.examhistory_77aaee0b, dayTime(record.at), formatElapsed(record.elapsedMillis), record.wrongIds.size),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = if (record.passed) stringResource(R.string.examhistory_88bf9121) else stringResource(R.string.examhistory_843b6a2a),
                style = MaterialTheme.typography.labelSmall,
                color = if (record.passed) {
                    MaterialTheme.colorScheme.tertiary
                } else {
                    MaterialTheme.colorScheme.error
                }
            )
        }
    }
}
