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
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.personal.workbench.R

// ────────────────────────────── 画布层 ──────────────────────────────

/**
 * 全屏背景：用户指定黄昏公路图等比裁切铺满 + iOS 26 风格可读性遮罩。
 *
 * 去掉装饰性的斜纹与网格（iOS 材质原则：玻璃负责层次，不靠纹理）；
 * 遮罩只在顶部状态栏/标题与底部 Dock 区加深，中部霞光与云层保留约 25% 压暗，
 * 左上按 Pixso「光源角度 -45°」加一团极轻的冷色辉光。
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
            drawRect(
                brush = Brush.linearGradient(*Glass.backdropStops, start = Offset.Zero, end = Offset(w, h))
            )
            drawRect(
                Brush.verticalGradient(
                    0.00f to Color(0x8C0A1020),
                    0.22f to Color(0x380A1020),
                    0.55f to Color(0x4D0A1020),
                    0.80f to Color(0x730A1020),
                    1.00f to Color(0xB30A1020)
                )
            )
            // 左上镜面辉光：对应 Pixso 液态玻璃「光源角度 / 光源亮度」
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(Color(0x3064D2FF), Color(0x0064D2FF)),
                    center = Offset(w * 0.15f, h * 0.10f),
                    radius = w * 0.8f
                ),
                radius = w * 0.8f,
                center = Offset(w * 0.15f, h * 0.10f)
            )
        }
        content()
    }
}

/** 顶/底渐进模糊（Pixso「渐进模糊」的轻量 Compose 近似），不拦截触摸 */
@Composable
fun EdgeBlurOverlay() {
    Canvas(Modifier.fillMaxSize()) {
        val h = size.height
        drawRect(
            Brush.verticalGradient(
                listOf(Color(0xCC08101A), Color(0x6608101A), Color(0x0008101A)),
                startY = 0f,
                endY = 128.dp.toPx()
            )
        )
        drawRect(
            Brush.verticalGradient(
                listOf(Color(0x0008101A), Color(0x7308101A), Color(0xC708101A)),
                startY = h - 128.dp.toPx(),
                endY = h
            )
        )
    }
}

// ────────────────────────────── 玻璃绘制原语 ──────────────────────────────

/** 七波段色散细边（呼应 Pixso「色散」参数，强度已调低，避免脏边） */
private fun DrawScope.drawSpectralFrame(
    topLeft: Offset,
    size: Size,
    radius: Float,
    intensity: Float
) {
    Glass.spectrum.forEachIndexed { i, color ->
        val inset = (i - 3) * 0.8.dp.toPx() * intensity
        val w = size.width - inset * 2f
        val h = size.height - inset * 2f
        if (w <= 0f || h <= 0f) return@forEachIndexed
        drawRoundRect(
            color = color.copy(alpha = (0.06f + 0.07f * intensity).coerceAtMost(0.4f)),
            topLeft = Offset(topLeft.x + inset, topLeft.y + inset),
            size = Size(w, h),
            cornerRadius = CornerRadius((radius - inset).coerceAtLeast(0f), (radius - inset).coerceAtLeast(0f)),
            style = Stroke(width = 1.2.dp.toPx())
        )
    }
}

/**
 * 液态玻璃胶囊：深色衬底（模糊感）+ 顶部白高光渐变 + 镜面描边 + 底部内阴影。
 * 对应 Pixso 液态玻璃的「折射 / 深度 / 亮度」组合。
 */
private fun DrawScope.drawGlassCapsule(size: Size, radius: Float, topAlpha: Float) {
    drawRoundRect(
        color = Glass.materialDeep,
        size = size,
        cornerRadius = CornerRadius(radius, radius)
    )
    drawRoundRect(
        brush = Brush.verticalGradient(
            listOf(Color.White.copy(alpha = topAlpha), Color(0x0AFFFFFF))
        ),
        size = size,
        cornerRadius = CornerRadius(radius, radius)
    )
    // 镜面高光：左上入射的 45° 高光描边
    drawRoundRect(
        brush = Brush.linearGradient(
            listOf(Color(0x8CFFFFFF), Color(0x1AFFFFFF), Color(0x00FFFFFF)),
            start = Offset.Zero,
            end = Offset(size.width * 0.75f, size.height)
        ),
        size = size,
        cornerRadius = CornerRadius(radius, radius),
        style = Stroke(width = 1.2.dp.toPx())
    )
    // 底边内阴影：折射「深度」
    drawRoundRect(
        brush = Brush.verticalGradient(
            listOf(Color.Transparent, Color(0x2E000000)),
            startY = size.height * 0.55f,
            endY = size.height
        ),
        topLeft = Offset(1.dp.toPx(), 1.dp.toPx()),
        size = Size(size.width - 2.dp.toPx(), size.height - 2.dp.toPx()),
        cornerRadius = CornerRadius(radius, radius)
    )
}

// ────────────────────────────── 内容层：卡片 ──────────────────────────────

