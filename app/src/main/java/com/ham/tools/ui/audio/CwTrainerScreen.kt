package com.ham.tools.ui.audio

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ham.tools.data.reference.MorseTable
import com.ham.tools.ui.components.ActionButton
import com.ham.tools.ui.components.InfoSurface
import com.ham.tools.ui.components.KeyValueRow
import com.ham.tools.ui.components.NoteCard
import com.ham.tools.ui.components.SectionLabel
import com.ham.tools.ui.components.SettingSlider
import com.ham.tools.ui.components.ToolScaffold
import com.ham.tools.ui.components.ToolScrollColumn
import com.ham.tools.ui.theme.AppShapes
import com.ham.tools.util.CwLesson
import com.ham.tools.util.MorsePlayer
import androidx.compose.ui.res.stringResource
import com.ham.tools.R
import com.ham.tools.util.AppStrings

/**
 * CW 听抄训练（科赫法）。
 *
 * 关键取舍：**速度始终用目标速度**，不放慢来迁就初学者；难度靠逐级增加字符数控制。
 * 一组码播放完才允许看答案，避免边看边听，保证训练的是听觉辨识而不是阅读。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CwTrainerScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    var level by rememberSaveable { mutableStateOf(2) }
    var wpm by rememberSaveable { mutableStateOf(15) }
    var groupSize by rememberSaveable { mutableStateOf(5) }
    var group by rememberSaveable { mutableStateOf("") }
    var revealed by rememberSaveable { mutableStateOf(false) }
    var playedCount by rememberSaveable { mutableStateOf(0) }

    val player = remember { MorsePlayer() }
    DisposableEffect(Unit) { onDispose { player.release() } }

    fun playGroup(next: Boolean) {
        if (next || group.isEmpty()) {
            group = CwLesson.generateGroup(level, groupSize, System.nanoTime())
            revealed = false
            playedCount += 1
        }
        player.play(MorseTable.toSymbols(group, wpm))
    }

    ToolScaffold(title = stringResource(R.string.cwtrainerscreen_30129023), onBack = onBack, modifier = modifier) { padding ->
        ToolScrollColumn(padding) {
            SectionLabel(text = stringResource(R.string.cwtrainerscreen_a05931e6))
            SettingSlider(
                label = stringResource(R.string.cwtrainerscreen_d4b26566),
                valueLabel = stringResource(R.string.cwtrainerscreen_ab3797ba, level, CwLesson.MAX_LEVEL),
                value = level.toFloat(),
                valueRange = CwLesson.MIN_LEVEL.toFloat()..CwLesson.MAX_LEVEL.toFloat(),
                steps = CwLesson.MAX_LEVEL - CwLesson.MIN_LEVEL - 1,
                onValueChange = { level = it.toInt() }
            )
            Text(
                text = stringResource(R.string.cwtrainerscreen_05af926d, CwLesson.newCharOf(level), CwLesson.charsForLevel(level).joinToString("")),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            SettingSlider(
                label = stringResource(R.string.cwtrainerscreen_bb509841),
                valueLabel = "$wpm WPM",
                value = wpm.toFloat(),
                valueRange = 5f..40f,
                steps = 34,
                onValueChange = { wpm = it.toInt() }
            )
            SettingSlider(
                label = stringResource(R.string.cwtrainerscreen_2871681f),
                valueLabel = stringResource(R.string.cwtrainerscreen_344219bf, groupSize),
                value = groupSize.toFloat(),
                valueRange = 3f..12f,
                steps = 8,
                onValueChange = { groupSize = it.toInt() }
            )

            SectionLabel(text = stringResource(R.string.cwtrainerscreen_33aecc43))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = AppShapes.large,
                color = MaterialTheme.colorScheme.surfaceContainerHigh
            ) {
                Text(
                    text = when {
                        group.isEmpty() -> stringResource(R.string.cwtrainerscreen_d42979f4)
                        revealed -> group
                        else -> "● ● ● ● ●"
                    },
                    modifier = Modifier.padding(vertical = 34.dp, horizontal = 16.dp),
                    style = MaterialTheme.typography.headlineSmall,
                    color = if (revealed) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    textAlign = TextAlign.Center
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ActionButton(
                    text = stringResource(R.string.cwtrainerscreen_c35d3e44),
                    onClick = { playGroup(true) },
                    modifier = Modifier.weight(1f)
                )
                ActionButton(
                    text = stringResource(R.string.cwtrainerscreen_e4102889),
                    onClick = { playGroup(false) },
                    modifier = Modifier.weight(1f),
                    enabled = group.isNotEmpty(),
                    tonal = true
                )
            }
            ActionButton(
                text = if (revealed) stringResource(R.string.cwtrainerscreen_99e5e517) else stringResource(R.string.cwtrainerscreen_45a21def),
                onClick = { revealed = !revealed },
                modifier = Modifier.fillMaxWidth(),
                enabled = group.isNotEmpty(),
                tonal = true
            )

            InfoSurface(title = stringResource(R.string.cwtrainerscreen_626c5378)) {
                KeyValueRow(label = stringResource(R.string.cwtrainerscreen_2735fc33), value = stringResource(R.string.cwtrainerscreen_a4cd115f, playedCount))
                KeyValueRow(label = stringResource(R.string.cwtrainerscreen_d278d8b4), value = stringResource(R.string.cwtrainerscreen_6478314c, MorseTable.totalDurationMs(group, wpm) / 1000.0))
                KeyValueRow(label = stringResource(R.string.cwtrainerscreen_ada4363e), value = "${CwLesson.unitMs(wpm)} ms")
            }

            NoteCard(
                text = stringResource(R.string.cwtrainerscreen_458db2bd)
            )
        }
    }
}
