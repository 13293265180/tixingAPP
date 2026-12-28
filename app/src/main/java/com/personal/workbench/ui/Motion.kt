package com.personal.workbench.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale

/**
 * 全局动效规格与可复用交互原语。
 * 只读取交互/状态变化、只改变绘制参数，不写入任何业务状态、不拦截点击事件。
 * 刻意不使用「进入时自动播放」的动画：交互驱动的动画初始帧即终态，
 * 不依赖动画时钟推进，也不会让组件在静态环境中停在不可见状态。
 */
object Motion {
    /** 按压回弹：中等弹性，松手有轻微回弹感 */
    val pressSpring = spring<Float>(
        dampingRatio = Spring.DampingRatioMediumBouncy,
        stiffness = Spring.StiffnessMedium
    )

    /** 指示器/进度平滑：无回弹，避免导航高亮与进度条抖动 */
    val indicatorSpring = spring<Float>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMedium
    )
}

/** 为按钮/卡片提供统一的按压来源，不消费点击，只观察按压 */
@Composable
fun rememberPressInteraction(): MutableInteractionSource = remember { MutableInteractionSource() }

/** 按压时轻微缩小、松手弹簧回弹；需把同一个 interactionSource 传给可点击组件 */
@Composable
fun Modifier.pressScale(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.96f
): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = Motion.pressSpring
    )
    return this.scale(scale)
}
