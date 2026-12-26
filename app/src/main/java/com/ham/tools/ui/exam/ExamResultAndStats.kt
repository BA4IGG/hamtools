package com.ham.tools.ui.exam

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ham.tools.data.exam.Ebbinghaus
import com.ham.tools.data.exam.ExamEngine
import com.ham.tools.data.exam.ExamMode
import com.ham.tools.data.exam.ExamProgressMerge
import com.ham.tools.data.exam.ExamQuestion
import com.ham.tools.ui.theme.AppShapes
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.compose.ui.res.stringResource
import com.ham.tools.util.AppStrings
import com.ham.tools.R

private fun formatDuration(millis: Long): String {
    val totalSeconds = millis / 1_000L
    return "%02d:%02d".format(totalSeconds / 60, totalSeconds % 60)
}

private fun formatTime(at: Long): String =
    SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(Date(at))

@Composable
fun ExamResultView(
    result: ExamResult,
    onRetry: () -> Unit,
    onWrong: () -> Unit,
    onHistory: () -> Unit,
    onHome: () -> Unit,
    modifier: Modifier = Modifier
) {
    val wrongQuestions = result.questions.filter {
        !ExamEngine.isCorrect(it, result.answers[it.id].orEmpty())
    }
    val singleTotal = result.questions.count { !it.multi }
    val singleCorrect = result.questions.count {
        !it.multi && ExamEngine.isCorrect(it, result.answers[it.id].orEmpty())
    }
    val multiTotal = result.questions.size - singleTotal
    val multiCorrect = result.questions.count {
        it.multi && ExamEngine.isCorrect(it, result.answers[it.id].orEmpty())
    }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = AppShapes.large,
                color = if (result.passed) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.errorContainer
                }
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = if (result.passed) Icons.Filled.Check else Icons.Filled.Clear,
                        contentDescription = null
                    )
                    Text(
                        text = "${result.score} / ${result.questions.size}",
                        style = MaterialTheme.typography.displayMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = when {
                            result.mode != ExamMode.EXAM -> stringResource(R.string.examresultandstats_51af86a7)
                            result.timedOut -> stringResource(R.string.examresultandstats_8847f399, if (result.passed) stringResource(R.string.examresultandstats_88bf9121) else stringResource(R.string.examresultandstats_843b6a2a))
                            result.passed -> stringResource(R.string.examresultandstats_e8caf67f, result.level.passScore)
                            else -> stringResource(R.string.examresultandstats_130e7b9a, result.level.passScore)
                        },
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                    Text(
                        text = stringResource(R.string.examresultandstats_80d5912f, formatDuration(result.elapsedMillis), result.level.label, result.mode.label),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
            }
        }

        item {
            ExamSectionCard(title = stringResource(R.string.examresultandstats_28f13a87)) {
                ExamInfoLine(stringResource(R.string.examresultandstats_ff66e21a), "$singleCorrect / $singleTotal")
                ExamInfoLine(stringResource(R.string.examresultandstats_3c0d7cd1), "$multiCorrect / $multiTotal")
                ExamInfoLine(stringResource(R.string.examresultandstats_7117567b), stringResource(R.string.examresultandstats_e6324ddc, wrongQuestions.size))
                if (result.mode == ExamMode.EXAM) {
                    ExamInfoLine(stringResource(R.string.examresultandstats_4e2c997c), stringResource(R.string.examresultandstats_a8e7a4ed, result.level.passScore, result.level.minutes))
                }
                Text(
                    text = stringResource(R.string.examresultandstats_661324f1),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onRetry,
                    modifier = Modifier.weight(1f),
                    shape = AppShapes.small
                ) {
                    Icon(imageVector = Icons.Filled.Refresh, contentDescription = null)
                    Text(text = stringResource(R.string.examresultandstats_07b31d3c), modifier = Modifier.padding(start = 4.dp))
                }
                FilledTonalButton(
                    onClick = onWrong,
                    modifier = Modifier.weight(1f),
                    shape = AppShapes.small
                ) { Text(text = stringResource(R.string.examresultandstats_049b847d)) }
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(
                    onClick = onHistory,
                    modifier = Modifier.weight(1f),
                    shape = AppShapes.small
                ) { Text(text = stringResource(R.string.examresultandstats_9c35d14f)) }
                FilledTonalButton(
                    onClick = onHome,
                    modifier = Modifier.weight(1f),
                    shape = AppShapes.small
                ) { Text(text = stringResource(R.string.examresultandstats_42e2aaad)) }
            }
        }

        if (wrongQuestions.isNotEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.examresultandstats_59a9f5b8, wrongQuestions.size),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
            items(wrongQuestions, key = { it.id }) { question ->
                ExamWrongCard(question = question, progress = null)
            }
        }
    }
}

