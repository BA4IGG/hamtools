package com.ham.tools.ui.audio

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ham.tools.ui.components.ActionButton
import com.ham.tools.ui.components.InfoSurface
import com.ham.tools.ui.components.KeyValueRow
import com.ham.tools.ui.components.NoteCard
import com.ham.tools.ui.components.SectionLabel
import com.ham.tools.ui.components.SettingSlider
import com.ham.tools.ui.components.ToolScaffold
import com.ham.tools.ui.components.ToolScrollColumn
import com.ham.tools.ui.components.StatusBanner
import com.ham.tools.util.AudioSignal
import com.ham.tools.util.ToneEngine
import com.ham.tools.util.Waveform
import androidx.compose.ui.res.stringResource
import com.ham.tools.R
import com.ham.tools.util.AppStrings

/**
 * 音调发生器：单音持续输出 + 线性扫频。
 *
 * 持续音用 MODE_STREAM，拖动频率滑块时通过 ToneEngine.update 实时改参数，
 * 不重建 AudioTrack，因此滑动过程中不会有断续或重启的咔哒声。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ToneGeneratorScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    var freq by rememberSaveable { mutableStateOf(600f) }
    var waveIndex by rememberSaveable { mutableStateOf(0) }
    var playing by remember { mutableStateOf(false) }
    var sweepFrom by rememberSaveable { mutableStateOf(300f) }
    var sweepTo by rememberSaveable { mutableStateOf(3000f) }
    var sweepMs by rememberSaveable { mutableStateOf(2000f) }
    var status by rememberSaveable { mutableStateOf(AppStrings.get(R.string.tonegeneratorscreen_ec41e907)) }

    val waves = Waveform.entries
    val engine = remember { ToneEngine() }
    DisposableEffect(Unit) { onDispose { engine.release() } }

    ToolScaffold(title = stringResource(R.string.tonegeneratorscreen_1e745053), onBack = onBack, modifier = modifier) { padding ->
        ToolScrollColumn(padding) {
            SectionLabel(text = stringResource(R.string.tonegeneratorscreen_2cdcbb2f))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                waves.forEachIndexed { index, wave ->
                    if (index == waveIndex) {
                        Button(
                            onClick = { waveIndex = index },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(text = wave.label, style = MaterialTheme.typography.labelSmall)
                        }
                    } else {
                        FilledTonalButton(
                            onClick = {
                                waveIndex = index
                                if (playing) engine.update(freq.toDouble(), wave)
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(text = wave.label, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }

            SectionLabel(text = stringResource(R.string.tonegeneratorscreen_b1875bdd))
            SettingSlider(
                label = stringResource(R.string.tonegeneratorscreen_1965b1c8),
                valueLabel = "${freq.toInt()} Hz",
                value = freq,
                valueRange = 20f..5000f,
                onValueChange = {
                    freq = it
                    if (playing) engine.update(it.toDouble(), waves[waveIndex])
                }
            )
            ActionButton(
                text = if (playing) stringResource(R.string.tonegeneratorscreen_d7aac98b) else stringResource(R.string.tonegeneratorscreen_f4c6c132),
                onClick = {
                    if (playing) {
                        engine.stop()
                        playing = false
                        status = AppStrings.get(R.string.tonegeneratorscreen_7ab29848)
                    } else {
                        engine.start(freq.toDouble(), waves[waveIndex])
                        playing = true
                        status = AppStrings.get(R.string.tonegeneratorscreen_3a182eea, waves[waveIndex].label, freq.toInt())
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                tonal = playing
            )

            SectionLabel(text = stringResource(R.string.tonegeneratorscreen_c9cac71e))
            SettingSlider(
                label = stringResource(R.string.tonegeneratorscreen_4329f4b0),
                valueLabel = "${sweepFrom.toInt()} Hz",
                value = sweepFrom,
                valueRange = 20f..5000f,
                onValueChange = { sweepFrom = it }
            )
            SettingSlider(
                label = stringResource(R.string.tonegeneratorscreen_d2a2e519),
                valueLabel = "${sweepTo.toInt()} Hz",
                value = sweepTo,
                valueRange = 20f..5000f,
                onValueChange = { sweepTo = it }
            )
            SettingSlider(
                label = stringResource(R.string.tonegeneratorscreen_596da6f2),
                valueLabel = stringResource(R.string.tonegeneratorscreen_6478314c, sweepMs.toInt() / 1000.0),
                value = sweepMs,
                valueRange = 500f..8000f,
                onValueChange = { sweepMs = it }
            )
            ActionButton(
                text = stringResource(R.string.tonegeneratorscreen_1a2b6ad2),
                onClick = {
                    if (playing) {
                        engine.stop()
                        playing = false
                    }
                    engine.play(
                        AudioSignal.sweep(
                            sweepFrom.toDouble(),
                            sweepTo.toDouble(),
                            sweepMs.toInt()
                        )
                    )
                    status = AppStrings.get(R.string.tonegeneratorscreen_935dc022, sweepFrom.toInt(), sweepTo.toInt())
                },
                modifier = Modifier.fillMaxWidth(),
                tonal = true
            )

            StatusBanner(text = stringResource(R.string.tonegeneratorscreen_369f1c73, status))
            InfoSurface(title = stringResource(R.string.tonegeneratorscreen_017875ac)) {
                KeyValueRow(label = stringResource(R.string.tonegeneratorscreen_4391b524), value = stringResource(R.string.tonegeneratorscreen_81b92117, AudioSignal.SAMPLE_RATE))
                KeyValueRow(label = stringResource(R.string.tonegeneratorscreen_2cdcbb2f), value = waves[waveIndex].label)
                KeyValueRow(label = stringResource(R.string.tonegeneratorscreen_0ade21a5), value = stringResource(R.string.tonegeneratorscreen_5908d200))
            }

            NoteCard(
                text = stringResource(R.string.tonegeneratorscreen_13f6bb02)
            )
        }
    }
}
