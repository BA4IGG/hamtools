package com.ham.tools

import com.ham.tools.data.onboarding.LANGUAGE_FOLLOW_SYSTEM
import com.ham.tools.data.onboarding.ONBOARDING_ACCENTS
import com.ham.tools.data.onboarding.ONBOARDING_LANGUAGES
import com.ham.tools.data.onboarding.OnboardingStep
import com.ham.tools.data.onboarding.UPGRADE_GAP_MS
import com.ham.tools.data.onboarding.findOnboardingAccent
import com.ham.tools.data.onboarding.findOnboardingLanguage
import com.ham.tools.data.onboarding.isFollowSystemLanguage
import com.ham.tools.data.onboarding.isSimplifiedChineseLanguage
import com.ham.tools.data.onboarding.matchSystemLanguage
import com.ham.tools.data.onboarding.needsOnboarding
import com.ham.tools.data.onboarding.resolveLanguageCode
import com.ham.tools.data.onboarding.rippleRadius
import com.ham.tools.data.onboarding.shouldAutoAdvanceAfterLogin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 首次安装引导的纯 JVM 逻辑测试。 */
class OnboardingTest {

    @Test
    fun freshInstall_showsOnboarding() {
        assertTrue(
            needsOnboarding(
                completed = false,
                firstInstallTime = 1_700_000_000_000L,
                lastUpdateTime = 1_700_000_000_000L,
                hasPriorPreferences = false
            )
        )
    }

    @Test
    fun completedOnboarding_neverShowsAgain() {
        assertFalse(
            needsOnboarding(
                completed = true,
                firstInstallTime = 1L,
                lastUpdateTime = 1L,
                hasPriorPreferences = false
            )
        )
    }

    @Test
    fun upgradedUserWithPriorPreferences_doesNotShow() {
        val first = 1_700_000_000_000L
        assertFalse(
            needsOnboarding(
                completed = false,
                firstInstallTime = first,
                lastUpdateTime = first + UPGRADE_GAP_MS,
                hasPriorPreferences = true
            )
        )
    }

    @Test
    fun upgradedUserWithInstallGap_butNoPreferences_stillShows() {
        // 清除数据不会重置 firstInstallTime，也不能再靠时间差把它判成老用户
        val first = 1_700_000_000_000L
        assertTrue(
            needsOnboarding(
                completed = false,
                firstInstallTime = first,
                lastUpdateTime = first + 45L * 24 * 60 * 60 * 1000,
                hasPriorPreferences = false
            )
        )
    }

    @Test
    fun preferencesWrittenDuringFreshInstall_doNotSkipOnboarding() {
        val first = 1_700_000_000_000L
        assertTrue(
            needsOnboarding(
                completed = false,
                firstInstallTime = first,
                lastUpdateTime = first,
                hasPriorPreferences = true
            )
        )
    }

    @Test
    fun installFingerprintChanged_showsOnboarding_evenIfCompletedRestored() {
        val newInstall = 1_800_000_000_000L
        assertTrue(
            needsOnboarding(
                completed = true,
                firstInstallTime = newInstall,
                lastUpdateTime = newInstall,
                hasPriorPreferences = true,
                recordedInstallTime = 1_700_000_000_000L
            )
        )
    }

    @Test
    fun pausedMidFlow_showsOnboarding_evenOnUpgradedInstall() {
        val first = 1_700_000_000_000L
        assertTrue(
            needsOnboarding(
                completed = false,
                firstInstallTime = first,
                lastUpdateTime = first + UPGRADE_GAP_MS,
                hasPriorPreferences = true,
                stepIndex = OnboardingStep.LANGUAGE.index
            )
        )
    }

    @Test
    fun forcedReplay_showsOnboarding_evenIfCompleted() {
        val first = 1_700_000_000_000L
        assertTrue(
            needsOnboarding(
                completed = true,
                firstInstallTime = first,
                lastUpdateTime = first + UPGRADE_GAP_MS,
                hasPriorPreferences = true,
                forced = true
            )
        )
    }

    @Test
    fun stepOrder_andNavigation() {
        assertEquals(
            listOf(
                OnboardingStep.WELCOME,
                OnboardingStep.LANGUAGE,
                OnboardingStep.AGREEMENT,
                OnboardingStep.ACCOUNT,
                OnboardingStep.ACCENT,
                OnboardingStep.FINISH
            ),
            OnboardingStep.entries
        )
        assertEquals(OnboardingStep.LANGUAGE, OnboardingStep.WELCOME.next())
        assertEquals(OnboardingStep.WELCOME, OnboardingStep.LANGUAGE.previous())
        assertNull(OnboardingStep.WELCOME.previous())
        assertNull(OnboardingStep.FINISH.next())
        assertEquals(OnboardingStep.FINISH, OnboardingStep.fromIndex(5))
        assertEquals(OnboardingStep.WELCOME, OnboardingStep.fromIndex(99))
    }

