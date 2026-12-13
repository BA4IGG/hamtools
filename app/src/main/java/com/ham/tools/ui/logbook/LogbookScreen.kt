package com.ham.tools.ui.logbook

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ham.tools.data.logbook.LogbookTime
import com.ham.tools.data.logbook.QsoRecord
import com.ham.tools.data.logbook.QslFlag
import com.ham.tools.data.remote.UserSession
import com.ham.tools.ui.components.ActionButton
import com.ham.tools.ui.components.InfoSurface
import com.ham.tools.ui.components.KeyValueRow
import com.ham.tools.ui.components.SectionLabel
import com.ham.tools.ui.components.StatusBanner
import com.ham.tools.ui.components.ToolScaffold
import java.nio.charset.StandardCharsets

/**
 * 通联日志的子页面。
 *
 * [depth] 用于切换动画判定方向：从低层进到高层视为「前进」（新页从右滑入），
 * 退回低层视为「返回」（新页从左滑入）。列表是根，其余都是它的二级页。
 */
private enum class LogbookPage(val depth: Int) {
    List(0),
    Editor(1),
    Detail(1),
    Stats(1),
    Data(1)
}

/** 页面切换的弹簧手感，与全局 Expressive 动效一致。 */
private val pageSlideSpring = spring<IntOffset>(dampingRatio = 0.82f, stiffness = 340f)

/**
 * 通联日志（Logbook）。
 *
 * 本地文件是唯一工作副本：不登录也能新增、检索、统计、导入导出；
 * 登录后自动同步，服务端未部署/断网时只在顶部如实标注，不阻塞任何操作。
 */
