package com.ham.tools.ui.logbook

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ham.tools.data.logbook.LogbookStats
import com.ham.tools.data.logbook.QsoRecord
import com.ham.tools.data.logbook.QslFlag
import com.ham.tools.ui.theme.AppShapes

/** 日志顶部概览：四个关键数字 + 云同步状态。 */
@Composable
fun LogbookOverviewCard(
    stats: LogbookStats,
    sync: LogbookSyncUi,
    onSync: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = AppShapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 2.dp
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Metric("总通联", stats.total.toString(), Modifier.weight(1f))
                Metric("QSL 确认", stats.qslConfirmed.toString(), Modifier.weight(1f))
                Metric("待处理", stats.qslPending.toString(), Modifier.weight(1f))
                Metric("前缀", stats.dxccPrefixes.toString(), Modifier.weight(1f))
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = when (sync.phase) {
                        LogbookSyncPhase.SYNCED -> Icons.Filled.CloudDone
                        LogbookSyncPhase.SYNCING -> Icons.Filled.CloudSync
                        LogbookSyncPhase.FAILED -> Icons.Filled.CloudOff
                        LogbookSyncPhase.LOCAL_ONLY -> Icons.Filled.CloudOff
                    },
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = when (sync.phase) {
                        LogbookSyncPhase.SYNCED -> MaterialTheme.colorScheme.primary
                        LogbookSyncPhase.FAILED -> MaterialTheme.colorScheme.error
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
                Text(
                    text = sync.detail,
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 6.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (sync.signedIn) {
                    TextButton(onClick = onSync, enabled = sync.phase != LogbookSyncPhase.SYNCING) {
                        Text(text = "同步", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun Metric(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** 一条通联记录卡片。 */
@Composable
fun QsoCard(
    record: QsoRecord,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = AppShapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        onClick = onClick
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = record.call,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "${record.qsoDate}  ${record.timeOn}Z",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Tag(record.bandLabel)
                Tag(record.mode)
                if (record.rstSent.isNotBlank() || record.rstRcvd.isNotBlank()) {
                    Text(
                        text = "RST ${record.rstSent}/${record.rstRcvd}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                QslBadge(record.qslRcvd)
            }
            val subtitle = listOfNotNull(
                record.qth.takeIf { it.isNotBlank() },
                record.theirGrid.takeIf { it.isNotBlank() },
                record.name.takeIf { it.isNotBlank() }
            ).joinToString(" · ")
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (record.comment.isNotBlank()) {
                Text(
                    text = record.comment.replace('\n', ' '),
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
fun Tag(text: String) {
    Surface(
        shape = AppShapes.medium,
        color = MaterialTheme.colorScheme.secondaryContainer
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSecondaryContainer
        )
    }
}

@Composable
fun QslBadge(flag: QslFlag, prefix: String = "QSL") {
    if (flag == QslFlag.NONE) return
    val color = when (flag) {
        QslFlag.CONFIRMED -> MaterialTheme.colorScheme.primary
        QslFlag.SENT, QslFlag.REQUESTED -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Surface(
            shape = CircleShape,
            color = color,
            modifier = Modifier.size(6.dp)
        ) {}
        Text(
            text = "$prefix ${flag.label}",
            modifier = Modifier.padding(start = 4.dp),
            style = MaterialTheme.typography.labelSmall,
            color = color
        )
    }
}

/** 搜索 + 三个筛选下拉。 */
@Composable
fun LogbookFilterBar(
    query: String,
    band: String?,
    mode: String?,
    year: String?,
    bands: List<String>,
    modes: List<String>,
    years: List<String>,
    onQuery: (String) -> Unit,
    onBand: (String?) -> Unit,
    onMode: (String?) -> Unit,
    onYear: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = query,
            onValueChange = onQuery,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            shape = AppShapes.small,
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            placeholder = { Text(text = "搜呼号、QTH、网格、备注", style = MaterialTheme.typography.bodySmall) }
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterDropdown("波段", band ?: "全部波段", listOf("全部波段") + bands) {
                onBand(if (it == "全部波段") null else it)
            }
            FilterDropdown("模式", mode ?: "全部模式", listOf("全部模式") + modes) {
                onMode(if (it == "全部模式") null else it)
            }
            FilterDropdown("年份", year ?: "全部年份", listOf("全部年份") + years) {
                onYear(if (it == "全部年份") null else it)
            }
        }
    }
}

@Composable
private fun FilterDropdown(
    label: String,
    selectedLabel: String,
    options: List<String>,
    onSelect: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        FilterChip(
            selected = selectedLabel != "全部$label",
            onClick = { expanded = true },
            label = { Text(text = selectedLabel, style = MaterialTheme.typography.labelSmall) }
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(text = option) },
                    onClick = {
                        expanded = false
                        onSelect(option)
                    }
                )
            }
        }
    }
}

/** 空状态：新用户第一次进入时给出明确动作，而不是一片空白。 */
@Composable
fun LogbookEmptyState(
    onAdd: () -> Unit,
    onImport: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.MenuBook,
            contentDescription = null,
            modifier = Modifier.size(44.dp),
            tint = MaterialTheme.colorScheme.primary
        )
        Text(
            text = "还没有通联记录",
            style = MaterialTheme.typography.titleMedium
        )
        Text(
            text = "新增一条，或从其他日志软件导入 ADIF / CSV。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TextButton(onClick = onAdd) { Text(text = "新增记录") }
            TextButton(onClick = onImport) { Text(text = "导入文件") }
        }
    }
}
