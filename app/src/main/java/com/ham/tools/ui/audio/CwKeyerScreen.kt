package com.ham.tools.ui.audio

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.ham.tools.data.reference.MorseTable
import com.ham.tools.ui.components.ActionButton
import com.ham.tools.ui.components.NoteCard
import com.ham.tools.ui.components.SectionLabel
import com.ham.tools.ui.components.SettingSlider
import com.ham.tools.ui.components.ToolScaffold
import com.ham.tools.ui.components.ToolScrollColumn
import com.ham.tools.ui.theme.AppShapes
import com.ham.tools.util.CwLesson
import com.ham.tools.util.MorsePlayer
import com.ham.tools.util.ToneEngine
import com.ham.tools.util.Waveform
import androidx.compose.ui.res.stringResource
import com.ham.tools.R
import com.ham.tools.util.AppStrings

/**
 * CW 电键：按住大按钮即发声，抬手即停，模拟真实手键。
 *
 * 与「摩尔斯对照」页的整段播放不同，这里走 ToneEngine 的 MODE_STREAM 持续音通路，
 * 按下/抬起几乎没有延迟；点划时长由 PARIS 标准的点长提示，供练习时对照节奏。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CwKeyerScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    var wpm by rememberSaveable { mutableStateOf(15) }
    var toneHz by rememberSaveable { mutableStateOf(600) }
    var autoText by rememberSaveable { mutableStateOf("CQ CQ DE BA4IGG") }
    var keyDown by remember { mutableStateOf(false) }

    val engine = remember { ToneEngine() }
    val player = remember { MorsePlayer() }
    DisposableEffect(Unit) {
        onDispose {
            engine.release()
            player.release()
        }
    }

    ToolScaffold(title = stringResource(R.string.cwkeyerscreen_6512affb), onBack = onBack, modifier = modifier) { padding ->
        ToolScrollColumn(padding) {
            SectionLabel(text = stringResource(R.string.cwkeyerscreen_e786e46e))
            SettingSlider(
                label = stringResource(R.string.cwkeyerscreen_5d32aa22),
                valueLabel = "$wpm WPM",
                value = wpm.toFloat(),
                valueRange = 5f..40f,
                steps = 34,
                onValueChange = { wpm = it.toInt() }
            )
            SettingSlider(
                label = stringResource(R.string.cwkeyerscreen_d94fe41f),
                valueLabel = "$toneHz Hz",
                value = toneHz.toFloat(),
                valueRange = 300f..1200f,
                onValueChange = { toneHz = it.toInt() }
            )
            Text(
                text = stringResource(R.string.cwkeyerscreen_c75b5aed, CwLesson.unitMs(wpm), CwLesson.unitMs(wpm) * 3, CwLesson.unitMs(wpm) * 3),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            SectionLabel(text = stringResource(R.string.cwkeyerscreen_d1959ccc))
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(132.dp)
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onPress = {
                                keyDown = true
                                engine.start(toneHz.toDouble(), Waveform.SINE)
                                tryAwaitRelease()
                                engine.stop()
                                keyDown = false
                            }
                        )
                    },
                shape = AppShapes.large,
                color = if (keyDown) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.primaryContainer
                }
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = if (keyDown) stringResource(R.string.cwkeyerscreen_be8b1006) else stringResource(R.string.cwkeyerscreen_9c595e53),
                        style = MaterialTheme.typography.titleMedium,
                        color = if (keyDown) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        }
                    )
                }
            }
            Text(
                text = stringResource(R.string.cwkeyerscreen_e24fd547),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            SectionLabel(text = stringResource(R.string.cwkeyerscreen_6f22b1b8))
            OutlinedTextField(
                value = autoText,
                onValueChange = { autoText = it.uppercase() },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(text = stringResource(R.string.cwkeyerscreen_ec5857d5)) },
                singleLine = true,
                shape = AppShapes.small
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ActionButton(
                    text = stringResource(R.string.cwkeyerscreen_401de14f),
                    onClick = {
                        player.play(MorseTable.toSymbols(autoText, wpm))
                    },
                    modifier = Modifier.weight(1f),
                    enabled = autoText.isNotBlank()
                )
                ActionButton(
                    text = stringResource(R.string.cwkeyerscreen_6d7c9681),
                    onClick = { player.stop() },
                    modifier = Modifier.weight(1f),
                    tonal = true
                )
            }

            NoteCard(
                text = stringResource(R.string.cwkeyerscreen_07f578b4)
            )
        }
    }
}
