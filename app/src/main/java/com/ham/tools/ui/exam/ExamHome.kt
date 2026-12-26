package com.ham.tools.ui.exam

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ham.tools.data.exam.Ebbinghaus
import com.ham.tools.data.exam.ExamLevel
import com.ham.tools.data.exam.ExamMode
import com.ham.tools.data.remote.UserSession
import com.ham.tools.ui.theme.AppShapes
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.compose.ui.res.stringResource
import com.ham.tools.R
import com.ham.tools.util.AppStrings

@Composable
fun ExamHome(
    state: ExamUiState,
    onLevel: (ExamLevel) -> Unit,
    onStart: (ExamMode, ExamLevel) -> Unit,
    onWrongBook: () -> Unit,
    onStats: () -> Unit,
    onHistory: () -> Unit,
    onExportPdf: (ExamLevel) -> Unit,
    onLogin: () -> Unit,
    onSync: () -> Unit,
    onResetCursor: (ExamLevel) -> Unit,
    onClear: () -> Unit,
    session: UserSession? = null,
    modifier: Modifier = Modifier
) {
    var showClear by remember { mutableStateOf(false) }
    val level = state.level
    val bank = state.bank
    val poolCount = bank?.questions?.count { it.belongsTo(level) } ?: 0
    val cursor = (state.progressData.practiceCursor[level.name] ?: 0).coerceIn(0, poolCount)
    val examCount = state.progressData.history.count { it.mode == ExamMode.EXAM.name }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ExamSectionCard(title = stringResource(R.string.examhome_49d37cf0), subtitle = stringResource(R.string.examhome_a18c78be)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ExamLevel.entries.forEach { item ->
                        val selected = item == level
                        Surface(
                            modifier = Modifier.weight(1f),
                            shape = AppShapes.medium,
                            color = if (selected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            onClick = { onLevel(item) }
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 14.dp, horizontal = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = item.name,
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    }
                                )
                                Text(
                                    text = stringResource(R.string.examhome_7685dcd4, item.totalCount, item.minutes),
                                    style = MaterialTheme.typography.labelSmall,
                                    textAlign = TextAlign.Center,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                                Text(
                                    text = stringResource(R.string.examhome_556e1c28, item.passScore),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        }
                    }
                }
                Text(
                    text = stringResource(R.string.examhome_34cda395, level.label, poolCount, level.singleCount, level.multiCount),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 10.dp)
                )
            }
        }

        item {
            ExamSectionCard(title = stringResource(R.string.examhome_43f30883), subtitle = stringResource(R.string.examhome_b3301a95)) {
                Button(
                    onClick = { onStart(ExamMode.EXAM, level) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = AppShapes.medium,
                    enabled = !state.loading && bank != null
                ) {
                    Icon(imageVector = Icons.Filled.PlayArrow, contentDescription = null)
                    Text(text = stringResource(R.string.examhome_fa381add, level.label), modifier = Modifier.padding(start = 8.dp))
                }
                Text(
                    text = stringResource(R.string.examhome_30922227, level.singleCount, level.multiCount, level.minutes, level.passScore) +
                        stringResource(R.string.examhome_d287646c),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
        }

        item {
            ExamSectionCard(title = stringResource(R.string.examhome_933037e5), subtitle = stringResource(R.string.examhome_372b1e5c)) {
                Button(
                    onClick = { onExportPdf(level) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = AppShapes.medium,
                    enabled = bank != null && !state.paperGenerating
                ) {
                    Icon(imageVector = Icons.Filled.Description, contentDescription = null)
                    Text(
                        text = stringResource(R.string.examhome_e92ab09e, level.label, level.totalCount),
                        modifier = Modifier.padding(start = 8.dp)
                    )
                }
                Text(
                    text = stringResource(R.string.examhome_fd2558d3) +
                        stringResource(R.string.examhome_b70d3e2f),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
        }

        item {
            ExamSectionCard(title = stringResource(R.string.examhome_3572fff1), subtitle = stringResource(R.string.examhome_e73d8f0a)) {
                val intervals = Ebbinghaus.INTERVAL_MINUTES.map { minutes ->
                    when {
                        minutes < 60 -> stringResource(R.string.examhome_1cc07d27, minutes)
                        minutes < 1_440 -> stringResource(R.string.examhome_f947ffc0, minutes / 60)
                        else -> stringResource(R.string.examhome_c172a05d, minutes / 1_440)
                    }
                }
                Text(
                    text = intervals.joinToString(" → "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalButton(
                        onClick = { onStart(ExamMode.PRACTICE, level) },
                        modifier = Modifier.weight(1f),
                        shape = AppShapes.small,
                        enabled = bank != null
                    ) { Text(text = stringResource(R.string.examhome_63be24c4)) }
                    FilledTonalButton(
                        onClick = { onStart(ExamMode.REVIEW, level) },
                        modifier = Modifier.weight(1f),
                        shape = AppShapes.small,
                        enabled = bank != null
                    ) { Text(text = stringResource(R.string.examhome_6cf476be, state.overview.due)) }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalButton(
                        onClick = { onStart(ExamMode.WRONG, level) },
                        modifier = Modifier.weight(1f),
                        shape = AppShapes.small,
                        enabled = bank != null
                    ) { Text(text = stringResource(R.string.examhome_ba822819, state.overview.wrong)) }
                    FilledTonalButton(
                        onClick = onWrongBook,
                        modifier = Modifier.weight(1f),
                        shape = AppShapes.small
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Quiz,
                            contentDescription = null,
                            modifier = Modifier.padding(end = 4.dp)
                        )
                        Text(text = stringResource(R.string.examhome_128a6da4))
                    }
                }
                Surface(
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                    shape = AppShapes.small,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.examhome_c3a1fcc4, cursor, poolCount),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = stringResource(R.string.examhome_54e95a92, cursor + 1),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (cursor > 0) {
                            TextButton(onClick = { onResetCursor(level) }) { Text(text = stringResource(R.string.examhome_cc5a4503)) }
                        }
                    }
                }
                Text(
                    text = stringResource(R.string.examhome_bf6c472b, ExamViewModel.PRACTICE_LIMIT),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 10.dp)
                )
            }
        }

        item {
            ExamSectionCard(title = stringResource(R.string.examhome_b8d452c0), subtitle = stringResource(R.string.examhome_c88f5cce)) {
                if (session == null) {
                    Text(
                        text = stringResource(R.string.examhome_7b431587),
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        text = stringResource(R.string.examhome_b30de618),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                    TextButton(onClick = onLogin, modifier = Modifier.fillMaxWidth()) {
                        Text(text = stringResource(R.string.examhome_a1d31b3a))
                    }
                } else {
                    val phase = state.sync.phase
                    val label = when (phase) {
                        ExamSyncPhase.LOCAL_ONLY -> stringResource(R.string.examhome_5d3fbfd5)
                        ExamSyncPhase.CHECKING -> stringResource(R.string.examhome_f283070f)
                        ExamSyncPhase.SYNCING -> stringResource(R.string.examhome_d364a4a3)
                        ExamSyncPhase.SYNCED -> stringResource(R.string.examhome_83b7f9d6)
                        ExamSyncPhase.NOT_DEPLOYED -> stringResource(R.string.examhome_9930ebb4)
                        ExamSyncPhase.FAILED -> stringResource(R.string.examhome_9eb98b31)
                    }
                    ExamInfoLine(stringResource(R.string.examhome_a43182db), session.profile.callsign)
                    ExamInfoLine(stringResource(R.string.examhome_1d4386c7), label)
                    if (state.sync.lastSyncedAt > 0L && phase == ExamSyncPhase.SYNCED) {
                        ExamInfoLine(
                            stringResource(R.string.examhome_b6cec151),
                            SimpleDateFormat("MM-dd HH:mm", Locale.getDefault())
                                .format(Date(state.sync.lastSyncedAt))
                        )
                    }
                    Text(
                        text = state.sync.detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (phase == ExamSyncPhase.FAILED || phase == ExamSyncPhase.NOT_DEPLOYED) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.padding(vertical = 6.dp)
                    )
                    FilledTonalButton(
                        onClick = onSync,
                        modifier = Modifier.fillMaxWidth(),
                        shape = AppShapes.small,
                        enabled = phase != ExamSyncPhase.CHECKING && phase != ExamSyncPhase.SYNCING
                    ) { Text(text = stringResource(R.string.examhome_35634698)) }
                }
                Text(
                    text = stringResource(R.string.examhome_449d7677) +
                        stringResource(R.string.examhome_f344b284),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
        }

        item {
            ExamSectionCard(title = stringResource(R.string.examhome_cebaa9ae)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ExamStatChip(stringResource(R.string.examhome_09c54465), "${state.overview.learned}", Modifier.weight(1f))
                    ExamStatChip(stringResource(R.string.examhome_3cd7a56e), "${state.overview.due}", Modifier.weight(1f), state.overview.due > 0)
                    ExamStatChip(stringResource(R.string.examhome_7117567b), "${state.overview.wrong}", Modifier.weight(1f))
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ExamStatChip(stringResource(R.string.examhome_38981d07), "${state.overview.mastered}", Modifier.weight(1f))
                    ExamStatChip(
                        stringResource(R.string.examhome_f1029a42),
                        "${(state.overview.accuracy * 100).toInt()}%",
                        Modifier.weight(1f)
                    )
                    ExamStatChip(stringResource(R.string.examhome_23657ced), stringResource(R.string.examhome_eb3b178d, state.overview.examPassed), Modifier.weight(1f))
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onHistory,
                        modifier = Modifier.weight(1f),
                        shape = AppShapes.small
                    ) { Text(text = stringResource(R.string.examhome_5d915766, examCount)) }
                    FilledTonalButton(
                        onClick = onStats,
                        modifier = Modifier.weight(1f),
                        shape = AppShapes.small
                    ) { Text(text = stringResource(R.string.examhome_034a5ce5)) }
                }
                TextButton(
                    onClick = { showClear = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Filled.DeleteForever,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error
                    )
                    Text(
                        text = stringResource(R.string.examhome_3bb7126f),
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(start = 4.dp)
                    )
                }
            }
        }

        item {
            Text(
                text = stringResource(R.string.examhome_16615e73) +
                    stringResource(R.string.examhome_5c41caea) +
                    stringResource(R.string.examhome_14276472),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
            )
        }
    }

    if (showClear) {
        AlertDialog(
            onDismissRequest = { showClear = false },
            title = { Text(text = stringResource(R.string.examhome_864a1d05)) },
            text = {
                Text(
                    text = stringResource(R.string.examhome_8bc88b20) +
                        if (session != null) stringResource(R.string.examhome_23cf931b) else stringResource(R.string.examhome_0326e0fb)
                )
            },
            confirmButton = {
                TextButton(onClick = { showClear = false; onClear() }) {
                    Text(text = stringResource(R.string.examhome_fc8e943d), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClear = false }) { Text(text = stringResource(R.string.examhome_a206a893)) }
            }
        )
    }
}