/**
 * 内容层材质（iOS「厚材质 / regular material」）：
 * 深色底 + 顶部白 14% 高光 + 顶部亮底暗的描边 + 柔和投影 + 连续曲率圆角。
 * 不再叠加玻璃卡片，遵守「禁止玻璃叠玻璃」。
 */
fun Modifier.liquidPanel(): Modifier = this
    .shadow(18.dp, Glass.cardShape, clip = false, ambientColor = Color(0x73000000), spotColor = Color(0x73000000))
    .clip(Glass.cardShape)
    .background(Glass.panelColor)
    .background(Glass.cardBrush)
    .border(1.dp, Glass.highlightBrush, Glass.cardShape)

/** 带顶部镜面高光与底部内阴影的卡片容器 */
@Composable
fun LiquidGlassFrame(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Box(modifier.fillMaxWidth().liquidPanel()) {
        Canvas(Modifier.matchParentSize()) {
            val r = 26.dp.toPx()
            // 顶部镜面高光（左上到右上渐隐）
            drawRoundRect(
                brush = Brush.linearGradient(
                    listOf(Color(0x99FFFFFF), Color(0x00FFFFFF)),
                    start = Offset.Zero,
                    end = Offset(size.width * 0.62f, 0f)
                ),
                topLeft = Offset(1.dp.toPx(), 1.dp.toPx()),
                size = Size(size.width - 2.dp.toPx(), size.height - 2.dp.toPx()),
                cornerRadius = CornerRadius(r, r),
                style = Stroke(width = 1.1.dp.toPx())
            )
            // 底部内阴影：玻璃厚度感
            drawRoundRect(
                brush = Brush.verticalGradient(
                    listOf(Color(0x00000000), Color(0x26000000)),
                    startY = size.height * 0.55f,
                    endY = size.height
                ),
                topLeft = Offset(1.dp.toPx(), 1.dp.toPx()),
                size = Size(size.width - 2.dp.toPx(), size.height - 2.dp.toPx()),
                cornerRadius = CornerRadius(r, r)
            )
        }
        Column(Modifier.padding(18.dp)) { content() }
    }
}

// ────────────────────────────── 功能层：iOS 26 浮动 TabBar ──────────────────────────────

/**
 * iOS 26 风格浮动 TabBar：液态玻璃胶囊底 + 单个白色玻璃胶囊选中指示器（弹簧滑动）。
 * 点击语义仍由 M3 NavigationBar / NavigationBarItem 承载，导航行为与测试不变。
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
        val x by animateDpAsState(
            targetValue = target,
            animationSpec = spring<Dp>(dampingRatio = 0.82f, stiffness = 360f)
        )
        Canvas(Modifier.matchParentSize()) {
            val r = size.height / 2f
            drawGlassCapsule(size, r, topAlpha = 0.16f)
            drawSpectralFrame(Offset.Zero, size, r, 0.45f)

            // 选中项：白色玻璃胶囊 + 顶部高光 + 内阴影
            val inset = 6.dp.toPx()
            val pw = tabWidth.toPx() - inset * 2f
            val ph = size.height - inset * 2f
            val left = x.toPx() + inset
            val pr = ph / 2f
            drawRoundRect(
                brush = Brush.verticalGradient(listOf(Color(0x4DFFFFFF), Color(0x14FFFFFF))),
                topLeft = Offset(left, inset),
                size = Size(pw, ph),
                cornerRadius = CornerRadius(pr, pr)
            )
            drawRoundRect(
                brush = Brush.linearGradient(
                    listOf(Color(0x99FFFFFF), Color(0x1AFFFFFF), Color(0x00FFFFFF)),
                    start = Offset(left, inset),
                    end = Offset(left + pw * 0.7f, inset + ph)
                ),
                topLeft = Offset(left, inset),
                size = Size(pw, ph),
                cornerRadius = CornerRadius(pr, pr),
                style = Stroke(width = 1.dp.toPx())
            )
            drawRoundRect(
                brush = Brush.verticalGradient(
                    listOf(Color.Transparent, Color(0x26000000)),
                    startY = inset + ph * 0.5f,
                    endY = inset + ph
                ),
                topLeft = Offset(left + 1.dp.toPx(), inset + 1.dp.toPx()),
                size = Size(pw - 2.dp.toPx(), ph - 2.dp.toPx()),
                cornerRadius = CornerRadius(pr, pr)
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
                        unselectedIconColor = Color(0xB3FFFFFF),
                        unselectedTextColor = Color(0x99FFFFFF)
                    )
                )
            }
        }
    }
}

// ────────────────────────────── 功能层：控件 ──────────────────────────────

/**
 * iOS 26 风格开关：胶囊轨道（关闭白 16%，开启系统绿渐变）+ 白色圆钮。
 * 按压时圆钮横向拉宽成胶囊，是液态玻璃的弹性反馈。
 */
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
        animationSpec = spring<Float>(dampingRatio = 0.78f, stiffness = 420f)
    )
    val p by animateFloatAsState(targetValue = if (pressed) 1f else 0f, animationSpec = Motion.pressSpring)
    Box(
        modifier
            .size(52.dp, 32.dp)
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
            // 关闭态轨道：深色玻璃
            drawRoundRect(
                brush = Brush.horizontalGradient(listOf(Color(0x3DFFFFFF), Color(0x24FFFFFF))),
                size = Size(w, h),
                cornerRadius = CornerRadius(r, r)
            )
            // 开启态：iOS 系统绿
            if (t > 0.001f) {
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        listOf(Color(0xFF34C759).copy(alpha = t), Color(0xFF30D158).copy(alpha = t))
                    ),
                    size = Size(w, h),
                    cornerRadius = CornerRadius(r, r)
                )
                drawRoundRect(
                    color = Color(0x40FFFFFF).copy(alpha = t),
                    topLeft = Offset(0f, 0f),
                    size = Size(w, h * 0.46f),
                    cornerRadius = CornerRadius(r, r)
                )
            }
            drawRoundRect(
                color = Color(0x38000000),
                size = Size(w, h),
                cornerRadius = CornerRadius(r, r),
                style = Stroke(width = 1.dp.toPx())
            )
            // 白色圆钮：带投影与高光，按压时横向拉伸
            val knobR = r - 2.5.dp.toPx()
            val stretch = p * 3.dp.toPx()
            val cx = r + (w - 2 * r) * t
            val cy = h / 2f
            drawRoundRect(
                color = Color(0x4D000000),
                topLeft = Offset(cx - knobR - stretch, cy - knobR + 1.5.dp.toPx()),
                size = Size((knobR + stretch) * 2f, knobR * 2f),
                cornerRadius = CornerRadius(knobR, knobR)
            )
            drawRoundRect(
                brush = Brush.verticalGradient(listOf(Color.White, Color(0xFFE6ECF2))),
                topLeft = Offset(cx - knobR - stretch, cy - knobR),
                size = Size((knobR + stretch) * 2f, knobR * 2f),
                cornerRadius = CornerRadius(knobR, knobR)
            )
        }
    }
}

