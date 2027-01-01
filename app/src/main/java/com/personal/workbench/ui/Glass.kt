package com.personal.workbench.ui

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * 视觉 token：按 iOS 26 Liquid Glass 的材质分层 + Pixso 液态玻璃参数体系组织。
 *
 * 材质分三层（对应 iOS 26 的层级原则，禁止玻璃叠玻璃）：
 * - 画布层：`LiquidBackdrop`（用户指定背景图 + 遮罩）；
 * - 内容层：`liquidPanel` 深色厚材质卡片，承载数据与正文；
 * - 功能层：Dock / 按钮 / 开关 / 胶囊 / 弹层，使用 regular 玻璃材质（高光 + 折射 + 色散）。
 *
 * Pixso 液态玻璃参数与本文件的对应关系：
 * 光源角度/亮度 → `LIGHT_ANGLE` 与各组件顶部镜面高光；折射/深度 → 边缘亮带与内阴影；
 * 色散 → `spectrum` 七波段细边；模糊/亮度/饱和度 → `materialDeep` / `materialTint` 叠层。
 */
object Glass {
    /** 光源方向（Pixso「光源角度 -45°」）：左上入射 */
    const val LIGHT_ANGLE = -45f
    /** 光源亮度（Pixso 80%） */
    const val LIGHT_BRIGHTNESS = 0.80f

    /** 背景图的低透明度对角光学叠层（图片色阶：深青蓝夜空 → 云雾冷白 → 霞光橙 → 路面深灰） */
    val backdropStops = arrayOf(
        0.00f to Color(0x2A103A4E),
        0.26f to Color(0x243E5A72),
        0.54f to Color(0x2AD8D3C4),
        0.80f to Color(0x30E8963E),
        1.00f to Color(0x2A1C2C30)
    )

    /** 七波段光谱色散（红橙黄绿青蓝紫），对应 Pixso「色散」与 ghn-ui 的 7 次采样 */
    val spectrum = listOf(
        Color(0xFFFF453A),
        Color(0xFFFF9F0A),
        Color(0xFFFFD60A),
        Color(0xFF30D158),
        Color(0xFF64D2FF),
        Color(0xFF0A84FF),
        Color(0xFFBF5AF2)
    )

    // ── iOS 系统语义色（深色模式） ──
    val accentBlue = Color(0xFF0A84FF)
    val accentCyan = Color(0xFF64D2FF)
    val accentPink = Color(0xFFFF375F)
    val accentViolet = Color(0xFFBF5AF2)
    val accentGreen = Color(0xFF30D158)
    val accentOrange = Color(0xFFFF9F0A)
    val accentRed = Color(0xFFFF453A)

    val backgroundTop = Color(0xFF0B1420)
    val backgroundMid = Color(0xFF12202E)
    val backgroundBottom = Color(0xFF0E1A26)

    /**
     * 材质：内容卡片用「厚材质」——深色底 62% + 顶部白 14% 高光渐变，
     * 在黄昏公路这种亮暗交错的底图上仍保证白字 AA 对比度（Pixso 亮度 0%、饱和度 0% 的深色玻璃）。
     */
    val cardBrush = Brush.verticalGradient(listOf(Color(0x26FFFFFF), Color(0x05FFFFFF)))
    val navBrush = Brush.verticalGradient(listOf(Color(0x2EFFFFFF), Color(0x0AFFFFFF)))
    val highlightBrush = Brush.verticalGradient(listOf(Color(0x8CFFFFFF), Color(0x14FFFFFF), Color(0x00FFFFFF)))

    /** 功能层玻璃（Dock / 弹层）的深色衬底 + 顶部高光 */
    val materialDeep = Color(0x66101826)
    val materialTint = Color(0x1AFFFFFF)

    val dialogColor = Color(0xF2131B28)
    val snackbarColor = Color(0xE61A2230)
    /** 内容卡片底色：iOS 深色「厚材质」，仍能透出背景图 */
    val panelColor = Color(0x9E0B1320)
    val primary = Color(0xFF0A84FF)
    val onPrimary = Color.White

    // ── 形态 ──
    val cardShape = RoundedCornerShape(26.dp)
    val barShape = RoundedCornerShape(30.dp)
    val controlShape = RoundedCornerShape(18.dp)
    val pillShape = RoundedCornerShape(999.dp)
    val sheetShape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)
}

/** 背景：由 [LiquidBackdrop] 实现，保留入口名以便表现层统一调用 */
@Composable
fun GlassBackground(content: @Composable BoxScope.() -> Unit) = LiquidBackdrop(content)

/** 卡片/面板玻璃：由 [liquidPanel] 实现 */
fun Modifier.glassPanel(): Modifier = this.liquidPanel()
