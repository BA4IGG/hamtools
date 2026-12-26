package com.ham.tools.ui.logbook

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.ham.tools.data.logbook.Bands
import com.ham.tools.data.logbook.LogbookTime
import com.ham.tools.data.logbook.LogbookValidation
import com.ham.tools.data.logbook.Modes
import com.ham.tools.data.logbook.QsoRecord
import com.ham.tools.data.logbook.QslFlag
import com.ham.tools.ui.components.ActionButton
import com.ham.tools.ui.components.SectionLabel
import com.ham.tools.ui.theme.AppShapes
import kotlinx.coroutines.delay
import androidx.compose.ui.res.stringResource
import com.ham.tools.R
import com.ham.tools.util.AppStrings

/**
 * 新增 / 编辑通联记录。
 *
 * 时间一律 UTC：顶部有实时 UTC 时钟与「用当前时间」按钮，
 * 频率填了会自动推导波段，切换模式时只在 RST 还是默认值的情况下联动改写，
 * 避免把用户手填的 59+ / 599 覆盖掉。
 */
@Composable
fun LogbookEditor(
    initial: QsoRecord,
    contentPadding: PaddingValues,
    onSave: (QsoRecord) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    var call by remember(initial.id) { mutableStateOf(initial.call) }
    var date by remember(initial.id) { mutableStateOf(initial.qsoDate) }
    var timeOn by remember(initial.id) { mutableStateOf(initial.timeOn) }
    var timeOff by remember(initial.id) { mutableStateOf(initial.timeOff) }
    var band by remember(initial.id) { mutableStateOf(initial.band) }
    var freq by remember(initial.id) { mutableStateOf(initial.freqMhz) }
    var mode by remember(initial.id) { mutableStateOf(initial.mode) }
    var rstSent by remember(initial.id) { mutableStateOf(initial.rstSent) }
    var rstRcvd by remember(initial.id) { mutableStateOf(initial.rstRcvd) }
    var myCall by remember(initial.id) { mutableStateOf(initial.myCall) }
    var myGrid by remember(initial.id) { mutableStateOf(initial.myGrid) }
    var theirGrid by remember(initial.id) { mutableStateOf(initial.theirGrid) }
    var qth by remember(initial.id) { mutableStateOf(initial.qth) }
    var name by remember(initial.id) { mutableStateOf(initial.name) }
    var power by remember(initial.id) { mutableStateOf(initial.txPower) }
    var rig by remember(initial.id) { mutableStateOf(initial.rig) }
    var antenna by remember(initial.id) { mutableStateOf(initial.antenna) }
    var comment by remember(initial.id) { mutableStateOf(initial.comment) }
    var qslSent by remember(initial.id) { mutableStateOf(initial.qslSent) }
    var qslRcvd by remember(initial.id) { mutableStateOf(initial.qslRcvd) }
    var error by remember(initial.id) { mutableStateOf("") }

    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1_000)
        }
    }

    // 频率变化时自动带出波段；只在不覆盖用户已选波段的情况下提示
    LaunchedEffect(freq) {
        Bands.fromFrequency(freq)?.let { derived ->
            if (band.isBlank()) band = derived
        }
    }

    fun build(): QsoRecord = initial.copy(
        call = call,
        qsoDate = date,
        timeOn = timeOn,
        timeOff = timeOff,
        band = band,
        freqMhz = freq,
        mode = mode,
        rstSent = rstSent,
        rstRcvd = rstRcvd,
        myCall = myCall,
        myGrid = myGrid,
        theirGrid = theirGrid,
        qth = qth,
        name = name,
        txPower = power,
        rig = rig,
        antenna = antenna,
        comment = comment,
        qslSent = qslSent,
        qslRcvd = qslRcvd
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(contentPadding)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        UtcClockCard(now) {
            date = LogbookTime.utcDate()
            timeOn = LogbookTime.utcTime()
            if (timeOff.isNotBlank()) timeOff = ""
        }

        SectionLabel(text = AppStrings.get(R.string.logbookeditor_28550cd9))
        OutlinedTextField(
            value = call,
            onValueChange = { call = it.uppercase() },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(text = AppStrings.get(R.string.logbookeditor_c0ec3765)) },
            placeholder = { Text(text = AppStrings.get(R.string.logbookeditor_f0c3e597)) },
            singleLine = true,
            shape = AppShapes.small,
            isError = call.isNotBlank() && !LogbookValidation.isValidCallsign(call),
            supportingText = {
                if (call.isNotBlank() && !LogbookValidation.isValidCallsign(call)) {
                    Text(text = AppStrings.get(R.string.logbookeditor_92f390c0))
                }
            },
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Characters,
                keyboardType = KeyboardType.Ascii
            )
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = date,
                onValueChange = { date = it },
                modifier = Modifier.weight(1.5f),
                label = { Text(text = AppStrings.get(R.string.logbookeditor_1e1cc7a1)) },
                singleLine = true,
                shape = AppShapes.small,
                isError = !LogbookTime.isValidDate(date),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
            )
            OutlinedTextField(
                value = timeOn,
                onValueChange = { timeOn = it.filter(Char::isDigit).take(4) },
                modifier = Modifier.weight(1f),
                label = { Text(text = AppStrings.get(R.string.logbookeditor_790e28d0)) },
                singleLine = true,
                shape = AppShapes.small,
                isError = !LogbookTime.isValidTime(timeOn),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
            )
            OutlinedTextField(
                value = timeOff,
                onValueChange = { timeOff = it.filter(Char::isDigit).take(4) },
                modifier = Modifier.weight(1f),
                label = { Text(text = AppStrings.get(R.string.logbookeditor_bf8b5e9f)) },
                singleLine = true,
                shape = AppShapes.small,
                isError = timeOff.isNotBlank() && !LogbookTime.isValidTime(timeOff),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
            )
        }

        SectionLabel(text = AppStrings.get(R.string.logbookeditor_8fd63912))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = freq,
                onValueChange = { freq = it.filter { ch -> ch.isDigit() || ch == '.' } },
                modifier = Modifier.weight(1f),
                label = { Text(text = AppStrings.get(R.string.logbookeditor_e34b95a1)) },
                placeholder = { Text(text = "14.074") },
                singleLine = true,
                shape = AppShapes.small,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
            )
            OutlinedTextField(
                value = band,
                onValueChange = { band = it },
                modifier = Modifier.weight(1f),
                label = { Text(text = AppStrings.get(R.string.logbookeditor_1004ec96)) },
                placeholder = { Text(text = "20m") },
                singleLine = true,
                shape = AppShapes.small
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Bands.common.take(10).forEach { item ->
                FilterChip(
                    selected = band == item,
                    onClick = { band = item },
                    label = { Text(text = item, style = MaterialTheme.typography.labelSmall) }
                )
            }
        }
        Text(
            text = AppStrings.get(R.string.logbookeditor_34b5150f),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Modes.common.take(8).forEach { item ->
                FilterChip(
                    selected = mode == item,
                    onClick = {
                        val wasDefault = rstSent == Modes.defaultRst(mode)
                        val wasDefaultRcvd = rstRcvd == Modes.defaultRst(mode)
                        mode = item
                        if (wasDefault) rstSent = Modes.defaultRst(item)
                        if (wasDefaultRcvd) rstRcvd = Modes.defaultRst(item)
                    },
                    label = { Text(text = item, style = MaterialTheme.typography.labelSmall) }
                )
            }
        }

        SectionLabel(text = AppStrings.get(R.string.logbookeditor_621e8433))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = rstSent,
                onValueChange = { rstSent = it.uppercase().take(4) },
                modifier = Modifier.weight(1f),
                label = { Text(text = AppStrings.get(R.string.logbookeditor_d75f241e)) },
                singleLine = true,
                shape = AppShapes.small
            )
            OutlinedTextField(
                value = rstRcvd,
                onValueChange = { rstRcvd = it.uppercase().take(4) },
                modifier = Modifier.weight(1f),
                label = { Text(text = AppStrings.get(R.string.logbookeditor_816ee00e)) },
                singleLine = true,
                shape = AppShapes.small
            )
        }

        SectionLabel(text = AppStrings.get(R.string.logbookeditor_17293b2f))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = myCall,
                onValueChange = { myCall = it.uppercase() },
                modifier = Modifier.weight(1f),
                label = { Text(text = AppStrings.get(R.string.logbookeditor_0b65571c)) },
                singleLine = true,
                shape = AppShapes.small
            )
            OutlinedTextField(
                value = myGrid,
                onValueChange = { myGrid = it.uppercase() },
                modifier = Modifier.weight(1f),
                label = { Text(text = AppStrings.get(R.string.logbookeditor_dcd45893)) },
                singleLine = true,
                shape = AppShapes.small
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = theirGrid,
                onValueChange = { theirGrid = it.uppercase() },
                modifier = Modifier.weight(1f),
                label = { Text(text = AppStrings.get(R.string.logbookeditor_59d2b53b)) },
                singleLine = true,
                shape = AppShapes.small
            )
            OutlinedTextField(
                value = qth,
                onValueChange = { qth = it },
                modifier = Modifier.weight(1.4f),
                label = { Text(text = AppStrings.get(R.string.logbookeditor_7be73381)) },
                singleLine = true,
                shape = AppShapes.small
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                modifier = Modifier.weight(1f),
                label = { Text(text = AppStrings.get(R.string.logbookeditor_4ecb47aa)) },
                singleLine = true,
                shape = AppShapes.small
            )
            OutlinedTextField(
                value = power,
                onValueChange = { power = it },
                modifier = Modifier.weight(1f),
                label = { Text(text = AppStrings.get(R.string.logbookeditor_77c328d9)) },
                placeholder = { Text(text = "100W") },
                singleLine = true,
                shape = AppShapes.small
            )
        }

        SectionLabel(text = AppStrings.get(R.string.logbookeditor_37dc996a))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = rig,
                onValueChange = { rig = it },
                modifier = Modifier.weight(1f),
                label = { Text(text = AppStrings.get(R.string.logbookeditor_e824b247)) },
                singleLine = true,
                shape = AppShapes.small
            )
            OutlinedTextField(
                value = antenna,
                onValueChange = { antenna = it },
                modifier = Modifier.weight(1f),
                label = { Text(text = AppStrings.get(R.string.logbookeditor_636dc887)) },
                singleLine = true,
                shape = AppShapes.small
            )
        }
        OutlinedTextField(
            value = comment,
            onValueChange = { comment = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(text = AppStrings.get(R.string.logbookeditor_ffb1277d)) },
            minLines = 2,
            maxLines = 4,
            shape = AppShapes.small
        )

        SectionLabel(text = AppStrings.get(R.string.logbookeditor_2d236f06))
        FlagRow(label = AppStrings.get(R.string.logbookeditor_68af87ce), selected = qslSent, onSelect = { qslSent = it })
        FlagRow(label = AppStrings.get(R.string.logbookeditor_19c33b42), selected = qslRcvd, onSelect = { qslRcvd = it })

        if (error.isNotBlank()) {
            Text(
                text = error,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ActionButton(
                text = AppStrings.get(R.string.logbookeditor_a206a893),
                onClick = onCancel,
                tonal = true,
                modifier = Modifier.weight(1f)
            )
            ActionButton(
                text = AppStrings.get(R.string.logbookeditor_ba88d786),
                onClick = {
                    val record = build()
                    val message = LogbookValidation.validate(record)
                    if (message.isNotEmpty()) {
                        error = message
                    } else {
                        onSave(record)
                    }
                },
                modifier = Modifier.weight(1.4f)
            )
        }
        Text(
            text = AppStrings.get(R.string.logbookeditor_044c1dad),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun UtcClockCard(now: Long, onUseNow: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = AppShapes.large,
        color = MaterialTheme.colorScheme.primaryContainer
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Filled.Schedule,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 10.dp)
            ) {
                Text(
                    text = LogbookTime.utcStamp(now),
                    style = MaterialTheme.typography.titleMedium,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Text(
                    text = stringResource(R.string.logbookeditor_00e142d1, LogbookTime.utcOffsetLabel(now), LogbookTime.utcClock(now)),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            TextButton(onClick = onUseNow) {
                Text(text = stringResource(R.string.logbookeditor_72030fae))
            }
        }
    }
}

@Composable
private fun FlagRow(label: String, selected: QslFlag, onSelect: (QslFlag) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            QslFlag.entries.forEach { flag ->
                FilterChip(
                    selected = selected == flag,
                    onClick = { onSelect(flag) },
                    label = { Text(text = flag.label, style = MaterialTheme.typography.labelSmall) }
                )
            }
        }
    }
}
