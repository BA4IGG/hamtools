package com.ham.tools.ui.network

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ham.tools.data.reference.DxSpot
import com.ham.tools.data.reference.DxSpotTable
import com.ham.tools.data.remote.HamDataClient
import com.ham.tools.ui.components.ActionButton
import com.ham.tools.ui.reference.EmptyResultHint
import com.ham.tools.ui.reference.EntryCard
import com.ham.tools.ui.reference.InfoRow
import com.ham.tools.ui.reference.ReferenceListScaffold
import com.ham.tools.ui.reference.SearchField
import com.ham.tools.ui.components.StatusBanner
import com.ham.tools.ui.components.ToolScaffold
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.res.stringResource
import com.ham.tools.R
import com.ham.tools.util.AppStrings

/**
 * DX 集群：spots 列表 + 频段筛选 + 在线同步。
 *
 * 在线源按顺序尝试：自部署服务端聚合（国内可达）→ DXWatch 实时 DX cluster 页面。
 * 两者都不可用时保留内置 EXAMPLE 样例，并明确标注「非实时通联」，
 * 绝不把内置样例伪装成实时 spots。
 */
@Composable
fun DxClusterScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    var query by rememberSaveable { mutableStateOf("") }
    var band by rememberSaveable { mutableStateOf(AppStrings.get(R.string.dxclusterscreen_41f1e30e)) }
    var spots by remember { mutableStateOf(DxSpotTable.spots) }
    var loading by remember { mutableStateOf(false) }
    var source by rememberSaveable {
        mutableStateOf(AppStrings.get(R.string.dxclusterscreen_248f1932))
    }
    val scope = rememberCoroutineScope()
    val client = remember { HamDataClient() }

    fun refresh() {
        if (loading) return
        loading = true
        scope.launch {
            val feed = withContext(Dispatchers.IO) { client.fetchSpots() }
            if (feed != null && feed.live && feed.spots.isNotEmpty()) {
                spots = feed.spots
                source = AppStrings.get(R.string.dxclusterscreen_d6e8a9df, feed.source)
            } else {
                source = AppStrings.get(R.string.dxclusterscreen_37c6a8fe)
            }
            loading = false
        }
    }

    val keyword = query.trim().uppercase()
    val filtered = remember(spots, keyword, band) {
        spots.filter { spot ->
            val matchesBand = band == AppStrings.get(R.string.dxclusterscreen_41f1e30e) || spot.bandLabel == band
            val matchesKeyword = keyword.isEmpty() ||
                spot.dxCallsign.contains(keyword) ||
                spot.spotter.contains(keyword) ||
                spot.comment.uppercase().contains(keyword)
            matchesBand && matchesKeyword
        }
    }
    val bands = listOf(stringResource(R.string.dxclusterscreen_41f1e30e), "160m", "80m", "40m", "30m", "20m", "17m", "15m", "12m", "10m")

    ToolScaffold(title = stringResource(R.string.dxclusterscreen_3466fe7f), onBack = onBack, modifier = modifier) { padding ->
        ReferenceListScaffold(
            innerPadding = padding,
            countLabel = stringResource(R.string.dxclusterscreen_ea0b682e, filtered.size),
            header = {
                SearchField(
                    value = query,
                    onValueChange = { query = it },
                    label = stringResource(R.string.dxclusterscreen_f03465ef)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    bands.take(5).forEach { item ->
                        FilledTonalButton(
                            onClick = { band = item },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = item,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (band == item) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                }
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    bands.drop(5).forEach { item ->
                        FilledTonalButton(
                            onClick = { band = item },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = item,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (band == item) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                }
                            )
                        }
                    }
                }
                StatusBanner(text = stringResource(R.string.dxclusterscreen_06fcff2c, source), warning = source.contains(stringResource(R.string.dxclusterscreen_781ff572)))
                ActionButton(
                    text = if (loading) stringResource(R.string.dxclusterscreen_46947c12) else stringResource(R.string.dxclusterscreen_186d2939),
                    onClick = { refresh() },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !loading,
                    tonal = true
                )
            },
            listContent = {
                if (filtered.isEmpty()) {
                    item { EmptyResultHint(text = stringResource(R.string.dxclusterscreen_1b802524)) }
                } else {
                    itemsIndexed(filtered) { index, spot ->
                        SpotCard(index = index, spot = spot)
                    }
                }
            }
        )
    }
}

@Composable
private fun SpotCard(index: Int, spot: DxSpot) {
    EntryCard(index = index) {
        InfoRow(label = stringResource(R.string.dxclusterscreen_14d0fa0c), value = spot.time, emphasize = true)
        InfoRow(label = stringResource(R.string.dxclusterscreen_e2066a86), value = spot.dxCallsign, emphasize = true)
        InfoRow(label = stringResource(R.string.dxclusterscreen_1965b1c8), value = "%.1f kHz · %s".format(spot.freqKHz, spot.bandLabel))
        InfoRow(label = "Spotter", value = spot.spotter)
        InfoRow(label = stringResource(R.string.dxclusterscreen_ffb1277d), value = spot.comment)
    }
}
