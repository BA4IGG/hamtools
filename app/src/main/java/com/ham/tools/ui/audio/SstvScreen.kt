package com.ham.tools.ui.audio

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.ham.tools.data.audio.MicCapture
import com.ham.tools.ui.components.ActionButton
import com.ham.tools.ui.components.InfoSurface
import com.ham.tools.ui.components.KeyValueRow
import com.ham.tools.ui.components.SectionLabel
import com.ham.tools.ui.components.ToolScaffold
import com.ham.tools.ui.components.ToolScrollColumn
import com.ham.tools.util.SstvCodec
import com.ham.tools.util.SstvImage
import com.ham.tools.util.SstvMode
import com.ham.tools.util.ToneEngine
import com.ham.tools.util.WavIo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.ceil
import androidx.compose.ui.res.stringResource
import com.ham.tools.R
import com.ham.tools.util.AppStrings

/**
 * SSTV 编解码工具页：选图 → 生成基带音频 → 播放/保存 WAV；
 * 解码可用麦克风、导入 WAV，或直接用本机生成的音频做闭环自测。
 */
@Composable
fun SstvScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val permission = rememberMicPermission()
    val scope = rememberCoroutineScope()
    val engine = remember { ToneEngine() }
    val mic = remember { MicCapture(context) }
    DisposableEffect(Unit) { onDispose { engine.release(); mic.release() } }

    var modeLabel by rememberSaveable { mutableStateOf(SstvMode.ROBOT36.label) }
    val mode = SstvMode.fromLabel(modeLabel)
    val targetSeconds = ceil(mode.imageMs / 1000.0).toInt() + 3

    var imageName by rememberSaveable { mutableStateOf(AppStrings.get(R.string.sstvscreen_ec97ce9a)) }
    var pixels by remember { mutableStateOf<IntArray?>(null) }
    var status by rememberSaveable { mutableStateOf(AppStrings.get(R.string.sstvscreen_8e6f059d)) }
    var busy by remember { mutableStateOf(false) }
    var decodedImage by remember { mutableStateOf<SstvImage?>(null) }
    var pendingWav by remember { mutableStateOf<ByteArray?>(null) }
    var pendingPng by remember { mutableStateOf<ByteArray?>(null) }

    val level by mic.level.collectAsState()
    val seconds by mic.seconds.collectAsState()
    val recording by mic.recording.collectAsState()
    val micError by mic.error.collectAsState()

    fun sourcePixels(): IntArray = pixels ?: builtInTestImage(mode.width, mode.height)

    fun decode(data: ShortArray, rate: Int) {
        if (busy) return
        busy = true
        status = AppStrings.get(R.string.sstvscreen_d25b7614, "%.1f".format(data.size.toDouble() / rate))
        scope.launch {
            val image = withContext(Dispatchers.Default) {
                runCatching { SstvCodec.decode(data, rate) }.getOrNull()
            }
            decodedImage = image
            status = if (image == null) {
                AppStrings.get(R.string.sstvscreen_624131b7) +
                    AppStrings.get(R.string.sstvscreen_da0f6292)
            } else image.note
            busy = false
        }
    }

    /** 编码耗时随模式增长（Martin M1 约 107 秒音频），放到后台线程避免卡界面。 */
    fun generate(onReady: (ShortArray) -> Unit) {
        if (busy) return
        busy = true
        status = AppStrings.get(R.string.sstvscreen_b6a685e3, mode.label)
        // 在主线程取一次快照，避免后台协程里读 Compose 状态
        val source = sourcePixels()
        val selectedMode = mode
        scope.launch {
            val pcm = withContext(Dispatchers.Default) {
                SstvCodec.encode(
                    source, selectedMode.width, selectedMode.height,
                    selectedMode, SstvCodec.SAMPLE_RATE
                )
            }
            status = AppStrings.get(R.string.sstvscreen_fdfab080, "%.1f".format(pcm.size.toDouble() / SstvCodec.SAMPLE_RATE)) +
                AppStrings.get(R.string.sstvscreen_ecd4a4c6, selectedMode.label, selectedMode.visCode)
            busy = false
            onReady(pcm)
        }
    }

    val saveWav = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("audio/wav")
    ) { uri: Uri? ->
        val bytes = pendingWav
        if (uri != null && bytes != null) {
            status = if (writeBytesToUri(context, uri, bytes)) AppStrings.get(R.string.sstvscreen_1d9f0baa) else AppStrings.get(R.string.sstvscreen_04d9a2bc)
        }
        pendingWav = null
    }

    val savePng = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("image/png")
    ) { uri: Uri? ->
        val bytes = pendingPng
        if (uri != null && bytes != null) {
            status = if (writeBytesToUri(context, uri, bytes)) AppStrings.get(R.string.sstvscreen_fa03fc50) else AppStrings.get(R.string.sstvscreen_04d9a2bc)
        }
        pendingPng = null
    }

    val openWav = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        val wav = runCatching {
            context.contentResolver.openInputStream(uri)?.use { WavIo.decode(it.readBytes()) }
        }.getOrNull()
        if (wav == null) {
            status = AppStrings.get(R.string.sstvscreen_ab9d89f7)
        } else {
            status = AppStrings.get(R.string.sstvscreen_397efdc1, "%.1f".format(wav.pcm.size.toDouble() / wav.sampleRate))
            decode(wav.pcm, wav.sampleRate)
        }
    }

    val pickImage = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        // 在进入后台协程前取一次模式快照：不同模式的分辨率不同，缩放必须按当时的模式做
        val selectedMode = mode
        scope.launch {
            val loaded = withContext(Dispatchers.Default) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        val bitmap = BitmapFactory.decodeStream(stream)
                            ?: return@runCatching null
                        val w = selectedMode.width
                        val h = selectedMode.height
                        val scaled = Bitmap.createScaledBitmap(bitmap, w, h, true)
                        val arr = IntArray(w * h)
                        scaled.getPixels(arr, 0, w, 0, 0, w, h)
                        arr
                    }
                }.getOrNull()
            }
            if (loaded == null) {
                status = AppStrings.get(R.string.sstvscreen_2ce6abb1)
            } else {
                pixels = loaded
                imageName = AppStrings.get(R.string.sstvscreen_f6d9260b, selectedMode.width, selectedMode.height)
                status = AppStrings.get(R.string.sstvscreen_276cba8d, selectedMode.label)
            }
        }
    }

    fun exportPng(image: SstvImage) {
        val bytes = runCatching {
            val bitmap = Bitmap.createBitmap(
                image.argb, image.width, image.height, Bitmap.Config.ARGB_8888
            )
            ByteArrayOutputStream().use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                out.toByteArray()
            }
        }.getOrNull()
        if (bytes == null) {
            status = AppStrings.get(R.string.sstvscreen_9e2103a0)
        } else {
            pendingPng = bytes
            savePng.launch("SSTV_${System.currentTimeMillis()}.png")
        }
    }

    LaunchedEffect(recording, targetSeconds) {
        if (recording) {
            while (mic.recording.value && mic.seconds.value < targetSeconds.toDouble()) {
                delay(300)
            }
            if (mic.recording.value) {
                val captured = mic.stop()
                decode(captured, MicCapture.SAMPLE_RATE)
            }
        }
    }

    ToolScaffold(title = stringResource(R.string.sstvscreen_b5866e42), onBack = onBack, modifier = modifier) { padding ->
        ToolScrollColumn(padding) {
            SectionLabel(text = stringResource(R.string.sstvscreen_e9bdc78a))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SstvMode.ALL.forEach { item ->
                    val selected = item == mode
                    val onClick = { modeLabel = item.label }
                    if (selected) {
                        Button(onClick = onClick, modifier = Modifier.weight(1f)) { Text(text = item.label) }
                    } else {
                        FilledTonalButton(onClick = onClick, modifier = Modifier.weight(1f)) {
                            Text(text = item.label)
                        }
                    }
                }
            }
            InfoSurface(title = stringResource(R.string.sstvscreen_e8f0cf1c)) {
                KeyValueRow(label = stringResource(R.string.sstvscreen_be7262f8), value = "${mode.visCode} / ${mode.width}×${mode.height}")
                KeyValueRow(label = stringResource(R.string.sstvscreen_857aa1cd), value = "%.3f ms".format(mode.lineMs))
                KeyValueRow(label = stringResource(R.string.sstvscreen_7594cf94), value = stringResource(R.string.sstvscreen_856ab190).format(mode.imageMs / 1000.0))
                KeyValueRow(label = stringResource(R.string.sstvscreen_dc56317f), value = imageName)
            }
            CodecActionRow(
                primary = stringResource(R.string.sstvscreen_847d1a38),
                onPrimary = { pickImage.launch("image/*") },
                secondary = stringResource(R.string.sstvscreen_ec97ce9a),
                onSecondary = {
                    pixels = null
                    imageName = AppStrings.get(R.string.sstvscreen_ec97ce9a)
                    status = AppStrings.get(R.string.sstvscreen_6d8b3511)
                }
            )

            SectionLabel(text = stringResource(R.string.sstvscreen_8e7cc59a))
            CodecActionRow(
                primary = stringResource(R.string.sstvscreen_96ddc8f2),
                onPrimary = { generate { pcm -> engine.play(pcm) } },
                secondary = stringResource(R.string.sstvscreen_3c3944e7),
                onSecondary = {
                    generate { pcm ->
                        pendingWav = WavIo.encode(pcm, SstvCodec.SAMPLE_RATE)
                        saveWav.launch("SSTV_${mode.name}_${System.currentTimeMillis()}.wav")
                    }
                },
                primaryEnabled = !busy,
                secondaryEnabled = !busy
            )
            CodecActionRow(
                primary = stringResource(R.string.sstvscreen_b93842cd),
                onPrimary = { generate { pcm -> decode(pcm, SstvCodec.SAMPLE_RATE) } },
                secondary = stringResource(R.string.sstvscreen_22dcbf4b),
                onSecondary = { openWav.launch("audio/*") },
                primaryEnabled = !busy
            )
            InfoSurface(title = stringResource(R.string.sstvscreen_41ab4b98)) {
                KeyValueRow(label = stringResource(R.string.sstvscreen_da3ac488), value = status)
                KeyValueRow(label = stringResource(R.string.sstvscreen_1965b1c8), value = stringResource(R.string.sstvscreen_4699f650))
            }

            SectionLabel(text = stringResource(R.string.sstvscreen_6ce071e8))
            MicPermissionCard(state = permission)
            LevelMeter(
                level = level,
                seconds = seconds,
                running = recording,
                targetSeconds = targetSeconds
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
                primary = if (recording) stringResource(R.string.sstvscreen_950eb5b5) else stringResource(R.string.sstvscreen_bbaf67e7, targetSeconds),
                onPrimary = {
                    if (recording) {
                        val captured = mic.stop()
                        decode(captured, MicCapture.SAMPLE_RATE)
                    } else {
                        mic.clearError()
                        if (!mic.start()) status = mic.error.value ?: AppStrings.get(R.string.sstvscreen_ddc8c3dc)
                    }
                },
                primaryEnabled = permission.granted && !busy,
                secondary = stringResource(R.string.sstvscreen_112b1678),
                onSecondary = { decodedImage = null },
                secondaryEnabled = decodedImage != null
            )

            decodedImage?.let { image ->
                SectionLabel(text = stringResource(R.string.sstvscreen_5b476d67))
                val bitmap = remember(image) {
                    Bitmap.createBitmap(
                        image.argb, image.width, image.height, Bitmap.Config.ARGB_8888
                    ).asImageBitmap()
                }
                Image(
                    bitmap = bitmap,
                    contentDescription = stringResource(R.string.sstvscreen_0aafd6bd),
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(image.width.toFloat() / image.height)
                        .padding(vertical = 8.dp)
                )
                InfoSurface(title = stringResource(R.string.sstvscreen_9a98aedf)) {
                    KeyValueRow(label = stringResource(R.string.sstvscreen_764652ac), value = image.note)
                }
                ActionButton(
                    text = stringResource(R.string.sstvscreen_3aea679e),
                    onClick = { exportPng(image) },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            CodecDisclaimer(
                extra = stringResource(R.string.sstvscreen_2604c4cb) +
                    stringResource(R.string.sstvscreen_bf351cf5)
            )
        }
    }
}

/** 内置测试图：横向红渐变、纵向绿渐变、对角线蓝渐变，便于一眼看出解码是否完整。 */
private fun builtInTestImage(width: Int, height: Int): IntArray = IntArray(width * height) { i ->
    val x = i % width
    val y = i / width
    val r = x * 255 / (width - 1)
    val g = y * 255 / (height - 1)
    val b = (x + y) * 255 / (width + height - 2)
    (0xFF shl 24) or (r shl 16) or (g shl 8) or b
}
