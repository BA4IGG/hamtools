package com.ham.tools

import android.app.Application
import android.content.pm.PackageInfo
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ham.tools.data.onboarding.OnboardingLanguage
import com.ham.tools.data.onboarding.OnboardingLocale
import com.ham.tools.data.onboarding.OnboardingPrefs
import com.ham.tools.data.onboarding.OnboardingStep
import com.ham.tools.data.onboarding.ONBOARDING_ACCENTS
import com.ham.tools.data.onboarding.findOnboardingLanguage
import com.ham.tools.data.onboarding.isFollowSystemLanguage
import com.ham.tools.data.onboarding.needsOnboarding
import com.ham.tools.data.preferences.UserPreferences
import com.ham.tools.data.preferences.settingsDataStore
import com.ham.tools.data.remote.AuthErrorCode
import com.ham.tools.data.remote.AuthRepository
import com.ham.tools.data.remote.AuthResult
import com.ham.tools.data.remote.UserSession
import com.ham.tools.ui.theme.DEFAULT_ACCENT_SEED
import com.ham.tools.ui.theme.M3Variant
import com.ham.tools.ui.theme.ThemeMode
import com.ham.tools.util.AppStrings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.launch

/** 登录/注册这类异步操作的界面状态。 */
data class AuthUiState(
    val inFlight: Boolean = false,
    val error: AuthErrorCode? = null
)

