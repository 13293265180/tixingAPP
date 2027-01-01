package com.personal.workbench.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * iOS 26 深色主题：
 * - 颜色取 iOS 系统语义色（systemBlue/Cyan/Green/Orange/Red/Pink/Violet）与深色背景；
 * - 字阶取 iOS 动态字体比例（大标题 32/700、标题 17/600、正文 15/400、辅助 13/400），
 *   Android 上以系统默认字体栈渲染，不引入网络字体；
 * - surface 保持半透明，让背景图与液态玻璃层透出。
 */
private val WorkbenchTypography = Typography(
    headlineLarge = TextStyle(fontSize = 32.sp, lineHeight = 38.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp),
    headlineMedium = TextStyle(fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp),
    headlineSmall = TextStyle(fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.SemiBold),
    titleLarge = TextStyle(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.2).sp),
    titleMedium = TextStyle(fontSize = 17.sp, lineHeight = 23.sp, fontWeight = FontWeight.SemiBold),
    titleSmall = TextStyle(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontSize = 15.sp, lineHeight = 22.sp),
    bodySmall = TextStyle(fontSize = 13.sp, lineHeight = 19.sp),
    labelLarge = TextStyle(fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold),
    labelMedium = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium),
    labelSmall = TextStyle(fontSize = 12.sp, lineHeight = 16.sp)
)

@Composable
fun WorkbenchTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Glass.primary,
            onPrimary = Glass.onPrimary,
            primaryContainer = Color(0x330A84FF),
            onPrimaryContainer = Color.White,
            secondary = Glass.accentBlue,
            onSecondary = Color.White,
            secondaryContainer = Color(0x5530D158),
            onSecondaryContainer = Color.White,
            tertiary = Glass.accentViolet,
            surface = Color(0x0AFFFFFF),
            surfaceContainerLowest = Color(0x0AFFFFFF),
            surfaceContainerLow = Color(0x14FFFFFF),
            surfaceContainer = Color(0x1AFFFFFF),
            surfaceContainerHigh = Color(0x24FFFFFF),
            surfaceContainerHighest = Color(0x2EFFFFFF),
            surfaceVariant = Color(0x1CFFFFFF),
            onSurface = Color(0xFFF5F7FA),
            onSurfaceVariant = Color(0xBFFFFFFF),
            background = Color.Transparent,
            onBackground = Color(0xFFF5F7FA),
            outline = Color(0x66FFFFFF),
            outlineVariant = Color(0x33FFFFFF),
            error = Glass.accentRed,
            onError = Color(0xFF2A0A0E),
            scrim = Color(0x99000000)
        ),
        typography = WorkbenchTypography,
        shapes = Shapes(
            extraSmall = RoundedCornerShape(10.dp),
            small = RoundedCornerShape(14.dp),
            medium = RoundedCornerShape(18.dp),
            large = RoundedCornerShape(24.dp),
            extraLarge = RoundedCornerShape(30.dp)
        ),
        content = content
    )
}
