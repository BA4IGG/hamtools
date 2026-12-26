package com.ham.tools.data.onboarding

/**
 * 首次安装引导会话。
 *
 * [language] 为当前实际生效的语言，[selectedLanguageCode] 为用户在列表中选中的模式
 * （具体代码或 [LANGUAGE_FOLLOW_SYSTEM]）。
 * [onEnterApp] 只在涟漪动画铺满屏幕之后调用，确保主页已经就绪、且不会有更新弹窗抢在引导前面出现。
 */
data class OnboardingSession(
    val step: OnboardingStep,
    val language: OnboardingLanguage,
    val selectedLanguageCode: String = LANGUAGE_FOLLOW_SYSTEM,
    val agreementAccepted: Boolean,
    val onStepChange: (OnboardingStep) -> Unit,
    val onLanguageChange: (String) -> Unit,
    val onAgreementChange: (Boolean) -> Unit,
    val onAccentSelect: (Int) -> Unit,
    val onEnterApp: () -> Unit
)
