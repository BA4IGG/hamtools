package com.ham.tools.util

import android.content.Context
import androidx.annotation.StringRes

/**
 * 非 Composable 代码（ViewModel、Repository、PDF 生成器等）获取本地化文案的入口。
 *
 * 在 MainViewModel 构造时传入 Application Context；由于 Application 的 resources
 * 已按 OnboardingLocale.attachBase 套用当前生效语言，getString 会实时返回对应语言。
 */
object AppStrings {

    @Volatile
    private var appContext: Context? = null

    fun init(context: Context) {
        appContext = context.applicationContext
    }

    fun get(@StringRes id: Int, vararg args: Any): String {
        val context = appContext
        if (context != null) {
            return if (args.isEmpty()) context.getString(id) else context.getString(id, *args)
        }
        // 本地 JVM 单测没有 Android Context，使用默认中文文案兜底
        val raw = AppStringsFallback.values[id] ?: return ""
        return if (args.isEmpty()) raw else raw.format(*args)
    }
}
