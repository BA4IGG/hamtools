package com.ham.tools.data.onboarding

/**
 * 首次安装引导的纯 JVM 模型与判定逻辑。
 *
 * 全部逻辑不依赖 Android 运行时，方便在本地 JVM 单测里覆盖
 * 「首次安装 / 老版本升级 / 已完成」三种场景与步骤流转。
 */

import java.util.Locale

/** 引导流程的六个步骤，顺序即用户点击推进的顺序。 */
enum class OnboardingStep {
    /** 欢迎动画 + 产品介绍 + 开始使用 */
    WELCOME,

    /** 语言选择 */
    LANGUAGE,

    /** 用户协议与隐私政策 */
    AGREEMENT,

    /** 登录 / 注册（可稍后） */
    ACCOUNT,

    /** 主题色选择（可跳过） */
    ACCENT,

    /** 进入应用 */
    FINISH;

    val index: Int get() = ordinal

    fun next(): OnboardingStep? = entries.getOrNull(ordinal + 1)
    fun previous(): OnboardingStep? = entries.getOrNull(ordinal - 1)

    companion object {
        fun fromIndex(index: Int): OnboardingStep = entries.getOrNull(index) ?: WELCOME
    }
}

/**
 * 引导与设置页可选语言。
 *
 * 语种依据全球持证业余无线电爱好者数量前 20 名国家/地区确定
 * （4X4XM《Amateur Radio Operators by Country》2026 版，结合 ARRL / MIC /
 * Bundesnetzagentur / Ofcom / CRAC 等各国监管数据；IARU 已于 2000 年后停止全球汇总）：
 * 美国、日本、中国、英国、加拿大、巴西、德国、泰国、印度尼西亚、意大利、
 * 俄罗斯、土耳其、西班牙、中国台湾、韩国、印度、波兰、法国、澳大利亚、阿根廷。
 * 去重后得到 13 种新增语种，加上原有简体中文 / 繁體中文（中國香港、中國台灣）/ English，
 * 共 17 种界面语言；中国香港保留为既有选项，不以独立国家呈现。
 *
 * 法规与部分无线电专业术语暂时沿用英文原文，界面提示已作说明。
 */
data class OnboardingLanguage(
    val code: String,
    val localeTag: String,
    val displayName: String,
    val subtitle: String
)

/** 默认「跟随系统」模式：界面语言随系统首选语言实时切换。 */
const val LANGUAGE_FOLLOW_SYSTEM: String = "system"

/**
 * 每种语言的 [subtitle] 使用该语言自身书写的国家/地区名称，
 * 这样在任何界面语言下，语言列表里的国家/地区都不会以中文呈现。
 */
val ONBOARDING_LANGUAGES: List<OnboardingLanguage> = listOf(
    OnboardingLanguage("zh_cn", "zh-CN", "简体中文", "中国大陆"),
    OnboardingLanguage("zh_hk", "zh-HK", "繁體中文", "中國香港"),
    OnboardingLanguage("zh_tw", "zh-TW", "繁體中文", "中國台灣"),
    OnboardingLanguage("en", "en", "English", "Global"),
    OnboardingLanguage("ja", "ja", "日本語", "日本"),
    OnboardingLanguage("pt_br", "pt-BR", "Português (Brasil)", "Brasil"),
    OnboardingLanguage("de", "de", "Deutsch", "Deutschland"),
    OnboardingLanguage("th", "th", "ไทย", "ประเทศไทย"),
    OnboardingLanguage("id", "id", "Bahasa Indonesia", "Indonesia"),
    OnboardingLanguage("it", "it", "Italiano", "Italia"),
    OnboardingLanguage("ru", "ru", "Русский", "Россия"),
    OnboardingLanguage("tr", "tr", "Türkçe", "Türkiye"),
    OnboardingLanguage("es", "es", "Español", "España / Argentina"),
    OnboardingLanguage("ko", "ko", "한국어", "한국"),
    OnboardingLanguage("hi", "hi", "हिन्दी", "भारत"),
    OnboardingLanguage("pl", "pl", "Polski", "Polska"),
    OnboardingLanguage("fr", "fr", "Français", "France / Canada")
)

