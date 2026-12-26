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
import androidx.compose.ui.res.stringResource
import com.ham.tools.R
import com.ham.tools.util.AppStrings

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
            viewModel.showMessage(AppStrings.get(R.string.logbookscreen_b481db9c, state.data.liveCount))
        }.onFailure {
            viewModel.showMessage(AppStrings.get(R.string.logbookscreen_6fcd67d7, it.message ?: AppStrings.get(R.string.logbookscreen_08709bcf)))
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
            viewModel.showMessage(AppStrings.get(R.string.logbookscreen_cd8dffe1, state.data.liveCount))
        }.onFailure {
            viewModel.showMessage(AppStrings.get(R.string.logbookscreen_6fcd67d7, it.message ?: AppStrings.get(R.string.logbookscreen_08709bcf)))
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
            .onFailure { viewModel.showMessage(AppStrings.get(R.string.logbookscreen_72e71862, it.message ?: AppStrings.get(R.string.logbookscreen_2d4debca))) }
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
            .onFailure { viewModel.showMessage(AppStrings.get(R.string.logbookscreen_72e71862, it.message ?: AppStrings.get(R.string.logbookscreen_2d4debca))) }
    }

    val title = when (page) {
        LogbookPage.List -> stringResource(R.string.logbookscreen_2b63edba)
        LogbookPage.Editor -> if (editing?.call.isNullOrBlank()) stringResource(R.string.logbookscreen_7286dee6) else stringResource(R.string.logbookscreen_ac8ebeed)
        LogbookPage.Detail -> stringResource(R.string.logbookscreen_28837374)
        LogbookPage.Stats -> stringResource(R.string.logbookscreen_1306d5a3)
        LogbookPage.Data -> stringResource(R.string.logbookscreen_6c2fda32)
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
                    text = stringResource(R.string.logbookscreen_ba21fc91),
                    onClick = onAdd,
                    modifier = Modifier.weight(1f)
                )
                ActionButton(
                    text = stringResource(R.string.logbookscreen_49549922),
                    onClick = onStats,
                    tonal = true,
                    modifier = Modifier.weight(1f)
                )
                ActionButton(
                    text = stringResource(R.string.logbookscreen_f9be741b),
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
                    stringResource(R.string.logbookscreen_7258fe63, filtered.size)
                } else {
                    stringResource(R.string.logbookscreen_9dd5fa04, filtered.size, stats.total)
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

        InfoSurface(title = stringResource(R.string.logbookscreen_11b93999)) {
            KeyValueRow(stringResource(R.string.logbookscreen_1004ec96), record.bandLabel)
            if (record.freqMhz.isNotBlank()) KeyValueRow(stringResource(R.string.logbookscreen_1965b1c8), "${record.freqMhz} MHz")
            KeyValueRow(stringResource(R.string.logbookscreen_6fee5876), record.mode)
            KeyValueRow("RST", "${record.rstSent} / ${record.rstRcvd}")
            if (record.myCall.isNotBlank()) KeyValueRow(stringResource(R.string.logbookscreen_0b65571c), record.myCall)
            if (record.myGrid.isNotBlank()) KeyValueRow(stringResource(R.string.logbookscreen_dcd45893), record.myGrid)
            if (record.theirGrid.isNotBlank()) KeyValueRow(stringResource(R.string.logbookscreen_59d2b53b), record.theirGrid)
            if (record.qth.isNotBlank()) KeyValueRow("QTH", record.qth)
            if (record.name.isNotBlank()) KeyValueRow(stringResource(R.string.logbookscreen_e589354f), record.name)
            if (record.txPower.isNotBlank()) KeyValueRow(stringResource(R.string.logbookscreen_77c328d9), record.txPower)
            if (record.rig.isNotBlank()) KeyValueRow(stringResource(R.string.logbookscreen_e824b247), record.rig)
            if (record.antenna.isNotBlank()) KeyValueRow(stringResource(R.string.logbookscreen_636dc887), record.antenna)
        }

        if (record.comment.isNotBlank()) {
            InfoSurface(title = stringResource(R.string.logbookscreen_ffb1277d)) {
                Text(text = record.comment, style = MaterialTheme.typography.bodyMedium)
            }
        }

        SectionLabel(text = stringResource(R.string.logbookscreen_5dd9792b))
        FlagSelector(selected = record.qslSent, onSelect = onQslSent)
        SectionLabel(text = stringResource(R.string.logbookscreen_5fb11021))
        FlagSelector(selected = record.qslRcvd, onSelect = onQslRcvd)

        if (record.qslExchangeId != null) {
            StatusBanner(text = stringResource(R.string.logbookscreen_902f16c4, record.qslExchangeId))
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ActionButton(
                text = stringResource(R.string.logbookscreen_24fdd399),
                onClick = onOpenQsl,
                modifier = Modifier.weight(1.2f)
            )
            ActionButton(
                text = stringResource(R.string.logbookscreen_c77fe120),
                onClick = onEdit,
                tonal = true,
                modifier = Modifier.weight(1f)
            )
        }
        ActionButton(
            text = stringResource(R.string.logbookscreen_577f14a9),
            onClick = { confirmDelete = true },
            tonal = true,
            modifier = Modifier.fillMaxWidth()
        )
        Text(
            text = stringResource(R.string.logbookscreen_d569f0ad),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(text = stringResource(R.string.logbookscreen_5df6041e)) },
            text = { Text(text = stringResource(R.string.logbookscreen_b2aacc67, record.call, record.qsoDate, record.timeOn)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    onDelete()
                }) { Text(text = stringResource(R.string.logbookscreen_0a62047b)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text(text = stringResource(R.string.logbookscreen_a206a893)) }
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
        SectionLabel(text = stringResource(R.string.logbookscreen_c7a27183))
        InfoSurface(title = if (state.sync.signedIn) stringResource(R.string.logbookscreen_9457f9a2) else stringResource(R.string.logbookscreen_b2aff0d6)) {
            Text(text = state.sync.detail, style = MaterialTheme.typography.bodySmall)
            Text(
                text = stringResource(R.string.logbookscreen_19d38489),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (state.sync.signedIn) {
                TextButton(onClick = onSync, enabled = state.sync.phase != LogbookSyncPhase.SYNCING) {
                    Text(text = stringResource(R.string.logbookscreen_35634698))
                }
            }
        }

        SectionLabel(text = stringResource(R.string.logbookscreen_24cc7e31))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ActionButton(text = stringResource(R.string.logbookscreen_4d15f5dc), onClick = onExportAdif, modifier = Modifier.weight(1f))
            ActionButton(text = stringResource(R.string.logbookscreen_d14702cb), onClick = onExportCsv, tonal = true, modifier = Modifier.weight(1f))
        }
        Text(
            text = stringResource(R.string.logbookscreen_069760b5),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        SectionLabel(text = stringResource(R.string.logbookscreen_dff733bd))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ActionButton(text = stringResource(R.string.logbookscreen_55d18691), onClick = onImportAdif, tonal = true, modifier = Modifier.weight(1f))
            ActionButton(text = stringResource(R.string.logbookscreen_f30fa749), onClick = onImportCsv, tonal = true, modifier = Modifier.weight(1f))
        }
        Text(
            text = stringResource(R.string.logbookscreen_b3ed1db8),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        SectionLabel(text = stringResource(R.string.logbookscreen_fcdd1795, deleted.size))
        if (deleted.isEmpty()) {
            Text(
                text = stringResource(R.string.logbookscreen_1a93a0cd),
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
                            Text(text = stringResource(R.string.logbookscreen_4a8c958c))
                        }
                    }
                }
            }
        }

        SectionLabel(text = stringResource(R.string.logbookscreen_448563c5))
        ActionButton(
            text = stringResource(R.string.logbookscreen_f93f10b9),
            onClick = { confirmClear = true },
            tonal = true,
            modifier = Modifier.fillMaxWidth()
        )
        Text(
            text = stringResource(R.string.logbookscreen_5a036a31),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.error
        )
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text(text = stringResource(R.string.logbookscreen_e6df0477)) },
            text = { Text(text = stringResource(R.string.logbookscreen_0980906c, state.data.liveCount)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmClear = false
                    onClear()
                }) { Text(text = stringResource(R.string.logbookscreen_448563c5)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text(text = stringResource(R.string.logbookscreen_a206a893)) }
            }
        )
    }
}
