package com.ham.tools.ui.theme

import androidx.compose.material3.Shapes
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

/**
 * Material 3 Expressive 形状系统。
 *
 * Expressive 强调「对比」：小控件接近全圆（药丸感），大容器用超大圆角，
 * 层级之间的形状差异比常规 M3 更明显。这里把各档圆角整体拉大，
 * 让按钮、卡片、输入框呈现更活泼、更有触感的观感。
 */
val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(12.dp),
    small = RoundedCornerShape(18.dp),
    medium = RoundedCornerShape(26.dp),
    large = RoundedCornerShape(34.dp),
    extraLarge = RoundedCornerShape(44.dp)
)

/** 药丸形：用于标签、Chip、状态徽章等需要极致圆润的小元素。 */
val PillShape = RoundedCornerShape(50)
