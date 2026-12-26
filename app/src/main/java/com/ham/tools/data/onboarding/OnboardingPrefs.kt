package com.ham.tools.data.onboarding

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import android.os.LocaleList
import java.util.Locale

/**
 * 首次引导与界面语言的轻量持久化。
 *
 * 这里刻意使用 SharedPreferences 而不是 DataStore：
 * Activity.attachBaseContext() 是同步调用、发生在 DataStore 初始化之前，
 * 只有同步读取才能在冷启动第一帧就套用用户选好的语言，避免先闪一下简体中文。
 * 只存非敏感的引导状态，账号令牌等仍留在 DataStore。
 */
class OnboardingPrefs(
    context: Context,
    private val systemTagsProvider: () -> List<String> = {
        systemLanguageTags(context.applicationContext)
    }
) {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    /** 每次读取都取当前系统首选语言，系统语言切换后不会停留在旧值。 */
    private val systemTags: List<String> get() = systemTagsProvider()

    var completed: Boolean
        get() = prefs.getBoolean(KEY_COMPLETED, false)
        set(value) = prefs.edit().putBoolean(KEY_COMPLETED, value).apply()

    var stepIndex: Int
        get() = prefs.getInt(KEY_STEP, OnboardingStep.WELCOME.index)
        set(value) = prefs.edit().putInt(KEY_STEP, value).apply()

    /** 用户是否已保存过语言模式（含默认的「跟随系统」）。 */
    val hasLanguagePreference: Boolean
        get() = prefs.contains(KEY_LANGUAGE)

    /** 用户选择的语言模式：具体语言代码，或 [LANGUAGE_FOLLOW_SYSTEM]。 */
    var languageCode: String
        get() = prefs.getString(KEY_LANGUAGE, null) ?: LANGUAGE_FOLLOW_SYSTEM
        set(value) = prefs.edit().putString(KEY_LANGUAGE, value).apply()

    /** 当前实际生效的语言代码；「跟随系统」每次都按最新系统首选语言解析。 */
    val effectiveLanguageCode: String
        get() = resolveLanguageCode(languageCode, systemTags)

    /** 是否处于跟随系统模式。 */
    val followsSystem: Boolean
        get() = isFollowSystemLanguage(prefs.getString(KEY_LANGUAGE, null))

    /** 首次启动还没有语言偏好时，默认进入「跟随系统」模式，之后随系统语言同步切换。 */
    fun ensureDefaultLanguage() {
        if (!hasLanguagePreference) {
            languageCode = LANGUAGE_FOLLOW_SYSTEM
        }
    }

    var agreementAccepted: Boolean
        get() = prefs.getBoolean(KEY_AGREEMENT, false)
        set(value) = prefs.edit().putBoolean(KEY_AGREEMENT, value).apply()

    var accentKey: String?
        get() = prefs.getString(KEY_ACCENT, null)
        set(value) = prefs.edit().putString(KEY_ACCENT, value).apply()

    /** 首次运行引导时记下的 PackageInfo.firstInstallTime，用于识别卸载重装。 */
    var installFingerprint: Long
        get() = prefs.getLong(KEY_INSTALL_FINGERPRINT, 0L)
        set(value) = prefs.edit().putLong(KEY_INSTALL_FINGERPRINT, value).apply()

    /** 用户主动点「重看首次引导」时置位，完成引导后清除。 */
    var forceOnboarding: Boolean
        get() = prefs.getBoolean(KEY_FORCE_ONBOARDING, false)
        set(value) = prefs.edit().putBoolean(KEY_FORCE_ONBOARDING, value).apply()

    /** 清除引导状态并强制从欢迎页重新播放一次（保留已选定的界面语言）。 */
    fun requestReplay() {
        val language = prefs.getString(KEY_LANGUAGE, null)
        prefs.edit().clear().apply()
        prefs.edit().putBoolean(KEY_FORCE_ONBOARDING, true).apply()
        if (language != null) {
            prefs.edit().putString(KEY_LANGUAGE, language).apply()
        }
    }

    companion object {
        const val PREFS_NAME = "ham_onboarding"
        private const val KEY_COMPLETED = "onboarding_completed"
        private const val KEY_STEP = "onboarding_step"
        private const val KEY_LANGUAGE = "onboarding_language"
        private const val KEY_AGREEMENT = "onboarding_agreement"
        private const val KEY_ACCENT = "onboarding_accent"
        private const val KEY_INSTALL_FINGERPRINT = "install_fingerprint"
        private const val KEY_FORCE_ONBOARDING = "force_onboarding"
    }
}

/**
 * 读取真正的系统语言偏好列表，用于首次启动预选欢迎页默认语言与冷启动第一帧的资源。
 *
 * 注意不能用 LocaleList.getDefault()：API 33+ 的 per-app 语言会改变它的返回值，
 * 导致清掉偏好后仍读回上一次选过的应用语言，而不是系统语言。
 */
fun systemLanguageTags(context: Context): List<String> {
    val locales: LocaleList = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val manager = context.getSystemService(Context.LOCALE_SERVICE)
        @Suppress("DEPRECATION")
        if (manager is android.app.LocaleManager) manager.systemLocales else LocaleList.getDefault()
    } else {
        @Suppress("DEPRECATION")
        Resources.getSystem().configuration.getLocales()
    }
    return (0 until locales.size()).map { index -> locales.get(index).toLanguageTag() }
}

/** 应用级语言切换工具：把用户选的语言同时作用到资源与系统应用语言列表。 */
object OnboardingLocale {

    /** 在 attachBaseContext 中按当前生效语言包装 Context，保证冷启动第一帧就是所选语言。 */
    fun attachBase(context: Context): Context {
        val prefs = OnboardingPrefs(context)
        val tag = findOnboardingLanguage(prefs.effectiveLanguageCode).localeTag
        val locale = Locale.forLanguageTag(tag)
        val configuration = Configuration(context.resources.configuration)
        configuration.setLocale(locale)
        configuration.setLayoutDirection(locale)
        return context.createConfigurationContext(configuration)
    }

    /**
     * 切换语言并持久化。
     *
     * [LANGUAGE_FOLLOW_SYSTEM] 会清空应用级语言覆盖，让系统首选语言直接驱动界面，
     * 之后系统语言变化时自动同步；选择具体语言则固定为该语言。
     * API 33+ 写入 LocaleManager 后由系统自动重建 Activity；
     * 更低版本手动 recreate，让 attachBaseContext 立即套用新语言。
     */
    fun select(context: Context, code: String) {
        val prefs = OnboardingPrefs(context)
        prefs.languageCode = code
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val localeManager = context.getSystemService(Context.LOCALE_SERVICE)
            @Suppress("DEPRECATION")
            if (localeManager is android.app.LocaleManager) {
                localeManager.applicationLocales = if (isFollowSystemLanguage(code)) {
                    LocaleList.getEmptyLocaleList()
                } else {
                    LocaleList.forLanguageTags(findOnboardingLanguage(code).localeTag)
                }
            }
        } else {
            context.findActivity()?.recreate()
        }
    }

    private fun Context.findActivity(): Activity? {
        var current: Context = this
        while (current is ContextWrapper) {
            if (current is Activity) return current
            current = current.baseContext ?: return null
        }
        return null
    }
}
