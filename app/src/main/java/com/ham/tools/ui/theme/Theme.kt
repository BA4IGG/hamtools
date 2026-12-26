package com.ham.tools.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/** 用户可选的三态主题模式。 */
enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

/**
 * 应用主题 —— Material 3 Expressive 风格。
 *
 * Expressive 的视觉语言由四部分共同构成，这里全部落地：
 * 1. 配色：默认变体为 TONAL_SPOT，由种子色经 HCT 派生完整角色且保留所选色相，
 *    用户选什么圆盘界面就呈现什么色系（设置页仍可切换 EXPRESSIVE 等其余变体）；
 * 2. 排版：[AppTypography] 加粗标题、收紧字距，形成强对比层级；
 * 3. 形状：[AppShapes] 采用更大的圆角与药丸形，控件更圆润有触感；
 * 4. 动效：组件层统一用 Motion.kt 的弹簧曲线，按压回弹更活泼。
 *
 * 说明：Compose Material3 1.4.0 将官方 MaterialExpressiveTheme 标记为 internal，
 * 因此这里用公开的 [MaterialTheme] 注入上面四套 Expressive 设计 token，
 * 由自定义共享组件负责形变与弹性反馈，效果一致且不依赖内部 API。
 *
 * 开启动态取色时由系统壁纸决定配色，此时忽略自定义种子色与变体。
 */
@Composable
fun HamToolsTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    dynamicColor: Boolean = true,
    accentSeed: Int = DEFAULT_ACCENT_SEED,
    accentVariant: M3Variant = M3Variant.TONAL_SPOT,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val context = LocalContext.current
    val useDynamic = dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    val colorScheme = when {
        useDynamic && darkTheme -> dynamicDarkColorScheme(context)
        useDynamic && !darkTheme -> dynamicLightColorScheme(context)
        else -> remember(accentSeed, accentVariant, darkTheme) {
            m3ColorScheme(
                seedArgb = accentSeed,
                dark = darkTheme,
                variant = accentVariant
            )
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
