package com.ham.tools.ui.audio

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.ham.tools.data.audio.MicCapture
import com.ham.tools.ui.components.InfoSurface
import com.ham.tools.ui.components.KeyValueRow
import com.ham.tools.ui.components.SectionLabel
import com.ham.tools.ui.components.ToolScaffold
import com.ham.tools.ui.components.ToolScrollColumn
import com.ham.tools.util.Ft8Codec
import com.ham.tools.util.Ft8Decode
import com.ham.tools.util.ToneEngine
import com.ham.tools.util.WavIo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.res.stringResource
import com.ham.tools.R
import com.ham.tools.util.AppStrings

/**
 * FT8 编解码工具页。
 *
 * 编码、播放、保存 WAV、本机自测都不需要任何权限；只有「开始监听」需要麦克风。
 * 所有信号都在本机处理，界面明确区分「本机自测」与「实际接收」，不把自测结果伪装成通联。
 */
@Composable
fun Ft8Screen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val permission = rememberMicPermission()
    val scope = rememberCoroutineScope()
    val engine = remember { ToneEngine() }
    val mic = remember { MicCapture(context) }
    DisposableEffect(Unit) { onDispose { engine.release(); mic.release() } }

    var message by rememberSaveable { mutableStateOf("CQ BA4IGG OM89") }
    var baseHz by rememberSaveable { mutableStateOf("1500") }
    var status by rememberSaveable { mutableStateOf(AppStrings.get(R.string.ft8screen_8e6f059d)) }
    var results by remember { mutableStateOf(emptyList<Ft8Decode>()) }
    var busy by remember { mutableStateOf(false) }
    var pendingWav by remember { mutableStateOf<ByteArray?>(null) }

    val level by mic.level.collectAsState()
    val seconds by mic.seconds.collectAsState()
    val recording by mic.recording.collectAsState()
    val micError by mic.error.collectAsState()

    fun buildPcm(): ShortArray? {
        val hz = baseHz.toDoubleOrNull()?.coerceIn(500.0, 3000.0) ?: Ft8Codec.BASE_HZ
        val pcm = Ft8Codec.encode(message, hz, Ft8Codec.SAMPLE_RATE)
        if (pcm == null) {
            status = AppStrings.get(R.string.ft8screen_702e954f)
        }
        return pcm
    }

    fun decode(data: ShortArray, rate: Int) {
        if (busy) return
        busy = true
        status = AppStrings.get(R.string.ft8screen_d25b7614, "%.1f".format(data.size.toDouble() / rate))
        scope.launch {
            val decoded = withContext(Dispatchers.Default) {
                runCatching { Ft8Codec.decode(data, rate) }.getOrDefault(emptyList())
            }
            results = decoded
            status = if (decoded.isEmpty()) {
                AppStrings.get(R.string.ft8screen_c0b8bda6) +
                    AppStrings.get(R.string.ft8screen_1bb77e38)
            } else {
                AppStrings.get(R.string.ft8screen_2a7435de, decoded.size)
            }
            busy = false
        }
    }

    val saveWav = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("audio/wav")
    ) { uri: Uri? ->
        val bytes = pendingWav
        if (uri != null && bytes != null) {
            status = if (writeBytesToUri(context, uri, bytes)) AppStrings.get(R.string.ft8screen_1d9f0baa) else AppStrings.get(R.string.ft8screen_04d9a2bc)
        }
        pendingWav = null
    }

    val openWav = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        val wav = runCatching {
            context.contentResolver.openInputStream(uri)?.use { WavIo.decode(it.readBytes()) }
        }.getOrNull()
        if (wav == null) {
            status = AppStrings.get(R.string.ft8screen_ab9d89f7)
        } else {
            status = AppStrings.get(R.string.ft8screen_79c5144f, "%.1f".format(wav.pcm.size.toDouble() / wav.sampleRate), wav.sampleRate)
            decode(wav.pcm, wav.sampleRate)
        }
    }

    // 收满一个 15 秒时隙后自动停止并解码；中途点「停止并解码」也会走同一路径
    LaunchedEffect(recording) {
        if (recording) {
            while (mic.recording.value && mic.seconds.value < Ft8Codec.CAPTURE_SECONDS.toDouble()) {
                delay(200)
            }
            if (mic.recording.value) {
                val captured = mic.stop()
                decode(captured, MicCapture.SAMPLE_RATE)
            }
        }
    }

    ToolScaffold(title = stringResource(R.string.ft8screen_6d513330), onBack = onBack, modifier = modifier) { padding ->
        ToolScrollColumn(padding) {
            SectionLabel(text = stringResource(R.string.ft8screen_c9b2af11))
            OutlinedTextField(
                value = message,
                onValueChange = { message = it.uppercase() },
                label = { Text(text = stringResource(R.string.ft8screen_7918f0eb)) },
                supportingText = { Text(text = stringResource(R.string.ft8screen_d8fd0274)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = baseHz,
                onValueChange = { baseHz = it.filter { ch -> ch.isDigit() } },
                label = { Text(text = stringResource(R.string.ft8screen_eb8e00b9)) },
                supportingText = { Text(text = stringResource(R.string.ft8screen_b3f0f425)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
            )
            CodecActionRow(
                primary = stringResource(R.string.ft8screen_96ddc8f2),
                onPrimary = {
                    val pcm = buildPcm()
                    if (pcm != null) {
                        engine.play(pcm)
                        status = AppStrings.get(R.string.ft8screen_abe12531)
                    }
                },
                secondary = stringResource(R.string.ft8screen_3c3944e7),
                onSecondary = {
                    val pcm = buildPcm()
                    if (pcm != null) {
                        pendingWav = WavIo.encode(pcm, Ft8Codec.SAMPLE_RATE)
                        saveWav.launch("FT8_${System.currentTimeMillis()}.wav")
                    }
                }
            )
            InfoSurface(title = stringResource(R.string.ft8screen_41ab4b98)) {
                KeyValueRow(label = stringResource(R.string.ft8screen_da3ac488), value = status)
                KeyValueRow(label = stringResource(R.string.ft8screen_7fd649bc), value = "12.64 s / ${Ft8Codec.SAMPLE_RATE} Hz")
            }
            CodecActionRow(
                primary = stringResource(R.string.ft8screen_b93842cd),
                onPrimary = {
                    val pcm = buildPcm()
                    if (pcm != null) {
                        val window = ShortArray(Ft8Codec.CAPTURE_SECONDS * Ft8Codec.SAMPLE_RATE)
                        pcm.copyInto(window)
                        decode(window, Ft8Codec.SAMPLE_RATE)
                    }
                },
                secondary = stringResource(R.string.ft8screen_22dcbf4b),
                onSecondary = { openWav.launch("audio/*") }
            )

            SectionLabel(text = stringResource(R.string.ft8screen_6ce071e8))
            MicPermissionCard(state = permission)
            LevelMeter(
                level = level,
                seconds = seconds,
                running = recording,
                targetSeconds = Ft8Codec.CAPTURE_SECONDS
            )
            if (micError != null) {
                Text(
                    text = micError.orEmpty(),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(vertical = 6.dp)
                )
            }
            CodecActionRow(
                primary = if (recording) stringResource(R.string.ft8screen_950eb5b5) else stringResource(R.string.ft8screen_f8561023),
                onPrimary = {
                    if (recording) {
                        val captured = mic.stop()
                        decode(captured, MicCapture.SAMPLE_RATE)
                    } else {
                        mic.clearError()
                        if (!mic.start()) status = mic.error.value ?: AppStrings.get(R.string.ft8screen_ddc8c3dc)
                    }
                },
                primaryEnabled = permission.granted && !busy,
                secondary = stringResource(R.string.ft8screen_359885e7),
                onSecondary = {
                    results = emptyList()
                    status = AppStrings.get(R.string.ft8screen_20a08bac)
                },
                secondaryEnabled = results.isNotEmpty()
            )
            InfoSurface(title = stringResource(R.string.ft8screen_7b23270f)) {
                if (results.isEmpty()) {
                    Text(
                        text = stringResource(R.string.ft8screen_e9cdd0ae),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    results.forEachIndexed { index, item ->
                        KeyValueRow(label = stringResource(R.string.ft8screen_42ff553c, index + 1), value = item.text)
                        KeyValueRow(
                            label = stringResource(R.string.ft8screen_ebff62b8),
                            value = "${"%.1f".format(item.frequencyHz)} Hz · ${item.offsetMs} ms · " +
                                "%.1f".format(item.score)
                        )
                    }
                }
            }

            CodecDisclaimer(
                extra = stringResource(R.string.ft8screen_1fb9311c) +
                    stringResource(R.string.ft8screen_6776b64b)
            )
        }
    }
}
