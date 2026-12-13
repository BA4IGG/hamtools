package com.ham.tools.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Material 3 Expressive 的交互原语。
 *
 * Expressive 最标志性的两点是「形状形变」与「弹性反馈」：控件被按下时圆角变大、
 * 整体轻微回弹，松手后用弹簧曲线弹回。这里把它们封装成可复用的函数，
 * 让各共享组件以一致的手感呈现 Expressive 观感。
 */

/** 按下时把圆角从 [resting] 平滑变到接近药丸的 [active]，用弹簧曲线回弹。 */
@Composable
fun expressiveMorphShape(
    interactionSource: MutableInteractionSource,
    resting: Dp,
    active: Dp = 56.dp
): Shape {
    val pressed by interactionSource.collectIsPressedAsState()
    val corner by animateDpAsState(
        targetValue = if (pressed) active else resting,
        animationSpec = Motion.expressive(),
        label = "expressiveMorph"
    )
    return RoundedCornerShape(corner)
}

/** 按压弹性缩放：按下缩小到 [pressedScale]，松手带回过冲地弹回 1。 */
@Composable
fun Modifier.expressivePress(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.96f
): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = Motion.expressive(),
        label = "expressivePressScale"
    )
    return this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/** 选中态弹性缩放：选中时放大到 [selectedScale]，用于 Dock、Chip 等强调元素。 */
@Composable
fun Modifier.expressiveSelected(selected: Boolean, selectedScale: Float = 1.14f): Modifier {
    val scale by animateFloatAsState(
        targetValue = if (selected) selectedScale else 1f,
        animationSpec = Motion.expressive(),
        label = "expressiveSelectedScale"
    )
    return this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/** 在两种颜色之间做弹簧过渡，用于选中/按下时的容器色切换。 */
@Composable
fun expressiveColor(
    active: Boolean,
    activeColor: Color,
    inactiveColor: Color
): Color {
    val color by animateColorAsState(
        targetValue = if (active) activeColor else inactiveColor,
        animationSpec = Motion.standard(200),
        label = "expressiveColor"
    )
    return color
}

/** 为组件统一创建并记住一个交互源，避免每次重组都新建。 */
@Composable
fun rememberInteractionSource(): MutableInteractionSource = remember { MutableInteractionSource() }