@Composable
fun LogbookScreen(
    onBack: () -> Unit,
    session: UserSession?,
    onOpenQsl: (QsoRecord) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LogbookViewModel = viewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(session?.token) { viewModel.bindSession(session?.token) }
    LaunchedEffect(state.message) {
        val message = state.message ?: return@LaunchedEffect
        snackbar.showSnackbar(message)
        viewModel.consumeMessage()
    }

    var page by rememberSaveable { mutableStateOf(LogbookPage.List) }
    var editing by remember { mutableStateOf<QsoRecord?>(null) }
    var detailId by rememberSaveable { mutableStateOf<String?>(null) }

    val goBack: () -> Unit = {
        when (page) {
            LogbookPage.List -> onBack()
            else -> {
                page = LogbookPage.List
                editing = null
                detailId = null
            }
        }
    }
    BackHandler(enabled = page != LogbookPage.List) { goBack() }

    val saveAdif = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val text = viewModel.exportAdif()
        runCatching {
            context.contentResolver.openOutputStream(uri)?.use {
                it.write(text.toByteArray(StandardCharsets.UTF_8))
            }
        }.onSuccess {
            viewModel.showMessage("已导出 ADIF：${state.data.liveCount} 条记录")
        }.onFailure {
            viewModel.showMessage("导出失败：${it.message ?: "无法写入所选文件"}")
        }
    }

    val saveCsv = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val text = viewModel.exportCsv()
        runCatching {
            context.contentResolver.openOutputStream(uri)?.use {
                it.write(text.toByteArray(StandardCharsets.UTF_8))
            }
        }.onSuccess {
            viewModel.showMessage("已导出 CSV：${state.data.liveCount} 条记录")
        }.onFailure {
            viewModel.showMessage("导出失败：${it.message ?: "无法写入所选文件"}")
        }
    }

    val openAdif = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.openInputStream(uri)?.bufferedReader(StandardCharsets.UTF_8)?.use {
                it.readText()
            }.orEmpty()
        }.onSuccess { viewModel.importText(it, adif = true) }
            .onFailure { viewModel.showMessage("读取失败：${it.message ?: "无法打开所选文件"}") }
    }

    val openCsv = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.openInputStream(uri)?.bufferedReader(StandardCharsets.UTF_8)?.use {
                it.readText()
            }.orEmpty()
        }.onSuccess { viewModel.importText(it, adif = false) }
            .onFailure { viewModel.showMessage("读取失败：${it.message ?: "无法打开所选文件"}") }
    }

    val title = when (page) {
        LogbookPage.List -> "通联日志"
        LogbookPage.Editor -> if (editing?.call.isNullOrBlank()) "新增通联" else "编辑通联"
        LogbookPage.Detail -> "通联详情"
        LogbookPage.Stats -> "日志统计"
        LogbookPage.Data -> "导入与备份"
    }

    ToolScaffold(title = title, onBack = goBack, modifier = modifier) { padding ->
        Box(modifier = Modifier.fillMaxSize()) {
            AnimatedContent(
                targetState = page,
                transitionSpec = {
                    // 层级升高=前进（新页从右进、旧页往左退）；降低=返回（反向）
                    if (targetState.depth >= initialState.depth) {
                        (fadeIn(tween(180)) + slideInHorizontally(pageSlideSpring) { it / 12 })
                            .togetherWith(
                                fadeOut(tween(140)) + slideOutHorizontally(pageSlideSpring) { -it / 14 }
                            )
                    } else {
                        (fadeIn(tween(180)) + slideInHorizontally(pageSlideSpring) { -it / 12 })
                            .togetherWith(
                                fadeOut(tween(140)) + slideOutHorizontally(pageSlideSpring) { it / 14 }
                            )
                    }
                },
                label = "logbookPageSwitch"
            ) { targetPage ->
                when (targetPage) {
                    LogbookPage.List -> LogbookList(
                    state = state,
                    contentPadding = padding,
                    onAdd = {
                        editing = viewModel.draft()
                        page = LogbookPage.Editor
                    },
                    onStats = { page = LogbookPage.Stats },
                    onData = { page = LogbookPage.Data },
                    onOpen = { record ->
                        detailId = record.id
                        page = LogbookPage.Detail
                    },
                    onSync = viewModel::syncNow,
                    onImport = {
                        page = LogbookPage.Data
                    },
                    onQuery = viewModel::setQuery,
                    onBand = viewModel::setBandFilter,
                    onMode = viewModel::setModeFilter,
                    onYear = viewModel::setYearFilter
                )

                LogbookPage.Editor -> LogbookEditor(
                    initial = editing ?: viewModel.draft(),
                    contentPadding = padding,
                    onSave = { record ->
                        if (viewModel.save(record)) {
                            page = LogbookPage.List
                            editing = null
                        }
                    },
                    onCancel = {
                        page = LogbookPage.List
                        editing = null
                    }
                )

                LogbookPage.Detail -> {
                    val record = state.data.records.firstOrNull { it.id == detailId }
                    if (record == null) {
                        LaunchedEffect(Unit) { page = LogbookPage.List }
                    } else {
                        LogbookDetail(
                            record = record,
                            contentPadding = padding,
                            onEdit = {
                                editing = record
                                page = LogbookPage.Editor
                            },
                            onDelete = {
                                viewModel.delete(record.id)
                                page = LogbookPage.List
                                detailId = null
                            },
                            onOpenQsl = { onOpenQsl(record) },
                            onQslSent = { viewModel.updateQsl(record.id, sent = it) },
                            onQslRcvd = { viewModel.updateQsl(record.id, rcvd = it) }
                        )
                    }
                }

                LogbookPage.Stats -> LogbookStatsView(
                    stats = state.stats,
                    contentPadding = padding
                )

                LogbookPage.Data -> LogbookDataPage(
                    state = state,
                    contentPadding = padding,
                    onSync = viewModel::syncNow,
                    onExportAdif = {
                        saveAdif.launch("HAM-Tools-Logbook-${LogbookTime.utcDate()}.adi")
                    },
                    onExportCsv = {
                        saveCsv.launch("HAM-Tools-Logbook-${LogbookTime.utcDate()}.csv")
                    },
                    onImportAdif = { openAdif.launch(arrayOf("text/plain", "application/octet-stream", "*/*")) },
                    onImportCsv = { openCsv.launch(arrayOf("text/csv", "text/comma-separated-values", "text/plain", "*/*")) },
                    onRestore = viewModel::restore,
                    onClear = viewModel::clearAll
                )
                }
            }

            SnackbarHost(
                hostState = snackbar,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(16.dp)
            )
        }
    }
}

