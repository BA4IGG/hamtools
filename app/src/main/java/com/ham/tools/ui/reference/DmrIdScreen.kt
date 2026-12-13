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
    var status by rememberSaveable { mutableStateOf("尚未查询。输入 DMR ID 或呼号，工具会自动识别类型。") }
    var loading by remember { mutableStateOf(false) }
    var history by remember { mutableStateOf(repository.cached()) }
    val scope = rememberCoroutineScope()

    val detected = remember(input) { DmrIdParser.normalizeInput(input) }

    LaunchedEffect(input) {
        result = null
        status = "尚未查询。输入 DMR ID 或呼号，工具会自动识别类型。"
    }

    fun lookup(force: Boolean = false) {
        if (loading) return
        val query = input
        loading = true
        result = null
        status = if (force) "正在重新查询 RadioID.net…" else "正在查询 RadioID.net…"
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
                    "已显示本地缓存 · ${found.source}"
                } else {
                    "在线查询成功 · ${found.source}"
                }
                is DmrLookup.NotFound -> "官方库中未查到「${found.query}」，可能是新号尚未登记或已从名录移除"
                is DmrLookup.Failed -> when (found.reason) {
                    DmrFailure.INVALID_INPUT -> found.detail
                    DmrFailure.NETWORK -> "${found.detail}。若下方有此前查过的资料，仅为本地缓存。"
                    DmrFailure.UPSTREAM, DmrFailure.PARSE -> found.detail
                }
            }
            loading = false
        }
    }

    ToolScaffold(title = "DMR ID 查询", onBack = onBack, modifier = modifier) { padding ->
        ToolScrollColumn(padding) {
            SectionLabel(text = "输入 DMR ID 或呼号")
            OutlinedTextField(
                value = input,
                onValueChange = { input = it.uppercase() },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(text = "7 位数字 ID，或业余无线电呼号") },
                supportingText = {
                    Text(
                        text = when (detected) {
                            null -> "未识别：请输入 1–7 位数字或含字母的呼号"
                            else -> "已识别为${if (detected.first == com.ham.tools.data.dmrid.DmrQueryKind.ID) " DMR ID " else " 呼号 "}：${detected.second}"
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

            StatusBanner(text = status, warning = status.contains("未查到") ||
                status.contains("网络") || status.contains("失败") ||
                status.contains("404") || status.contains("未识别") || status.contains("请输入"))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ActionButton(
                    text = if (loading) "查询中…" else "查询",
                    onClick = { lookup(false) },
                    modifier = Modifier.weight(1f),
                    enabled = !loading && detected != null,
                    tonal = false
                )
                ActionButton(
                    text = "刷新",
                    onClick = { lookup(true) },
                    modifier = Modifier.weight(1f),
                    enabled = !loading && detected != null,
                    tonal = true
                )
            }

            (result as? DmrLookup.Found)?.let { found ->
                InfoSurface(title = found.user.callsign) {
                    KeyValueRow(label = "DMR ID", value = found.user.id)
                    KeyValueRow(label = "登记姓名", value = found.user.fullName)
                    KeyValueRow(label = "国家 / 地区", value = found.user.region)
                    KeyValueRow(label = "备注", value = found.user.remarks ?: "—")
                    KeyValueRow(label = "数据来源", value = found.source)
                }
                StatusBanner(
                    text = "这是 RadioID.net 的登记资料，不是电台的实时位置，也不代表对方当前在线。",
                    warning = false
                )
            }

            SectionLabel(text = "最近查询（本机缓存 ${history.size} 条）")
            if (history.isEmpty()) {
                StatusBanner(text = "尚无缓存。查询过的 ID / 呼号会保存在本机，离线时也能回看。")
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
                        status = "已清空本机 DMR ID 缓存"
                    },
                    modifier = Modifier.padding(top = 4.dp)
                ) {
                    Text(text = "清空缓存")
                }
            }

            NoteCard(
                text = "数据来自 RadioID.net 官方公共数据库（radioid.net/api），按需单条查询，不会批量下载或再发布名录；" +
                    "本机仅保留最近 50 条查过的映射，用于离线回看，7 天后视为可能过期。" +
                    "优先直连官方接口，失败时尝试自部署服务端代理，两者都不可用才回退本地缓存并如实标注。" +
                    "登记资料可能缺失、滞后或已被注销，不能作为竞赛计分或身份核验依据；" +
                    "以 RadioID.net 官方最新记录为准。"
            )
        }
    }
}
