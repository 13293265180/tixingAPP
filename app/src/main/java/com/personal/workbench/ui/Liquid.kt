package com.personal.workbench.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.personal.workbench.R

// ────────────────────────────── 光学背景（_OpticalBackdropPainter 移植） ──────────────────────────────

/**
 * 全屏光学底：用户指定的黄昏公路长图等比裁切铺满，
 * 上叠 ghn-ui 的低透明度对角光学渐变 + 45° 斜纹 + 横向细网格 + 柔光团，
 * 再加一层可读性遮罩（图片中部是亮云与橙色霞光，白字必须压暗底图才看得清）。
 * 纯 Canvas 叠加，不依赖 RenderEffect / 着色器，API 26+ 与静态测试环境都稳定。
 */
@Composable
fun LiquidBackdrop(content: @Composable BoxScope.() -> Unit) {
    Box(Modifier.fillMaxSize().background(Glass.backgroundTop)) {
        Image(
            painter = painterResource(R.drawable.bg_road_dusk),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
            alignment = Alignment.Center
        )
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            // 图片色阶的低透明度对角叠层，把照片与 ghn-ui 光学渐变统一起来
            drawRect(
                brush = Brush.linearGradient(
                    *Glass.backdropStops,
                    start = Offset.Zero,
                    end = Offset(w, h)
                )
            )
            // 可读性遮罩：只在顶部状态栏/日期与底部 Dock 加深，中部亮云与霞光尽量透出
            drawRect(
                Brush.verticalGradient(
                    0.00f to Color(0x8C0A1020),
                    0.20f to Color(0x330A1020),
                    0.52f to Color(0x400A1020),
                    0.78f to Color(0x660A1020),
                    1.00f to Color(0xA60A1020)
                )
            )

            val stripeWidth = 6.dp.toPx()
            val stripeStep = 28.dp.toPx()
            var x = -h
            while (x < w + h) {
                drawLine(
                    color = Color.White.copy(alpha = 0.022f),
                    start = Offset(x, 0f),
                    end = Offset(x + h * 0.55f, h),
                    strokeWidth = stripeWidth
                )
                x += stripeStep
            }
            val gridStep = 22.dp.toPx()
            var y = 20.dp.toPx()
            while (y < h) {
                drawLine(
                    color = Color.White.copy(alpha = 0.018f),
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = 0.8.dp.toPx()
                )
                y += gridStep
            }

            drawCircle(
                brush = Brush.radialGradient(
                    listOf(Color(0x2A4A8CFF), Color(0x004A8CFF)),
                    center = Offset(w * 0.18f, h * 0.16f),
                    radius = w * 0.72f
                ),
                center = Offset(w * 0.18f, h * 0.16f),
                radius = w * 0.72f
            )
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(Color(0x2AFF953C), Color(0x00FF953C)),
                    center = Offset(w * 0.86f, h * 0.62f),
                    radius = w * 0.7f
                ),
                center = Offset(w * 0.86f, h * 0.62f),
                radius = w * 0.7f
            )
        }
        content()
    }
}

/** 顶边/底边连续渐进模糊近似（FastTopEdgeBlur 的轻量 Compose 版本），不拦截触摸 */
@Composable
fun EdgeBlurOverlay() {
    Canvas(Modifier.fillMaxSize()) {
        val h = size.height
        drawRect(
            Brush.verticalGradient(
                listOf(Color(0xC0060812), Color(0x00060812)),
                startY = 0f,
                endY = 112.dp.toPx()
            )
        )
        drawRect(
            Brush.verticalGradient(
                listOf(Color(0x00060812), Color(0x42060812)),
                startY = h - 100.dp.toPx(),
                endY = h
            )
        )
    }
}

// ────────────────────────────── 七波段色散折射绘制原语 ──────────────────────────────

