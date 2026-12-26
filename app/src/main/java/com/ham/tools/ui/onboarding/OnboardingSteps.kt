package com.ham.tools.ui.onboarding

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.ham.tools.AuthUiState
import com.ham.tools.R
import com.ham.tools.data.onboarding.ONBOARDING_ACCENTS
import com.ham.tools.ui.components.LanguageOptionList
import com.ham.tools.data.onboarding.findOnboardingAccent
import com.ham.tools.data.onboarding.shouldAutoAdvanceAfterLogin
import com.ham.tools.data.remote.UserSession
import com.ham.tools.ui.auth.authErrorMessage
import com.ham.tools.ui.components.Motion
import com.ham.tools.util.Callsign
import com.ham.tools.util.AppStrings

private const val MIN_PASSWORD = 6

/** 统一的引导页标题区：大标题 + 说明，Pixel 激活式的克制排版。 */
@Composable
private fun OnboardingHeading(
    title: String,
    description: String,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = description,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * 语言选择：「跟随系统」+ 17 种语言。
 *
 * 点选卡片立即应用该语言，当前引导页标题、按钮、国家/地区描述与后续步骤
 * 都会同步切换，无需等到走完整个欢迎流程。滚动位置由 rememberScrollState
 * 保存，语言变更触发的 Activity 重建不会把列表弹回顶部。
 */
@Composable
fun LanguageStep(
    selectedCode: String,
    detectedLanguageName: String,
    onSelect: (String) -> Unit,
    onContinue: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxSize()) {
        OnboardingHeading(
            title = stringResource(R.string.ob_language_title),
            description = stringResource(R.string.ob_language_desc),
            modifier = Modifier.padding(horizontal = 24.dp)
        )
        Spacer(modifier = Modifier.height(24.dp))

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
        ) {
            LanguageOptionList(
                selectedCode = selectedCode,
                detectedLanguageName = detectedLanguageName,
                onSelect = { code -> if (code != selectedCode) onSelect(code) },
                largeCards = true
            )

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.ob_language_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(12.dp))
        }

        OnboardingPrimaryButton(
            text = stringResource(R.string.ob_continue),
            onClick = onContinue,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp)
        )
    }
}

