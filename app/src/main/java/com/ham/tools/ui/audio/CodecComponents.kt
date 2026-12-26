package com.ham.tools.ui.audio

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.ham.tools.data.audio.MicCapture
import com.ham.tools.ui.components.ActionButton
import com.ham.tools.ui.components.InfoSurface
import com.ham.tools.ui.components.KeyValueRow
import com.ham.tools.ui.components.NoteCard
import androidx.compose.ui.res.stringResource
import com.ham.tools.util.AppStrings
import com.ham.tools.R

/** 麦克风权限的当前状态与两个动作。 */
data class MicPermissionState(
    val granted: Boolean,
    val request: () -> Unit,
    val openSettings: () -> Unit
)

/**
 * 运行时麦克风权限：不自动弹窗，用户点「申请权限」后先展示用途说明，
 * 确认后才调用系统权限对话框；被拒绝也不影响编码、播放、本机自测和导入 WAV。
 */
@Composable
fun rememberMicPermission(): MicPermissionState {
    val context = LocalContext.current
    var granted by rememberSaveable { mutableStateOf(MicCapture.isGranted(context)) }
    var showRationale by rememberSaveable { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { ok ->
        granted = ok
    }

    if (showRationale) {
        AlertDialog(
            onDismissRequest = { showRationale = false },
            title = { Text(text = stringResource(R.string.codeccomponents_94f3e0b0)) },
            text = {
                Text(
                    text = stringResource(R.string.codeccomponents_bc115f08) +
                        stringResource(R.string.codeccomponents_1205137a) +
                        stringResource(R.string.codeccomponents_6cf2961e)
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showRationale = false
                    launcher.launch(Manifest.permission.RECORD_AUDIO)
                }) { Text(text = stringResource(R.string.codeccomponents_b8dad9b0)) }
            },
            dismissButton = {
                TextButton(onClick = { showRationale = false }) { Text(text = stringResource(R.string.codeccomponents_9170f74d)) }
            }
        )
    }

    val openSettings: () -> Unit = {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:${context.packageName}")
        )
        runCatching { context.startActivity(intent) }
    }
    return MicPermissionState(
        granted = granted,
        request = { showRationale = true },
        openSettings = openSettings
    )
}

@Composable
fun MicPermissionCard(state: MicPermissionState, modifier: Modifier = Modifier) {
    InfoSurface(title = stringResource(R.string.codeccomponents_105cbf52), modifier = modifier) {
        KeyValueRow(
            label = stringResource(R.string.codeccomponents_a23bf35e),
            value = if (state.granted) stringResource(R.string.codeccomponents_16b540e4) else stringResource(R.string.codeccomponents_e474fb77)
        )
        Text(
            text = stringResource(R.string.codeccomponents_af30a7ae) +
                stringResource(R.string.codeccomponents_4c684287),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp, bottom = 10.dp)
        )
        if (!state.granted) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = state.request, modifier = Modifier.weight(1f)) {
                    Text(text = stringResource(R.string.codeccomponents_02a5a520))
                }
                OutlinedButton(onClick = state.openSettings, modifier = Modifier.weight(1f)) {
                    Text(text = stringResource(R.string.codeccomponents_1c80587b))
                }
            }
        }
    }
}

/** 实时电平与采集时长。电平只是相对值，不显示为 dB，避免伪装成校准过的仪表。 */
@Composable
fun LevelMeter(level: Float, seconds: Double, running: Boolean, targetSeconds: Int) {
    val scaled = (level * 4f).coerceIn(0f, 1f)
    InfoSurface(title = if (running) stringResource(R.string.codeccomponents_1297a2bb) else stringResource(R.string.codeccomponents_2ad18880)) {
        KeyValueRow(label = stringResource(R.string.codeccomponents_a2d26c11), value = if (running) "${(scaled * 100).toInt()}%" else "—")
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp)
                .height(10.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(scaled)
                    .fillMaxHeight()
                    .background(MaterialTheme.colorScheme.primary)
            )
        }
        KeyValueRow(
            label = stringResource(R.string.codeccomponents_f4bf16b4),
            value = stringResource(R.string.codeccomponents_1b4497da).format(seconds, targetSeconds)
        )
    }
}

/** 两个编解码工具共用的合规与能力边界说明。 */
@Composable
fun CodecDisclaimer(extra: String) {
    NoteCard(
        text = stringResource(R.string.codeccomponents_59e66c7d) +
            stringResource(R.string.codeccomponents_8f764d18) +
            stringResource(R.string.codeccomponents_222bce8b) + extra
    )
}

/** 统一把字节写到用户通过系统文件选择器选中的位置。 */
fun writeBytesToUri(context: Context, uri: Uri, bytes: ByteArray): Boolean = runCatching {
    context.contentResolver.openOutputStream(uri)?.use { stream ->
        stream.write(bytes)
        stream.flush()
    } ?: error(AppStrings.get(R.string.codeccomponents_a63d0df2))
    true
}.getOrElse { false }

/** 供界面拼按钮文字用，避免各处重复写毫秒换算。 */
fun formatSeconds(seconds: Double): String = "%.1f s".format(seconds)

/** 统一的操作按钮，保持两个工具页的视觉一致。 */
@Composable
fun CodecActionRow(
    primary: String,
    onPrimary: () -> Unit,
    secondary: String,
    onSecondary: () -> Unit,
    primaryEnabled: Boolean = true,
    secondaryEnabled: Boolean = true
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        ActionButton(
            text = primary,
            onClick = onPrimary,
            modifier = Modifier.weight(1f),
            enabled = primaryEnabled
        )
        ActionButton(
            text = secondary,
            onClick = onSecondary,
            modifier = Modifier.weight(1f),
            enabled = secondaryEnabled,
            tonal = true
        )
    }
}