fun findOnboardingLanguage(code: String?): OnboardingLanguage =
    ONBOARDING_LANGUAGES.firstOrNull { it.code == code } ?: ONBOARDING_LANGUAGES.first()

/** 已保存的语言选项是否为「跟随系统」。 */
fun isFollowSystemLanguage(code: String?): Boolean =
    code == null || code == LANGUAGE_FOLLOW_SYSTEM || code !in ONBOARDING_LANGUAGES.map { it.code }

/**
 * 实际生效语言是否为「简体中文（中国大陆）」。
 *
 * 模拟考试题库、解析与法规说明以简体中文编写，仅供简体中文用户完整使用；
 * 其他语言的用户进入考试页时会看到红色语言警示，但不会被阻止使用。
 * 调用方应传入解析后的实际语言代码（「跟随系统」先经 [resolveLanguageCode]）。
 */
fun isSimplifiedChineseLanguage(effectiveCode: String?): Boolean =
    effectiveCode == "zh_cn"

/**
 * 把用户偏好解析成实际生效的语言代码。
 *
 * [LANGUAGE_FOLLOW_SYSTEM]（或空值 / 未知旧值）按当前系统首选语言实时匹配；
 * 其余值视为用户手动固定的语言。
 */
fun resolveLanguageCode(code: String?, systemTags: List<String?>): String =
    if (isFollowSystemLanguage(code)) {
        matchSystemLanguage(systemTags).code
    } else {
        findOnboardingLanguage(code).code
    }

/**
 * 根据系统首选语言匹配应用支持的语言。
 *
 * 只判断系统首选语言（列表第一项）；若它不是本应用支持的语言，直接回退 English：
 * - 精确匹配已支持的 BCP-47 标签；
 * - zh 的繁体（Hant）或中国香港/中国澳门地区 → 繁體中文（中國香港）；
 * - zh 的中国台湾地区 → 繁體中文（中國台灣）；其余 zh（含 zh-Hans、zh-SG）→ 简体中文；
 * - 其余按主语言段匹配：ja / pt / de / th / id / it / ru / tr / es / ko / hi / pl / fr / en；
 * - 其他语言或空列表 → English。
 */
fun matchSystemLanguage(systemTags: List<String?>): OnboardingLanguage {
    val primary = systemTags.mapNotNull { raw ->
        raw?.trim()?.takeIf { it.isNotEmpty() }
    }.firstOrNull() ?: return findOnboardingLanguage("en")

    val tag = primary.replace('_', '-')
    val exact = ONBOARDING_LANGUAGES.associateBy { it.localeTag.lowercase(Locale.ROOT) }
    exact[tag.lowercase(Locale.ROOT)]?.let { return it }

    val segments = tag.split('-').map { it.uppercase(Locale.ROOT) }
    val language = segments.first().lowercase(Locale.ROOT)
    val subtags = segments.drop(1)
    val script = subtags.firstOrNull { it.length == 4 && it.all { c -> c in 'A'..'Z' } }.orEmpty()
    val region = subtags.firstOrNull { it.length == 2 && it.all { c -> c in 'A'..'Z' } }.orEmpty()
    return when (language) {
        "zh" -> when {
            region == "TW" -> findOnboardingLanguage("zh_tw")
            region == "HK" || region == "MO" || script == "HANT" -> findOnboardingLanguage("zh_hk")
            else -> findOnboardingLanguage("zh_cn")
        }
        else -> ONBOARDING_LANGUAGES.firstOrNull { it.code == language }
            ?: ONBOARDING_LANGUAGES.firstOrNull { it.localeTag.substringBefore('-').lowercase(Locale.ROOT) == language }
            ?: findOnboardingLanguage("en")
    }
}

