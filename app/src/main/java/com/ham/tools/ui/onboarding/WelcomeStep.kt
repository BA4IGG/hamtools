package com.ham.tools.ui.onboarding

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.MailOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ham.tools.R
import com.ham.tools.ui.components.Motion
import kotlin.math.min
import kotlin.math.sin
import com.ham.tools.util.AppStrings

/**
 * 首次激活欢迎页（Pixel 激活风格）：
 * 柔和渐变背景 + 电波脉冲环 + 弹性入场的品牌图标 + 四个环绕浮动的工具气泡。
 *
 * 所有动画都是纯 Compose 绘制，不依赖 Lottie 或额外资源；infinite 动画在
 * 离屏时由 Compose 自动暂停，不会常驻耗电。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WelcomeStep(
    onStart: () -> Unit,
    modifier: Modifier = Modifier
) {
    val reduceMotion = rememberReduceMotion()
    val ambient = remember { Animatable(0f) }
    LaunchedEffect(reduceMotion) {
        if (reduceMotion) {
            ambient.snapTo(0.25f)
            return@LaunchedEffect
        }
        // 自己驱动循环，系统开启「减少动态效果」时直接停驻，不做无谓的后台动画
        while (true) {
            ambient.animateTo(1f, tween(durationMillis = 3600, easing = LinearEasing))
            ambient.snapTo(0f)
        }
    }
    val phase = ambient.value

    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }

    val enterSpring = if (reduceMotion) tween<Float>(0) else Motion.bouncy()
    val heroScale by animateFloatAsState(
        targetValue = if (entered) 1f else 0.52f,
        animationSpec = enterSpring,
        label = "welcomeHeroScale"
    )
    val heroAlpha by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = Motion.standard(if (reduceMotion) 0 else 260),
        label = "welcomeHeroAlpha"
    )
    val textAlpha by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = Motion.standard(if (reduceMotion) 0 else 360),
        label = "welcomeTextAlpha"
    )
    val textOffset by animateFloatAsState(
        targetValue = if (entered) 0f else 30f,
        animationSpec = enterSpring,
        label = "welcomeTextOffset"
    )
    val buttonAlpha by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = Motion.standard(if (reduceMotion) 0 else 420),
        label = "welcomeButtonAlpha"
    )
    val buttonOffset by animateFloatAsState(
        targetValue = if (entered) 0f else 24f,
        animationSpec = enterSpring,
        label = "welcomeButtonOffset"
    )

    val primary = MaterialTheme.colorScheme.primary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val onPrimary = MaterialTheme.colorScheme.onPrimary
    val topTint = MaterialTheme.colorScheme.primaryContainer
    val surface = MaterialTheme.colorScheme.surface

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(topTint.copy(alpha = 0.42f), surface)
                )
            )
    ) {
        // 按屏幕高度自适应：长屏把主视觉压到中部略偏下，矮屏收紧避免挤压按钮
        val compact = maxHeight < 620.dp
        val stageSize = if (compact) 176.dp else 208.dp
        val iconSize = if (compact) 82.dp else 92.dp
        val badgeSize = if (compact) 40.dp else 44.dp
        val orbitRadius = if (compact) 74.dp else 84.dp
        val topWeight = if (compact) 1.1f else 1.9f
        val bottomWeight = if (compact) 0.45f else 0.5f

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 上方弹性空间明显大于下方，让图标与标题落在视觉重心处而非顶在状态栏下
            Spacer(modifier = Modifier.weight(topWeight))

            // 动画主视觉：圆形舞台
            Box(
                modifier = Modifier
                    .size(stageSize)
                    .graphicsLayer {
                        alpha = heroAlpha
                        scaleX = heroScale
                        scaleY = heroScale
                    },
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val baseRadius = min(size.width, size.height) / 2f

                    // 中心柔光
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                primary.copy(alpha = 0.18f),
                                Color.Transparent
                            ),
                            center = center,
                            radius = baseRadius
                        ),
                        radius = baseRadius,
                        center = center
                    )

                    // 三层电波脉冲环，相位错开依次向外扩散
                    repeat(3) { index ->
                        val p = (phase + index / 3f) % 1f
                        drawCircle(
                            color = primary,
                            radius = baseRadius * (0.40f + p * 0.58f),
                            center = center,
                            alpha = (1f - p) * 0.28f
                        )
                    }
                    drawCircle(
                        color = tertiary,
                        radius = baseRadius * 0.68f,
                        center = center,
                        alpha = 0.14f
                    )
                }

                // 核心品牌图标圆盘
                Surface(
                    modifier = Modifier.size(iconSize),
                    shape = CircleShape,
                    color = primary,
                    shadowElevation = 12.dp
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_launcher_foreground),
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // 四个工具徽章沿圆周轻微呼吸浮动
                val orbiting = listOf(
                    Triple(Icons.Filled.Calculate, -0.92f, -0.52f),
                    Triple(Icons.Filled.MailOutline, 0.92f, -0.48f),
                    Triple(Icons.AutoMirrored.Filled.MenuBook, -0.86f, 0.60f),
                    Triple(Icons.Filled.EditNote, 0.88f, 0.58f)
                )
                orbiting.forEachIndexed { index, (icon, dx, dy) ->
                    val wave = sin((phase * 2f + index * 0.25f) * Math.PI.toFloat() * 2f)
                    Box(
                        modifier = Modifier
                            .offset(
                                x = orbitRadius * dx,
                                y = orbitRadius * dy + (wave * 5).dp
                            )
                            .size(badgeSize)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            modifier = Modifier.size(22.dp),
                            tint = if (index % 2 == 0) primary else tertiary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(if (compact) 14.dp else 18.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        alpha = textAlpha
                        translationY = textOffset
                    },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = stringResource(R.string.ob_welcome_kicker),
                    style = MaterialTheme.typography.labelLarge,
                    color = primary,
                    letterSpacing = 1.2.sp
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.ob_welcome_title),
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.ob_welcome_desc),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(18.dp))

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        R.string.ob_welcome_badge_offline,
                        R.string.ob_welcome_badge_tools,
                        R.string.ob_welcome_badge_free
                    ).forEach { res ->
                        Surface(
                            shape = MaterialTheme.shapes.large,
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                text = stringResource(res),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.weight(bottomWeight))

            OnboardingPrimaryButton(
                text = stringResource(R.string.ob_welcome_start),
                onClick = onStart,
                modifier = Modifier
                    .graphicsLayer {
                        alpha = buttonAlpha
                        translationY = buttonOffset
                    }
                    .padding(bottom = 12.dp)
            )
        }
    }
}

/** 读取系统「减少动态效果」设置：动画时长缩放为 0 时关闭常驻动画与弹跳。 */
@Composable
internal fun rememberReduceMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        try {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) == 0f
        } catch (_: Exception) {
            false
        }
    }
}