/** iOS 风格细胶囊进度条：白 16% 轨道 + 蓝青渐变填充 + 顶部高光 */
@Composable
fun LiquidProgress(progress: () -> Float, modifier: Modifier = Modifier) {
    val target = progress().coerceIn(0f, 1f)
    val p by animateFloatAsState(targetValue = target, animationSpec = Motion.indicatorSpring)
    Canvas(modifier.fillMaxWidth().height(10.dp)) {
        val w = size.width
        val h = size.height
        val r = h / 2f
        drawRoundRect(
            color = Color(0x29FFFFFF),
            size = Size(w, h),
            cornerRadius = CornerRadius(r, r)
        )
        val fill = w * p
        if (fill > h * 0.8f) {
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    listOf(Color(0xFF0A84FF), Color(0xFF64D2FF)),
                    endX = fill.coerceAtLeast(1f)
                ),
                size = Size(fill, h),
                cornerRadius = CornerRadius(r, r)
            )
            drawRoundRect(
                color = Color(0x40FFFFFF),
                topLeft = Offset(0f, 0f),
                size = Size(fill, h * 0.45f),
                cornerRadius = CornerRadius(r, r)
            )
        }
    }
}

/** iOS 分段控件风格的胶囊选择项：选中为白色玻璃胶囊，未选中为透明弱底 */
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
                    Brush.verticalGradient(listOf(Color(0x52FFFFFF), Color(0x24FFFFFF)))
                } else {
                    Brush.verticalGradient(listOf(Color(0x14FFFFFF), Color(0x08FFFFFF)))
                }
            )
            .border(1.dp, if (selected) Color(0x80FFFFFF) else Color(0x24FFFFFF), CircleShape)
            .clickable(enabled = enabled, interactionSource = interaction, indication = null) { onClick() }
            .pressScale(interaction, pressedScale = 0.94f)
            .padding(horizontal = 16.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelLarge,
            color = when {
                !enabled -> Color(0x66FFFFFF)
                selected -> Color.White
                else -> Color(0xB8FFFFFF)
            }
        )
    }
}

/** iOS `.glassProminent` 风格的实心主按钮：蓝青渐变胶囊 + 顶部高光描边 + 蓝色柔光 */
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
            .shadow(
                elevation = if (enabled) 14.dp else 0.dp,
                shape = CircleShape,
                clip = false,
                ambientColor = Color(0x660A84FF),
                spotColor = Color(0x660A84FF)
            )
            .clip(CircleShape)
            .background(
                if (enabled) {
                    Brush.verticalGradient(listOf(Color(0xFF3FA6FF), Color(0xFF0A84FF)))
                } else {
                    Brush.verticalGradient(listOf(Color(0x2EFFFFFF), Color(0x14FFFFFF)))
                }
            )
            .border(1.dp, Brush.verticalGradient(listOf(Color(0x8CFFFFFF), Color(0x1AFFFFFF))), CircleShape)
            .clickable(enabled = enabled, interactionSource = interactionSource, indication = null) { onClick() }
            .pressScale(interactionSource, pressedScale = 0.95f)
            .padding(horizontal = 22.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}
