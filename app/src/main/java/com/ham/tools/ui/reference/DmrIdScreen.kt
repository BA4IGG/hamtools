package com.ham.tools.ui.reference

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.ham.tools.data.dmrid.DmrFailure
import com.ham.tools.data.dmrid.DmrIdParser
import com.ham.tools.data.dmrid.DmrIdRepository
import com.ham.tools.data.dmrid.DmrLookup
import com.ham.tools.ui.components.ActionButton
import com.ham.tools.ui.components.InfoSurface
import com.ham.tools.ui.components.KeyValueRow
import com.ham.tools.ui.components.NoteCard
import com.ham.tools.ui.components.SectionLabel
import com.ham.tools.ui.components.StatusBanner
import com.ham.tools.ui.components.ToolScaffold
import com.ham.tools.ui.components.ToolScrollColumn
import com.ham.tools.ui.theme.AppShapes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.res.stringResource
import com.ham.tools.R
import com.ham.tools.util.AppStrings

/**
 * DMR ID 查询：7 位 ID 与呼号双向查询，数据来自 RadioID.net 官方公共接口。
 *
 * 采用「官方直连 → 服务端代理 → 本地近期缓存」的降级顺序；
 * 失败原因区分网络不通、上游错误与未登记，不把缓存说成实时结果。
 */
@Composable
fun DmrIdScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val repository = remember(context) { DmrIdRepository(context) }
    var input by rememberSaveable { mutableStateOf("3101234") }
    var result by remember { mutableStateOf<DmrLookup?>(null) }
    var status by rememberSaveable { mutableStateOf(AppStrings.get(R.string.dmridscreen_d2470235)) }
    var loading by remember { mutableStateOf(false) }
    var history by remember { mutableStateOf(repository.cached()) }
    val scope = rememberCoroutineScope()

    val detected = remember(input) { DmrIdParser.normalizeInput(input) }

    LaunchedEffect(input) {
        result = null
        status = AppStrings.get(R.string.dmridscreen_d2470235)
    }

    fun lookup(force: Boolean = false) {
        if (loading) return
        val query = input
        loading = true
        result = null
        status = if (force) AppStrings.get(R.string.dmridscreen_4848ba35) else AppStrings.get(R.string.dmridscreen_df0f2cb4)
        scope.launch {
            val found = withContext(Dispatchers.IO) { repository.lookup(query, force) }
            if (input != query) {
                loading = false
                return@launch
            }
            result = found
            history = repository.cached()
            status = when (found) {
                is DmrLookup.Found -> if (found.fromCache) {
                    AppStrings.get(R.string.dmridscreen_f2c6017a, found.source)
                } else {
                    AppStrings.get(R.string.dmridscreen_352769c4, found.source)
                }
                is DmrLookup.NotFound -> AppStrings.get(R.string.dmridscreen_69534e7d, found.query)
                is DmrLookup.Failed -> when (found.reason) {
                    DmrFailure.INVALID_INPUT -> found.detail
                    DmrFailure.NETWORK -> AppStrings.get(R.string.dmridscreen_422fae0f, found.detail)
                    DmrFailure.UPSTREAM, DmrFailure.PARSE -> found.detail
                }
            }
            loading = false
        }
    }

    ToolScaffold(title = stringResource(R.string.dmridscreen_ef599e33), onBack = onBack, modifier = modifier) { padding ->
        ToolScrollColumn(padding) {
            SectionLabel(text = stringResource(R.string.dmridscreen_62cf3dac))
            OutlinedTextField(
                value = input,
                onValueChange = { input = it.uppercase() },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(text = stringResource(R.string.dmridscreen_1689c51b)) },
                supportingText = {
                    Text(
                        text = when (detected) {
                            null -> stringResource(R.string.dmridscreen_f808f696)
                            else -> stringResource(R.string.dmridscreen_5f045ee9, if (detected.first == com.ham.tools.data.dmrid.DmrQueryKind.ID) " DMR ID " else stringResource(R.string.dmridscreen_37f9ee5a), detected.second)
                        },
                        style = MaterialTheme.typography.labelSmall
                    )
                },
                singleLine = true,
                shape = AppShapes.small
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("3101234", "W1AW", "BA4IGG", "4606666").forEach { sample ->
                    FilledTonalButton(
                        onClick = { input = sample },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(text = sample, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            StatusBanner(text = status, warning = status.contains(stringResource(R.string.dmridscreen_ad8b972e)) ||
                status.contains(stringResource(R.string.dmridscreen_8254c302)) || status.contains(stringResource(R.string.dmridscreen_5f749971)) ||
                status.contains("404") || status.contains(stringResource(R.string.dmridscreen_7648e8c9)) || status.contains(stringResource(R.string.dmridscreen_4b400e89)))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ActionButton(
                    text = if (loading) stringResource(R.string.dmridscreen_6c728d85) else stringResource(R.string.dmridscreen_2728f8cd),
                    onClick = { lookup(false) },
                    modifier = Modifier.weight(1f),
                    enabled = !loading && detected != null,
                    tonal = false
                )
                ActionButton(
                    text = stringResource(R.string.dmridscreen_50d016c0),
                    onClick = { lookup(true) },
                    modifier = Modifier.weight(1f),
                    enabled = !loading && detected != null,
                    tonal = true
                )
            }

            (result as? DmrLookup.Found)?.let { found ->
                InfoSurface(title = found.user.callsign) {
                    KeyValueRow(label = "DMR ID", value = found.user.id)
                    KeyValueRow(label = stringResource(R.string.dmridscreen_3b321502), value = found.user.fullName)
                    KeyValueRow(label = stringResource(R.string.dmridscreen_c01a4622), value = found.user.region)
                    KeyValueRow(label = stringResource(R.string.dmridscreen_ffb1277d), value = found.user.remarks ?: "—")
                    KeyValueRow(label = stringResource(R.string.dmridscreen_478e09a6), value = found.source)
                }
                StatusBanner(
                    text = stringResource(R.string.dmridscreen_bbe59f8a),
                    warning = false
                )
            }

            SectionLabel(text = stringResource(R.string.dmridscreen_62a594ee, history.size))
            if (history.isEmpty()) {
                StatusBanner(text = stringResource(R.string.dmridscreen_0b12fd93))
            } else {
                history.take(8).forEach { user ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        TextButton(onClick = { input = user.id }) {
                            Text(text = user.id, style = MaterialTheme.typography.labelLarge)
                        }
                        TextButton(onClick = { input = user.callsign }) {
                            Text(text = user.callsign, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
                TextButton(
                    onClick = {
                        repository.clear()
                        history = emptyList()
                        status = AppStrings.get(R.string.dmridscreen_3139bfd4)
                    },
                    modifier = Modifier.padding(top = 4.dp)
                ) {
                    Text(text = stringResource(R.string.dmridscreen_92be3cb1))
                }
            }

            NoteCard(
                text = stringResource(R.string.dmridscreen_08afa325) +
                    stringResource(R.string.dmridscreen_8f54047f) +
                    stringResource(R.string.dmridscreen_a6524b52) +
                    stringResource(R.string.dmridscreen_806ae13f) +
                    stringResource(R.string.dmridscreen_18ed4c03)
            )
        }
    }
}