@Composable
fun ExamWrongBook(
    state: ExamUiState,
    onRetry: () -> Unit,
    onHome: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bank = state.bank?.questions.orEmpty()
    val wrong = bank.filter { (state.progressData.progress[it.id]?.wrongCount ?: 0) > 0 }
        .sortedWith(
            compareByDescending<ExamQuestion> {
                state.progressData.progress[it.id]?.wrongCount ?: 0
            }.thenBy { it.difficulty }
        )
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text(
                text = stringResource(R.string.examresultandstats_89030d53, wrong.size),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = onRetry,
                    modifier = Modifier.weight(1f),
                    shape = AppShapes.small,
                    enabled = wrong.isNotEmpty()
                ) { Text(text = stringResource(R.string.examresultandstats_049b847d)) }
                FilledTonalButton(
                    onClick = onHome,
                    modifier = Modifier.weight(1f),
                    shape = AppShapes.small
                ) { Text(text = stringResource(R.string.examresultandstats_fa9b2c8f)) }
            }
        }
        if (wrong.isEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.examresultandstats_15f45ef4),
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp)
                )
            }
        } else {
            items(wrong, key = { it.id }) { question ->
                ExamWrongCard(
                    question = question,
                    progress = state.progressData.progress[question.id]
                )
            }
        }
    }
}

@Composable
private fun ExamWrongCard(
    question: ExamQuestion,
    progress: com.ham.tools.data.exam.QuestionProgress?,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = AppShapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = question.id,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                if (progress != null) {
                    Text(
                        text = stringResource(R.string.examresultandstats_12db2c09, progress.wrongCount),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(start = 8.dp)
                    )
                }
            }
            Text(
                text = question.text,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 6.dp)
            )
            Text(
                text = stringResource(R.string.examresultandstats_955b8a64, question.answer, if (question.multi) stringResource(R.string.examresultandstats_2863cbba) else stringResource(R.string.examresultandstats_e48c3f02), question.levels, question.chapter),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp)
            )
        }
    }
}

@Composable
fun ExamStats(
    state: ExamUiState,
    onHome: () -> Unit,
    onHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    val data = state.progressData
    val stageCount = (0..Ebbinghaus.MAX_STAGE).associateWith { stage ->
        data.progress.values.count { it.stage == stage }
    }
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ExamSectionCard(title = stringResource(R.string.examresultandstats_7b52ab7d)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    ExamStatChip(stringResource(R.string.examresultandstats_09c54465), "${state.overview.learned}", Modifier.weight(1f))
                    ExamStatChip(stringResource(R.string.examresultandstats_3cd7a56e), "${state.overview.due}", Modifier.weight(1f), state.overview.due > 0)
                    ExamStatChip(stringResource(R.string.examresultandstats_38981d07), "${state.overview.mastered}", Modifier.weight(1f))
                }
                ExamInfoLine(stringResource(R.string.examresultandstats_ffcc7c60), stringResource(R.string.examresultandstats_eb3b178d, state.overview.totalAnswered))
                ExamInfoLine(stringResource(R.string.examresultandstats_2bd67de7), stringResource(R.string.examresultandstats_eb3b178d, state.overview.totalCorrect))
                ExamInfoLine(stringResource(R.string.examresultandstats_f1029a42), "${(state.overview.accuracy * 100).toInt()}%")
                ExamInfoLine(stringResource(R.string.examresultandstats_e964caa6), stringResource(R.string.examresultandstats_eb3b178d, state.overview.examPassed))
            }
        }
        item {
            ExamSectionCard(title = stringResource(R.string.examresultandstats_aa1d0d61), subtitle = stringResource(R.string.examresultandstats_d01964c6)) {
                stageCount.forEach { (stage, count) ->
                    ExamInfoLine(
                        label = stringResource(R.string.examresultandstats_01e04dc9, stage + 1, formatInterval(Ebbinghaus.intervalMinutes(stage))),
                        value = stringResource(R.string.examresultandstats_e6324ddc, count)
                    )
                }
            }
        }
        item {
            ExamSectionCard(
                title = stringResource(R.string.examresultandstats_9ab3d851),
                subtitle = stringResource(R.string.examresultandstats_320a6880, ExamProgressMerge.MAX_HISTORY)
            ) {
                if (data.history.isEmpty()) {
                    Text(
                        text = stringResource(R.string.examresultandstats_1bef9d5d),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    data.history.take(12).forEach { record ->
                        val mode = runCatching { ExamMode.valueOf(record.mode) }
                            .getOrDefault(ExamMode.PRACTICE)
                        ExamInfoLine(
                            label = stringResource(R.string.examresultandstats_5587d6dd, formatTime(record.at), record.level, mode.label),
                            value = "${record.score}/${record.total}${if (record.passed) " ✓" else ""}"
                        )
                    }
                }
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onHistory,
                    modifier = Modifier.weight(1f),
                    shape = AppShapes.small
                ) { Text(text = stringResource(R.string.examresultandstats_e3925c41)) }
                FilledTonalButton(
                    onClick = onHome,
                    modifier = Modifier.weight(1f),
                    shape = AppShapes.small
                ) { Text(text = stringResource(R.string.examresultandstats_fa9b2c8f)) }
            }
        }
    }
}

private fun formatInterval(minutes: Long): String = when {
    minutes < 60 -> AppStrings.get(R.string.examresultandstats_1cc07d27, minutes)
    minutes < 1_440 -> AppStrings.get(R.string.examresultandstats_f947ffc0, minutes / 60)
    else -> AppStrings.get(R.string.examresultandstats_c172a05d, minutes / 1_440)
}
