package com.ham.tools.ui.home

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ham.tools.R
import com.ham.tools.model.ToolMeta
import com.ham.tools.ui.components.Motion
import com.ham.tools.ui.components.expressiveMorphShape
import com.ham.tools.util.AppStrings

/**
 * 首页宫格里的单个工具卡片 —— Material 3 Expressive。
 *
 * 按下时整卡轻微回弹、圆角向药丸形变，图标同步放大；松手用弹簧曲线弹回，
 * 呈现有触感、有生命力的反馈。未实现的工具保持低对比的灰阶，不抢视觉焦点。
 */
@Composable
fun ToolCard(
    tool: ToolMeta,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val enabled = tool.implemented
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    // 形状形变：按下时圆角从 34dp 过渡到接近药丸，是 Expressive 最标志性的反馈
    val cardShape = expressiveMorphShape(interactionSource, resting = 34.dp, active = 52.dp)

    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.955f else 1f,
        animationSpec = Motion.expressive(),
        label = "cardScale"
    )
    val iconScale by animateFloatAsState(
        targetValue = if (pressed) 1.16f else 1f,
        animationSpec = Motion.expressive(),
        label = "cardIconScale"
    )
    val elevation by animateFloatAsState(
        targetValue = if (pressed) 0f else 3f,
        animationSpec = Motion.expressive(),
        label = "cardElevation"
    )

    val containerColor = if (enabled) {
        MaterialTheme.colorScheme.surfaceContainerHigh
    } else {
        MaterialTheme.colorScheme.surfaceContainerLowest
    }
    val iconContainer = if (enabled) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerHighest
    }
    val iconTint = if (enabled) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        modifier = modifier.graphicsLayer {
            scaleX = pressScale
            scaleY = pressScale
        },
        onClick = onClick,
        interactionSource = interactionSource,
        shape = cardShape,
        color = containerColor,
        tonalElevation = elevation.dp
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(MaterialTheme.shapes.medium)
                    .background(iconContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = tool.icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.graphicsLayer {
                        scaleX = iconScale
                        scaleY = iconScale
                    }
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(tool.nameRes),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = stringResource(tool.descriptionRes),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    minLines = 2,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (!enabled) {
                ComingSoonBadge()
            }
        }
    }
}

@Composable
private fun ComingSoonBadge(modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.tertiaryContainer
    ) {
        Text(
            text = stringResource(R.string.coming_soon),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onTertiaryContainer
        )
    }
}