/** 引导页提供的主题色预设；默认晴空蓝与全局默认种子色一致。 */
data class OnboardingAccent(
    val key: String,
    val seedArgb: Int,
    val displayName: String,
    val hex: String,
    val nameRes: Int = 0
)

val ONBOARDING_ACCENTS: List<OnboardingAccent> = listOf(
    OnboardingAccent("sky", 0xFF66CCFF.toInt(), "晴空蓝", "#66CCFF", com.ham.tools.R.string.accent_sky),
    OnboardingAccent("teal", 0xFF006C5B.toInt(), "松石绿", "#006C5B", com.ham.tools.R.string.accent_teal),
    OnboardingAccent("violet", 0xFF8E6CE8.toInt(), "星云紫", "#8E6CE8", com.ham.tools.R.string.accent_violet),
    OnboardingAccent("coral", 0xFFFF7A59.toInt(), "珊瑚橙", "#FF7A59", com.ham.tools.R.string.accent_coral),
    OnboardingAccent("rose", 0xFFE86AA8.toInt(), "霞光粉", "#E86AA8", com.ham.tools.R.string.accent_rose),
    OnboardingAccent("lime", 0xFF7BC96F.toInt(), "嫩芽绿", "#7BC96F", com.ham.tools.R.string.accent_lime)
)

fun findOnboardingAccent(key: String?): OnboardingAccent =
    ONBOARDING_ACCENTS.firstOrNull { it.key == key } ?: ONBOARDING_ACCENTS.first()

/**
 * 区分「覆盖安装的老用户」与「真正首次安装 / 已清除数据待激活」。
 *
 * 判定原则（按优先级）：
 * 1. [forced]：用户主动点「重看首次引导」，无条件显示；
 * 2. [recordedInstallTime] 与当前 [firstInstallTime] 不一致：包名被卸载重装过，
 *    即便系统备份恢复了旧的完成标记，也必须重新激活；
 * 3. [completed]：本次安装已完成引导；
 * 4. [stepIndex] 已越过欢迎页但未完成：上次引导中途退出，继续走完；
 * 5. 无历史偏好：无论安装/更新时间差多少都显示——「清除数据」不会重置
 *    firstInstallTime，不能再用时间差把它误判成老用户升级；
 * 6. 有历史偏好：只有确实发生过覆盖升级（时间差达到 [UPGRADE_GAP_MS]）才跳过。
 *    这样引导中写下的主题色等偏好也不会把未完成的用户误判为已完成。
 */
const val UPGRADE_GAP_MS: Long = 60_000L

fun needsOnboarding(
    completed: Boolean,
    firstInstallTime: Long,
    lastUpdateTime: Long,
    hasPriorPreferences: Boolean,
    recordedInstallTime: Long = 0L,
    stepIndex: Int = OnboardingStep.WELCOME.index,
    forced: Boolean = false
): Boolean {
    if (forced) return true
    if (recordedInstallTime > 0L && firstInstallTime > 0L &&
        recordedInstallTime != firstInstallTime
    ) {
        return true
    }
    if (completed) return false
    if (stepIndex > OnboardingStep.WELCOME.index) return true
    if (!hasPriorPreferences) return true
    return lastUpdateTime - firstInstallTime < UPGRADE_GAP_MS
}

/**
 * 账号页是否应在登录成功后自动前进。
 *
 * 只有「进入本页时未登录、停留期间拿到了新令牌」才自动跳到下一步；
 * 若用户已经登录、之后从主题色等后续步骤返回账号页，则不应被立刻弹走。
 */
fun shouldAutoAdvanceAfterLogin(initialToken: String?, currentToken: String?): Boolean =
    initialToken == null && currentToken != null

/** 涟漪半径随进度二次缓出扩散：起手立刻可见，收尾干脆不拖沓。 */
fun rippleRadius(progress: Float, maxRadius: Float): Float {
    val p = progress.coerceIn(0f, 1f)
    val eased = 1f - (1f - p) * (1f - p)
    return maxRadius * eased
}