/** 沿圆角矩形轮廓绘制 7 条按波长偏移的谱线，模拟 kyant_capsule_lens.frag 的色散边 */
private fun DrawScope.drawSpectralFrame(
    topLeft: Offset,
    size: Size,
    radius: Float,
    intensity: Float
) {
    Glass.spectrum.forEachIndexed { i, color ->
        val inset = (i - 3) * 0.9.dp.toPx() * intensity
        val w = size.width - inset * 2f
        val h = size.height - inset * 2f
        if (w <= 0f || h <= 0f) return@forEachIndexed
        drawRoundRect(
            color = color.copy(alpha = (0.10f + 0.11f * intensity).coerceAtMost(0.6f)),
            topLeft = Offset(topLeft.x + inset, topLeft.y + inset),
            size = Size(w, h),
            cornerRadius = CornerRadius((radius - inset).coerceAtLeast(0f), (radius - inset).coerceAtLeast(0f)),
            style = Stroke(width = 1.5.dp.toPx())
        )
    }
}

/** 胶囊折射玻璃：静态白 10% 表面着色 + 上亮下暗渐变 + 45° 方向性高光描边 + 内阴影 */
private fun DrawScope.drawCapsuleGlass(size: Size, radius: Float, press: Float) {
    drawRoundRect(
        brush = Brush.verticalGradient(
            listOf(Color.White.copy(alpha = 0.14f * (1f - press) + 0.04f), Color(0x2A0A0C18))
        ),
        size = size,
        cornerRadius = CornerRadius(radius, radius)
    )
    drawRoundRect(
        brush = Brush.linearGradient(
            listOf(Color(0x7AFFFFFF), Color(0x18FFFFFF), Color(0x00FFFFFF)),
            start = Offset.Zero,
            end = Offset(size.width * 0.75f, size.height)
        ),
        size = size,
        cornerRadius = CornerRadius(radius, radius),
        style = Stroke(width = 1.2.dp.toPx())
    )
    drawRoundRect(
        brush = Brush.verticalGradient(
            listOf(Color.Transparent, Color(0x28000000)),
            startY = size.height * 0.55f,
            endY = size.height
        ),
        topLeft = Offset(1.dp.toPx(), 1.dp.toPx()),
        size = Size(size.width - 2.dp.toPx(), size.height - 2.dp.toPx()),
        cornerRadius = CornerRadius(radius, radius)
    )
}

/** 双水滴融球：主水珠 + 滞后拖尾水珠 + 拉丝桥 + 七波段折射环（MochiMetaballGlassSurface 观感） */
private fun DrawScope.drawMetaballPair(lead: Offset, trail: Offset, radius: Float) {
    val distance = (lead - trail).getDistance()
    val tailRadius = (radius * (1f - (distance / (radius * 7f)).coerceIn(0f, 0.5f)))
        .coerceAtLeast(radius * 0.5f)
    val bridge = minOf(radius, tailRadius) * 1.55f
    drawLine(
        color = Color.White.copy(alpha = 0.20f),
        start = lead,
        end = trail,
        strokeWidth = bridge,
        cap = StrokeCap.Round
    )
    drawCircle(
        brush = Brush.radialGradient(
            listOf(Color.White.copy(alpha = 0.24f), Color(0x14FFFFFF)),
            center = trail,
            radius = tailRadius * 1.8f
        ),
        radius = tailRadius,
        center = trail
    )
    Glass.spectrum.forEachIndexed { i, color ->
        drawCircle(
            color = color.copy(alpha = 0.30f),
            radius = radius + (i - 3) * 0.7.dp.toPx(),
            center = lead,
            style = Stroke(width = 1.3.dp.toPx())
        )
    }
    drawCircle(
        brush = Brush.radialGradient(
            listOf(Color.White.copy(alpha = 0.42f), Color(0x2AFFFFFF), Color(0x0CFFFFFF)),
            center = Offset(lead.x - radius * 0.3f, lead.y - radius * 0.35f),
            radius = radius * 1.7f
        ),
        radius = radius,
        center = lead
    )
    drawCircle(
        color = Color.White.copy(alpha = 0.55f),
        radius = radius * 0.26f,
        center = Offset(lead.x - radius * 0.34f, lead.y - radius * 0.38f)
    )
}

/** 卡片/面板：深色玻璃 + 折射高光 + 七波段边框 */
fun Modifier.liquidPanel(): Modifier = this
    .shadow(18.dp, Glass.cardShape, clip = false, ambientColor = Color(0x66000000), spotColor = Color(0x66000000))
    .clip(Glass.cardShape)
    .background(Glass.panelColor)
    .background(Glass.cardBrush)
    .border(1.dp, Glass.highlightBrush, Glass.cardShape)