@Composable
private fun LogbookList(
    state: LogbookUiState,
    contentPadding: PaddingValues,
    onAdd: () -> Unit,
    onStats: () -> Unit,
    onData: () -> Unit,
    onOpen: (QsoRecord) -> Unit,
    onSync: () -> Unit,
    onImport: () -> Unit,
    onQuery: (String) -> Unit,
    onBand: (String?) -> Unit,
    onMode: (String?) -> Unit,
    onYear: (String?) -> Unit
) {
    val stats = remember(state.data) { state.stats }
    val filtered = remember(state.data, state.query, state.bandFilter, state.modeFilter, state.yearFilter) {
        state.filtered()
    }
    val bands = remember(stats) { stats.byBand.map { it.key } }
    val modes = remember(stats) { stats.byMode.map { it.key } }
    val years = remember(stats) { stats.byYear.map { it.key } }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "overview") {
            LogbookOverviewCard(stats = stats, sync = state.sync, onSync = onSync)
        }
        item(key = "filter") {
            LogbookFilterBar(
                query = state.query,
                band = state.bandFilter,
                mode = state.modeFilter,
                year = state.yearFilter,
                bands = bands,
                modes = modes,
                years = years,
                onQuery = onQuery,
                onBand = onBand,
                onMode = onMode,
                onYear = onYear
            )
        }
        item(key = "actions") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ActionButton(
                    text = "新增",
                    onClick = onAdd,
                    modifier = Modifier.weight(1f)
                )
                ActionButton(
                    text = "统计",
                    onClick = onStats,
                    tonal = true,
                    modifier = Modifier.weight(1f)
                )
                ActionButton(
                    text = "导入导出",
                    onClick = onData,
                    tonal = true,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (filtered.isEmpty()) {
            item(key = "empty") {
                LogbookEmptyState(onAdd = onAdd, onImport = onImport)
            }
        } else {
            items(filtered, key = { it.id }) { record ->
                QsoCard(record = record, onClick = { onOpen(record) })
            }
        }

        item(key = "footer_gap") {
            Text(
                text = if (state.query.isBlank() && state.bandFilter == null &&
                    state.modeFilter == null && state.yearFilter == null
                ) {
                    "共 ${filtered.size} 条，最近的在最上面。所有时间均为 UTC。"
                } else {
                    "筛选结果 ${filtered.size} 条 / 全部 ${stats.total} 条。"
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 8.dp)
            )
        }
    }
}

@Composable
private fun LogbookDetail(
    record: QsoRecord,
    contentPadding: PaddingValues,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onOpenQsl: () -> Unit,
    onQslSent: (QslFlag) -> Unit,
    onQslRcvd: (QslFlag) -> Unit
) {
    var confirmDelete by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = record.call,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.SemiBold,
            fontFamily = FontFamily.Monospace,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = "${record.qsoDate}  ${record.timeOn}Z" +
                (record.timeOff.takeIf { it.isNotBlank() }?.let { " – ${it}Z" } ?: ""),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        InfoSurface(title = "通联信息") {
            KeyValueRow("波段", record.bandLabel)
            if (record.freqMhz.isNotBlank()) KeyValueRow("频率", "${record.freqMhz} MHz")
            KeyValueRow("模式", record.mode)
            KeyValueRow("RST", "${record.rstSent} / ${record.rstRcvd}")
            if (record.myCall.isNotBlank()) KeyValueRow("我的呼号", record.myCall)
            if (record.myGrid.isNotBlank()) KeyValueRow("我的网格", record.myGrid)
            if (record.theirGrid.isNotBlank()) KeyValueRow("对方网格", record.theirGrid)
            if (record.qth.isNotBlank()) KeyValueRow("QTH", record.qth)
            if (record.name.isNotBlank()) KeyValueRow("姓名", record.name)
            if (record.txPower.isNotBlank()) KeyValueRow("功率", record.txPower)
            if (record.rig.isNotBlank()) KeyValueRow("设备", record.rig)
            if (record.antenna.isNotBlank()) KeyValueRow("天线", record.antenna)
        }

        if (record.comment.isNotBlank()) {
            InfoSurface(title = "备注") {
                Text(text = record.comment, style = MaterialTheme.typography.bodyMedium)
            }
        }

        SectionLabel(text = "QSL 发送")
        FlagSelector(selected = record.qslSent, onSelect = onQslSent)
        SectionLabel(text = "QSL 接收")
        FlagSelector(selected = record.qslRcvd, onSelect = onQslRcvd)

        if (record.qslExchangeId != null) {
            StatusBanner(text = "已关联 QSL 交换 #${record.qslExchangeId}，状态可在 QSL 板块查看。")
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ActionButton(
                text = "发起 QSL",
                onClick = onOpenQsl,
                modifier = Modifier.weight(1.2f)
            )
            ActionButton(
                text = "编辑",
                onClick = onEdit,
                tonal = true,
                modifier = Modifier.weight(1f)
            )
        }
        ActionButton(
            text = "删除这条记录",
            onClick = { confirmDelete = true },
            tonal = true,
            modifier = Modifier.fillMaxWidth()
        )
        Text(
            text = "删除只打墓碑，登录账号时同步到云端；可在「导入与备份」里恢复。",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(text = "删除这条通联记录？") },
            text = { Text(text = "${record.call} ${record.qsoDate} ${record.timeOn}Z\n删除后可在「导入与备份」的回收站里恢复。") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    onDelete()
                }) { Text(text = "删除") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text(text = "取消") }
            }
        )
    }
}

