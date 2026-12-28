package com.personal.workbench.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * ghn-ui（GHN UI · 面向 Impeller 的流体玻璃与光学着色器组件库）视觉规范的 Compose 移植常量。
 * 参考其 _OpticalBackdropPainter 的对角光学渐变、kyant_capsule_lens.frag 的七波段光谱色散、
 * OriginLiquidDock 的融球底栏与 KyantLiquidControls 的水珠开关/滑块。
 * 本文件只定义静态规格，不含任何业务逻辑。
 */
object Glass {
    /**
     * 对角光学渐变：改为取自用户指定背景图（黄昏公路）的色阶，
     * 深青蓝夜空 → 云雾冷白 → 霞光橙 → 路面深灰，仅作为低透明度光学叠层使用。
     */
    val backdropStops = arrayOf(
        0.00f to Color(0x2A103A4E),
        0.26f to Color(0x243E5A72),
        0.54f to Color(0x2AD8D3C4),
        0.80f to Color(0x30E8963E),
        1.00f to Color(0x2A1C2C30)
    )

    /** 七波段光谱色散（红橙黄绿青蓝紫），对应 kyant_capsule_lens.frag 的 7 次采样 */
    val spectrum = listOf(
        Color(0xFFFF4757),
        Color(0xFFFF953C),
        Color(0xFFFFE05C),
        Color(0xFF56E296),
        Color(0xFF48D2EB),
        Color(0xFF4A80FF),
        Color(0xFFB266FF)
    )

    val accentBlue = Color(0xFF0A84FF)
    val accentPink = Color(0xFFFF5D8F)
    val accentViolet = Color(0xFF7C6BFF)

    val backgroundTop = Color(0xFF122C3C)
    val backgroundMid = Color(0xFF1A3346)
    val backgroundBottom = Color(0xFF1C2C30)

    /** 卡片玻璃：上亮下暗的半透明白，叠在深色底上形成折射面 */
    val cardBrush = Brush.verticalGradient(listOf(Color(0x30FFFFFF), Color(0x0AFFFFFF)))
    val navBrush = Brush.verticalGradient(listOf(Color(0x26FFFFFF), Color(0x0CFFFFFF)))
    val highlightBrush = Brush.verticalGradient(listOf(Color(0x66FFFFFF), Color(0x0AFFFFFF)))

    val dialogColor = Color(0xF2121524)
    val snackbarColor = Color(0xE6161A2E)
    /** 图片中部有亮云与霞光，卡片底色需足够深以保证白字对比度，同时仍能透出画面 */
    val panelColor = Color(0x8C0B1420)
    val primary = Color(0xFF8FB6FF)
    val onPrimary = Color(0xFF0B1020)

    val cardShape = RoundedCornerShape(22.dp)
    val barShape = RoundedCornerShape(30.dp)
    val controlShape = RoundedCornerShape(18.dp)
}

/** 背景：由 [LiquidBackdrop] 实现，保留入口名以便表现层统一调用 */
@Composable
fun GlassBackground(content: @Composable BoxScope.() -> Unit) = LiquidBackdrop(content)

/** 卡片/面板玻璃：由 [liquidPanel] 实现 */
fun Modifier.glassPanel(): Modifier = this.liquidPanel()