/** 带色散边框的玻璃卡片容器 */
@Composable
fun LiquidGlassFrame(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Box(modifier.fillMaxWidth().liquidPanel()) {
        Canvas(Modifier.matchParentSize()) {
            drawSpectralFrame(Offset.Zero, size, 22.dp.toPx(), 0.55f)
        }
        Column(Modifier.padding(18.dp)) { content() }
    }
}

// ────────────────────────────── 悬浮液态 Dock（OriginLiquidDock 移植） ──────────────────────────────

/**
 * 底部悬浮玻璃 Dock：七波段光谱色散胶囊 + 双水滴融球滑动指示器 + 五弹簧阻尼拖拽观感。
 * 点击语义保留在带文本的容器上，导航行为与原有 NavigationBar 完全一致。
 */
@Composable
fun LiquidDock(
    selected: AppTab,
    onSelect: (AppTab) -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(
        modifier = modifier
            .padding(horizontal = 14.dp)
            .padding(bottom = 14.dp)
            .height(80.dp)
    ) {
        val tabWidth = maxWidth / AppTab.entries.size
        val target = tabWidth * selected.ordinal.toFloat()
        val lead by animateDpAsState(
            targetValue = target,
            animationSpec = spring<Dp>(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMedium
            )
        )
        val trail by animateDpAsState(
            targetValue = target,
            animationSpec = spring<Dp>(dampingRatio = 0.86f, stiffness = 340f)
        )
        // 玻璃胶囊与双水滴融球完全自绘；导航点击语义仍交给 NavigationBarItem
        Canvas(Modifier.matchParentSize()) {
            val radius = 30.dp.toPx()
            drawCapsuleGlass(size, radius, press = 0.28f)
            drawSpectralFrame(Offset.Zero, size, radius, 0.85f)
            val cy = size.height * 0.34f
            val half = tabWidth.toPx() / 2f
            drawMetaballPair(
                lead = Offset(lead.toPx() + half, cy),
                trail = Offset(trail.toPx() + half, cy),
                radius = 17.dp.toPx()
            )
        }
        NavigationBar(containerColor = Color.Transparent, tonalElevation = 0.dp) {
            AppTab.entries.forEach { tab ->
                val interaction = rememberPressInteraction()
                NavigationBarItem(
                    selected = tab == selected,
                    onClick = { onSelect(tab) },
                    interactionSource = interaction,
                    icon = { Text(tab.label.take(1), modifier = Modifier.pressScale(interaction)) },
                    label = { Text(tab.label) },
                    colors = NavigationBarItemDefaults.colors(
                        indicatorColor = Color.Transparent,
                        selectedIconColor = Color.White,
                        selectedTextColor = Color.White,
                        unselectedIconColor = Color(0xC8FFFFFF),
                        unselectedTextColor = Color(0xA8FFFFFF)
                    )
                )
            }
        }
    }
}

// ────────────────────────────── 水珠控件（KyantLiquidControls 移植） ──────────────────────────────

/** 按压膨胀 1.4 倍的透明折射水珠开关；toggleable 语义与 M3 Switch 一致 */
@Composable
fun LiquidToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val t by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = spring<Float>(dampingRatio = 0.72f, stiffness = 420f)
    )
    val p by animateFloatAsState(targetValue = if (pressed) 1f else 0f, animationSpec = Motion.pressSpring)
    Box(
        modifier
            .size(56.dp, 32.dp)
            .clip(CircleShape)
            .toggleable(
                value = checked,
                enabled = enabled,
                interactionSource = interaction,
                indication = null,
                onValueChange = onCheckedChange
            )
    ) {
        Canvas(Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            val r = h / 2f
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    listOf(
                        Color(0xCC1E2333).copy(alpha = 0.95f - 0.4f * t),
                        Glass.accentBlue.copy(alpha = 0.30f + 0.65f * t),
                        Glass.accentPink.copy(alpha = 0.22f + 0.62f * t)
                    )
                ),
                size = Size(w, h),
                cornerRadius = CornerRadius(r, r)
            )
            drawRoundRect(
                color = Color.White.copy(alpha = 0.16f),
                size = Size(w, h),
                cornerRadius = CornerRadius(r, r),
                style = Stroke(width = 1.dp.toPx())
            )
            val knobR = r - 2.4.dp.toPx() + p * 3.2.dp.toPx()
            val cx = (r + 1.dp.toPx()) + (w - 2 * r - 2.dp.toPx()) * t
            val center = Offset(cx, h / 2f)
            Glass.spectrum.forEachIndexed { i, c ->
                drawCircle(
                    color = c.copy(alpha = 0.20f),
                    radius = knobR + (i - 3) * 0.55.dp.toPx(),
                    center = center,
                    style = Stroke(width = 1.dp.toPx())
                )
            }
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(Color.White, Color(0xFFEAF1FF), Color(0xFFB9C9FF)),
                    center = Offset(cx - knobR * 0.3f, h / 2f - knobR * 0.35f),
                    radius = knobR * 1.7f
                ),
                radius = knobR,
                center = center
            )
        }
    }
}