/**
 * 用户协议与隐私政策：两份文件必须分别滑到最底部才算读完，
 * 都读完后才允许勾选同意；未同意时主按钮呈灰态且不可点击。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AgreementStep(
    initiallyAccepted: Boolean,
    onAcceptanceChange: (Boolean) -> Unit,
    onContinue: () -> Unit,
    modifier: Modifier = Modifier
) {
    var tabIndex by rememberSaveable { mutableIntStateOf(0) }
    var termsRead by rememberSaveable { mutableStateOf(false) }
    var privacyRead by rememberSaveable { mutableStateOf(false) }
    // 每次进入都从未勾选开始，不沿用历史同意状态
    var checked by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(checked) { onAcceptanceChange(checked) }

    val termsScroll = rememberScrollState()
    val privacyScroll = rememberScrollState()
    val termsAtBottom by remember {
        derivedStateOf {
            termsScroll.maxValue <= 0 || termsScroll.value >= termsScroll.maxValue - 12
        }
    }
    val privacyAtBottom by remember {
        derivedStateOf {
            privacyScroll.maxValue <= 0 || privacyScroll.value >= privacyScroll.maxValue - 12
        }
    }
    LaunchedEffect(termsAtBottom) { if (termsAtBottom) termsRead = true }
    LaunchedEffect(privacyAtBottom) { if (privacyAtBottom) privacyRead = true }
    val bothRead = termsRead && privacyRead

    fun updateChecked(value: Boolean) {
        if (value && !bothRead) return
        checked = value
    }

    Column(modifier = modifier.fillMaxSize()) {
        OnboardingHeading(
            title = stringResource(R.string.ob_agreement_title),
            description = stringResource(R.string.ob_agreement_desc),
            modifier = Modifier.padding(horizontal = 24.dp)
        )
        Spacer(modifier = Modifier.height(14.dp))

        PrimaryTabRow(selectedTabIndex = tabIndex) {
            Tab(
                selected = tabIndex == 0,
                onClick = { tabIndex = 0 },
                text = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(text = stringResource(R.string.ob_agreement_tab_terms))
                        if (termsRead) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            )
            Tab(
                selected = tabIndex == 1,
                onClick = { tabIndex = 1 },
                text = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(text = stringResource(R.string.ob_agreement_tab_privacy))
                        if (privacyRead) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            )
        }

        Surface(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 12.dp),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainerLow
        ) {
            val scrollState = if (tabIndex == 0) termsScroll else privacyScroll
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(horizontal = 18.dp, vertical = 14.dp)
            ) {
                Text(
                    text = stringResource(
                        if (tabIndex == 0) R.string.ob_agreement_terms_body
                        else R.string.ob_agreement_privacy_body
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = MaterialTheme.typography.bodyMedium.lineHeight * 1.25f
                )
                Spacer(modifier = Modifier.height(20.dp))
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = if (bothRead) Icons.Filled.CheckCircle else Icons.Filled.Info,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = if (bothRead) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
            Text(
                text = stringResource(
                    if (bothRead) R.string.ob_agreement_read_done
                    else R.string.ob_agreement_read_tip
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .clip(MaterialTheme.shapes.medium)
                .clickable(enabled = bothRead) { updateChecked(!checked) }
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            androidx.compose.material3.Checkbox(
                checked = checked,
                onCheckedChange = ::updateChecked,
                enabled = bothRead
            )
            Text(
                text = stringResource(R.string.ob_agreement_checkbox),
                style = MaterialTheme.typography.bodyMedium,
                color = if (bothRead) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                }
            )
        }

        OnboardingPrimaryButton(
            text = stringResource(R.string.ob_agreement_action),
            enabled = checked && bothRead,
            onClick = onContinue,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp)
        )
    }
}

/** 引导内的登录 / 注册页：登录成功自动前进，或明确选择「稍后再登录 / 注册」。 */
@Composable
fun AccountStep(
    uiState: AuthUiState,
    session: UserSession?,
    onLogin: (String, String) -> Unit,
    onRegister: (String, String, String) -> Unit,
    onClearError: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    var tabIndex by remember { mutableIntStateOf(0) }
    var callsign by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var nickname by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var localErrorRes by remember { mutableStateOf<Int?>(null) }

    // 只在本页停留期间新拿到令牌时自动前进；已登录用户从后续步骤返回时不会被弹走
    val enteredToken = remember { mutableStateOf(session?.token) }
    LaunchedEffect(session?.token) {
        if (shouldAutoAdvanceAfterLogin(enteredToken.value, session?.token)) onNext()
    }

    val isRegister = tabIndex == 1
    val normalizedCallsign = remember(callsign) { Callsign.normalize(callsign) }

    fun submit() {
        onClearError()
        val normalized = Callsign.normalize(callsign)
        val problem = when {
            normalized == null -> R.string.login_callsign_invalid
            password.length < MIN_PASSWORD -> R.string.login_password_too_short
            isRegister && password != confirmPassword -> R.string.login_password_mismatch
            else -> null
        }
        localErrorRes = problem
        if (problem != null) return
        val safeCallsign = normalized ?: return
        if (isRegister) {
            onRegister(safeCallsign, password, nickname.trim())
        } else {
            onLogin(safeCallsign, password)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(12.dp))
        OnboardingHeading(
            title = stringResource(R.string.ob_account_title),
            description = stringResource(R.string.ob_account_desc)
        )
        Spacer(modifier = Modifier.height(20.dp))

        PrimaryTabRow(selectedTabIndex = tabIndex, modifier = Modifier.fillMaxWidth()) {
            Tab(
                selected = !isRegister,
                onClick = { tabIndex = 0; localErrorRes = null; onClearError() },
                text = { Text(text = stringResource(R.string.login_tab_login)) }
            )
            Tab(
                selected = isRegister,
                onClick = { tabIndex = 1; localErrorRes = null; onClearError() },
                text = { Text(text = stringResource(R.string.login_tab_register)) }
            )
        }

        Spacer(modifier = Modifier.height(18.dp))

        OutlinedTextField(
            value = callsign,
            onValueChange = { callsign = it; localErrorRes = null },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text(text = stringResource(R.string.login_callsign_label)) },
            placeholder = { Text(text = stringResource(R.string.login_callsign_placeholder)) },
            visualTransformation = remember { UppercaseTransformation() },
            isError = callsign.isNotBlank() && normalizedCallsign == null,
            supportingText = {
                if (callsign.isNotBlank() && normalizedCallsign == null) {
                    Text(text = stringResource(R.string.login_callsign_invalid))
                }
            },
            shape = MaterialTheme.shapes.medium,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text)
        )

        Spacer(modifier = Modifier.height(10.dp))

        OutlinedTextField(
            value = password,
            onValueChange = { password = it; localErrorRes = null },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text(text = stringResource(R.string.login_password_label)) },
            visualTransformation = if (passwordVisible) {
                VisualTransformation.None
            } else {
                PasswordVisualTransformation()
            },
            trailingIcon = {
                IconButton(onClick = { passwordVisible = !passwordVisible }) {
                    Icon(
                        imageVector = if (passwordVisible) Icons.Filled.Visibility
                        else Icons.Filled.VisibilityOff,
                        contentDescription = null
                    )
                }
            },
            isError = password.isNotBlank() && password.length < MIN_PASSWORD,
            supportingText = {
                if (password.isNotBlank() && password.length < MIN_PASSWORD) {
                    Text(text = stringResource(R.string.login_password_too_short))
                }
            },
            shape = MaterialTheme.shapes.medium,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
        )

        if (isRegister) {
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = confirmPassword,
                onValueChange = { confirmPassword = it; localErrorRes = null },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text(text = stringResource(R.string.login_password_confirm_label)) },
                visualTransformation = PasswordVisualTransformation(),
                isError = confirmPassword.isNotBlank() && confirmPassword != password,
                supportingText = {
                    if (confirmPassword.isNotBlank() && confirmPassword != password) {
                        Text(text = stringResource(R.string.login_password_mismatch))
                    }
                },
                shape = MaterialTheme.shapes.medium,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
            )
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = nickname,
                onValueChange = { nickname = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text(text = stringResource(R.string.login_nickname_label)) },
                shape = MaterialTheme.shapes.medium
            )
        }

        val remoteError = uiState.error
        val combinedError = when {
            localErrorRes != null -> stringResource(localErrorRes!!)
            remoteError != null -> authErrorMessage(remoteError)
            else -> null
        }
        if (combinedError != null) {
            Spacer(modifier = Modifier.height(12.dp))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.errorContainer
            ) {
                Text(
                    text = combinedError,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        val canSubmit = normalizedCallsign != null &&
            password.length >= MIN_PASSWORD &&
            (!isRegister || confirmPassword == password) &&
            !uiState.inFlight

        OnboardingPrimaryButton(
            text = stringResource(
                if (isRegister) R.string.login_action_register else R.string.login_action_login
            ),
            enabled = canSubmit,
            inFlight = uiState.inFlight,
            onClick = { submit() }
        )

        Spacer(modifier = Modifier.height(12.dp))

        TextButton(onClick = onNext, modifier = Modifier.fillMaxWidth()) {
            Text(
                text = stringResource(R.string.ob_account_later),
                style = MaterialTheme.typography.titleMedium
            )
        }
        Text(
            text = stringResource(R.string.ob_account_later_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(20.dp))
    }
}

/** 主题色选择：点击色盘即时换肤；可跳过保持默认色。 */
@Composable
fun AccentStep(
    currentSeed: Int,
    onSelect: (Int) -> Unit,
    onSkip: () -> Unit,
    onContinue: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxSize()) {
        OnboardingHeading(
            title = stringResource(R.string.ob_accent_title),
            description = stringResource(R.string.ob_accent_desc),
            modifier = Modifier.padding(horizontal = 24.dp)
        )
        Spacer(modifier = Modifier.height(28.dp))

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            ONBOARDING_ACCENTS.chunked(3).forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    row.forEach { accent ->
                        val selected = accent.seedArgb == currentSeed
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .weight(1f)
                                .clip(MaterialTheme.shapes.medium)
                                .clickable { onSelect(accent.seedArgb) }
                                .padding(vertical = 8.dp)
                        ) {
                            val scale by animateFloatAsState(
                                targetValue = if (selected) 1.08f else 1f,
                                animationSpec = Motion.expressive(),
                                label = "accentSwatchScale"
                            )
                            Box(
                                modifier = Modifier
                                    .size(76.dp)
                                    .graphicsLayer { scaleX = scale; scaleY = scale }
                                    .clip(CircleShape)
                                    .background(Color(accent.seedArgb))
                                    .then(
                                        if (selected) {
                                            Modifier.border(
                                                3.dp,
                                                MaterialTheme.colorScheme.onSurface,
                                                CircleShape
                                            )
                                        } else Modifier
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = null,
                                        tint = onSwatch(Color(accent.seedArgb)),
                                        modifier = Modifier.size(30.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = stringResource(accent.nameRes) + if (accent.key == "sky")
                                    " · " + stringResource(R.string.ob_accent_default)
                                else "",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Text(
                text = stringResource(R.string.ob_accent_more),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(
                onClick = onSkip,
                modifier = Modifier.weight(1f)
            ) {
                Text(text = stringResource(R.string.ob_skip))
            }
            OnboardingPrimaryButton(
                text = stringResource(R.string.ob_continue),
                onClick = onContinue,
                modifier = Modifier.weight(1.6f)
            )
        }
    }
}

/** 完成页：设置摘要 + 「进入应用」按钮，点击位置作为涟漪动画圆心。 */
@Composable
fun FinishStep(
    languageName: String,
    signedIn: Boolean,
    accentSeed: Int,
    onEnter: (androidx.compose.ui.geometry.Offset) -> Unit,
    modifier: Modifier = Modifier
) {
    var buttonCenter by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
    val reduceMotion = rememberReduceMotion()
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }
    val scale by animateFloatAsState(
        targetValue = if (entered) 1f else 0.55f,
        animationSpec = if (reduceMotion) tween(0) else Motion.bouncy(),
        label = "finishCheckScale"
    )
    val contentAlpha by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = Motion.standard(if (reduceMotion) 0 else 280),
        label = "finishContentAlpha"
    )
    val displayMetrics = LocalContext.current.resources.displayMetrics
    val fallbackOrigin = androidx.compose.ui.geometry.Offset(
        displayMetrics.widthPixels / 2f,
        displayMetrics.heightPixels / 2f
    )

    val accent = findOnboardingAccent(
        ONBOARDING_ACCENTS.firstOrNull { it.seedArgb == accentSeed }?.key
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer { alpha = contentAlpha }
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(48.dp))

        // 勾选徽章放在圆形裁切之外，避免被父圆裁掉半截；整组一起做弹性入场
        Box(
            modifier = Modifier
                .size(120.dp)
                .graphicsLayer { scaleX = scale; scaleY = scale }
        ) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_launcher_foreground),
                    contentDescription = null,
                    modifier = Modifier.size(84.dp)
                )
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
                    .border(3.dp, MaterialTheme.colorScheme.surface, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(30.dp))
        Text(
            text = stringResource(R.string.ob_finish_title),
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = stringResource(R.string.ob_finish_desc),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(32.dp))

        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp)) {
                SummaryRow(
                    label = stringResource(
                        R.string.ob_finish_summary_language,
                        languageName
                    )
                )
                SummaryRow(
                    label = stringResource(
                        R.string.ob_finish_summary_account,
                        stringResource(
                            if (signedIn) R.string.ob_finish_account_signed
                            else R.string.ob_finish_account_later
                        )
                    )
                )
                SummaryRow(
                    label = stringResource(R.string.ob_finish_summary_accent, stringResource(accent.nameRes)),
                    swatch = Color(accent.seedArgb)
                )
            }
        }

        Spacer(modifier = Modifier.weight(1f))
        Spacer(modifier = Modifier.height(24.dp))

        OnboardingPrimaryButton(
            text = stringResource(R.string.ob_finish_enter),
            onClick = {
                val origin = buttonCenter
                onEnter(if (origin == androidx.compose.ui.geometry.Offset.Zero) fallbackOrigin else origin)
            },
            modifier = Modifier
                .onGloballyPositioned { coordinates ->
                    val pos = coordinates.positionInRoot()
                    buttonCenter = androidx.compose.ui.geometry.Offset(
                        pos.x + coordinates.size.width / 2f,
                        pos.y + coordinates.size.height / 2f
                    )
                }
                .padding(bottom = 24.dp)
        )
    }
}

@Composable
private fun SummaryRow(label: String, swatch: Color? = null) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (swatch != null) {
            Box(
                modifier = Modifier
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(swatch)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Medium
        )
    }
}

/** 与登录页一致的呼号大写显示变换。 */
private class UppercaseTransformation : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        return TransformedText(AnnotatedString(text.text.uppercase()), OffsetMapping.Identity)
    }
}

/** 在亮色主题色圆盘上用深色勾，暗色圆盘上用白色勾。 */
private fun onSwatch(color: Color): Color {
    val luminance = 0.2126f * color.red + 0.7152f * color.green + 0.0722f * color.blue
    return if (luminance > 0.62f) Color(0xFF10202C) else Color.White
}
