package com.ham.tools.ui.network

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ham.tools.data.reference.BandQuality
import com.ham.tools.data.reference.SolarModel
import com.ham.tools.data.reference.SolarSnapshot
import com.ham.tools.data.remote.HamDataClient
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
 * 传播指数：太阳活动快照 + HF 波段经验评估。
 *
 * 在线数据为可选增强：hamqsl.com 与 NOAA SWPC 都是公开免密钥源，
 * 任一不可达就退回内置典型值，并在状态条里如实写明，绝不把离线值标成实时。
 */
@Composable
fun PropagationScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    var snapshot by remember { mutableStateOf(SolarModel.FALLBACK) }
    var loading by remember { mutableStateOf(false) }
    var status by rememberSaveable {
        mutableStateOf(AppStrings.get(R.string.propagationscreen_c3506268))
    }
    val scope = rememberCoroutineScope()
    val client = remember { HamDataClient() }

    fun refresh() {
        if (loading) return
        loading = true
        scope.launch {
            val result = withContext(Dispatchers.IO) { client.fetchSolar() }
            if (result != null) {
                snapshot = result
                status = AppStrings.get(R.string.propagationscreen_23e3202b, result.source)
            } else {
                status = AppStrings.get(R.string.propagationscreen_c4c1f821)
            }
            loading = false
        }
    }

    val forecast = remember(snapshot) { SolarModel.forecast(snapshot.sfi, snapshot.kp) }

    ToolScaffold(title = stringResource(R.string.propagationscreen_e3b0ff2b), onBack = onBack, modifier = modifier) { padding ->
        ToolScrollColumn(padding) {
            StatusBanner(text = status, warning = status.contains(stringResource(R.string.propagationscreen_781ff572)))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ActionButton(
                    text = if (loading) stringResource(R.string.propagationscreen_f568cefc) else stringResource(R.string.propagationscreen_79f9c6d1),
                    onClick = { refresh() },
                    modifier = Modifier.weight(1f),
                    enabled = !loading
                )
                if (loading) {
                    CircularProgressIndicator(modifier = Modifier.padding(8.dp))
                }
            }

            SectionLabel(text = stringResource(R.string.propagationscreen_7d71c1c2))
            InfoSurface(title = snapshot.source) {
                KeyValueRow(label = stringResource(R.string.propagationscreen_3072c044), value = "${snapshot.sfi} sfu")
                KeyValueRow(label = stringResource(R.string.propagationscreen_5c9d1354), value = "${snapshot.kp} · ${SolarModel.kpDescription(snapshot.kp)}")
                KeyValueRow(label = stringResource(R.string.propagationscreen_7c4ad960), value = "${snapshot.aIndex}")
                KeyValueRow(label = stringResource(R.string.propagationscreen_2a1bdd01), value = "${snapshot.sunspots}")
                KeyValueRow(label = stringResource(R.string.propagationscreen_afa045b2), value = snapshot.updatedAt)
            }

            SectionLabel(text = stringResource(R.string.propagationscreen_9116dd33))
            forecast.forEach { item ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = AppShapes.medium,
                    color = when (item.quality) {
                        BandQuality.GOOD -> MaterialTheme.colorScheme.primaryContainer
                        BandQuality.FAIR -> MaterialTheme.colorScheme.secondaryContainer
                        BandQuality.POOR -> MaterialTheme.colorScheme.surfaceContainerHigh
                    }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(text = item.band, style = MaterialTheme.typography.titleSmall)
                        Text(text = item.quality.label, style = MaterialTheme.typography.titleSmall)
                    }
                }
                Text(
                    text = item.advice,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 8.dp)
                )
            }

            NoteCard(
                text = stringResource(R.string.propagationscreen_f2782080)
            )
        }
    }
}