/** 供底部主按钮复用的主色胶囊，按下时带 Expressive 弹性反馈。 */
@Composable
internal fun OnboardingPrimaryButton(
    text: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    inFlight: Boolean = false,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val reduceMotion = rememberReduceMotion()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled && !reduceMotion) 0.97f else 1f,
        animationSpec = if (reduceMotion) tween(0) else Motion.expressive(),
        label = "onboardingButtonScale"
    )
    // 未满足前置条件时明确呈现灰态，避免禁用按钮仍像可点击一样亮着
    val containerColor by animateColorAsState(
        targetValue = if (enabled) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = Motion.standard(180),
        label = "onboardingButtonContainer"
    )
    val contentColor by animateColorAsState(
        targetValue = if (enabled) {
            MaterialTheme.colorScheme.onPrimary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
        },
        animationSpec = Motion.standard(180),
        label = "onboardingButtonContent"
    )
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale },
        shape = androidx.compose.foundation.shape.RoundedCornerShape(
            if (pressed && enabled) 28.dp else 20.dp
        ),
        color = containerColor,
        interactionSource = interactionSource
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (inFlight) {
                CircularProgressIndicator(
                    modifier = Modifier.size(24.dp),
                    strokeWidth = 2.dp,
                    color = contentColor
                )
            } else {
                Text(
                    text = text,
                    style = MaterialTheme.typography.titleLarge,
                    color = contentColor
                )
            }
        }
    }
}