/** 应用级界面状态：主题偏好与账号登录态，均持久化在本地。 */
class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val userPreferences = UserPreferences(application.settingsDataStore)
    private val authRepository = AuthRepository()
    private val onboardingPrefs = OnboardingPrefs(application)

    init {
        AppStrings.init(application)
    }

    private val installInfo: PackageInfo = try {
        @Suppress("DEPRECATION")
        application.packageManager.getPackageInfo(application.packageName, 0)
    } catch (_: Exception) {
        PackageInfo().apply {
            firstInstallTime = 0L
            lastUpdateTime = 0L
        }
    }

    /**
     * 首次安装引导是否已完成。
     *
     * 初值先用同步偏好快速判断，避免异步读 DataStore 时出现一帧闪烁；
     * 随后再用历史偏好做二次确认，确保「清除数据待激活」与「覆盖升级老用户」都能正确区分。
     */
    private val _onboardingCompleted = MutableStateFlow(
        !needsOnboarding(
            completed = onboardingPrefs.completed,
            firstInstallTime = installInfo.firstInstallTime,
            lastUpdateTime = installInfo.lastUpdateTime,
            hasPriorPreferences = false,
            recordedInstallTime = onboardingPrefs.installFingerprint,
            stepIndex = onboardingPrefs.stepIndex,
            forced = onboardingPrefs.forceOnboarding
        )
    )
    val onboardingCompleted: StateFlow<Boolean> = _onboardingCompleted.asStateFlow()

    private val _onboardingStep = MutableStateFlow(
        OnboardingStep.fromIndex(onboardingPrefs.stepIndex)
    )
    val onboardingStep: StateFlow<OnboardingStep> = _onboardingStep.asStateFlow()

    private val _onboardingLanguage = MutableStateFlow(
        findOnboardingLanguage(onboardingPrefs.effectiveLanguageCode)
    )
    val onboardingLanguage: StateFlow<OnboardingLanguage> = _onboardingLanguage.asStateFlow()

    private val _languageSelectionCode = MutableStateFlow(onboardingPrefs.languageCode)
    val languageSelectionCode: StateFlow<String> = _languageSelectionCode.asStateFlow()

    init {
        // 首次启动默认「跟随系统」，随系统首选语言自动切换；用户手动选过则固定该语言
        onboardingPrefs.ensureDefaultLanguage()
        viewModelScope.launch {
            userPreferences.hasAnyPreferences.take(1).collect { hasPrior ->
                val recorded = onboardingPrefs.installFingerprint
                val stepIndex = onboardingPrefs.stepIndex
                val show = needsOnboarding(
                    completed = onboardingPrefs.completed,
                    firstInstallTime = installInfo.firstInstallTime,
                    lastUpdateTime = installInfo.lastUpdateTime,
                    hasPriorPreferences = hasPrior,
                    recordedInstallTime = recorded,
                    stepIndex = stepIndex,
                    forced = onboardingPrefs.forceOnboarding
                )
                if (installInfo.firstInstallTime > 0L &&
                    (recorded != installInfo.firstInstallTime || !show)
                ) {
                    // 记下本次安装指纹；指纹变化时说明是卸载重装，需从头激活
                    onboardingPrefs.installFingerprint = installInfo.firstInstallTime
                    if (recorded > 0L && recorded != installInfo.firstInstallTime && show) {
                        onboardingPrefs.completed = false
                        _onboardingStep.value = OnboardingStep.WELCOME
                        onboardingPrefs.stepIndex = OnboardingStep.WELCOME.index
                    }
                }
                if (!show) {
                    onboardingPrefs.completed = true
                    onboardingPrefs.forceOnboarding = false
                    _onboardingCompleted.value = true
                } else {
                    _onboardingCompleted.value = false
                }
            }
        }
    }

    val themeMode: StateFlow<ThemeMode> = userPreferences.themeMode
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = ThemeMode.SYSTEM
        )

    val dynamicColor: StateFlow<Boolean> = userPreferences.dynamicColor
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = false
        )

    val accentSeed: StateFlow<Int> = userPreferences.accentSeed
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = DEFAULT_ACCENT_SEED
        )

    val accentVariant: StateFlow<M3Variant> = userPreferences.accentVariant
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = M3Variant.TONAL_SPOT
        )

    val session: StateFlow<UserSession?> = userPreferences.session
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = null
        )

    private val _authState = MutableStateFlow(AuthUiState())
    val authState: StateFlow<AuthUiState> = _authState.asStateFlow()

    /** 通知点击后请求打开 QSL 板块；用 StateFlow 而不是一次性事件，避免重组时丢失。 */
    private val _openQsl = MutableStateFlow(false)
    val openQsl: StateFlow<Boolean> = _openQsl.asStateFlow()

    fun requestOpenQsl() {
        _openQsl.value = true
    }

    fun consumeOpenQsl() {
        _openQsl.value = false
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { userPreferences.setThemeMode(mode) }
    }

    fun setDynamicColor(enabled: Boolean) {
        viewModelScope.launch { userPreferences.setDynamicColor(enabled) }
    }

    fun setAccent(seed: Int, variant: M3Variant) {
        viewModelScope.launch { userPreferences.setAccent(seed, variant) }
    }

    fun setOnboardingStep(step: OnboardingStep) {
        onboardingPrefs.stepIndex = step.index
        _onboardingStep.value = step
    }

    fun setOnboardingLanguage(code: String) {
        onboardingPrefs.languageCode = code
        _languageSelectionCode.value = code
        _onboardingLanguage.value = findOnboardingLanguage(onboardingPrefs.effectiveLanguageCode)
    }

    /** 系统首选语言变化后刷新当前生效语言（仅「跟随系统」模式会变化）。 */
    fun syncSystemLanguage() {
        val resolved = findOnboardingLanguage(onboardingPrefs.effectiveLanguageCode)
        if (_onboardingLanguage.value != resolved) {
            _onboardingLanguage.value = resolved
        }
    }

    fun followsSystemLanguage(): Boolean = isFollowSystemLanguage(_languageSelectionCode.value)

    fun setOnboardingAgreement(accepted: Boolean) {
        onboardingPrefs.agreementAccepted = accepted
    }

    fun hasAcceptedOnboardingAgreement(): Boolean = onboardingPrefs.agreementAccepted

    /**
     * 引导页选主题色：关闭动态取色，并用 TONAL_SPOT 保留种子色本身色相
     * （EXPRESSIVE 会大幅旋转色相，导致选蓝显绿、选绿显棕，看起来像没生效）。
     * Expressive 风格仍由排版、形状与弹簧动效承载。
     */
    fun setOnboardingAccent(seed: Int) {
        setDynamicColor(false)
        setAccent(seed, M3Variant.TONAL_SPOT)
        onboardingPrefs.accentKey = ONBOARDING_ACCENTS.firstOrNull { it.seedArgb == seed }?.key
    }

    fun completeOnboarding() {
        onboardingPrefs.completed = true
        onboardingPrefs.forceOnboarding = false
        onboardingPrefs.stepIndex = OnboardingStep.WELCOME.index
        if (installInfo.firstInstallTime > 0L) {
            onboardingPrefs.installFingerprint = installInfo.firstInstallTime
        }
        _onboardingCompleted.value = true
    }

    /** 从关于页主动重看首次引导；不影响语言、账号与主题色偏好。 */
    fun replayOnboarding() {
        onboardingPrefs.requestReplay()
        _onboardingStep.value = OnboardingStep.WELCOME
        _onboardingCompleted.value = false
    }

    fun clearAuthError() {
        _authState.value = _authState.value.copy(error = null)
    }

    /** 呼号 + 密码登录，成功后本地保存令牌。 */
    fun login(callsign: String, password: String) {
        viewModelScope.launch {
            _authState.value = AuthUiState(inFlight = true)
            val result = authRepository.login(callsign, password)
            _authState.value = when (result) {
                is AuthResult.Success -> {
                    userPreferences.saveSession(result.value)
                    AuthUiState()
                }
                is AuthResult.Failure -> AuthUiState(error = result.code)
            }
        }
    }

    /** 呼号注册，成功后直接登录。 */
    fun register(callsign: String, password: String, nickname: String) {
        viewModelScope.launch {
            _authState.value = AuthUiState(inFlight = true)
            val result = authRepository.register(callsign, password, nickname)
            _authState.value = when (result) {
                is AuthResult.Success -> {
                    userPreferences.saveSession(result.value)
                    AuthUiState()
                }
                is AuthResult.Failure -> AuthUiState(error = result.code)
            }
        }
    }

    fun logout() {
        viewModelScope.launch { userPreferences.clearSession() }
    }

    /** 冷启动校验：令牌失效就清掉本地登录态。 */
    fun refreshSession() {
        val current = session.value ?: return
        viewModelScope.launch {
            when (val result = authRepository.fetchProfile(current.token)) {
                is AuthResult.Success -> userPreferences.saveSession(
                    current.copy(profile = result.value)
                )
                is AuthResult.Failure -> {
                    if (result.code in INVALID_TOKEN_CODES) {
                        userPreferences.clearSession()
                    }
                }
            }
        }
    }

    companion object {
        private val INVALID_TOKEN_CODES = setOf(
            AuthErrorCode.NO_TOKEN,
            AuthErrorCode.TOKEN_EXPIRED,
            AuthErrorCode.NO_USER
        )
    }
}
