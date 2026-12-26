package com.ham.tools.ui.network

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ham.tools.data.reference.CallsignLookup
import com.ham.tools.data.remote.HamDataClient
import com.ham.tools.data.remote.OnlineCallsign
import com.ham.tools.ui.components.ActionButton
import com.ham.tools.ui.components.InfoSurface
import com.ham.tools.ui.components.KeyValueRow
import com.ham.tools.ui.components.NoteCard
import com.ham.tools.ui.components.SectionLabel
import com.ham.tools.ui.components.StatusBanner
import com.ham.tools.ui.components.ToolScaffold
import com.ham.tools.ui.components.ToolScrollColumn
import com.ham.tools.ui.theme.AppShapes
import com.ham.tools.util.Format
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.res.stringResource
import com.ham.tools.R
import com.ham.tools.util.AppStrings

/**
 * 呼号查询：离线前缀表解析 + HamDB 在线执照资料。
 *
 * 「归属信息」「后缀与中国分区」始终来自内置离线前缀表，断网也能用；
 * 在线查询是可选增强，成功才额外展示执照登记资料，失败如实标注，
 * 不会把离线结果伪装成在线数据。
 */
@Composable
fun CallsignLookupScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    var input by rememberSaveable { mutableStateOf("BA4IGG") }
    val profile = remember(input) { CallsignLookup.parse(input) }

    var online by remember { mutableStateOf<OnlineCallsign?>(null) }
    var onlineStatus by rememberSaveable { mutableStateOf(AppStrings.get(R.string.callsignlookupscreen_9a3dc733)) }
    var onlineLoading by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val client = remember { HamDataClient() }

    // 输入变化时清掉上一次的在线结果，避免把旧呼号的资料显示在新呼号下面
    LaunchedEffect(input) {
        online = null
        onlineStatus = AppStrings.get(R.string.callsignlookupscreen_9a3dc733)
    }

    fun lookupOnline() {
        if (onlineLoading) return
        val requested = input
        onlineLoading = true
        online = null
        onlineStatus = AppStrings.get(R.string.callsignlookupscreen_72bcd9be)
        scope.launch {
            val result = withContext(Dispatchers.IO) { client.fetchCallsign(requested) }
            // 查询期间用户改了呼号，就丢弃这次结果
            if (input != requested) {
                onlineLoading = false
                return@launch
            }
            online = result
            onlineStatus = if (result != null) {
                AppStrings.get(R.string.callsignlookupscreen_352769c4, result.source)
            } else {
                AppStrings.get(R.string.callsignlookupscreen_6ec3d828)
            }
            onlineLoading = false
        }
    }

    ToolScaffold(title = stringResource(R.string.callsignlookupscreen_be3eda7d), onBack = onBack, modifier = modifier) { padding ->
        ToolScrollColumn(padding) {
            SectionLabel(text = stringResource(R.string.callsignlookupscreen_8e7377d8))
            OutlinedTextField(
                value = input,
                onValueChange = { input = it.uppercase() },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(text = stringResource(R.string.callsignlookupscreen_8fa45b6a)) },
                singleLine = true,
                shape = AppShapes.small
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("BA4IGG", "W1AW", "JA1ABC", "G3ABC").forEach { sample ->
                    FilledTonalButton(
                        onClick = { input = sample },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(text = sample, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            if (!profile.isValid) {
                StatusBanner(text = stringResource(R.string.callsignlookupscreen_cb4ce287), warning = true)
            }

            SectionLabel(text = stringResource(R.string.callsignlookupscreen_e412fdc8))
            StatusBanner(
                text = onlineStatus,
                warning = onlineStatus.contains(stringResource(R.string.callsignlookupscreen_781ff572))
            )
            ActionButton(
                text = if (onlineLoading) stringResource(R.string.callsignlookupscreen_6c728d85) else stringResource(R.string.callsignlookupscreen_8e5b91b3),
                onClick = { lookupOnline() },
                modifier = Modifier.fillMaxWidth(),
                enabled = !onlineLoading,
                tonal = true
            )
            online?.let { info ->
                InfoSurface(title = info.callsign) {
                    KeyValueRow(label = stringResource(R.string.callsignlookupscreen_2ae7c3e1), value = info.name ?: "—")
                    KeyValueRow(label = stringResource(R.string.callsignlookupscreen_bc23c029), value = info.country ?: "—")
                    KeyValueRow(label = stringResource(R.string.callsignlookupscreen_2a7e82b7), value = info.grid ?: "—")
                    KeyValueRow(label = stringResource(R.string.callsignlookupscreen_c8ca8d1b), value = info.licenseClass ?: "—")
                    KeyValueRow(label = stringResource(R.string.callsignlookupscreen_478e09a6), value = info.source)
                }
                StatusBanner(text = stringResource(R.string.callsignlookupscreen_2c667760))
            }

            SectionLabel(text = stringResource(R.string.callsignlookupscreen_2cf2bf71))
            InfoSurface(title = profile.normalized.ifEmpty { "—" }) {
                KeyValueRow(label = stringResource(R.string.callsignlookupscreen_47ac70f6), value = profile.entity)
                KeyValueRow(label = stringResource(R.string.callsignlookupscreen_6a1df39f), value = profile.entityEn)
                KeyValueRow(label = stringResource(R.string.callsignlookupscreen_4cdde700), value = profile.continent)
                KeyValueRow(label = stringResource(R.string.callsignlookupscreen_316d8c49), value = profile.cqZone?.toString() ?: Format.PLACEHOLDER)
                KeyValueRow(label = stringResource(R.string.callsignlookupscreen_b3f95d97), value = profile.ituZone?.toString() ?: Format.PLACEHOLDER)
            }

            SectionLabel(text = stringResource(R.string.callsignlookupscreen_736771da))
            InfoSurface {
                KeyValueRow(label = stringResource(R.string.callsignlookupscreen_5f42aba3), value = profile.suffix ?: stringResource(R.string.callsignlookupscreen_27055417))
                KeyValueRow(label = stringResource(R.string.callsignlookupscreen_0254e0e5), value = profile.suffixMeaning ?: "—")
                KeyValueRow(label = stringResource(R.string.callsignlookupscreen_7bca9515), value = profile.chinaRegion ?: stringResource(R.string.callsignlookupscreen_b1ce87a8))
                KeyValueRow(label = stringResource(R.string.callsignlookupscreen_ffb1277d), value = profile.prefixNote ?: "—")
            }

            NoteCard(
                text = stringResource(R.string.callsignlookupscreen_36c6f807)
            )
        }
    }
}
