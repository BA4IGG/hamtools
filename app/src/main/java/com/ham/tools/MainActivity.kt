package com.ham.tools

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.ham.tools.data.onboarding.OnboardingLocale
import com.ham.tools.data.onboarding.OnboardingSession
import com.ham.tools.data.onboarding.systemLanguageTags
import com.ham.tools.data.preferences.UserPreferences
import com.ham.tools.data.qsl.QslNotifier
import com.ham.tools.data.preferences.settingsDataStore
import com.ham.tools.ui.theme.HamToolsTheme
import com.ham.tools.util.FrameRateBoost
import com.ham.tools.util.FrameRateController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()
    private val preferences by lazy { UserPreferences(settingsDataStore) }
    private val boost by lazy { FrameRateBoost(this) }

    /** 上次套用界面语言时的系统首选语言，用于感知系统语言切换。 */
    private var appliedSystemLanguageTag: String? = null

    /** 冷启动第一帧就套用用户选好的界面语言，避免先闪一下默认简体中文。 */
    override fun attachBaseContext(newBase: Context) {
        appliedSystemLanguageTag = systemLanguageTags(newBase).firstOrNull()
        super.attachBaseContext(OnboardingLocale.attachBase(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleOpenQsl(intent)
        // 应用层：告诉系统本 App 想跑多少帧（60Hz 屏会自动跳过）
        FrameRateController.apply(this)
        // 部分 ROM 会在窗口真正显示后重置窗口属性，首帧之后再补一次
        window.decorView.post { FrameRateController.apply(this) }
        watchRefreshBoost()
        setContent {
            val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
            val dynamicColor by viewModel.dynamicColor.collectAsStateWithLifecycle()
            val accentSeed by viewModel.accentSeed.collectAsStateWithLifecycle()
            val accentVariant by viewModel.accentVariant.collectAsStateWithLifecycle()
            val session by viewModel.session.collectAsStateWithLifecycle()
            val authState by viewModel.authState.collectAsStateWithLifecycle()
            val openQsl by viewModel.openQsl.collectAsStateWithLifecycle()
            val onboardingCompleted by viewModel.onboardingCompleted.collectAsStateWithLifecycle()
            val onboardingStep by viewModel.onboardingStep.collectAsStateWithLifecycle()
            val onboardingLanguage by viewModel.onboardingLanguage.collectAsStateWithLifecycle()
            val languageSelectionCode by viewModel.languageSelectionCode.collectAsStateWithLifecycle()
            val effectiveLanguageCode = onboardingLanguage.code

            val changeLanguage: (String) -> Unit = { code ->
                viewModel.setOnboardingLanguage(code)
                // 传 Activity 而非 Application：API 33 以下需要 recreate 才能套用新语言
                OnboardingLocale.select(this@MainActivity, code)
            }

            val onboarding = if (onboardingCompleted) null else OnboardingSession(
                step = onboardingStep,
                language = onboardingLanguage,
                selectedLanguageCode = languageSelectionCode,
                agreementAccepted = viewModel.hasAcceptedOnboardingAgreement(),
                onStepChange = viewModel::setOnboardingStep,
                onLanguageChange = changeLanguage,
                onAgreementChange = viewModel::setOnboardingAgreement,
                onAccentSelect = viewModel::setOnboardingAccent,
                onEnterApp = viewModel::completeOnboarding
            )

            HamToolsTheme(
                themeMode = themeMode,
                dynamicColor = dynamicColor,
                accentSeed = accentSeed,
                accentVariant = accentVariant
            ) {
                HamToolsApp(
                    themeMode = themeMode,
                    dynamicColor = dynamicColor,
                    accentSeed = accentSeed,
                    accentVariant = accentVariant,
                    languageCode = languageSelectionCode,
                    effectiveLanguageCode = effectiveLanguageCode,
                    onLanguageChange = changeLanguage,
                    onThemeModeChange = viewModel::setThemeMode,
                    onDynamicColorChange = viewModel::setDynamicColor,
                    onAccentChange = viewModel::setAccent,
                    session = session,
                    authState = authState,
                    onLogin = viewModel::login,
                    onRegister = viewModel::register,
                    onLogout = viewModel::logout,
                    onClearAuthError = viewModel::clearAuthError,
                    onSessionRefresh = viewModel::refreshSession,
                    onReplayOnboarding = viewModel::replayOnboarding,
                    openQsl = openQsl,
                    onOpenQslConsumed = viewModel::consumeOpenQsl,
                    onboarding = onboarding
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleOpenQsl(intent)
    }

    /** 通知点击会带 open_qsl 标记；读完立刻移除，避免旋转屏幕后重复跳转。 */
    private fun handleOpenQsl(intent: Intent?) {
        if (intent?.getBooleanExtra(QslNotifier.EXTRA_OPEN_QSL, false) == true) {
            viewModel.requestOpenQsl()
            intent.removeExtra(QslNotifier.EXTRA_OPEN_QSL)
        }
    }

    override fun onPause() {
        super.onPause()
        boost.onBackground()
    }

    override fun onResume() {
        super.onResume()
        // 回到前台时重申一次偏好，防止系统在切后台期间把刷新率收回去
        FrameRateController.apply(this)
        boost.onForeground()
        // 部分 ROM 修改系统语言后不重建 Activity：在这里补一次同步与重建
        val currentTag = systemLanguageTags(this).firstOrNull()
        viewModel.syncSystemLanguage()
        if (currentTag != appliedSystemLanguageTag && viewModel.followsSystemLanguage()) {
            appliedSystemLanguageTag = currentTag
            recreate()
        }
    }

    /**
     * 监听用户的「提升到最高帧率」开关。
     *
     * 用 repeatOnLifecycle 而不是在 onResume 里读一次：开关拨动时 Activity 仍在前台，
     * 不触发生命周期回调，只有数据驱动才能立刻生效。
     */
    private fun watchRefreshBoost() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                preferences.refreshBoost.collect { enabled ->
                    applyBoost(enabled)
                }
            }
        }
    }

    /** 写系统设置是阻塞 IPC，放到 IO 线程，别拖慢首帧。 */
    private suspend fun applyBoost(enabled: Boolean) {
        withContext(Dispatchers.IO) {
            val targetHz = FrameRateController.probe(this@MainActivity).targetHz
            if (enabled && targetHz > 0f) {
                boost.setTarget(targetHz)
            } else {
                boost.clearTarget()
            }
        }
    }
}
