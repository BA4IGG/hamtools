package com.ham.tools.model

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.vector.ImageVector

/** 工具分组；[labelRes] 让分组标题随界面语言切换。 */
enum class ToolCategory(val label: String, @StringRes val labelRes: Int) {
    CALCULATOR("计算工具", com.ham.tools.R.string.tool_category_calculator),
    REFERENCE("查询手册", com.ham.tools.R.string.tool_category_reference),
    AUDIO("音频与硬件", com.ham.tools.R.string.tool_category_audio),
    NETWORK("联网与地图", com.ham.tools.R.string.tool_category_network),
    LOG("通联与日志", com.ham.tools.R.string.tool_category_log)
}

/**
 * 首页宫格里一个工具的元数据描述。
 *
 * @param implemented 是否已经有真实实现。为 false 时在首页呈现「即将推出」状态，
 *                    点击后进入占位页而不是具体功能页。
 */
data class ToolMeta(
    val id: String,
    val name: String,
    val description: String,
    @StringRes val nameRes: Int,
    @StringRes val descriptionRes: Int,
    val category: ToolCategory,
    val icon: ImageVector,
    val implemented: Boolean = false
)
