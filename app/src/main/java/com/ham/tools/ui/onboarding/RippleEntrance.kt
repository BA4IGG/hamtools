package com.ham.tools.ui.onboarding

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.ham.tools.data.onboarding.rippleRadius
import kotlin.math.hypot

private const val REVEAL_MS = 760
private const val REVEAL_MS_REDUCED = 200

/**
 * 「进入应用」的一气呵成圆形揭幕动画。
 *
 * 在引导层自身的离屏图层上挖出逐渐扩大的透明圆孔，直接露出下层已就绪的主页；
 * 圆孔边缘带一圈高光波环与内跟随波，不再有「先纯色铺满、再淡出揭幕」的第二段。
 * 圆孔覆盖全屏后回调 [onFinished] 移除引导层，此刻画面已完全切到主页，无跳变。
 *
 * 本层始终调用 [content]，避免动画进出时改变兄弟组合槽位而打断动画；
 * 系统开启「减少动态效果」时缩短时长且不画跟随波环。
 */
@Composable
fun RippleEntrance(
    active: Boolean,
    origin: Offset?,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (Modifier) -> Unit
) {
    val reduceMotion = rememberReduceMotion()
    val revealMs = if (reduceMotion) REVEAL_MS_REDUCED else REVEAL_MS
    val progress = remember { Animatable(0f) }

    LaunchedEffect(active) {
        if (!active) return@LaunchedEffect
        progress.snapTo(0f)
        progress.animateTo(1f, tween(revealMs, easing = LinearEasing))
        onFinished()
    }

    val primary = androidx.compose.material3.MaterialTheme.colorScheme.primary
    val tertiary = androidx.compose.material3.MaterialTheme.colorScheme.tertiary

    val revealModifier = if (active && origin != null) {
        Modifier
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()

                val maxRadius = maxOf(
                    hypot(origin.x, origin.y),
                    hypot(size.width - origin.x, origin.y),
                    hypot(origin.x, size.height - origin.y),
                    hypot(size.width - origin.x, size.height - origin.y)
                ) + 40f

                val p = progress.value
                val radius = rippleRadius(p, maxRadius)
                if (radius > 0f) {
                    // 挖空引导层，让下层主页从圆孔中直接透出
                    drawCircle(
                        color = Color.Black,
                        radius = radius,
                        center = origin,
                        blendMode = BlendMode.Clear
                    )
                }

                if (!reduceMotion && p < 0.995f) {
                    val fade = 1f - p
                    // 贴着孔沿的高光波环
                    drawCircle(
                        color = primary,
                        radius = radius + 8.dp.toPx(),
                        center = origin,
                        alpha = 0.65f * (0.35f + 0.65f * fade),
                        style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round)
                    )
                    // 孔内一圈淡色余波，强化水波层次
                    val innerRadius = radius - 38.dp.toPx()
                    if (innerRadius > 0f) {
                        drawCircle(
                            color = tertiary,
                            radius = innerRadius,
                            center = origin,
                            alpha = 0.38f * fade,
                            style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                }
            }
    } else {
        Modifier
    }

    content(modifier.then(revealModifier))
}