    @Test
    fun languageOptions_coverTop20Countries_andRegionWording() {
        assertEquals(17, ONBOARDING_LANGUAGES.size)
        assertEquals(
            listOf(
                "zh_cn", "zh_hk", "zh_tw", "en", "ja", "pt_br", "de", "th", "id",
                "it", "ru", "tr", "es", "ko", "hi", "pl", "fr"
            ),
            ONBOARDING_LANGUAGES.map { it.code }
        )
        assertEquals(17, ONBOARDING_LANGUAGES.map { it.code }.toSet().size)
        assertEquals(17, ONBOARDING_LANGUAGES.map { it.localeTag }.toSet().size)
        assertEquals(listOf("zh-CN", "zh-HK", "zh-TW", "en"), ONBOARDING_LANGUAGES.take(4).map { it.localeTag })
        assertTrue(ONBOARDING_LANGUAGES[1].subtitle.contains("中國香港"))
        assertTrue(ONBOARDING_LANGUAGES[2].subtitle.contains("中國台灣"))
        // 国家/地区描述使用该语言自身的写法，不出现中文国名
        val nativeSubtitles = mapOf(
            "ja" to "日本", "pt_br" to "Brasil", "de" to "Deutschland",
            "th" to "ประเทศไทย", "id" to "Indonesia", "it" to "Italia",
            "ru" to "Россия", "tr" to "Türkiye", "es" to "España / Argentina",
            "ko" to "한국", "hi" to "भारत", "pl" to "Polska",
            "fr" to "France / Canada"
        )
        nativeSubtitles.forEach { (code, expected) ->
            assertEquals(code, expected, findOnboardingLanguage(code).subtitle)
        }
        listOf("德国", "泰国", "巴西", "印度尼西亚", "意大利", "俄罗斯", "土耳其",
            "韩国", "印度", "波兰", "法国", "西班牙", "西班牙 / 阿根廷", "法国 / 加拿大")
            .forEach { chineseName ->
                assertTrue(
                    "language list still contains Chinese country name $chineseName",
                    ONBOARDING_LANGUAGES.drop(4).none { it.subtitle == chineseName }
                )
            }
        assertEquals(ONBOARDING_LANGUAGES.first(), findOnboardingLanguage("unknown"))
        assertEquals("en", findOnboardingLanguage("en").code)
        assertTrue(isFollowSystemLanguage(LANGUAGE_FOLLOW_SYSTEM))
        assertTrue(isFollowSystemLanguage(null))
        assertFalse(isFollowSystemLanguage("ja"))
    }

    @Test
    fun accentPresets_includeDefaultBlue_andAreValidArgb() {
        assertEquals(6, ONBOARDING_ACCENTS.size)
        assertEquals(6, ONBOARDING_ACCENTS.map { it.key }.toSet().size)
        assertEquals("#66CCFF", ONBOARDING_ACCENTS.first().hex)
        assertEquals(0xFF66CCFF.toInt(), ONBOARDING_ACCENTS.first().seedArgb)
        assertTrue(ONBOARDING_ACCENTS.all { (it.seedArgb ushr 24) == 0xFF })
        assertEquals(ONBOARDING_ACCENTS.first(), findOnboardingAccent(null))
        assertEquals("lime", findOnboardingAccent("lime").key)
    }

    @Test
    fun accountStep_autoAdvancesOnlyOnNewLogin() {
        // 未登录 -> 登录成功：自动前进
        assertTrue(shouldAutoAdvanceAfterLogin(null, "token-new"))
        // 已登录用户从后续步骤返回：不自动弹走
        assertFalse(shouldAutoAdvanceAfterLogin("token-a", "token-a"))
        // 未拿到令牌：不前进
        assertFalse(shouldAutoAdvanceAfterLogin(null, null))
        // 已登录期间令牌刷新：也不应把用户弹走
        assertFalse(shouldAutoAdvanceAfterLogin("token-a", "token-refreshed"))
    }

    @Test
    fun rippleRadius_easesOut_andClamps() {
        assertEquals(0f, rippleRadius(0f, 1000f), 0.001f)
        assertEquals(1000f, rippleRadius(1f, 1000f), 0.001f)
        assertEquals(750f, rippleRadius(0.5f, 1000f), 0.001f)
        assertEquals(0f, rippleRadius(-0.5f, 1000f), 0.001f)
        assertEquals(1000f, rippleRadius(3f, 1000f), 0.001f)
    }

    @Test
    fun matchSystemLanguage_supportedLocales_pickMatchingVariant() {
        assertEquals("zh_cn", matchSystemLanguage(listOf("zh-CN")).code)
        assertEquals("zh_cn", matchSystemLanguage(listOf("zh-Hans-CN")).code)
        assertEquals("zh_cn", matchSystemLanguage(listOf("zh-SG")).code)
        assertEquals("zh_cn", matchSystemLanguage(listOf("zh")).code)
        assertEquals("zh_hk", matchSystemLanguage(listOf("zh-HK")).code)
        assertEquals("zh_hk", matchSystemLanguage(listOf("zh-MO")).code)
        assertEquals("zh_hk", matchSystemLanguage(listOf("zh-Hant")).code)
        assertEquals("zh_hk", matchSystemLanguage(listOf("zh-Hant-HK")).code)
        assertEquals("zh_tw", matchSystemLanguage(listOf("zh-TW")).code)
        assertEquals("zh_tw", matchSystemLanguage(listOf("zh-Hant-TW")).code)
        assertEquals("en", matchSystemLanguage(listOf("en")).code)
        assertEquals("en", matchSystemLanguage(listOf("en-US")).code)
        assertEquals("en", matchSystemLanguage(listOf("en-GB")).code)
    }

