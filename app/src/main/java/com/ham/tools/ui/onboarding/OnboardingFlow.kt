package com.ham.tools.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.ham.tools.AuthUiState
import com.ham.tools.R
import com.ham.tools.data.onboarding.OnboardingSession
import com.ham.tools.data.onboarding.OnboardingStep
import com.ham.tools.data.onboarding.isFollowSystemLanguage
import com.ham.tools.data.remote.UserSession
import com.ham.tools.util.AppStrings

/**
 * Pixel 激活风格的首次安装引导容器。
 *
 * 六个步骤顺序推进，支持系统返回键与上一步按钮；步骤间用方向感知的横向滑动 + 淡入淡出，
 * 与全局 Material 3 Expressive 弹簧手感一致。
 */
@Composable
fun OnboardingFlow(
    session: OnboardingSession,
    authState: AuthUiState,
    userSession: UserSession?,
    accentSeed: Int,
    onLogin: (String, String) -> Unit,
    onRegister: (String, String, String) -> Unit,
    onClearAuthError: () -> Unit,
    onRequestEnter: (Offset) -> Unit,
    modifier: Modifier = Modifier
) {
    val step = session.step
    val reduceMotion = rememberReduceMotion()

    fun go(target: OnboardingStep?) {
        if (target != null) session.onStepChange(target)
    }

    // 欢迎页不响应返回，避免首次启动时被系统返回键意外退出
    BackHandler(enabled = step != OnboardingStep.WELCOME) {
        go(step.previous())
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // 顶部进度条 + 返回 / 跳过：避开状态栏，同时压到最紧凑，不挤占内容。
            // 欢迎页不套这一层，让它的渐变背景一直铺到屏幕顶端（沉浸式激活页）。
            if (step != OnboardingStep.WELCOME) {
                Column(modifier = Modifier.statusBarsPadding()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { go(step.previous()) },
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.ob_back),
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp),
                        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp)
                    ) {
                        repeat(OnboardingStep.entries.size) { index ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(4.dp)
                                    .background(
                                        color = if (index <= step.index) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.surfaceContainerHigh
                                        },
                                        shape = RoundedCornerShape(2.dp)
                                    )
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                }
            }

            AnimatedContent(
                targetState = step,
                modifier = Modifier
                    .weight(1f)
                    .navigationBarsPadding(),
                transitionSpec = {
                    if (reduceMotion) {
                        fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                    } else {
                        val slide = spring<IntOffset>(dampingRatio = 0.86f, stiffness = 380f)
                        if (targetState.index >= initialState.index) {
                            (slideInHorizontally(slide) { it / 8 } + fadeIn(tween(220))) togetherWith
                                (slideOutHorizontally(slide) { -it / 8 } + fadeOut(tween(180)))
                        } else {
                            (slideInHorizontally(slide) { -it / 8 } + fadeIn(tween(220))) togetherWith
                                (slideOutHorizontally(slide) { it / 8 } + fadeOut(tween(180)))
                        }
                    }
                },
                label = "onboardingStepTransition"
            ) { current ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { clip = true }
                ) {
                    when (current) {
                        OnboardingStep.WELCOME -> WelcomeStep(
                            onStart = { go(current.next()) }
                        )

                        OnboardingStep.LANGUAGE -> LanguageStep(
                            selectedCode = session.selectedLanguageCode,
                            detectedLanguageName = session.language.displayName,
                            onSelect = session.onLanguageChange,
                            onContinue = { go(current.next()) }
                        )

                        OnboardingStep.AGREEMENT -> AgreementStep(
                            initiallyAccepted = session.agreementAccepted,
                            onAcceptanceChange = session.onAgreementChange,
                            onContinue = { go(current.next()) }
                        )

                        OnboardingStep.ACCOUNT -> AccountStep(
                            uiState = authState,
                            session = userSession,
                            onLogin = onLogin,
                            onRegister = onRegister,
                            onClearError = onClearAuthError,
                            onNext = { go(current.next()) }
                        )

                        OnboardingStep.ACCENT -> AccentStep(
                            currentSeed = accentSeed,
                            onSelect = session.onAccentSelect,
                            onSkip = { go(current.next()) },
                            onContinue = { go(current.next()) }
                        )

                        OnboardingStep.FINISH -> FinishStep(
                            languageName = if (isFollowSystemLanguage(session.selectedLanguageCode)) {
                                stringResource(R.string.language_follow_system) +
                                    "（" + session.language.displayName + "）"
                            } else {
                                session.language.displayName +
                                    "（" + session.language.subtitle + "）"
                            },
                            signedIn = userSession != null,
                            accentSeed = accentSeed,
                            onEnter = onRequestEnter
                        )
                    }
                }
            }
        }
    }
}