@Composable
private fun FlagSelector(selected: QslFlag, onSelect: (QslFlag) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        QslFlag.entries.forEach { flag ->
            androidx.compose.material3.FilterChip(
                selected = selected == flag,
                onClick = { onSelect(flag) },
                label = {
                    Text(text = flag.label, style = MaterialTheme.typography.labelSmall)
                }
            )
        }
    }
}

@Composable
private fun LogbookDataPage(
    state: LogbookUiState,
    contentPadding: PaddingValues,
    onSync: () -> Unit,
    onExportAdif: () -> Unit,
    onExportCsv: () -> Unit,
    onImportAdif: () -> Unit,
    onImportCsv: () -> Unit,
    onRestore: (String) -> Unit,
    onClear: () -> Unit
) {
    var confirmClear by remember { mutableStateOf(false) }
    val deleted = remember(state.data) { state.data.records.filter { it.deleted } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SectionLabel(text = "云同步")
        InfoSurface(title = if (state.sync.signedIn) "账号同步" else "未登录") {
            Text(text = state.sync.detail, style = MaterialTheme.typography.bodySmall)
            Text(
                text = "本机日志始终是工作副本；服务端不可用时不会阻塞新增、检索与导出。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (state.sync.signedIn) {
                TextButton(onClick = onSync, enabled = state.sync.phase != LogbookSyncPhase.SYNCING) {
                    Text(text = "立即同步")
                }
            }
        }

        SectionLabel(text = "导出")
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ActionButton(text = "导出 ADIF", onClick = onExportAdif, modifier = Modifier.weight(1f))
            ActionButton(text = "导出 CSV", onClick = onExportCsv, tonal = true, modifier = Modifier.weight(1f))
        }
        Text(
            text = "ADIF 可与 N1MM、Log4OM、QRZ 等日志软件互导；CSV 便于 Excel 查看。导出不含已删除记录。",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        SectionLabel(text = "导入")
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ActionButton(text = "导入 ADIF", onClick = onImportAdif, tonal = true, modifier = Modifier.weight(1f))
            ActionButton(text = "导入 CSV", onClick = onImportCsv, tonal = true, modifier = Modifier.weight(1f))
        }
        Text(
            text = "同一条记录（呼号 + 日期 + 时间 + 波段 + 模式）重复导入会覆盖而不是新增；没有 id 的 ADIF 会推导稳定 id。",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        SectionLabel(text = "回收站（${deleted.size}）")
        if (deleted.isEmpty()) {
            Text(
                text = "没有已删除的记录。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            deleted.take(30).forEach { record ->
                InfoSurface {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = record.call,
                                style = MaterialTheme.typography.titleSmall,
                                fontFamily = FontFamily.Monospace
                            )
                            Text(
                                text = "${record.qsoDate} ${record.timeOn}Z · ${record.bandLabel} ${record.mode}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(onClick = { onRestore(record.id) }) {
                            Text(text = "恢复")
                        }
                    }
                }
            }
        }

        SectionLabel(text = "清空")
        ActionButton(
            text = "清空本机日志（可选同时清云端）",
            onClick = { confirmClear = true },
            tonal = true,
            modifier = Modifier.fillMaxWidth()
        )
        Text(
            text = "清空不可撤销，建议先导出 ADIF 备份。",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.error
        )
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text(text = "清空全部日志？") },
            text = { Text(text = "本机 ${state.data.liveCount} 条记录将被删除；登录状态下也会尝试清空云端。此操作不可撤销。") },
            confirmButton = {
                TextButton(onClick = {
                    confirmClear = false
                    onClear()
                }) { Text(text = "清空") }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text(text = "取消") }
            }
        )
    }
}