    @Test
    fun matchSystemLanguage_unsupportedOrEmpty_fallsBackToEnglish() {
        assertEquals("en", matchSystemLanguage(listOf("vi-VN")).code)
        assertEquals("en", matchSystemLanguage(listOf("nl-NL", "ar-SA")).code)
        assertEquals("en", matchSystemLanguage(emptyList()).code)
        assertEquals("en", matchSystemLanguage(listOf(null, "")).code)
    }

    @Test
    fun matchSystemLanguage_checksPrimaryLanguageOnly() {
        // 系统首选不受支持时直接 English，不回退到次要的受支持语言
        assertEquals("en", matchSystemLanguage(listOf("vi-VN", "zh-HK", "en-US")).code)
        assertEquals("en", matchSystemLanguage(listOf("ar-SA", "de-DE", "zh-CN")).code)
        // 系统首选受支持时按首选匹配
        assertEquals("zh_hk", matchSystemLanguage(listOf("zh-HK", "ja-JP", "en-US")).code)
        assertEquals("zh_tw", matchSystemLanguage(listOf("zh-TW", "en-US")).code)
        assertEquals("ja", matchSystemLanguage(listOf("ja-JP", "zh-HK", "en-US")).code)
    }

    @Test
    fun matchSystemLanguage_top20Countries_resolveToSupportedLanguages() {
        val expected = mapOf(
            "en-US" to "en",       // 1 美国
            "ja-JP" to "ja",       // 2 日本
            "zh-CN" to "zh_cn",    // 3 中国
            "en-GB" to "en",       // 4 英国
            "en-CA" to "en",       // 5 加拿大（英语）
            "fr-CA" to "fr",       // 5 加拿大（法语）
            "pt-BR" to "pt_br",    // 6 巴西
            "de-DE" to "de",       // 7 德国
            "th-TH" to "th",       // 8 泰国
            "id-ID" to "id",       // 9 印度尼西亚
            "it-IT" to "it",       // 10 意大利
            "ru-RU" to "ru",       // 11 俄罗斯
            "tr-TR" to "tr",       // 12 土耳其
            "es-ES" to "es",       // 13 西班牙
            "zh-TW" to "zh_tw",    // 14 中国台湾
            "ko-KR" to "ko",       // 15 韩国
            "hi-IN" to "hi",       // 16 印度
            "pl-PL" to "pl",       // 17 波兰
            "fr-FR" to "fr",       // 18 法国
            "en-AU" to "en",       // 19 澳大利亚
            "es-AR" to "es"        // 20 阿根廷
        )
        expected.forEach { (tag, code) ->
            assertEquals("system tag $tag", code, matchSystemLanguage(listOf(tag)).code)
        }
        // 葡萄牙其他地区、简体中文其他地区等也按主语言/文字合理归一
        assertEquals("pt_br", matchSystemLanguage(listOf("pt-PT")).code)
        assertEquals("zh_cn", matchSystemLanguage(listOf("zh-SG")).code)
        assertEquals("zh_hk", matchSystemLanguage(listOf("zh-MO")).code)
    }

    @Test
    fun resolveLanguageCode_followSystem_tracksSystemChange_butFixedChoiceStays() {
        val japanese = listOf("ja-JP")
        val german = listOf("de-DE")
        assertEquals("ja", resolveLanguageCode(LANGUAGE_FOLLOW_SYSTEM, japanese))
        assertEquals("de", resolveLanguageCode(LANGUAGE_FOLLOW_SYSTEM, german))
        assertEquals("de", resolveLanguageCode(null, german))
        assertEquals("de", resolveLanguageCode("legacy_unknown", german))
        // 固定语言不随系统语言改变
        assertEquals("zh_cn", resolveLanguageCode("zh_cn", german))
        assertEquals("fr", resolveLanguageCode("fr", japanese))
    }

    @Test
    fun examLanguageRestriction_onlySimplifiedChineseIsExempt() {
        assertTrue(isSimplifiedChineseLanguage("zh_cn"))
        assertFalse(isSimplifiedChineseLanguage("zh_hk"))
        assertFalse(isSimplifiedChineseLanguage("zh_tw"))
        assertFalse(isSimplifiedChineseLanguage("en"))
        assertFalse(isSimplifiedChineseLanguage(LANGUAGE_FOLLOW_SYSTEM))
        assertFalse(isSimplifiedChineseLanguage(null))
        ONBOARDING_LANGUAGES.filter { it.code != "zh_cn" }.forEach {
            assertFalse("${it.code} should trigger the language warning", isSimplifiedChineseLanguage(it.code))
        }
    }
}