/** 水珠滑块观感的进度条：渐变轨道 + 末端折射水珠（KyantLiquidSlider 视觉） */
@Composable
fun LiquidProgress(progress: () -> Float, modifier: Modifier = Modifier) {
    val target = progress().coerceIn(0f, 1f)
    val p by animateFloatAsState(targetValue = target, animationSpec = Motion.indicatorSpring)
    Canvas(modifier.fillMaxWidth().height(14.dp)) {
        val w = size.width
        val h = size.height
        val r = h / 2f
        drawRoundRect(
            color = Color.White.copy(alpha = 0.11f),
            size = Size(w, h),
            cornerRadius = CornerRadius(r, r)
        )
        val fill = w * p
        if (fill > 0.5f) {
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    listOf(Glass.accentBlue, Glass.accentViolet, Glass.accentPink),
                    endX = fill.coerceAtLeast(1f)
                ),
                size = Size(fill, h),
                cornerRadius = CornerRadius(r, r)
            )
            if (p < 0.995f) {
                val center = Offset(fill, h / 2f)
                Glass.spectrum.forEachIndexed { i, c ->
                    drawCircle(
                        color = c.copy(alpha = 0.22f),
                        radius = h * 0.62f + (i - 3) * 0.45.dp.toPx(),
                        center = center,
                        style = Stroke(width = 1.dp.toPx())
                    )
                }
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(Color.White, Color(0xFFD8E4FF)),
                        center = center,
                        radius = h * 0.6f
                    ),
                    radius = h * 0.55f,
                    center = center
                )
            }
        }
    }
}

/** 自适应胶囊选择按钮（Ios26FluidPopupButton / KyantLiquidPill 观感） */
@Composable
fun LiquidPill(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val interaction = rememberPressInteraction()
    Box(
        modifier
            .clip(CircleShape)
            .background(
                if (selected) {
                    Brush.horizontalGradient(listOf(Glass.accentBlue.copy(alpha = 0.62f), Glass.accentPink.copy(alpha = 0.58f)))
                } else {
                    Brush.horizontalGradient(listOf(Color(0x26FFFFFF), Color(0x10FFFFFF)))
                }
            )
            .border(1.dp, if (selected) Color(0x8AFFFFFF) else Color(0x38FFFFFF), CircleShape)
            .clickable(enabled = enabled, interactionSource = interaction, indication = null) { onClick() }
            .pressScale(interaction, pressedScale = 0.92f)
            .padding(horizontal = 15.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelLarge,
            color = if (enabled) Color.White else Color(0x80FFFFFF)
        )
    }
}

/** 液态渐变主按钮（对应 ghn-ui 的大胶囊 CTA） */
@Composable
fun LiquidButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    interactionSource: MutableInteractionSource = rememberPressInteraction(),
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier
            .clip(CircleShape)
            .background(
                if (enabled) {
                    Brush.horizontalGradient(listOf(Glass.accentBlue, Glass.accentViolet, Glass.accentPink))
                } else {
                    Brush.horizontalGradient(listOf(Color(0x33FFFFFF), Color(0x22FFFFFF)))
                }
            )
            .border(1.dp, Color(0x66FFFFFF), CircleShape)
            .clickable(enabled = enabled, interactionSource = interactionSource, indication = null) { onClick() }
            .pressScale(interactionSource, pressedScale = 0.95f)
            .padding(horizontal = 22.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

