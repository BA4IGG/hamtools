package com.ham.tools.ui.qsl

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.ham.tools.data.qsl.QslCard
import com.ham.tools.data.qsl.QslImageSniffer
import com.ham.tools.data.qsl.QslJson
import com.ham.tools.data.qsl.QslMode
import com.ham.tools.ui.theme.AppShapes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.res.stringResource
import com.ham.tools.R
import com.ham.tools.util.AppStrings

/**
 * 「我的资料」子页：填写 QSL 名片信息、上传当前板块的卡片图片。
 *
 * 纸质与 eQSL 共用一份个人信息（邮寄地址、邮箱不分模式），
 * 但卡片图片按板块分别管理：纸质板块上传的是纸卡扫描/照片，
 * eQSL 板块上传的是电子卡片图。
 */
@Composable
fun QslProfileEditor(
    viewModel: QslViewModel,
    mode: QslMode,
    modifier: Modifier = Modifier
) {
    val profile = viewModel.state.profile
    val cards = viewModel.state.cards.filter { it.mode == mode }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // 表单是「草稿」：只在服务端资料版本真正变化时同步，
    // 否则用户正在打字时一次后台刷新就会把输入清空。
    var draft by remember { mutableStateOf(profile) }
    var syncedKey by remember { mutableStateOf("") }
    val versionKey = listOf(
        profile.callsign, profile.updatedAt, profile.configured.toString(),
        profile.cardId?.toString().orEmpty()
    ).joinToString("|")
    LaunchedEffect(versionKey) {
        if (syncedKey != versionKey) {
            draft = profile
            syncedKey = versionKey
        }
    }

    var localError by remember { mutableStateOf<String?>(null) }
    var profileError by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    var picking by remember { mutableStateOf(false) }

    val pickImage = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri == null) {
            picking = false
            return@rememberLauncherForActivityResult
        }
        scope.launch {
            val bytes = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                }.getOrNull()
            }
            picking = false
            if (bytes == null) {
                localError = AppStrings.get(R.string.qslprofileeditor_2774910a)
                return@launch
            }
            val check = QslImageSniffer.check(bytes)
            if (!check.ok) {
                localError = check.error ?: AppStrings.get(R.string.qslprofileeditor_b59e78c4)
                return@launch
            }
            localError = null
            viewModel.uploadCard(mode, bytes, check.mime!!)
        }
    }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        QslSectionCard(
            title = stringResource(R.string.qslprofileeditor_74cddee9),
            subtitle = stringResource(R.string.qslprofileeditor_64289ce2)
        ) {
            QslField(
                value = profile.callsign.ifBlank { "—" },
                onValueChange = {},
                label = stringResource(R.string.qslprofileeditor_2055acc3),
                enabled = false,
                imeAction = ImeAction.Next
            )
            QslField(
                value = draft.displayName,
                onValueChange = { draft = draft.copy(displayName = it) },
                label = stringResource(R.string.qslprofileeditor_cbaac924),
                placeholder = stringResource(R.string.qslprofileeditor_222aa5c1),
                maxLength = 64
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QslField(
                    value = draft.grid,
                    onValueChange = { draft = draft.copy(grid = it.uppercase()) },
                    label = stringResource(R.string.qslprofileeditor_1705e2ba),
                    placeholder = "OM89",
                    maxLength = 8,
                    modifier = Modifier.weight(1f)
                )
                QslField(
                    value = draft.qth,
                    onValueChange = { draft = draft.copy(qth = it) },
                    label = stringResource(R.string.qslprofileeditor_5a2a9cb4),
                    placeholder = stringResource(R.string.qslprofileeditor_35fa7c71),
                    maxLength = 128,
                    modifier = Modifier.weight(1f)
                )
            }
            QslField(
                value = draft.email,
                onValueChange = { draft = draft.copy(email = it) },
                label = stringResource(R.string.qslprofileeditor_6d852a54),
                placeholder = stringResource(R.string.qslprofileeditor_fc1691ce),
                maxLength = 128
            )
            QslField(
                value = draft.address,
                onValueChange = { draft = draft.copy(address = it) },
                label = stringResource(R.string.qslprofileeditor_3bc4d8c8),
                placeholder = stringResource(R.string.qslprofileeditor_d7c6438d),
                singleLine = false,
                minLines = 3,
                maxLength = 500,
                imeAction = ImeAction.Done
            )
            QslField(
                value = draft.note,
                onValueChange = { draft = draft.copy(note = it) },
                label = stringResource(R.string.qslprofileeditor_5b0636e9),
                placeholder = stringResource(R.string.qslprofileeditor_825faf78),
                singleLine = false,
                minLines = 2,
                maxLength = 255,
                imeAction = ImeAction.Done
            )

            QslToggle(
                label = stringResource(R.string.qslprofileeditor_a155a44a),
                checked = draft.paperEnabled,
                onCheckedChange = { draft = draft.copy(paperEnabled = it) }
            )
            QslToggle(
                label = stringResource(R.string.qslprofileeditor_b1dc2704),
                checked = draft.eqslEnabled,
                onCheckedChange = { draft = draft.copy(eqslEnabled = it) }
            )
            QslToggle(
                label = stringResource(R.string.qslprofileeditor_491c222f),
                description = stringResource(R.string.qslprofileeditor_5530c996),
                checked = draft.discoverable,
                onCheckedChange = { draft = draft.copy(discoverable = it) }
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        val issue = QslJson.validateProfile(draft)
                        if (issue != null) {
                            profileError = issue
                        } else {
                            profileError = null
                            viewModel.saveProfile(draft)
                        }
                    },
                    modifier = Modifier.weight(1f),
                    shape = AppShapes.medium
                ) {
                    Text(text = stringResource(R.string.qslprofileeditor_b1e18571))
                }
                FilledTonalButton(
                    onClick = {
                        draft = profile
                        profileError = null
                    },
                    shape = AppShapes.medium
                ) {
                    Text(text = stringResource(R.string.qslprofileeditor_29e0c719))
                }
            }
            profileError?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
            Text(
                text = stringResource(R.string.qslprofileeditor_b154920b),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        QslSectionCard(
            title = if (mode == QslMode.PAPER) stringResource(R.string.qslprofileeditor_b35a674d) else stringResource(R.string.qslprofileeditor_2cf13835),
            subtitle = stringResource(R.string.qslprofileeditor_5c353429),
            action = {
                FilledTonalButton(
                    onClick = {
                        localError = null
                        picking = true
                        pickImage.launch("image/*")
                    },
                    enabled = !picking
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(text = stringResource(R.string.qslprofileeditor_c280a92d), modifier = Modifier.padding(start = 6.dp))
                }
            }
        ) {
            if (picking) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp))
                    Text(
                        text = stringResource(R.string.qslprofileeditor_09e1cfb7),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(start = 10.dp)
                    )
                }
            }
            localError?.let {
                Surface(
                    shape = AppShapes.small,
                    color = MaterialTheme.colorScheme.errorContainer
                ) {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }
            if (cards.isEmpty()) {
                QslEmptyHint(text = stringResource(R.string.qslprofileeditor_b53056d4, if (mode == QslMode.PAPER) stringResource(R.string.qslprofileeditor_6a5b5925) else stringResource(R.string.qslprofileeditor_8740d3a9)))
            } else {
                cards.forEach { card ->
                    QslCardRow(
                        card = card,
                        load = { id -> viewModel.cardImage(id) },
                        onDelete = { viewModel.deleteCard(card.id) }
                    )
                }
            }
        }

        QslSectionCard(title = stringResource(R.string.qslprofileeditor_4430e049), subtitle = stringResource(R.string.qslprofileeditor_db3ba2fa)) {
            Text(
                text = stringResource(R.string.qslprofileeditor_d1f8b98e),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FilledTonalButton(
                onClick = { confirmDelete = true },
                shape = AppShapes.medium
            ) {
                Icon(
                    imageVector = Icons.Filled.Delete,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Text(text = stringResource(R.string.qslprofileeditor_0c562ac4), modifier = Modifier.padding(start = 6.dp))
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(text = stringResource(R.string.qslprofileeditor_0cc11ae4)) },
            text = { Text(text = stringResource(R.string.qslprofileeditor_619bb782)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    viewModel.deleteProfile()
                }) { Text(text = stringResource(R.string.qslprofileeditor_06751806)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text(text = stringResource(R.string.qslprofileeditor_a206a893)) }
            }
        )
    }
}

@Composable
private fun QslCardRow(
    card: QslCard,
    load: suspend (Long) -> ByteArray?,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = AppShapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            QslCardImage(
                cardId = card.id,
                load = load,
                emptyText = stringResource(R.string.qslprofileeditor_05f51568)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Filled.Image,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "%.1f KB · %s".format(card.sizeBytes / 1024.0, card.createdAt.take(10)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 8.dp)
                )
                TextButton(onClick = onDelete) { Text(text = stringResource(R.string.qslprofileeditor_0a62047b)) }
            }
        }
    }
}


