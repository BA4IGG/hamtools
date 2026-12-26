package com.ham.tools.ui.qsl

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.ham.tools.data.logbook.Bands
import com.ham.tools.data.logbook.QsoRecord
import com.ham.tools.data.qsl.QslContact
import com.ham.tools.data.qsl.QslDirection
import com.ham.tools.data.qsl.QslExchange
import com.ham.tools.data.qsl.QslExchangeDraft
import com.ham.tools.data.qsl.QslMode
import com.ham.tools.data.qsl.QslResult
import com.ham.tools.data.qsl.QslStateMachine
import com.ham.tools.data.qsl.QslStatus
import com.ham.tools.ui.theme.AppShapes
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.compose.ui.res.stringResource
import com.ham.tools.util.AppStrings
import com.ham.tools.R

/** 「发起交换」子页：填写一次通联，向对方发出卡片交换申请。 */
@Composable
fun QslNewExchange(
    viewModel: QslViewModel,
    mode: QslMode,
    prefill: String,
    onPrefillConsumed: () -> Unit,
    onSubmitted: () -> Unit,
    modifier: Modifier = Modifier,
    /** 从通联日志跳转过来时携带的 QSO，用于预填呼号/日期/波段/模式/RST/备注。 */
    logRecord: QsoRecord? = null,
    onLogRecordConsumed: () -> Unit = {}
) {
    var peer by remember { mutableStateOf("") }
    var qsoDate by remember { mutableStateOf(SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())) }
    var band by remember { mutableStateOf("") }
    var radioMode by remember { mutableStateOf("") }
    var rstSent by remember { mutableStateOf("59") }
    var rstRcvd by remember { mutableStateOf("59") }
    var note by remember { mutableStateOf("") }
    var recordOnly by remember { mutableStateOf(false) }
    var localError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(prefill) {
        if (prefill.isNotBlank()) {
            peer = prefill
            onPrefillConsumed()
        }
    }
    // 日志预填优先：日志里的呼号、日期、波段、模式、RST 与备注一次带全
    LaunchedEffect(logRecord) {
        val record = logRecord ?: return@LaunchedEffect
        peer = record.call
        qsoDate = record.qsoDate
        band = record.band.ifBlank { Bands.fromFrequency(record.freqMhz).orEmpty() }
        radioMode = record.mode
        rstSent = record.rstSent.ifBlank { "59" }
        rstRcvd = record.rstRcvd.ifBlank { "59" }
        note = record.comment
        onLogRecordConsumed()
    }
    LaunchedEffect(mode) { localError = null }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        if (!viewModel.state.profile.configured) {
            Surface(
                shape = AppShapes.medium,
                color = MaterialTheme.colorScheme.tertiaryContainer
            ) {
                Text(
                    text = stringResource(R.string.qslexchangeboard_9e3a9291),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                )
            }
        }

        QslSectionCard(
            title = stringResource(R.string.qslexchangeboard_a3cefe88, mode.label),
            subtitle = stringResource(R.string.qslexchangeboard_80e17525)
        ) {
            QslField(
                value = peer,
                onValueChange = { peer = it.uppercase() },
                label = stringResource(R.string.qslexchangeboard_c0ec3765),
                placeholder = stringResource(R.string.qslexchangeboard_749106ee),
                maxLength = 16
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QslField(
                    value = qsoDate,
                    onValueChange = { qsoDate = it },
                    label = stringResource(R.string.qslexchangeboard_6cf0c5a0),
                    placeholder = "YYYY-MM-DD",
                    maxLength = 16,
                    modifier = Modifier.weight(1f)
                )
                QslField(
                    value = band,
                    onValueChange = { band = it },
                    label = stringResource(R.string.qslexchangeboard_1004ec96),
                    placeholder = "20m",
                    maxLength = 16,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QslField(
                    value = radioMode,
                    onValueChange = { radioMode = it },
                    label = stringResource(R.string.qslexchangeboard_6fee5876),
                    placeholder = "FT8 / SSB / CW",
                    maxLength = 16,
                    modifier = Modifier.weight(1f)
                )
                QslField(
                    value = rstSent,
                    onValueChange = { rstSent = it },
                    label = stringResource(R.string.qslexchangeboard_8e52e4bd),
                    maxLength = 8,
                    modifier = Modifier.weight(1f)
                )
                QslField(
                    value = rstRcvd,
                    onValueChange = { rstRcvd = it },
                    label = stringResource(R.string.qslexchangeboard_a816e5d9),
                    maxLength = 8,
                    modifier = Modifier.weight(1f)
                )
            }
            QslField(
                value = note,
                onValueChange = { note = it },
                label = stringResource(R.string.qslexchangeboard_94bb3b9d),
                placeholder = stringResource(R.string.qslexchangeboard_b78fbc19),
                singleLine = false,
                minLines = 2,
                maxLength = 255,
                imeAction = ImeAction.Done
            )
            QslToggle(
                label = stringResource(R.string.qslexchangeboard_1a447344),
                description = stringResource(R.string.qslexchangeboard_68dc4df7),
                checked = recordOnly,
                onCheckedChange = { recordOnly = it }
            )
            localError?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
            Button(
                onClick = {
                    if (peer.trim().isEmpty()) {
                        localError = AppStrings.get(R.string.qslexchangeboard_07709783)
                        return@Button
                    }
                    localError = null
                    viewModel.createExchange(
                        QslExchangeDraft(
                            mode = mode,
                            peerCallsign = peer,
                            qsoDate = qsoDate,
                            qsoBand = band,
                            qsoMode = radioMode,
                            rstSent = rstSent,
                            rstRcvd = rstRcvd,
                            note = note,
                            recordOnly = recordOnly,
                            sourceRecordId = logRecord?.id
                        )
                    ) { ok ->
                        if (ok) {
                            peer = ""
                            note = ""
                            recordOnly = false
                            onSubmitted()
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                shape = AppShapes.medium
            ) {
                Text(text = if (recordOnly) stringResource(R.string.qslexchangeboard_e76eb71e) else stringResource(R.string.qslexchangeboard_87e22711))
            }
        }

        QslSectionCard(title = stringResource(R.string.qslexchangeboard_c0686d09)) {
            Text(
                text = if (mode == QslMode.PAPER) {
                    stringResource(R.string.qslexchangeboard_63c7a8bc) +
                        stringResource(R.string.qslexchangeboard_6518e0e1)
                } else {
                    stringResource(R.string.qslexchangeboard_860b67d7) +
                        stringResource(R.string.qslexchangeboard_1efdab7d)
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = stringResource(R.string.qslexchangeboard_bb2f48d8),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** 「交换记录」子页：进行中的流转操作 + 完整的交换历史。 */
@Composable
fun QslExchangeList(
    viewModel: QslViewModel,
    mode: QslMode,
    modifier: Modifier = Modifier
) {
    var filter by remember { mutableIntStateOf(0) }
    var contactTarget by remember { mutableStateOf<Long?>(null) }
    var contact by remember { mutableStateOf<QslContact?>(null) }
    var contactError by remember { mutableStateOf<String?>(null) }
    var viewingCardId by remember { mutableStateOf<Long?>(null) }

    val all = viewModel.state.exchanges.filter { it.mode == mode }.sortedByDescending { it.id }
    val shown = when (filter) {
        0 -> all.filter { it.status.isOpen }
        1 -> all.filter { it.status == QslStatus.PENDING }
        else -> all
    }

    LaunchedEffect(contactTarget) {
        val id = contactTarget ?: return@LaunchedEffect
        contact = null
        contactError = null
        when (val result = viewModel.contact(id)) {
            is QslResult.Success -> contact = result.value
            is QslResult.Failure -> contactError = result.code.humanMessage(result.message)
        }
    }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(stringResource(R.string.qslexchangeboard_7422cf9a), stringResource(R.string.qslexchangeboard_414d8fde), stringResource(R.string.qslexchangeboard_8af721f4)).forEachIndexed { index, label ->
                FilledTonalButton(
                    onClick = { filter = index },
                    modifier = Modifier.weight(1f),
                    shape = AppShapes.small
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (filter == index) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        }
                    )
                }
            }
        }
        Text(
            text = stringResource(R.string.qslexchangeboard_a85efb2e, shown.size, mode.label, if (viewModel.state.demo) stringResource(R.string.qslexchangeboard_b3302ead) else ""),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (shown.isEmpty()) {
            QslEmptyHint(
                text = when (filter) {
                    0 -> stringResource(R.string.qslexchangeboard_d9377863)
                    1 -> stringResource(R.string.qslexchangeboard_22a06fcd)
                    else -> stringResource(R.string.qslexchangeboard_7348e382)
                }
            )
        } else {
            shown.forEach { exchange ->
                QslExchangeCard(
                    exchange = exchange,
                    onAction = { action -> viewModel.actOnExchange(exchange.id, action) },
                    onContact = { contactTarget = exchange.id },
                    onViewCard = { id -> viewingCardId = id }
                )
            }
        }
    }

    val target = contactTarget
    if (target != null) {
        AlertDialog(
            onDismissRequest = { contactTarget = null },
            title = { Text(text = stringResource(R.string.qslexchangeboard_cbde4144)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    when {
                        contact != null -> {
                            val c = contact!!
                            ContactLine(stringResource(R.string.qslexchangeboard_02ef40f8), c.callsign)
                            if (c.displayName.isNotBlank()) ContactLine(stringResource(R.string.qslexchangeboard_468d15f8), c.displayName)
                            if (c.address.isNotBlank()) ContactLine(stringResource(R.string.qslexchangeboard_871da7ea), c.address)
                            if (c.email.isNotBlank()) ContactLine(stringResource(R.string.qslexchangeboard_7d6b020b), c.email)
                            if (c.qth.isNotBlank()) ContactLine("QTH", c.qth)
                            if (c.grid.isNotBlank()) ContactLine(stringResource(R.string.qslexchangeboard_1705e2ba), c.grid)
                            Text(
                                text = stringResource(R.string.qslexchangeboard_548ca415),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                        contactError != null -> Text(
                            text = contactError!!,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                        else -> Text(text = stringResource(R.string.qslexchangeboard_f98985ca), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { contactTarget = null }) { Text(text = stringResource(R.string.qslexchangeboard_afb01535)) }
            }
        )
    }

    val cardId = viewingCardId
    if (cardId != null) {
        AlertDialog(
            onDismissRequest = { viewingCardId = null },
            title = { Text(text = stringResource(R.string.qslexchangeboard_77e58a64)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    QslCardImage(
                        cardId = cardId,
                        load = { id -> viewModel.cardImage(id) },
                        imageHeight = 220.dp,
                        emptyText = if (viewModel.state.demo) {
                            stringResource(R.string.qslexchangeboard_2941e6ab)
                        } else {
                            stringResource(R.string.qslexchangeboard_dbfba07a)
                        }
                    )
                    Text(
                        text = stringResource(R.string.qslexchangeboard_1919c21d),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { viewingCardId = null }) { Text(text = stringResource(R.string.qslexchangeboard_afb01535)) }
            }
        )
    }
}

@Composable
private fun ContactLine(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "$label：",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(text = value, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun QslExchangeCard(
    exchange: QslExchange,
    onAction: (String) -> Unit,
    onContact: () -> Unit,
    onViewCard: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val actions = QslStateMachine.availableActions(
        exchange.mode, exchange.status, exchange.direction
    )
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = AppShapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = exchange.peerCallsign,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "${if (exchange.direction == QslDirection.INCOMING) "对方发起" else "我发起的"} · ${exchange.mode.label}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                QslStatusChip(status = exchange.status)
            }
            val qso = listOf(
                exchange.qsoDate, exchange.qsoBand, exchange.qsoMode,
                if (exchange.rstSent.isNotBlank()) "${exchange.rstSent}/${exchange.rstRcvd}" else ""
            ).filter { it.isNotBlank() }.joinToString(" · ")
            if (qso.isNotBlank()) {
                Text(text = qso, style = MaterialTheme.typography.bodySmall)
            }
            if (exchange.note.isNotBlank()) {
                Text(
                    text = exchange.note,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            HorizontalDivider()
            if (actions.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    actions.forEach { (action, label) ->
                        FilledTonalButton(
                            onClick = { onAction(action) },
                            modifier = Modifier.weight(1f),
                            shape = AppShapes.small
                        ) {
                            Text(text = label, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                        }
                    }
                }
            }
            if (exchange.status in listOf(
                    QslStatus.ACCEPTED, QslStatus.SENT, QslStatus.COMPLETED
                )
            ) {
                // fromCardId / toCardId 分别对应发起方与接收方的卡片，按方向取对方的
                val peerCardId = if (exchange.direction == QslDirection.OUTGOING) {
                    exchange.toCardId
                } else {
                    exchange.fromCardId
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    if (peerCardId != null) {
                        TextButton(onClick = { onViewCard(peerCardId) }) {
                            Text(text = stringResource(R.string.qslexchangeboard_36430e14))
                        }
                    }
                    TextButton(onClick = onContact) { Text(text = stringResource(R.string.qslexchangeboard_7e317021)) }
                }
            }
            Text(
                text = stringResource(R.string.qslexchangeboard_0dd78be8, exchange.updatedAt.take(16).replace('T', ' ')),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (!exchange.registeredPeer) {
                Text(
                    text = stringResource(R.string.qslexchangeboard_492860da),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/** 「台站名录」子页：按呼号搜索已开放交换的台站，发起申请。 */
@Composable
fun QslDirectory(
    viewModel: QslViewModel,
    mode: QslMode,
    onPeerSelected: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var query by remember { mutableStateOf("") }
    val users = viewModel.state.directory.filter {
        if (mode == QslMode.PAPER) it.paperEnabled else it.eqslEnabled
    }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        QslSectionCard(
            title = stringResource(R.string.qslexchangeboard_fa751e4d),
            subtitle = stringResource(R.string.qslexchangeboard_9349def6, mode.label)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                QslField(
                    value = query,
                    onValueChange = { query = it.uppercase() },
                    label = stringResource(R.string.qslexchangeboard_02ef40f8),
                    placeholder = stringResource(R.string.qslexchangeboard_81562c99),
                    maxLength = 16,
                    imeAction = ImeAction.Search,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = { viewModel.searchDirectory(query) },
                    shape = AppShapes.medium
                ) {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = stringResource(R.string.qslexchangeboard_0d6da4b6)
                    )
                }
            }
            Text(
                text = stringResource(R.string.qslexchangeboard_4974d7e3),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (users.isEmpty()) {
            QslEmptyHint(text = stringResource(R.string.qslexchangeboard_da060b96, if (viewModel.state.demo) stringResource(R.string.qslexchangeboard_8406be03) else ""))
        } else {
            users.forEach { user ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = AppShapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = user.callsign,
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = listOf(user.displayName, user.grid, user.qth)
                                        .filter { it.isNotBlank() }
                                        .joinToString(" · ")
                                        .ifBlank { stringResource(R.string.qslexchangeboard_d1e9ebfb) },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (user.hasCard) {
                                Text(
                                    text = stringResource(R.string.qslexchangeboard_1289d929),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        if (user.note.isNotBlank()) {
                            Text(
                                text = user.note,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(top = 6.dp)
                            )
                        }
                        Text(
                            text = stringResource(R.string.qslexchangeboard_54166c71, listOfNotNull(
                                if (user.paperEnabled) stringResource(R.string.qslexchangeboard_19362e62) else null,
                                if (user.eqslEnabled) "eQSL" else null
                            ).joinToString(" / ").ifBlank { stringResource(R.string.qslexchangeboard_aaf15037) }),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                        TextButton(onClick = { onPeerSelected(user.callsign) }) {
                            Text(text = stringResource(R.string.qslexchangeboard_f64498e1))
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.padding(start = 4.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
